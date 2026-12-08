package com.offlinemusic.player.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Jamendo search: the request we send and the way we read the answer. */
class JamendoTest {

    private fun trackJson(
        id: Long = 1,
        name: String = "Song",
        artist: String = "Someone",
        allowed: Boolean = true,
        download: String = "https://mp3d.jamendo.com/download/track/$id/mp32",
        licenseUrl: String = "https://creativecommons.org/licenses/by-nc-sa/3.0/",
        shareUrl: String = "https://www.jamendo.com/track/$id",
        extra: String = ""
    ): String = """{"id":$id,"name":"$name","artist_name":"$artist","album_name":"Album","duration":215,
        "image":"https://img.jamendo.com/albums/s$($id)/covers/300.jpg","album_image":"",
        "audio":"https://mp3d.jamendo.com/stream/track/$id/mp32","audiodownload":"$download",
        "audiodownload_allowed":$allowed,"license_url":"$licenseUrl","shareurl":"$shareUrl"$extra}"""

    private fun response(results: String, code: Int = 0, error: String = ""): String =
        """{"headers":{"status":"${if (code == 0) "succeed" else "failed"}","code":$code,"error_message":"$error","warnings":""},"results":[$results]}"""

    @Test
    fun `search url carries the client id, the scope and the download-friendly options`() {
        val url = Jamendo.searchUrl(" b6747d04 ", "Blue Sky", SearchScope.TITLE)
        assertEquals("https://api.jamendo.com/v3.0/tracks/?client_id=b6747d04&format=json&namesearch=Blue+Sky&type=single+albumtrack&include=licenses&audiodlformat=mp32&imagesize=300&limit=30&offset=0", url)
        val artist = Jamendo.searchUrl("b6747d04", "Daft Punk", SearchScope.ARTIST, offset = 30)
        assertTrue(artist.contains("&artist_name=Daft+Punk&"))
        assertTrue(artist.endsWith("&offset=30"))
        val genre = Jamendo.searchUrl("b6747d04", "jazz chill", SearchScope.GENRE)
        assertTrue(genre.contains("&fuzzy_tags=jazz+chill&"))
        assertFalse(genre.contains("namesearch"))
    }

    @Test
    fun `results are read with their licence, cover, length and download allowance`() {
        val parsed = Jamendo.parseTracks(response(trackJson(id = 42, name = "Night Drive", artist = "Lone", allowed = true) + "," + trackJson(id = 43, name = "Other", allowed = false, download = "")))
        val tracks = (parsed as JamendoSearch.Found).tracks
        assertEquals(2, tracks.size)
        val first = tracks[0]
        assertEquals(42L, first.id)
        assertEquals("Night Drive", first.title)
        assertEquals("Lone", first.artist)
        assertEquals(215, first.durationSec)
        assertTrue(first.imageUrl.endsWith("/300.jpg"))
        assertTrue(first.downloadAllowed)
        assertEquals("https://mp3d.jamendo.com/download/track/42/mp32", first.downloadUrl)
        assertEquals("https://www.jamendo.com/track/42", first.pageUrl)
        assertEquals("CC BY-NC-SA", first.licenseName)

        val second = tracks[1]
        assertFalse(second.downloadAllowed)
        assertEquals("", second.downloadUrl)
    }

    @Test
    fun `a song may not be downloaded when the artist did not allow it`() {
        val parsed = Jamendo.parseTracks(response(trackJson(allowed = false, download = "")))
        val track = (parsed as JamendoSearch.Found).tracks.single()
        assertFalse(track.downloadAllowed)
        assertEquals("", track.downloadUrl)
    }

    @Test
    fun `the licence include is used when the result has no licence link of its own`() {
        val parsed = Jamendo.parseTracks(response(trackJson(licenseUrl = "", extra = ""","licenses":[{"ccnc":false,"license_url":"https://creativecommons.org/licenses/by-nc-nd/4.0/"}]""")))
        val track = (parsed as JamendoSearch.Found).tracks.single()
        assertEquals("https://creativecommons.org/licenses/by-nc-nd/4.0/", track.licenseUrl)
        assertEquals("CC BY-NC-ND", track.licenseName)
    }

    @Test
    fun `the song page is derived from the id when jamendo gives no share url`() {
        val parsed = Jamendo.parseTracks(response(trackJson(id = 7, shareUrl = "")))
        assertEquals("https://www.jamendo.com/track/7", (parsed as JamendoSearch.Found).tracks.single().pageUrl)
    }

    @Test
    fun `jamendo errors become sentences naming the cause`() {
        assertEquals("Jamendo did not accept the Client ID — check it under Free music.", Jamendo.failureText(5, "Invalid Client Id"))
        assertEquals("Jamendo is limiting requests right now — try again in a minute.", Jamendo.failureText(6, "Rate Limit Exceeded"))
        assertEquals("Jamendo has suspended this app's access.", Jamendo.failureText(11, ""))
        assertEquals("Jamendo: Something odd", Jamendo.failureText(1, "Something odd"))
        assertEquals("Jamendo could not complete the search.", Jamendo.failureText(1, ""))
        assertEquals("Jamendo did not answer.", Jamendo.failureText(-1, ""))
    }

    @Test
    fun `a failed search reports jamendo's code`() {
        val parsed = Jamendo.parseTracks("""{"headers":{"status":"failed","code":5,"error_message":"Invalid Client Id","warnings":""},"results":[]}""")
        assertEquals(JamendoSearch.Failed("Jamendo did not accept the Client ID — check it under Free music."), parsed)
    }

    @Test
    fun `an unreadable answer is a failure, not a crash`() {
        assertTrue(Jamendo.parseTracks("<html>") is JamendoSearch.Failed)
        assertTrue(Jamendo.parseTracks("") is JamendoSearch.Failed)
    }

    @Test
    fun `licence badges come from the licence link`() {
        assertEquals("CC BY-NC-SA", Jamendo.licenseName("https://creativecommons.org/licenses/by-nc-sa/3.0/"))
        assertEquals("CC BY", Jamendo.licenseName("https://creativecommons.org/licenses/by/4.0"))
        assertEquals("CC0", Jamendo.licenseName("https://creativecommons.org/licenses/zero/1.0/"))
        assertEquals("Licence", Jamendo.licenseName(""))
        assertEquals("Licence", Jamendo.licenseName("https://example.com/licence"))
    }
}
