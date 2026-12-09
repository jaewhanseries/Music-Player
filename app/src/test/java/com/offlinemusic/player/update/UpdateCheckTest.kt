package com.offlinemusic.player.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The update notice: reading GitHub's latest-release answer and comparing versions. */
class UpdateCheckTest {

    private fun releaseJson(
        tag: String = "v1.4.0",
        draft: Boolean = false,
        prerelease: Boolean = false,
        assets: String = """{"name":"Music-debug.apk","browser_download_url":"https://github.com/jaewhanseries/Music-Player/releases/download/v1.4.0/Music-debug.apk"}""",
        page: String = "https://github.com/jaewhanseries/Music-Player/releases/tag/v1.4.0"
    ): String = """{"tag_name":"$tag","name":"Music v1.4.0","draft":$draft,"prerelease":$prerelease,"html_url":"$page","assets":[$assets]}"""

    @Test
    fun `the latest release is read with its apk link`() {
        val update = UpdateCheck.parseLatest(releaseJson())
        assertNotNull(update)
        assertEquals("1.4.0", update!!.version)
        assertEquals("https://github.com/jaewhanseries/Music-Player/releases/tag/v1.4.0", update.releaseUrl)
        assertEquals("https://github.com/jaewhanseries/Music-Player/releases/download/v1.4.0/Music-debug.apk", update.apkUrl)
        assertEquals(update.apkUrl, update.downloadUrl)
    }

    @Test
    fun `without an apk asset the release page is the download target`() {
        val update = UpdateCheck.parseLatest(releaseJson(assets = """{"name":"notes.txt","browser_download_url":"https://x/notes.txt"}"""))
        assertNotNull(update)
        assertNull(update!!.apkUrl)
        assertEquals(update.releaseUrl, update.downloadUrl)
    }

    @Test
    fun `drafts, pre-releases, unknown tags and garbage are not offered`() {
        assertNull(UpdateCheck.parseLatest(releaseJson(draft = true)))
        assertNull(UpdateCheck.parseLatest(releaseJson(prerelease = true)))
        assertNull(UpdateCheck.parseLatest(releaseJson(tag = "nightly")))
        assertNull(UpdateCheck.parseLatest("""{"message":"Not Found"}"""))
        assertNull(UpdateCheck.parseLatest("<html>"))
        assertNull(UpdateCheck.parseLatest(""))
    }

    @Test
    fun `a newer version is recognised whatever the decoration`() {
        assertTrue(UpdateCheck.isNewer("1.3.1", "1.4.0"))
        assertTrue(UpdateCheck.isNewer("1.3.1 (build 63)", "1.4.0"))
        assertTrue(UpdateCheck.isNewer("1.3.1 (build 63)", "v1.4.0"))
        assertTrue(UpdateCheck.isNewer("1.9", "1.10.0"))
        assertTrue(UpdateCheck.isNewer("1.3", "1.3.1"))
    }

    @Test
    fun `the same or an older version is not an update`() {
        assertFalse(UpdateCheck.isNewer("1.4.0", "1.4.0"))
        assertFalse(UpdateCheck.isNewer("1.4.0 (build 70)", "v1.4.0"))
        assertFalse(UpdateCheck.isNewer("1.4.0", "1.3.1"))
        assertFalse(UpdateCheck.isNewer("1.4.0", "1.4"))
        assertFalse(UpdateCheck.isNewer("1.4.0", "latest"))
        assertFalse(UpdateCheck.isNewer("", "1.4.0"))
        assertFalse(UpdateCheck.isNewer("1.4.0", ""))
    }

    @Test
    fun `plain version strips the build suffix and the leading v`() {
        assertEquals("1.3.1", UpdateCheck.plainVersion("1.3.1 (build 63)"))
        assertEquals("1.4.0", UpdateCheck.plainVersion(" v1.4.0 "))
    }
}
