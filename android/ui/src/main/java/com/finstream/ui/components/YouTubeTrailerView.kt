package com.finstream.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.finstream.shared.i18n.AppLanguage
import com.finstream.shared.i18n.Strings

enum class YouTubeTrailerMode {
    Preview,
    Full,
}

private const val YOUTUBE_ORIGIN = "https://www.youtube.com"
private const val YOUTUBE_EMBED_REFERER = "https://com.finstream.tv"
private const val DESKTOP_CHROME_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
private const val JS_BRIDGE_NAME = "FinStreamTrailerBridge"

private val youtubeEmbedRequestHeaders = mapOf(
    "Referer" to YOUTUBE_EMBED_REFERER,
    "Referrer-Policy" to "strict-origin-when-cross-origin",
)

private class YouTubeTrailerBridge(
    private val onPlayingChanged: ((Boolean) -> Unit)?,
    private val onPlaybackEnded: (() -> Unit)?,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onPlaying(playing: Boolean) {
        mainHandler.post { onPlayingChanged?.invoke(playing) }
    }

    @JavascriptInterface
    fun onPlaybackEnded() {
        mainHandler.post {
            onPlayingChanged?.invoke(false)
            onPlaybackEnded?.invoke()
        }
    }
}

private fun seedYouTubeConsentCookies() {
    CookieManager.getInstance().apply {
        setCookie("https://www.youtube.com", "CONSENT=YES+cb; Domain=.youtube.com; Path=/")
        setCookie("https://www.youtube.com", "SOCS=CAI; Domain=.youtube.com; Path=/")
        flush()
    }
}

private fun buildYouTubeEmbedHtml(embedUrl: String): String = """
<!DOCTYPE html>
<html>
<head>
    <meta name="referrer" content="strict-origin-when-cross-origin">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <style>
        html, body { margin: 0; padding: 0; background: #000; height: 100%; overflow: hidden; }
        iframe { position: absolute; top: 0; left: 0; width: 100%; height: 100%; border: 0; }
    </style>
</head>
<body>
    <iframe
        src="$embedUrl"
        referrerpolicy="strict-origin-when-cross-origin"
        allow="autoplay; encrypted-media; fullscreen"
        allowfullscreen>
    </iframe>
</body>
</html>
""".trimIndent()

private fun buildYouTubePreviewPlayerHtml(videoId: String, playerVarsJson: String): String = """
<!DOCTYPE html>
<html>
<head>
    <meta name="referrer" content="strict-origin-when-cross-origin">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <style>
        html, body { margin: 0; padding: 0; background: #000; height: 100%; overflow: hidden; }
        #player { position: absolute; top: 0; left: 0; width: 100%; height: 100%; }
    </style>
</head>
<body>
    <div id="player"></div>
    <script src="https://www.youtube.com/iframe_api"></script>
    <script>
        var player;
        function onYouTubeIframeAPIReady() {
            player = new YT.Player('player', {
                videoId: '$videoId',
                playerVars: $playerVarsJson,
                events: {
                    onReady: function() {
                        try {
                            player.unMute();
                            player.setVolume(100);
                        } catch (e) {}
                    },
                    onStateChange: function(event) {
                        if (event.data === YT.PlayerState.PLAYING) {
                            try {
                                player.unMute();
                                player.setVolume(100);
                            } catch (e) {}
                            $JS_BRIDGE_NAME.onPlaying(true);
                        } else if (event.data === YT.PlayerState.ENDED) {
                            $JS_BRIDGE_NAME.onPlaybackEnded();
                        }
                    }
                }
            });
        }
    </script>
</body>
</html>
""".trimIndent()

private fun WebView.loadYouTubeEmbed(embedUrl: String) {
    loadDataWithBaseURL(
        YOUTUBE_EMBED_REFERER,
        buildYouTubeEmbedHtml(embedUrl),
        "text/html",
        "utf-8",
        null,
    )
    tag = embedUrl
}

