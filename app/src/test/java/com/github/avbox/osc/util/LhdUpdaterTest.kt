package com.github.avbox.osc.util

import android.app.Application
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, manifest = Config.NONE, sdk = [35])
class LhdUpdaterTest {
    private val url = "https://github.com/z289448150/L-HD/releases/download/v0.0.3/L-HD-0.0.3.apk"

    @Test fun onlyPublicProjectApksUseProxy() {
        assertEquals(listOf("https://gh-proxy.com/$url", "https://ghfast.top/$url", url), LhdUpdater.downloadUrls(url, true))
        assertEquals(listOf("https://ghfast.top/$url", "https://gh-proxy.com/$url", url),
            LhdUpdater.downloadUrls(url, true, secondFirst = true))
        assertEquals(listOf(url), LhdUpdater.downloadUrls(url, false))
        assertEquals(listOf("$url?sig=test"), LhdUpdater.downloadUrls("$url?sig=test", true))
        assertTrue(runCatching { LhdUpdater.downloadUrls("https://example.org/app.apk", true) }.isFailure)
    }

    @Test fun bothProxiesFailThenRetryOriginalOnce() = kotlinx.coroutines.runBlocking {
        val calls = mutableListOf<String>()
        val result = LhdUpdater.downloadWithFallback(url,true) {
            calls.add(it)
            if (it != url) error("bad digest")
            "ok"
        }
        assertEquals("ok", result)
        assertEquals(listOf("https://gh-proxy.com/$url", "https://ghfast.top/$url", url), calls)
    }

    @Test fun cancelledDownloadDoesNotRetry() = kotlinx.coroutines.runBlocking {
        var calls = 0
        val result = runCatching {
            LhdUpdater.downloadWithFallback<Unit>(url, true) {
                calls++
                throw kotlinx.coroutines.CancellationException()
            }
        }
        assertTrue(result.exceptionOrNull() is kotlinx.coroutines.CancellationException)
        assertEquals(1, calls)
    }

    @Test fun tvLatestDoesNotHideAppUpdate() {
        val releases = JSONArray("""[{"tag_name":"tv-arm32-v70"},{"tag_name":"v0.0.2"},{"tag_name":"v0.0.3","body":"界面优化"}]""")
        val selected = LhdUpdater.selectMobileRelease(releases)
        assertEquals("v0.0.3", selected?.getString("tag_name"))
        assertEquals("界面优化", selected?.getString("body"))
    }

    @Test fun draftAndPrereleaseAreNotOffered() {
        val releases = JSONArray("""[{"tag_name":"v0.0.4","draft":true},{"tag_name":"v0.0.3","prerelease":true},{"tag_name":"v0.0.2"}]""")
        assertEquals("v0.0.2", LhdUpdater.selectMobileRelease(releases)?.getString("tag_name"))
    }

    @Test fun releaseAssetRequiresSha256Digest() = kotlinx.coroutines.runBlocking {
        val releases = JSONArray("""[{"tag_name":"v0.0.3","assets":[{"name":"L-HD-0.0.3.apk","browser_download_url":"$url","size":12345}]}]""")
        val failed = runCatching { LhdUpdater.checkFeeds(packageId, "0.0.2") { releases.toString() } }
        assertTrue(failed.isFailure)
        val good = JSONArray("""[{"tag_name":"v0.0.3","assets":[{"name":"L-HD-0.0.3.apk","digest":"sha256:$digest","browser_download_url":"$url","size":12345}]}]""")
        val update = LhdUpdater.checkFeeds(packageId, "0.0.2") { good.toString() }
        assertEquals(LhdUpdater.UpdateInfo("0.0.3", url, digest, 12345), update)
    }

    @Test fun coexistPackagesAreSkipped() = kotlinx.coroutines.runBlocking {
        val releases = JSONArray("""[{"tag_name":"v0.0.3","assets":[
            {"name":"L-HD-0.0.3_coexist_arm64-v8a.apk","digest":"sha256:$digest","size":12345,
             "browser_download_url":"$url"},
            {"name":"L-HD-0.0.3.apk","digest":"sha256:$digest","size":12345,
             "browser_download_url":"$url"}]}]""")
        assertEquals(url, LhdUpdater.checkFeeds(packageId, "0.0.2") { releases.toString() }?.assetUrl)
    }

