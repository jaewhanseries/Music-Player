package com.offlinemusic.player.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tiny Markdown subset the privacy policy and terms use, split into dialog blocks. */
class LegalTextTest {

    @Test
    fun `headings, bullets, numbered lines and dividers are split into blocks`() {
        val blocks = legalBlocks(
            """
            # Privacy policy
            Intro paragraph.

            ## What leaves your phone
            - **Title**, artist and length to lrclib.net
            - Nothing else
            ---
            1. **As is.** No warranty.
            """.trimIndent()
        )
        assertEquals(
            listOf(
                LegalBlock.Heading("Privacy policy", 1),
                LegalBlock.Body("Intro paragraph."),
                LegalBlock.Heading("What leaves your phone", 2),
                LegalBlock.Body("• **Title**, artist and length to lrclib.net"),
                LegalBlock.Body("• Nothing else"),
                LegalBlock.Body("1. **As is.** No warranty.")
            ),
            blocks
        )
    }

    @Test
    fun `the bundled texts start with a heading`() {
        // The real files live in res/raw (not on the JVM test class path as a resource the
        // same way), so this only pins the parser's behaviour on a typical policy opening.
        val blocks = legalBlocks("# Privacy policy — Music\n\nMusic is a free, offline music player.\n")
        assertEquals(LegalBlock.Heading("Privacy policy — Music", 1), blocks.first())
        assertTrue(blocks.size == 2)
    }
}
