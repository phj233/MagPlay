package top.phj233.magplay.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import top.phj233.magplay.i18n.AppLanguage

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

    @Test
    fun parseIpAndConvertFlag() {
        assertEquals("8.8.8.8", IpGeoUtils.extractHostIp("8.8.8.8:6881"))
        assertEquals("2001:db8::1", IpGeoUtils.extractHostIp("[2001:db8::1]:51413"))
        assertTrue(IpGeoUtils.isLocalOrPrivateIp("192.168.1.10"))
        assertTrue(IpGeoUtils.isLocalOrPrivateIp("127.0.0.1"))
        assertFalse(IpGeoUtils.isLocalOrPrivateIp("8.8.8.8"))
        assertEquals("🇨🇳", IpGeoUtils.countryCodeToFlag("cn"))
        assertEquals("🇺🇸", IpGeoUtils.countryCodeToFlag("US"))
        assertEquals("", IpGeoUtils.countryCodeToFlag("INVALID"))
    }

    @Test
    fun rewriteSessionPathsAndBuildCandidates() {
        val raw = """
            {
              "torrents": {
                "0": {
                  "info_hash": "0123456789abcdef0123456789abcdef01234567",
                  "trackers": [],
                  "output_folder": "/storage/emulated/0/Android/data/top.phj233.magplay/files/Download/MagPlay/ShowA",
                  "only_files": [0],
                  "is_paused": false
                }
              }
            }
        """.trimIndent()
        val rewritten = SessionPathUtils.rewriteSessionJsonOutputFolders(
            sessionJson = raw,
            newDownloadDir = "/storage/emulated/0/Download/MagPlay",
            oldDownloadDir = "/storage/emulated/0/Android/data/top.phj233.magplay/files/Download/MagPlay",
        )
        assertTrue(rewritten != null)
        assertTrue(rewritten.contains("/storage/emulated/0/Download/MagPlay/ShowA"))

        val autoHealed = SessionPathUtils.rewriteSessionJsonOutputFolders(
            sessionJson = raw,
            newDownloadDir = "/storage/emulated/0/Download/MagPlay",
            oldDownloadDir = null,
            shouldRewrite = { true },
        )
        assertTrue(autoHealed != null)
        assertTrue(autoHealed.contains("/storage/emulated/0/Download/MagPlay/ShowA"))

        val candidates = SessionPathUtils.candidateTaskBaseDirs(
            taskOutputFolder = "/old/path/MagPlay/ShowA",
            currentDownloadDir = "/new/path/MagPlay",
        )
        assertEquals(
            listOf("/old/path/MagPlay/ShowA", "/new/path/MagPlay/ShowA", "/new/path/MagPlay"),
            candidates,
        )
    }

    @Test
    fun resolveLanguageFromSystemAndTag() {
        assertEquals(AppLanguage.ZH_CN, AppLanguage.fromSystemTag("zh-Hans-CN"))
        assertEquals(AppLanguage.EN, AppLanguage.fromSystemTag("en-US"))
        assertEquals(AppLanguage.EN, AppLanguage.fromSystemTag("ja-JP"))
        assertEquals(AppLanguage.ZH_CN, AppLanguage.fromTag("zh-CN"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("system"))
    }
}
