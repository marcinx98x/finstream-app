package com.finstream.shared.contract

import com.finstream.shared.model.PlaybackInfoResponse
import com.finstream.shared.network.createJson
import com.finstream.shared.settings.FinStreamClientConfig
import com.finstream.shared.settings.FinStreamGenreCatalogResponse
import com.finstream.shared.settings.FinStreamIdListResponse
import com.finstream.shared.settings.FinStreamMovieCollectionResponse
import com.finstream.shared.testing.FixtureLoader
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ContractFixtureTest {
    private val json = createJson()

    @Test
    fun browseConfig_parsesAndOmitsSecrets() {
        val raw = FixtureLoader.read("finstream/browse-config.json")
        assertFalse(raw.contains("tmdb", ignoreCase = true) && raw.contains("ApiKey", ignoreCase = true))
        assertFalse(raw.contains("tvdbApiKey", ignoreCase = true))
        assertFalse(raw.contains("tvdbPin", ignoreCase = true))

        val config = json.decodeFromString(FinStreamClientConfig.serializer(), raw)
        assertTrue(config.homeSlots.isNotEmpty())
        assertTrue(config.moviesSlots.any { it.kind.name == "Top10" || it.kind.name.contains("Top") })
        assertTrue(config.seriesSlots.isNotEmpty())
    }

    @Test
    fun top10Home_parsesOrderedIds() {
        val parsed = json.decodeFromString(
            FinStreamIdListResponse.serializer(),
            FixtureLoader.read("finstream/top10-home.json"),
        )
        assertEquals("home", parsed.scope)
        assertEquals(10, parsed.itemIds.size)
        assertEquals("11111111-1111-1111-1111-111111111111", parsed.itemIds.first())
        assertNotNull(parsed.updatedAt)
    }

    @Test
    fun top10PascalCase_parsesViaJsonNames() {
        val parsed = json.decodeFromString(
            FinStreamIdListResponse.serializer(),
            FixtureLoader.read("finstream/top10-pascal.json"),
        )
        assertEquals("movies", parsed.scope)
        assertEquals(1, parsed.itemIds.size)
    }

    @Test
    fun genresPl_parsesMergedGroups() {
        val parsed = json.decodeFromString(
            FinStreamGenreCatalogResponse.serializer(),
            FixtureLoader.read("finstream/genres-pl.json"),
        )
        assertEquals(2, parsed.genres.size)
        assertEquals("tmdb:35", parsed.genres.first().key)
        assertTrue(parsed.genres.first().matched)
        assertTrue(parsed.genres.first().names.contains("Komedia"))
    }

    @Test
    fun movieCollection_parsesTitleAndIds() {
        val parsed = json.decodeFromString(
            FinStreamMovieCollectionResponse.serializer(),
            FixtureLoader.read("finstream/movie-collection.json"),
        )
        assertEquals("The Matrix Collection", parsed.title)
        assertEquals(3, parsed.itemIds.size)
    }

    @Test
    fun seriesCollection_parsesTitleAndIds() {
        val parsed = json.decodeFromString(
            FinStreamMovieCollectionResponse.serializer(),
            FixtureLoader.read("finstream/series-collection.json"),
        )
        assertEquals("Star Wars Universe", parsed.title)
        assertEquals(2, parsed.itemIds.size)
    }

    @Test
    fun movieSimilar_parsesIdList() {
        val parsed = json.decodeFromString(
            FinStreamIdListResponse.serializer(),
            FixtureLoader.read("finstream/movie-similar.json"),
        )
        assertEquals(3, parsed.itemIds.size)
    }

    @Test
    fun ping_hasOkPluginVersion() {
        val obj = json.decodeFromString(JsonObject.serializer(), FixtureLoader.read("finstream/ping.json"))
        assertEquals("true", obj.getValue("ok").jsonPrimitive.content)
        assertEquals("FinStream", obj.getValue("plugin").jsonPrimitive.content)
        assertTrue(obj.getValue("version").jsonPrimitive.content.isNotBlank())
    }

    @Test
    fun playbackInfoDirectPlay_parsesMediaSourceFlags() {
        val parsed = json.decodeFromString(
            PlaybackInfoResponse.serializer(),
            FixtureLoader.read("playback/playbackinfo-direct-play.json"),
        )
        val source = parsed.mediaSources.single()
        assertTrue(source.supportsDirectPlay)
        assertTrue(source.supportsDirectStream)
        assertEquals("h264", source.mediaStreams.first { it.type.equals("Video", true) }.codec)
    }

    @Test
    fun playbackInfoTranscodeOnly_parsesHevc() {
        val parsed = json.decodeFromString(
            PlaybackInfoResponse.serializer(),
            FixtureLoader.read("playback/playbackinfo-transcode-only.json"),
        )
        val source = parsed.mediaSources.single()
        assertFalse(source.supportsDirectPlay)
        assertFalse(source.supportsDirectStream)
        assertEquals("hevc", source.mediaStreams.first { it.type.equals("Video", true) }.codec)
    }

    @Test
    fun softFailEmptySimilar_isEmptyList() {
        val parsed = json.decodeFromString(
            FinStreamIdListResponse.serializer(),
            FixtureLoader.read("errors/movie-similar-empty.json"),
        )
        assertTrue(parsed.itemIds.isEmpty())
    }
}
