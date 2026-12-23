package me.weishu.kernelsu.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManagerReleaseTest {
    private val tag = "2026.12.23-085154"
    private val name = "noroiSU_2026.12.23_33932-release.apk"
    private val url = "https://github.com/re-noroi/KernelSU/releases/download/$tag/$name"
    private val hash = "76671339944dd4c2ff6e98fba856648ec58a00b52333f8d67dc6ac4865c4bc47"

    private fun release(link: String = url, size: Long = 11238037, digest: String = "sha256:$hash") =
        managerRelease(tag, name, link, size, digest, "Notes")

    @Test
    fun readsPublishedApkAndPreservesReleaseTimeForSameCodeUpdates() {
        val info = requireNotNull(release())
        assertEquals(33932, info.versionCode)
        assertEquals(1797983514L, info.buildTime)
        assertEquals(hash, info.expected?.sha256)
        assertEquals(11238037L, info.expected?.size)
        val later = "2026.12.23-085155"
        val next = requireNotNull(managerRelease(later, name, url.replace(tag, later), 11238037, "sha256:$hash", ""))
        assertEquals(info.versionCode, next.versionCode)
        assertEquals(info.buildTime + 1, next.buildTime)
    }

    @Test
    fun requiresExactReleaseAsset() {
        assertNull(release(url.replace("re-noroi", "other")))
        assertNull(release(url.replace("KernelSU", "other")))
        assertNull(release(url.replace("download/$tag/$name", "tag/$tag")))
        assertNull(release(url.replace("releases/download", "actions/artifacts")))
        assertNull(release(url.replace(tag, "latest")))
        assertNull(release(url.replace(name, "other.apk")))
        assertNull(managerApkVersion(name.replace("release", "debug")))
        assertNull(managerApkVersion(name.replace("33932", "0")))
        assertNull(managerApkVersion("../$name"))
    }

    @Test
    fun rejectsUnverifiableAssets() {
        assertNull(release(size = 0))
        assertNull(release(size = -1))
        assertNull(release(digest = ""))
        assertNull(release(digest = "sha256:1234"))
        assertNull(release(digest = "sha256:${"z".repeat(64)}"))
        assertNull(release(digest = "md5:$hash"))
    }
}
