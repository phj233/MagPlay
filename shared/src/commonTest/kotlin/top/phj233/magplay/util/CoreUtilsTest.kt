package top.phj233.magplay.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoreUtilsTest {
    @Test
    fun parseValidMagnetAndMergeTrackers() {
        val link = "magnet:?xt=urn:btih:0123456789ABCDEF0123456789ABCDEF01234567&dn=Sample+Video&tr=udp%3A%2F%2Ftracker.a.com%3A1337%2Fannounce"
        val parsed = MagnetUriParser.parse(link).getOrThrow()
        assertEquals("0123456789abcdef0123456789abcdef01234567", parsed.infoHash)
        assertEquals("Sample Video", parsed.displayName)
        assertEquals(listOf("udp://tracker.a.com:1337/announce"), parsed.trackers)

        val merged = MagnetUriParser.mergeTrackers(
            link,
            listOf("udp://tracker.a.com:1337/announce", "https://tracker.b.com/announce"),
        )
        val reparsed = MagnetUriParser.parse(merged).getOrThrow()
        assertEquals(2, reparsed.trackers.size)
    }

    @Test
    fun rejectInvalidMagnet() {
        assertTrue(MagnetUriParser.parse("https://example.com").isFailure)
        assertTrue(MagnetUriParser.parse("magnet:?dn=NoHash").isFailure)
    }

    @Test
    fun extractMagnetFromSharedText() {
        val mixed = "【测试标题】\nmagnet:?xt=urn:btih:89153ab34f9da3802e29764a3c6d523153941472&dn=demo\n来自浏览器"
        assertEquals(
            "magnet:?xt=urn:btih:89153ab34f9da3802e29764a3c6d523153941472&dn=demo",
            MagnetUriParser.extractFirstMagnetLink(mixed),
        )
        assertNull(MagnetUriParser.extractFirstMagnetLink("普通网页文本 https://example.com"))
    }

    @Test
    fun formatBytesAndSpeed() {
        assertEquals("0 B", FormatUtils.formatBytes(0))
        assertEquals("512 B", FormatUtils.formatBytes(512))
        assertEquals("1.5 KB", FormatUtils.formatBytes(1536))
        assertEquals("2.0 MB/s", FormatUtils.formatSpeed(2L * 1024L * 1024L))
        assertEquals("45%", FormatUtils.formatPercent(0.452f))
    }

    @Test
    fun classifyMediaAndNormalizeTrackers() {
        assertTrue(MediaFileClassifier.isVideo("movie.MKV"))
        assertTrue(MediaFileClassifier.isVideo("clip.mp4"))
        assertFalse(MediaFileClassifier.isVideo("readme.txt"))
        assertTrue(MediaFileClassifier.isAudio("song.flac"))

        val trackers = TrackerNormalizer.parseLines(
            """
            udp://a.example:1337/announce

            ftp://invalid.example/announce
            udp://a.example:1337/announce
            https://b.example/announce
            """.trimIndent(),
        )
        assertEquals(
            listOf("udp://a.example:1337/announce", "https://b.example/announce"),
            trackers,
        )
    }
}
