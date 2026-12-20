package com.kazhdyy.whiteboard.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun isNewerVersion_comparesNumericSegmentsProperly() {
        assertTrue(AppUpdateChecker.isNewerVersion("2.2.10", "2.2.3"))
        assertTrue(AppUpdateChecker.isNewerVersion("v2.3.0", "2.2.9"))
        assertTrue(AppUpdateChecker.isNewerVersion("V3.0.0", "2.99.99"))
        assertTrue(AppUpdateChecker.isNewerVersion("v3", "2.2.6"))
        assertTrue(AppUpdateChecker.isNewerVersion("v3.1", "v3"))
        assertTrue(AppUpdateChecker.isNewerVersion("v3.10", "v3.2"))
        assertTrue(AppUpdateChecker.isNewerVersion("v4.0", "v3.9"))
        assertTrue(AppUpdateChecker.isNewerVersion("2.2.4", "2.2.3-debug"))
        assertFalse(AppUpdateChecker.isNewerVersion("3.0", "3"))
        assertFalse(AppUpdateChecker.isNewerVersion("2.2.3", "2.2.3"))
        assertFalse(AppUpdateChecker.isNewerVersion("2.2.2", "2.2.3"))
        assertFalse(AppUpdateChecker.isNewerVersion("2.2.3", "2.2.10"))
    }

    @Test
    fun parseReleaseJson_prefersShortAndMultiSegmentVersionedApkAssets() {
        val jsonV3 = """
            {
              "tag_name": "v3",
              "html_url": "https://github.com/SpandanBiswaz/Kazhdyy/releases/tag/v3",
              "body": "Major v3 release",
              "assets": [
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://example.com/app-release.apk"
                },
                {
                  "name": "kazhdyy-v3.apk",
                  "browser_download_url": "https://example.com/kazhdyy-v3.apk"
                }
              ]
            }
        """.trimIndent()
        val parsedV3 = AppUpdateChecker.parseReleaseJson(jsonV3)
        assertNotNull(parsedV3)
        assertEquals("3", parsedV3?.versionName)
        assertEquals("https://example.com/kazhdyy-v3.apk", parsedV3?.apkDownloadUrl)

        val jsonV31 = """
            {
              "tag_name": "v3.1",
              "html_url": "https://github.com/SpandanBiswaz/Kazhdyy/releases/tag/v3.1",
              "body": "Minor v3.1 release",
              "assets": [
                {
                  "name": "kazhdyy-v3.1.apk",
                  "browser_download_url": "https://example.com/kazhdyy-v3.1.apk"
                }
              ]
            }
        """.trimIndent()
        val parsedV31 = AppUpdateChecker.parseReleaseJson(jsonV31)
        assertNotNull(parsedV31)
        assertEquals("3.1", parsedV31?.versionName)
        assertEquals("https://example.com/kazhdyy-v3.1.apk", parsedV31?.apkDownloadUrl)
    }

    @Test
    fun parseReleaseJson_prefersVersionedApkAsset() {
        val json = """
            {
              "tag_name": "v2.2.4",
              "html_url": "https://github.com/SpandanBiswaz/Kazhdyy/releases/tag/v2.2.4",
              "body": "Bug fixes and improvements",
              "assets": [
                {
                  "name": "Kazhdyy-debug.apk",
                  "browser_download_url": "https://example.com/debug.apk"
                },
                {
                  "name": "kazhdyy-v2.2.4.apk",
                  "browser_download_url": "https://example.com/kazhdyy-v2.2.4.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = AppUpdateChecker.parseReleaseJson(json)
        assertNotNull(parsed)
        assertEquals("2.2.4", parsed?.versionName)
        assertEquals("v2.2.4", parsed?.tagName)
        assertEquals("Bug fixes and improvements", parsed?.releaseNotes)
        assertEquals("https://example.com/kazhdyy-v2.2.4.apk", parsed?.apkDownloadUrl)
    }

    @Test
    fun parseReleaseJson_fallsBackToFirstApkAsset() {
        val json = """
            {
              "tag_name": "v2.3.0",
              "html_url": "https://github.com/SpandanBiswaz/Kazhdyy/releases/tag/v2.3.0",
              "body": "",
              "assets": [
                {
                  "name": "notes.txt",
                  "browser_download_url": "https://example.com/notes.txt"
                },
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://example.com/app-release.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = AppUpdateChecker.parseReleaseJson(json)
        assertNotNull(parsed)
        assertEquals("https://example.com/app-release.apk", parsed?.apkDownloadUrl)
    }

    @Test
    fun parseReleaseJson_returnsNullOnMalformedOrMissingTag() {
        assertNull(AppUpdateChecker.parseReleaseJson("{invalid"))
        assertNull(AppUpdateChecker.parseReleaseJson("""{"body":"no tag"}"""))
    }
}