    private val packageId = "com.lhd.mobile"
    private val api = "https://api.github.com/repos/z289448150/L-HD/releases?per_page=100"
    private val manifestUrl = "https://github.com/z289448150/L-HD/releases/latest/download/lhd-update.json"
    private val mobileApk = url
    private val digest = "d7".repeat(32)
    private fun manifest() = org.json.JSONObject().put("version", "0.0.3").put("packageName", packageId)
        .put("url", mobileApk).put("sha256", digest).put("size", 12345).put("notes", "界面优化")

    @Test fun fourPartVersionsWorkOnBothRoutes() = kotlinx.coroutines.runBlocking {
        val version = "0.0.3.1"
        val apk = "https://github.com/z289448150/L-HD/releases/download/v$version/L-HD-$version.apk"
        val asset = org.json.JSONObject().put("name", apk.substringAfterLast('/'))
            .put("digest", "sha256:$digest").put("size", 83475969).put("browser_download_url", apk)
        val feed = JSONArray("""[{"tag_name":"v0.0.3"},{"tag_name":"v0.0.3.99.1"}]""")
            .put(org.json.JSONObject().put("tag_name", "v$version").put("assets", JSONArray().put(asset)))
        for (useApi in listOf(true, false)) {
            fun read(route: String): String {
                if (route == api) return if (useApi) feed.toString() else error("offline")
                return manifest().put("version", version).put("url", apk).toString()
            }
            assertEquals(apk, LhdUpdater.checkFeeds(packageId, "0.0.3", read = ::read)?.assetUrl)
            assertNull(LhdUpdater.checkFeeds(packageId, version, read = ::read))
            assertNull(LhdUpdater.checkFeeds(packageId, "0.0.4", read = ::read))
        }
        feed.put(org.json.JSONObject().put("tag_name", "v0.0.4"))
        assertEquals("v0.0.4", LhdUpdater.selectMobileRelease(feed)?.getString("tag_name"))
    }

    @Test fun interruptedGithubConnectionsUseAcceleratedManifest() = kotlinx.coroutines.runBlocking {
        val routes = mutableListOf<String>()
        val update = LhdUpdater.checkFeeds(packageId, "0.0.2") {
            routes += it
            when (it) {
                api -> throw java.io.IOException("HTTP 403")
                manifestUrl -> throw java.io.EOFException("unexpected end of stream")
                else -> manifest().toString()
            }
        }
        assertEquals(listOf(api, manifestUrl, "https://gh-proxy.com/$manifestUrl"), routes)
        assertEquals(LhdUpdater.UpdateInfo("0.0.3", mobileApk, digest, 12345), update)
    }

    @Test fun truncatedReleaseListUsesDirectManifestFirst() = kotlinx.coroutines.runBlocking {
        val routes = mutableListOf<String>()
        val update = LhdUpdater.checkFeeds(packageId, "0.0.2") {
            routes += it
            if (it == api) "[{" else manifest().toString()
        }
        assertEquals(listOf(api, manifestUrl), routes)
        assertEquals("界面优化", update?.releaseNotes)
    }

    @Test fun noUpdateDoesNotContactProxy() = kotlinx.coroutines.runBlocking {
        val routes = mutableListOf<String>()
        assertNull(LhdUpdater.checkFeeds(packageId, "0.0.3") {
            routes += it
            """[{"tag_name":"v0.0.3"}]"""
        })
        assertEquals(listOf(api), routes)
    }

    @Test fun relayCannotSupplyOtherPackagesVersionsOrPaths() = kotlinx.coroutines.runBlocking {
        for (bad in listOf(
            manifest().put("packageName", "com.other"),
            manifest().put("version", "0.0.4"),
            manifest().put("version", "0.0.3b"),
            manifest().put("url", "https://example.org/app.apk"),
            manifest().put("url", mobileApk + "?key=secret"),
            manifest().put("url", mobileApk.replace("L-HD-", "../L-HD-")),
            manifest().put("size", 0),
            manifest().put("size", 268435456),
            manifest().put("sha256", "z".repeat(64))
        )) {
            val result = runCatching {
                LhdUpdater.checkFeeds(packageId, "0.0.2") {
                    if (it == api || it == manifestUrl) throw java.io.EOFException()
                    bad.toString()
                }
            }
            assertTrue(result.isFailure)
        }
    }

    @Test fun cancelledCheckStopsImmediately() = kotlinx.coroutines.runBlocking {
        var calls = 0
        val result = runCatching {
            LhdUpdater.checkFeeds(packageId, "0.0.2") {
                calls++
                throw kotlinx.coroutines.CancellationException()
            }
        }
        assertTrue(result.exceptionOrNull() is kotlinx.coroutines.CancellationException)
        assertEquals(1, calls)
    }