private fun WebView.loadYouTubePreviewPlayer(videoId: String, playerVarsJson: String) {
    val html = buildYouTubePreviewPlayerHtml(videoId, playerVarsJson)
    loadDataWithBaseURL(
        YOUTUBE_EMBED_REFERER,
        html,
        "text/html",
        "utf-8",
        null,
    )
    tag = "preview:$videoId"
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeTrailerView(
    videoId: String,
    mode: YouTubeTrailerMode,
    modifier: Modifier = Modifier,
    blockTouchInput: Boolean = false,
    onPlayingChanged: ((Boolean) -> Unit)? = null,
    onPlaybackEnded: (() -> Unit)? = null,
) {
    val embedUrl = remember(videoId, mode, Strings.language) {
        buildYouTubeEmbedUrl(videoId, mode)
    }
    val previewPlayerVars = remember(Strings.language) {
        buildYouTubePreviewPlayerVars()
    }
    val bridge = remember(onPlayingChanged, onPlaybackEnded) {
        YouTubeTrailerBridge(onPlayingChanged, onPlaybackEnded)
    }

    DisposableEffect(videoId) {
        onDispose { onPlayingChanged?.invoke(false) }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(Color.BLACK)
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                isFocusable = false
                isFocusableInTouchMode = false
                isClickable = false
                isLongClickable = false
                if (blockTouchInput) {
                    setOnTouchListener { _, _ -> false }
                }
                setOnFocusChangeListener { view, hasFocus ->
                    if (hasFocus) view.clearFocus()
                }
                if (mode == YouTubeTrailerMode.Preview) {
                    setOnKeyListener { _, keyCode, event ->
                        if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                        when (keyCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT,
                            KeyEvent.KEYCODE_DPAD_RIGHT,
                            KeyEvent.KEYCODE_DPAD_UP,
                            KeyEvent.KEYCODE_DPAD_DOWN,
                            -> false
                            else -> false
                        }
                    }
                }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.userAgentString = DESKTOP_CHROME_UA
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                seedYouTubeConsentCookies()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    settings.safeBrowsingEnabled = true
                }
                webChromeClient = WebChromeClient()
                if (mode == YouTubeTrailerMode.Preview) {
                    addJavascriptInterface(bridge, JS_BRIDGE_NAME)
                    webViewClient = WebViewClient()
                    loadYouTubePreviewPlayer(videoId, previewPlayerVars)
                } else {
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            onPlayingChanged?.invoke(true)
                        }
                    }
                    loadYouTubeEmbed(embedUrl)
                }
            }
        },
        update = { webView ->
            if (mode == YouTubeTrailerMode.Preview) {
                val tag = "preview:$videoId"
                if (webView.tag != tag) {
                    webView.loadYouTubePreviewPlayer(videoId, previewPlayerVars)
                }
            } else if (webView.tag != embedUrl) {
                webView.loadYouTubeEmbed(embedUrl)
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.loadUrl("about:blank", youtubeEmbedRequestHeaders)
            webView.destroy()
            onPlayingChanged?.invoke(false)
        },
    )
}

private fun buildYouTubePreviewPlayerVars(): String {
    val params = buildList {
        add("autoplay" to 1)
        add("playsinline" to 1)
        add("rel" to 0)
        add("modestbranding" to 1)
        add("controls" to 0)
        add("origin" to YOUTUBE_EMBED_REFERER)
        if (Strings.language == AppLanguage.POLISH) {
            add("hl" to "pl")
            add("cc_load_policy" to 1)
            add("cc_lang_pref" to "pl")
        }
    }
    return params.joinToString(prefix = "{", postfix = "}") { (key, value) ->
        when (value) {
            is Int -> "\"$key\":$value"
            is String -> "\"$key\":\"$value\""
            else -> "\"$key\":$value"
        }
    }
}

fun buildYouTubeEmbedUrl(videoId: String, mode: YouTubeTrailerMode): String {
    val params = buildList {
        add("autoplay=1")
        add("playsinline=1")
        add("rel=0")
        add("modestbranding=1")
        add("enablejsapi=1")
        if (Strings.language == AppLanguage.POLISH) {
            add("hl=pl")
            add("cc_load_policy=1")
            add("cc_lang_pref=pl")
        }
        when (mode) {
            YouTubeTrailerMode.Preview -> {
                add("controls=0")
            }
            YouTubeTrailerMode.Full -> {
                add("controls=1")
            }
        }
    }.joinToString("&")
    return "$YOUTUBE_ORIGIN/embed/$videoId?$params"
}
