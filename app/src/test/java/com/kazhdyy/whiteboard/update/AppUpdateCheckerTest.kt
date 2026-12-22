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
    fun isTestBuild_and_extractTestNumber_handleTestVersions() {
        assertTrue(AppUpdateChecker.isTestBuild("1TEST"))
        assertTrue(AppUpdateChecker.isTestBuild("v2TEST"))
        assertTrue(AppUpdateChecker.isTestBuild("2TEST-debug"))
        assertFalse(AppUpdateChecker.isTestBuild("3.2"))
        assertFalse(AppUpdateChecker.isTestBuild("v3.2"))
        assertEquals(2, AppUpdateChecker.extractTestNumber("2TEST"))
        assertEquals(12, AppUpdateChecker.extractTestNumber("v12test"))
        assertNull(AppUpdateChecker.extractTestNumber("3.2"))
    }

    @Test
    fun evaluateTestReleaseUpdate_distinguishesTestFromPublicRelease() {
        val json = """
            [
              {
                "tag_name": "v2TEST",
                "prerelease": true,
                "html_url": "https://github.com/SpandanBiswaz/Kazhdyy/releases/tag/v2TEST",
                "body": "Test v2",
                "assets": [
                  {
                    "name": "kazhdyy-v2TEST.apk",
                    "browser_download_url": "https://example.com/kazhdyy-v2TEST.apk"
                  }
                ]
              },
              {
                "tag_name": "v3.2",
                "prerelease": false,
                "html_url": "https://github.com/SpandanBiswaz/Kazhdyy/releases/tag/v3.2",
                "body": "Public v3.2",
                "assets": [
                  {
                    "name": "kazhdyy-v3.2.apk",
                    "browser_download_url": "https://example.com/kazhdyy-v3.2.apk"
                  }
                ]
              }
            ]
        """.trimIndent()
        val releases = AppUpdateChecker.parseReleasesJson(json)
        assertNotNull(releases)

        val resultForV2 = AppUpdateChecker.evaluateTestReleaseUpdate(releases!!, "2TEST")
        assertTrue(resultForV2 is UpdateCheckResult.UpToDateTestBuild)
        val testStatus = resultForV2 as UpdateCheckResult.UpToDateTestBuild
        assertEquals("2TEST", testStatus.currentVersionName)
        assertEquals("v3.2", testStatus.latestPublicTag)

        val resultForV1 = AppUpdateChecker.evaluateTestReleaseUpdate(releases, "1TEST")
        assertTrue(resultForV1 is UpdateCheckResult.UpdateAvailable)
        val update = (resultForV1 as UpdateCheckResult.UpdateAvailable).info
        assertEquals("2TEST", update.versionName)
        assertEquals("v2TEST", update.tagName)
        assertEquals("https://example.com/kazhdyy-v2TEST.apk", update.apkDownloadUrl)
    }
}
