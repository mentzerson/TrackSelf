package com.trackself.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesMarkdownTest {

    @Test
    fun parseReleaseNotesMarkdown_parsesRealisticGitHubReleaseNotes() {
        val raw = """
            ## Nouveautés


            - **Interface** : pop-up de mise à jour compacte
              - Sous-puce avec *italique* et `Code`

            ---

            ### Correctifs

            * **Audio** : correction du *ducking* sur `SoundPool`
            1. Normalisation des tags sur [GitHub](https://github.com/mentzerson/TrackSelf)



            Texte libre sans markdown.
        """.trimIndent()

        val blocks = parseReleaseNotesMarkdown(raw)
        assertEquals(
            listOf(
                ReleaseNoteBlock.Heading(level = 2, text = "Nouveautés"),
                ReleaseNoteBlock.BulletItem(
                    text = "**Interface** : pop-up de mise à jour compacte",
                    indentLevel = 0,
                    marker = "•"
                ),
                ReleaseNoteBlock.BulletItem(
                    text = "Sous-puce avec *italique* et `Code`",
                    indentLevel = 1,
                    marker = "•"
                ),
                ReleaseNoteBlock.Divider,
                ReleaseNoteBlock.Heading(level = 3, text = "Correctifs"),
                ReleaseNoteBlock.BulletItem(
                    text = "**Audio** : correction du *ducking* sur `SoundPool`",
                    indentLevel = 0,
                    marker = "•"
                ),
                ReleaseNoteBlock.BulletItem(
                    text = "Normalisation des tags sur [GitHub](https://github.com/mentzerson/TrackSelf)",
                    indentLevel = 0,
                    marker = "1."
                ),
                ReleaseNoteBlock.Paragraph("Texte libre sans markdown.")
            ),
            blocks
        )

        // Ensure no raw block markers leak in heading/bullet texts
        blocks.filterIsInstance<ReleaseNoteBlock.Heading>().forEach {
            assertFalse(it.text.contains("#"))
        }
        blocks.filterIsInstance<ReleaseNoteBlock.BulletItem>().forEach {
            assertFalse(it.text.startsWith("- "))
            assertFalse(it.text.startsWith("* "))
        }
    }

    @Test
    fun parseInlineMarkdownSpans_parsesBoldItalicCodeAndLinksCleanly() {
        val line = "**Audio** : correction du *ducking* sur `SoundPool` et __MAJ__ via [GitHub](https://github.com/mentzerson/TrackSelf)"
        val parsed = parseInlineMarkdownSpans(line)

        assertEquals(
            "Audio : correction du ducking sur SoundPool et MAJ via GitHub",
            parsed.plainText
        )
        assertFalse(parsed.plainText.contains("**"))
        assertFalse(parsed.plainText.contains("__"))
        assertFalse(parsed.plainText.contains("`"))
        assertFalse(parsed.plainText.contains("https://"))

        fun slice(span: InlineMarkdownSpan) = parsed.plainText.substring(span.start, span.end)

        assertTrue(parsed.spans.any { it.kind == InlineStyleKind.BOLD && slice(it) == "Audio" })
        assertTrue(parsed.spans.any { it.kind == InlineStyleKind.ITALIC && slice(it) == "ducking" })
        assertTrue(parsed.spans.any { it.kind == InlineStyleKind.CODE && slice(it) == "SoundPool" })
        assertTrue(parsed.spans.any { it.kind == InlineStyleKind.BOLD && slice(it) == "MAJ" })
        assertTrue(
            parsed.spans.any {
                it.kind == InlineStyleKind.LINK &&
                    slice(it) == "GitHub" &&
                    it.url == "https://github.com/mentzerson/TrackSelf"
            }
        )
    }

    @Test
    fun parseReleaseNotesMarkdown_handlesPlainTextAndDuplicateDividers() {
        val plain = "Simple mise à jour de stabilité."
        assertEquals(
            listOf(ReleaseNoteBlock.Paragraph(plain)),
            parseReleaseNotesMarkdown(plain)
        )

        val noisy = """
            ---
            ***
            ## Titre
            ---
            ---
        """.trimIndent()
        assertEquals(
            listOf(ReleaseNoteBlock.Heading(level = 2, text = "Titre")),
            parseReleaseNotesMarkdown(noisy)
        )
    }

    @Test
    fun parseInlineMarkdownSpans_preservesSnakeCaseInsideAndOutsideCode() {
        val parsed = parseInlineMarkdownSpans("Fichier rest_timer_done.wav et `*brut*`")
        assertEquals("Fichier rest_timer_done.wav et *brut*", parsed.plainText)
        assertEquals(1, parsed.spans.size)
        assertEquals(InlineStyleKind.CODE, parsed.spans.first().kind)
        assertEquals("*brut*", parsed.plainText.substring(parsed.spans.first().start, parsed.spans.first().end))
    }
}