    @Test fun otherAppIdDoesNotUseManifest() = kotlinx.coroutines.runBlocking {
        val routes = mutableListOf<String>()
        val failed = runCatching {
            LhdUpdater.checkFeeds("com.lhd.other", "0.0.2") {
                routes += it
                throw java.io.EOFException()
            }
        }
        assertTrue(failed.isFailure)
        assertEquals(listOf(api), routes)
    }

    @Test fun previewChannelAllowsPrereleaseOnlyWhenOptedIn() = kotlinx.coroutines.runBlocking {
        val pre = "https://github.com/z289448150/L-HD/releases/download/v0.0.3/L-HD-0.0.3.apk"
        val releases = """[
            {"tag_name":"v0.0.2","assets":[{"name":"${mobileApk.substringAfterLast('/')}","digest":"sha256:$digest",
                "size":123,"browser_download_url":"$mobileApk"}]},
            {"tag_name":"v0.0.3","prerelease":true,"assets":[
                {"name":"L-HD-0.0.3.apk","digest":"sha256:$digest","size":456,"browser_download_url":"$pre"}]}
        ]"""
        assertEquals("0.0.2", LhdUpdater.checkFeeds(packageId, "0.0.1") { releases }?.versionName)
        val preview = LhdUpdater.checkFeeds(packageId, "0.0.1", true) { releases }
        assertEquals("0.0.3", preview?.versionName)
        assertEquals(true, preview?.preview)
    }

    @Test fun probesBoundReadsRejectTruncationAndWebPages() {
        val sample = java.io.ByteArrayInputStream(byteArrayOf(80, 75, 3, 4) + ByteArray(300000))
        LhdUpdater.readSample(sample, 300004)
        assertEquals(300004 - 256 * 1024, sample.available())
        for (invalid in listOf("<html>".toByteArray(), byteArrayOf(80, 75, 3, 4))) {
            assertTrue(runCatching { LhdUpdater.readSample(invalid.inputStream(), 123) }.isFailure)
        }
    }

    @Test fun originSelectedFirstStillFailsOverToBothLines() = kotlinx.coroutines.runBlocking {
        val tried = mutableListOf<String>()
        LhdUpdater.downloadWithFallback(url, false, directFirst = true) {
            tried.add(it)
            if (tried.size < 3) error("retry")
        }
        assertEquals(LhdUpdater.lines(LhdUpdater.UpdateInfo("0.0.3", url, digest, 100)), tried)
    }

    @Test fun optInSchedulesOneJobAndClearsStaleOffersOnChannelChange() = kotlinx.coroutines.runBlocking {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences("mobile_updates", 0)
        prefs.edit().clear().commit()
        val checks = UpdateChecks(app)
        val jobs = app.getSystemService(android.app.job.JobScheduler::class.java)
        fun scheduled() = jobs.allPendingJobs.filter { it.service.className == UpdateCheckJob::class.java.name }
        assertFalse(checks.automatic)
        assertNull(checks.check(true) { error("no check when disabled") })
        assertTrue(checks.setAutomatic(true))
        assertTrue(checks.schedule())
        val job = scheduled().single()
        assertEquals(86400000L, job.intervalMillis)
        assertTrue(job.isPersisted)
        assertEquals(android.app.job.JobInfo.NETWORK_TYPE_ANY, job.networkType)
        assertTrue(checks.due())
        val update = LhdUpdater.UpdateInfo("0.0.4", mobileApk, digest, 12345, "changes")
        assertEquals(update, checks.check(true) { update })
        assertFalse(checks.due())
        assertEquals(update, UpdateChecks(app).cached())
        assertNull(checks.check(true) { error("should only run once in 24 hours") })
        assertTrue(checks.due(System.currentTimeMillis() + 86400001L))
        checks.setChannel(!checks.preview)
        assertNull(checks.cached())
        assertTrue(checks.due())
        assertTrue(checks.setAutomatic(false))
        assertTrue(scheduled().isEmpty())
        assertFalse(checks.due())
        assertEquals(update, checks.check { update })
        prefs.edit().clear().commit()
        Unit
    }

    @Test fun disablingAutomaticChecksDiscardsInFlightJob() = kotlinx.coroutines.runBlocking {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val checks = UpdateChecks(app)
        checks.setAutomatic(true)
        val offered = checks.check(true) {
            checks.setAutomatic(false)
            LhdUpdater.UpdateInfo("0.0.4", mobileApk, digest, 12345)
        }
        assertNull(offered)
        assertNull(checks.cached())
    }
}
