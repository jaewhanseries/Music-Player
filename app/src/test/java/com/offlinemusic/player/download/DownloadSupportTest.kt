package com.offlinemusic.player.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** File names, MIME types and link extraction for "Download from a link". */
class DownloadSupportTest {

    @Test
    fun `audio extensions are recognised from links in any case`() {
        assertEquals("mp3", DownloadSupport.audioExtensionOf("https://example.com/a/song.mp3"))
        assertEquals("mp3", DownloadSupport.audioExtensionOf("https://example.com/a/SONG.MP3?token=1#frag"))
        assertEquals("flac", DownloadSupport.audioExtensionOf("https://example.com/a/song.flac?x=1"))
        assertEquals("m4a", DownloadSupport.audioExtensionOf("song.m4a"))
        assertNull(DownloadSupport.audioExtensionOf("https://example.com/a/page.html"))
        assertNull(DownloadSupport.audioExtensionOf("https://example.com/a/noext"))
        assertNull(DownloadSupport.audioExtensionOf("https://example.com/a.mp3/other"))
    }

    @Test
    fun `mime types map to extensions and back`() {
        assertEquals("mp3", DownloadSupport.extensionForContentType("audio/mpeg"))
        assertEquals("mp3", DownloadSupport.extensionForContentType("audio/mpeg; charset=binary"))
        assertEquals("flac", DownloadSupport.extensionForContentType("AUDIO/FLAC"))
        assertEquals("wav", DownloadSupport.extensionForContentType("audio/x-wav"))
        assertEquals("m4a", DownloadSupport.extensionForContentType("audio/mp4"))
        assertNull(DownloadSupport.extensionForContentType("text/html"))
        assertNull(DownloadSupport.extensionForContentType(null))
        assertEquals("audio/mpeg", DownloadSupport.mimeForExtension("mp3"))
        assertEquals("audio/flac", DownloadSupport.mimeForExtension("FLAC"))
        assertNull(DownloadSupport.mimeForExtension("exe"))
    }

    @Test
    fun `file names lose characters android and other players dislike`() {
        assertEquals("AC DC - Back in Black", DownloadSupport.baseNameFor("AC/DC - Back: in *Black*?"))
        assertEquals("Song", DownloadSupport.baseNameFor("  ...  "))
        assertEquals("Song", DownloadSupport.baseNameFor("\u0001\u0002"))
        assertEquals("a".repeat(100), DownloadSupport.baseNameFor("a".repeat(300)))
        assertEquals("Lead trailing", DownloadSupport.baseNameFor(" Lead \n trailing  "))
        assertEquals("Tabbed name", DownloadSupport.baseNameFor("Tabbed\tname"))
    }

    @Test
    fun `the first link in shared text is found without trailing punctuation`() {
        assertEquals("https://example.com/a/song.mp3", DownloadSupport.firstUrlIn("Listen: https://example.com/a/song.mp3."))
        assertEquals("https://example.com/a/song.mp3", DownloadSupport.firstUrlIn("\"https://example.com/a/song.mp3\" said someone"))
        assertEquals("https://a.example/x.mp3", DownloadSupport.firstUrlIn("https://a.example/x.mp3 https://b.example/y.mp3"))
        assertEquals("HTTPS://A.EXAMPLE/x.mp3", DownloadSupport.firstUrlIn("HTTPS://A.EXAMPLE/x.mp3,"))
        assertNull(DownloadSupport.firstUrlIn("no link here"))
        assertNull(DownloadSupport.firstUrlIn("http://ab")) // bare host, no path
        assertEquals("http://ab/x.mp3", DownloadSupport.firstUrlIn("see http://ab/x.mp3"))
    }

    @Test
    fun `only absolute http or https links without spaces count as links`() {
        assertTrue(DownloadSupport.isHttpUrl("https://example.com/a.mp3?x=1&y=2"))
        assertTrue(DownloadSupport.isHttpUrl("http://example.com/a.mp3"))
        assertFalse(DownloadSupport.isHttpUrl("ftp://example.com/a.mp3"))
        assertFalse(DownloadSupport.isHttpUrl("example.com/a.mp3"))
        assertFalse(DownloadSupport.isHttpUrl("https://example.com/a b.mp3"))
        assertFalse(DownloadSupport.isHttpUrl(" https://example.com/a.mp3"))
        assertFalse(DownloadSupport.isHttpUrl(""))
    }

    @Test
    fun `the credit names the artist, the licence and the song page`() {
        val track = JamendoTrack(
            id = 9, title = "T", artist = "Lone", album = "A", durationSec = 10, imageUrl = "",
            downloadUrl = "https://mp3d.jamendo.com/download/track/9/mp32", downloadAllowed = true,
            licenseUrl = "https://creativecommons.org/licenses/by-nc-sa/3.0/", pageUrl = "https://www.jamendo.com/track/9"
        )
        assertEquals(
            "Downloaded from Jamendo · Lone · Licence: https://creativecommons.org/licenses/by-nc-sa/3.0/ · https://www.jamendo.com/track/9",
            DownloadSupport.creditComment(track)
        )
        val bare = track.copy(artist = "", licenseUrl = "", pageUrl = "")
        assertEquals("Downloaded from Jamendo · Unknown artist · Licence: Licence · https://www.jamendo.com", DownloadSupport.creditComment(bare))
    }
}
