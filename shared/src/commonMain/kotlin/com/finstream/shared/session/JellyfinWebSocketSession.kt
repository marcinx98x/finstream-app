package com.finstream.shared.session

import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.model.PlaystateCommand
import com.finstream.shared.model.RemotePlaybackCommand
import com.finstream.shared.model.UserDto
import com.finstream.shared.network.HttpClientProvider
import com.finstream.shared.network.SkipActiveSessionExpiry
import com.finstream.shared.network.createJson
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.header
import io.ktor.http.URLProtocol
import io.ktor.http.path
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * Cast receiver: keeps a Jellyfin WebSocket + Capabilities/Full open for each saved
 * profile (shadow sessions), so the phone can discover the TV without the same
 * profile already selected on Who's Watching.
 *
 * Also advertises the active [SessionManager] session when that user is not already
 * covered by a saved-profile shadow (URL mismatch / edge cases).
 *
 * Shadow [deviceId] = `{base}:cast:{userId}` so Jellyfin does not merge sessions.
 */
class JellyfinWebSocketSession(
    private val apiClient: JellyfinApiClient,
    private val sessionStorage: SessionStorage,
    private val sessionManager: SessionManager,
    private val jellyfinClientConfig: JellyfinClientConfig,
    private val httpClientProvider: HttpClientProvider,
) {
    private val json = createJson()
    private val _commands = MutableSharedFlow<RemotePlaybackCommand>(extraBufferCapacity = 16)
    val commands: SharedFlow<RemotePlaybackCommand> = _commands.asSharedFlow()

    private var supervisorJob: Job? = null
    private val connectionsMutex = Mutex()
    private val connectionJobs = mutableMapOf<String, Job>()

    fun start(scope: CoroutineScope) {
        if (supervisorJob?.isActive == true) return
        supervisorJob = scope.launch {
            while (isActive) {
                runCatching { syncCastReceivers(this) }
                    .onFailure { println("[FinStream] Cast receiver sync failed: ${it.message}") }
                delay(PROFILE_SYNC_INTERVAL_MS)
            }
        }
    }

    fun stop() {
        supervisorJob?.cancel()
        supervisorJob = null
        connectionJobs.values.forEach { it.cancel() }
        connectionJobs.clear()
    }

    /** Force an immediate re-read of saved profiles (e.g. after add/remove profile). */
    fun requestSync(scope: CoroutineScope) {
        scope.launch {
            runCatching { syncCastReceivers(scope) }
        }
    }

    private suspend fun syncCastReceivers(scope: CoroutineScope) {
        val desired = loadCastReceiverSessions()
        val desiredIds = desired.map { it.deviceId }.toSet()
        connectionsMutex.withLock {
            val stale = connectionJobs.keys.filter { it !in desiredIds }
            stale.forEach { id ->
                connectionJobs.remove(id)?.cancel()
            }
            for (session in desired) {
                val existing = connectionJobs[session.deviceId]
                if (existing?.isActive == true) continue
                connectionJobs[session.deviceId] = scope.launch {
                    runConnectionLoop(session)
                }
            }
        }
    }

    internal suspend fun loadCastReceiverSessions(): List<ServerSession> {
        val server = sessionStorage.getServer() ?: return emptyList()
        httpClientProvider.ensureAllowInsecure(server.allowInsecureCertificates)
        val baseDeviceId = sessionStorage.getDeviceId()
        val serverKey = normalizeServerUrl(server.url)

        val byUserId = linkedMapOf<String, ServerSession>()
        for (profile in sessionStorage.getProfiles()) {
            if (!serverUrlsMatch(profile.serverUrl, serverKey)) continue
            byUserId[profile.userId] = ServerSession(
                serverUrl = profile.serverUrl.trim().trimEnd('/'),
                accessToken = profile.accessToken,
                user = UserDto(
                    id = profile.userId,
                    name = profile.userName,
                    primaryImageTag = profile.imageTag,
                ),
                deviceId = castDeviceId(baseDeviceId, profile.userId),
                clientName = FinStreamClients.ANDROID_TV,
                deviceName = jellyfinClientConfig.deviceName,
                clientVersion = jellyfinClientConfig.clientVersion,
                allowInsecureCertificates = server.allowInsecureCertificates,
            )
        }

        val active = sessionManager.currentSession()
        if (active != null &&
            serverUrlsMatch(active.serverUrl, serverKey) &&
            active.user.id !in byUserId
        ) {
            byUserId[active.user.id] = active.copy(
                serverUrl = active.serverUrl.trim().trimEnd('/'),
                deviceId = castDeviceId(baseDeviceId, active.user.id),
                clientName = FinStreamClients.ANDROID_TV,
                allowInsecureCertificates = server.allowInsecureCertificates,
            )
        }

        return byUserId.values.toList()
    }

    private suspend fun runConnectionLoop(session: ServerSession) {
        var attempt = 0
        while (currentCoroutineContext().isActive) {
            try {
                connectOnce(session)
                attempt = 0
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                println(
                    "[FinStream] Cast WS disconnected user=${session.user.id}: ${error.message}",
                )
                val message = error.message.orEmpty()
                if (message.contains("401") || message.contains("Unauthorized", ignoreCase = true)) {
                    // Revoked cast token — stop hammering the server.
                    break
                }
            }
            attempt += 1
            delay((1_000L * (1 shl attempt.coerceAtMost(5))).coerceAtMost(30_000L))
        }
    }

    private suspend fun connectOnce(session: ServerSession) {
        val base = session.serverUrl.trimEnd('/')
        val isSecure = base.startsWith("https://", ignoreCase = true)
        val withoutScheme = base
            .substringAfter("://", missingDelimiterValue = base)
        val authority = withoutScheme.substringBefore('/')
        val pathPrefix = withoutScheme.substringAfter('/', missingDelimiterValue = "")
        val hostname = authority.substringBefore(':')
        val portNumber = authority.substringAfter(':', missingDelimiterValue = "")
            .toIntOrNull()
        val pathSegments = buildList {
            if (pathPrefix.isNotBlank()) {
                addAll(pathPrefix.split('/').filter { it.isNotBlank() })
            }
            add("socket")
        }

        httpClientProvider.client.webSocket(
            request = {
                attributes.put(SkipActiveSessionExpiry, Unit)
                url {
                    protocol = if (isSecure) URLProtocol.WSS else URLProtocol.WS
                    host = hostname
                    if (portNumber != null) {
                        port = portNumber
                    }
                    path(*pathSegments.toTypedArray())
                    parameters.append("api_key", session.accessToken)
                    parameters.append("deviceId", session.deviceId)
                }
                header(
                    "Authorization",
                    apiClient.buildAuthorizationHeader(session),
                )
            },
        ) {
            // Keep shadow LastActivityDate / SupportsRemoteControl fresh: Jellyfin
            // does not bump session activity from WebSocket KeepAlive alone, and the
            // phone filters with activeWithinSeconds — without this, Cast finds the
            // TV once then loses it until app restart.
            coroutineScope {
                suspend fun postCapabilities() {
                    runCatching {
                        apiClient.postFullCapabilities(
                            session,
                            expireSessionOnUnauthorized = false,
                        )
                    }
                        .onFailure {
                            println(
                                "[FinStream] Capabilities/Full failed user=${session.user.id}: ${it.message}",
                            )
                        }
                }
                postCapabilities()
                launch {
                    while (isActive) {
                        delay(CAPABILITIES_HEARTBEAT_MS)
                        postCapabilities()
                    }
                }
                for (frame in incoming) {
                    val text = (frame as? Frame.Text)?.readText() ?: continue
                    handleMessage(text, receiverUserId = session.user.id) { outgoingMessage ->
                        outgoing.send(Frame.Text(outgoingMessage))
                    }
                }
            }
        }
    }

    private suspend fun handleMessage(
        text: String,
        receiverUserId: String,
        send: suspend (String) -> Unit,
    ) {
        val envelope = runCatching { json.decodeFromString(WsEnvelope.serializer(), text) }
            .getOrNull() ?: return
        when (envelope.messageType) {
            "ForceKeepAlive" -> {
                send("""{"MessageType":"KeepAlive"}""")
            }
            "KeepAlive" -> send("""{"MessageType":"KeepAlive"}""")
            "Play" -> {
                val data = envelope.data ?: return
                val play = runCatching {
                    json.decodeFromJsonElement(PlayMessageData.serializer(), data)
                }.getOrNull() ?: return
                val itemId = play.itemIds?.firstOrNull() ?: return
                _commands.emit(
                    RemotePlaybackCommand.Play(
                        itemId = itemId,
                        startPositionTicks = play.startPositionTicks ?: 0L,
                        controllingUserId = play.controllingUserId ?: receiverUserId,
                    ),
                )
            }
            "Playstate" -> {
                val data = envelope.data ?: return
                val state = runCatching {
                    json.decodeFromJsonElement(PlaystateMessageData.serializer(), data)
                }.getOrNull() ?: return
                _commands.emit(
                    RemotePlaybackCommand.Playstate(
                        command = parsePlaystateCommand(state.command),
                        seekPositionTicks = state.seekPositionTicks,
                    ),
                )
            }
        }
    }

    private fun parsePlaystateCommand(raw: String?): PlaystateCommand = when (raw?.lowercase()) {
        "stop" -> PlaystateCommand.Stop
        "pause" -> PlaystateCommand.Pause
        "unpause" -> PlaystateCommand.Unpause
        "seek" -> PlaystateCommand.Seek
        "nexttrack" -> PlaystateCommand.NextTrack
        "previoustrack" -> PlaystateCommand.PreviousTrack
        else -> PlaystateCommand.Unknown
    }

    @Serializable
    private data class WsEnvelope(
        @SerialName("MessageType") val messageType: String,
        @SerialName("MessageId") val messageId: String? = null,
        @SerialName("Data") val data: JsonElement? = null,
    )

    @Serializable
    private data class PlayMessageData(
        @SerialName("ItemIds") val itemIds: List<String>? = null,
        @SerialName("StartPositionTicks") val startPositionTicks: Long? = null,
        @SerialName("ControllingUserId") val controllingUserId: String? = null,
    )

    @Serializable
    private data class PlaystateMessageData(
        @SerialName("Command") val command: String? = null,
        @SerialName("SeekPositionTicks") val seekPositionTicks: Long? = null,
    )

    companion object {
        private const val PROFILE_SYNC_INTERVAL_MS = 15_000L
        private const val CAPABILITIES_HEARTBEAT_MS = 60_000L

        fun castDeviceId(baseDeviceId: String, userId: String): String =
            "$baseDeviceId:cast:$userId"

        fun normalizeServerUrl(url: String): String = url.trim().trimEnd('/')

        fun serverUrlsMatch(a: String, bNormalized: String): Boolean =
            normalizeServerUrl(a).equals(bNormalized, ignoreCase = true)
    }
}
