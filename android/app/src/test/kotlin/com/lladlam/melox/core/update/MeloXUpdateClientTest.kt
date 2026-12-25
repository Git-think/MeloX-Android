package com.lladlam.melox.core.update

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeloXUpdateClientTest {
    private val client = MeloXUpdateClient()

    @Test
    fun androidTagPrefixIsIgnored() {
        assertTrue(client.isNewer("android-v0.4.2-Dev", "0.4.1-Beta"))
    }

    @Test
    fun equalAndroidTagIsNotNewer() {
        assertFalse(client.isNewer("android-v0.4.2-Dev", "0.4.2-Dev"))
    }

    @Test
    fun regularVersionPrefixStillWorks() {
        assertTrue(client.isNewer("v0.5.0", "0.4.2-Dev"))
    }

    @Test
    fun supportedReleaseTagFormatsAreDetected() {
        listOf(
            "android-0.5.0-Beta",
            "0.5.0-Beta",
            "0.5.0",
            "android-0.5.0",
        ).forEach { latest ->
            assertTrue("Expected $latest to be detected as newer", client.isNewer(latest, "0.4.4-Beta"))
        }
    }

    @Test
    fun supportedFormatsCompareAsTheSameVersion() {
        listOf(
            "android-0.4.4-Beta",
            "0.4.4-Beta",
            "0.4.4",
            "android-0.4.4",
        ).forEach { latest ->
            assertFalse("Expected $latest to match the installed version", client.isNewer(latest, "0.4.4-Beta"))
        }
    }

    @Test
    fun malformedVersionsAreNotTreatedAsUpdates() {
        assertFalse(client.isNewer("android-latest", "0.4.4-Beta"))
        assertFalse(client.isNewer("0.5", "0.4.4-Beta"))
        assertFalse(client.isNewer("0.5.0", "unknown"))
    }

    @Test
    fun releasesSelectHighestSupportedAndroidVersion() {
        val release = client.parseReleases(
            """[
                {"tag_name":"unrelated","draft":false,"html_url":"https://github.com/Git-think/MeloX-Android/releases/tag/unrelated"},
                {"tag_name":"android-0.5.0-Beta","name":"Beta","body":"notes","draft":false,"prerelease":true,"published_at":"2026-08-26T00:00:00Z","html_url":"https://github.com/Git-think/MeloX-Android/releases/tag/android-0.5.0-Beta","assets":[{"name":"MeloX.apk","browser_download_url":"https://github.com/Git-think/MeloX-Android/releases/download/android-0.5.0-Beta/MeloX.apk"}]},
                {"tag_name":"0.4.9","draft":false,"published_at":"2026-08-27T00:00:00Z","html_url":"https://github.com/Git-think/MeloX-Android/releases/tag/0.4.9","assets":[]},
                {"tag_name":"android-9.0.0","draft":true,"html_url":"https://github.com/Git-think/MeloX-Android/releases/tag/android-9.0.0"}
            ]""".trimIndent(),
        )

        requireNotNull(release)
        assertEquals("android-0.5.0-Beta", release.version)
        assertEquals("MeloX.apk", release.apkName)
    }

    @Test
    fun releasesAcceptEverySupportedTagShape() {
        listOf("android-0.5.0-Beta", "0.5.0-Beta", "0.5.0", "android-0.5.0").forEach { tag ->
            val release = client.parseReleases(
                """[{"tag_name":"$tag","draft":false,"html_url":"https://github.com/Git-think/MeloX-Android/releases/tag/$tag","assets":[]}]""",
            )
            assertEquals(tag, release?.version)
        }
    }

    @Test
    fun securitySuffixIsParsedByBaseVersionAndCanBeDetected() {
        // The suffix is accepted by VERSION_PATTERN and stripped for comparison.
        assertTrue(client.isNewer("0.7.4-security", "0.7.3"))
        // A security rebuild of the same version is not a new version.
        assertFalse(client.isNewer("0.7.3-security", "0.7.3"))
        // The installed security build (0.7.4) must not update in a loop.
        assertFalse(client.isNewer("0.7.4-security", "0.7.4"))
    }

    @Test
    fun releasesSelectTheSecurityTagAsARelease() {
        val release = client.parseReleases(
            """[{"tag_name":"0.7.4-security","draft":false,"html_url":"https://github.com/Git-think/MeloX-Android/releases/tag/0.7.4-security","assets":[{"name":"MeloX-Android-0.7.4-security-arm64-v8a.apk","browser_download_url":"https://github.com/Git-think/MeloX-Android/releases/download/0.7.4-security/MeloX-Android-0.7.4-security-arm64-v8a.apk"}]}]""",
            supportedAbis = listOf("arm64-v8a"),
        )
        requireNotNull(release)
        assertEquals("0.7.4-security", release.version)
        assertEquals("MeloX-Android-0.7.4-security-arm64-v8a.apk", release.apkName)
        assertTrue(release.securityCritical)
    }

    @Test
    fun staticManifestReplacesRateLimitedGitHubApi() {
        val release = client.parseManifest(
            """{
                "version":"0.5.0",
                "name":"MeloX 0.5.0",
                "notes":"notes",
                "pageUrl":"https://github.com/Git-think/MeloX-Android/releases/tag/0.5.0",
                "apkUrl":"https://github.com/Git-think/MeloX-Android/releases/download/0.5.0/MeloX.apk",
                "apkName":"MeloX.apk",
                "publishedAt":"2026-08-25T00:00:00Z"
            }""".trimIndent(),
        )

        assertEquals("0.5.0", release.version)
        assertEquals("MeloX.apk", release.apkName)
    }

    @Test
    fun upstreamSignedDownloadsAreNotOfferedToForkInstallations() {
        listOf("lladlam", "MeloX-Third").forEach { owner ->
            val upstreamPage = "https://github.com/$owner/MeloX-Android/releases/tag/9.0.0"
            val upstreamApk =
                "https://github.com/$owner/MeloX-Android/releases/download/9.0.0/MeloX-Android-arm64-v8a.apk"
            val pageManifest = """{"version":"9.0.0","pageUrl":"$upstreamPage"}"""
            assertTrue(
                "$owner manifest page must be rejected",
                runCatching { client.parseManifest(pageManifest) }.isFailure,
            )

            val release = """{
                "tag_name":"9.0.0",
                "html_url":"$upstreamPage",
                "assets":[{"name":"MeloX-Android-arm64-v8a.apk","browser_download_url":"$upstreamApk"}]
            }"""
            assertEquals(null, client.parseReleases("[$release]", listOf("arm64-v8a")))

            val forkPage = "https://github.com/Git-think/MeloX-Android/releases/tag/9.0.0"
            val mixedRelease = """{
                "tag_name":"9.0.0",
                "html_url":"$forkPage",
                "assets":[{"name":"MeloX-Android-arm64-v8a.apk","browser_download_url":"$upstreamApk"}]
            }"""
            val filteredRelease = requireNotNull(client.parseReleases("[$mixedRelease]", listOf("arm64-v8a")))
            assertEquals(null, filteredRelease.apkUrl)
            assertEquals(emptyList<MeloXReleaseAsset>(), filteredRelease.assets)

            val mixedManifest = """{
                "version":"9.0.0",
                "pageUrl":"$forkPage",
                "apkUrl":"$upstreamApk",
                "assets":[{"abi":"arm64-v8a","name":"MeloX-Android-arm64-v8a.apk","url":"$upstreamApk"}]
            }"""
            assertTrue(
                "$owner download must be rejected",
                runCatching { client.parseManifest(mixedManifest, listOf("arm64-v8a")) }.isFailure,
            )

            val assetOnlyManifest = """{
                "version":"9.0.0",
                "pageUrl":"$forkPage",
                "assets":[{"abi":"arm64-v8a","name":"MeloX-Android-arm64-v8a.apk","url":"$upstreamApk"}]
            }"""
            val ignored = client.parseManifest(assetOnlyManifest, listOf("arm64-v8a"))
            assertEquals(null, ignored.apkUrl)
            assertEquals(emptyList<MeloXReleaseAsset>(), ignored.assets)
        }

        listOf(
            "https://mdl.lladlam.top/app/9.0.0/MeloX-Android.apk",
            "https://mdl-cdn.lladlam.top/app/9.0.0/MeloX-Android.apk",
            "https://cdn.lladlam.top/app/9.0.0/MeloX-Android.apk",
        ).forEach { untrustedUrl ->
            val manifest = """{
                "version":"9.0.0",
                "pageUrl":"https://github.com/Git-think/MeloX-Android/releases/tag/9.0.0",
                "apkUrl":"$untrustedUrl"
            }"""
            assertTrue(untrustedUrl, runCatching { client.parseManifest(manifest, listOf("arm64-v8a")) }.isFailure)
        }
    }

    @Test
    fun forkPageCannotSmuggleAnUpstreamApkDownload() {
        listOf(
            "https://github.com/lladlam/MeloX-Android/releases/download/0.7.1/MeloX.apk",
            "https://github.com/MeloX-Third/MeloX-Android/releases/download/0.7.1/MeloX.apk",
            "https://github.com/Git-think/MeloX-Android/releases/download-evil/0.7.1/MeloX.apk",
            "https://mdl.lladlam.top/app/0.7.1/MeloX.apk",
            "https://mdl-cdn.lladlam.top/app/0.7.1/MeloX.apk",
            "https://cdn.lladlam.top/app/0.7.1/MeloX.apk",
        ).forEach { apkUrl ->
            val manifest = """{
                "version":"0.7.1",
                "pageUrl":"https://github.com/Git-think/MeloX-Android/releases/tag/0.7.1",
                "apkUrl":"$apkUrl"
            }"""
            assertTrue("Expected $apkUrl to be rejected", runCatching { client.parseManifest(manifest) }.isFailure)
        }
    }

    @Test
    fun downloadUrlRefusesNonForkApkUrls() = runBlocking {
        val release = MeloXRelease(
            version = "9.0.0",
            name = "MeloX 9.0.0",
            notes = "",
            pageUrl = "https://github.com/Git-think/MeloX-Android/releases/tag/9.0.0",
            apkUrl = "https://mdl.lladlam.top/app/9.0.0/MeloX-Android.apk",
            apkName = "MeloX-Android.apk",
            publishedAt = "",
        )
        assertEquals(null, client.downloadUrl(release))
    }

    @Test
    fun releaseRevisionDoesNotRepeatOrDowngrade() {
        assertFalse(client.isNewer("0.8.0-v1", "0.8.0"))
        assertTrue(client.isNewer("0.8.0-v2", "0.8.0-v1"))
        assertFalse(client.isNewer("0.8.0-v3", "0.8.0-v3"))
        assertFalse(client.isNewer("0.8.0-v2", "0.8.0-v3"))
        assertTrue(client.isNewer("0.8.1", "0.8.0-v3"))
    }

    @Test
    fun githubSelectsDeviceAbiAndOrdersRevisionsBeforeDates() {
        val body = """[
            {"tag_name":"0.8.0-v2","html_url":"https://github.com/Git-think/MeloX-Android/releases/tag/0.8.0-v2","published_at":"2026-12-16T00:00:00Z"},
            {"tag_name":"0.8.0-v3","html_url":"https://github.com/Git-think/MeloX-Android/releases/tag/0.8.0-v3","published_at":"2026-12-14T00:00:00Z","assets":[
                {"name":"MeloX-arm64-v8a.apk","browser_download_url":"https://github.com/Git-think/MeloX-Android/releases/download/0.8.0-v3/MeloX-arm64-v8a.apk"},
                {"name":"MeloX-armeabi-v7a.apk","browser_download_url":"https://github.com/Git-think/MeloX-Android/releases/download/0.8.0-v3/MeloX-armeabi-v7a.apk"}
            ]}
        ]""".trimIndent()
        val arm32 = requireNotNull(client.parseReleases(body, listOf("armeabi-v7a")))
        assertEquals("0.8.0-v3", arm32.version)
        assertEquals("MeloX-armeabi-v7a.apk", arm32.apkName)
        assertEquals("MeloX-arm64-v8a.apk", client.parseReleases(body, listOf("arm64-v8a", "armeabi-v7a"))?.apkName)
        val x86 = requireNotNull(client.parseReleases(body, listOf("x86_64")))
        assertEquals(null, x86.apkUrl)
        assertTrue(x86.pageUrl.endsWith("/0.8.0-v3"))
    }

    @Test
    fun incompatibleDefaultDoesNotOverrideMissingAbi() {
        val body = """{
            "version":"0.8.0",
            "pageUrl":"https://github.com/Git-think/MeloX-Android/releases/tag/0.8.0",
            "apkUrl":"https://github.com/Git-think/MeloX-Android/releases/download/0.8.0/MeloX-arm64-v8a.apk",
            "apkName":"MeloX-arm64-v8a.apk",
            "assets":[{"abi":"arm64-v8a","name":"MeloX-arm64-v8a.apk","url":"https://github.com/Git-think/MeloX-Android/releases/download/0.8.0/MeloX-arm64-v8a.apk"}]
        }""".trimIndent()
        assertEquals(null, client.parseManifest(body, listOf("armeabi-v7a")).apkUrl)
        assertEquals("MeloX-arm64-v8a.apk", client.parseManifest(body, listOf("arm64-v8a")).apkName)
    }

    @Test
    fun installedBuildRevisionPreventsRepeatedOrOlderUpdates() {
        assertTrue(client.isNewer("0.8.0-v3", "0.8.0", currentRevision = 2))
        assertFalse(client.isNewer("0.8.0-v3", "0.8.0", currentRevision = 3))
        assertFalse(client.isNewer("0.8.0-v2", "0.8.0", currentRevision = 3))
        assertFalse(client.isNewer("0.8.0-v1", "0.8.0"))
        assertTrue(client.isNewer("0.8.0-v3-security", "0.8.0-v2"))
        assertTrue(client.isNewer("0.8.1", "0.8.0", currentRevision = 20))
    }

    @Test
    fun releaseManifestDoesNotApplyArm64DigestToV7aApk() {
        val prefix = "https://github.com/Git-think/MeloX-Android/releases/download/0.8.0-v3"
        val json = """{"version":"0.8.0-v3","pageUrl":"https://github.com/Git-think/MeloX-Android/releases/tag/0.8.0-v3",
            "apkUrl":"$prefix/MeloX-arm64-v8a.apk","apkSha256":"primary-digest","apkBytes":123,
            "assets":[{"abi":"armeabi-v7a","name":"MeloX-armeabi-v7a.apk","url":"$prefix/MeloX-armeabi-v7a.apk"}]}""".trimIndent()
        val release = client.parseManifest(json, listOf("armeabi-v7a"))
        assertEquals("MeloX-armeabi-v7a.apk", release.apkName)
        assertEquals(null, release.apkSha256)
        assertEquals(0L, release.apkBytes)
    }
}
