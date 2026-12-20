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
        assertTrue(AppUpdateChecker.isNewerVersion("2.2.4", "2.2.3-debug"))
        assertFalse(AppUpdateChecker.isNewerVersion("2.2.3", "2.2.3"))
        assertFalse(AppUpdateChecker.isNewerVersion("2.2.2", "2.2.3"))
        assertFalse(AppUpdateChecker.isNewerVersion("2.2.3", "2.2.10"))
    }

    @Test
    fun parseReleaseJson_prefersUniversalApkAsset() {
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
                  "name": "Kazhdyy-universal.apk",
                  "browser_download_url": "https://example.com/Kazhdyy-universal.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = AppUpdateChecker.parseReleaseJson(json)
        assertNotNull(parsed)
        assertEquals("2.2.4", parsed?.versionName)
        assertEquals("v2.2.4", parsed?.tagName)
        assertEquals("Bug fixes and improvements", parsed?.releaseNotes)
        assertEquals("https://example.com/Kazhdyy-universal.apk", parsed?.apkDownloadUrl)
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
