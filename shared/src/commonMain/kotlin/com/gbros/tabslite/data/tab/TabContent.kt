package com.gbros.tabslite.data.tab

import com.gbros.tabslite.data.chord.ChordNotation
import com.gbros.tabslite.data.chord.ChordProfile
import com.gbros.tabslite.data.chord.ChordSimplifier
import com.gbros.tabslite.data.chord.WrittenChord

/**
 * Tab content (with `{ch:...}` chord tags) split into blocks to show, each a [TabText] with its
 * chords and links marked. Links have no click handler of their own, so they open with the
 * screen's `LocalUriHandler`.
 *
 * Chord spans hold the written names; [chords] contains their lookup names, without notation
 * marks or hints.
 */
class TabContent(content: String, private val notation: ChordNotation = ChordNotation.English) {
    val contentBlocks: List<TabContentBlock>
    val chords: Set<String>

    init {
        val chordNames = mutableSetOf<String>()
        contentBlocks = TabMarkupSyntax.segments(content).map { segment ->
            val text = buildContentBlock(segment.text, chordNames, inline = !segment.inTab)
            TabContentBlock(
                text,
                tab = segment.inTab,
                // several lines in one [tab] block (tablature, chord charts) only line up in a monospace font
                monospace = segment.inTab && text.text.contains('\n'),
                spaceBefore = segment.blankLineBefore,
            )
        }
        chords = chordNames
    }

    /**
     * Build a block's text with its chords and links marked, adding each chord's name to [chordNames]
     */
    private fun buildContentBlock(content: String, chordNames: MutableSet<String>, inline: Boolean): TabText = TabText.build {
        appendChordContent(content, chordNames, inline)

        for (hyperlink in URL_PATTERN.findAll(currentText)) {
            // group 1 is the link itself, without the non-word character the pattern may match
            // before it. It ends where the match does (MatchGroup.range is only on the JVM).
            val linkGroup = hyperlink.groups[1] ?: continue
            val end = hyperlink.range.last + 1
            link(normalizeUrl(linkGroup.value), end - linkGroup.value.length, end)
        }
    }

    /**
     * Append [content] without its chord tags, marking each chord: an [inline] one where its tag
     * was, the others on the character after their tag
     */
    private fun TabText.Builder.appendChordContent(content: String, chordNames: MutableSet<String>, inline: Boolean) {
        var index = 0 // how much of the content has been appended
        for (tag in TabMarkupSyntax.CHORD_ROW_TAG.findAll(content)) {
            append(content.substring(index, tag.range.first))
            index = tag.range.last + 1

            val escaped = tag.groups[2]?.value
            val hint = tag.value.startsWith(TabMarkupSyntax.HINT_START)
            val name = if (escaped == null) tag.groupValues[1] else notationMarkText(escaped)
            if (escaped == null && !hint) chordNames.add(WrittenChord.englishName(name))
            if (inline) {
                chord(name, inline = true, notation = escaped != null, hint = hint) {
                    // room for the chord's button, so the text around it isn't under it
                    mark(TextMark.Hidden) { append(if (escaped == null) notation.display(name) else name) }
                    append("  ") // the button's padding
                }
            } else {
                // Adjacent tags share an anchor without inserting spaces into the lyrics.
                chord(name, inline = false, notation = escaped != null, hint = hint) {
                    when {
                        index == content.length -> append(' ')
                        content.startsWith(TabMarkupSyntax.CHORD_START, index) ||
                            content.startsWith(TabMarkupSyntax.HINT_START, index) ||
                            content.startsWith(TabMarkupSyntax.NOTATION_START, index) -> Unit
                        else -> append(content[index++])
                    }
                }
            }
        }
        append(content.substring(index))
    }

    companion object {
        /**
         * Transpose [content] by [halfSteps]: its chords, and the fret numbers in its tablature.
         * Chords are written with flats if [useFlats], otherwise with sharps.
         */
        fun transpose(content: String, halfSteps: Int, useFlats: Boolean): String =
            TabMarkupSyntax.CHORD_ROW_TAG.replace(TablatureTranspose.transpose(content, halfSteps)) {
                val name = it.groups[1]?.value ?: return@replace it.value
                TabMarkupSyntax.chordTag(WrittenChord.transpose(name, halfSteps, useFlats), it.value.startsWith(TabMarkupSyntax.HINT_START))
            }

        /**
         * Simplify the chords in [content] to what [profile] keeps. If the profile removes repeats,
         * a chord that's the same as the chord before it on its line is removed (A Am → A). Chords
         * take up no space in the text (they're drawn above the character after them), so nothing
         * else moves.
         */
        fun simplify(content: String, profile: ChordProfile): String =
            content.split('\n').joinToString("\n") { line ->
                var previous: String? = null
                TabMarkupSyntax.CHORD_ROW_TAG.replace(line) {
                    val written = it.groups[1]?.value ?: return@replace it.value
                    val name = WrittenChord.englishName(written)
                    val chord = ChordSimplifier.simplify(name, profile)
                    val hint = it.value.startsWith(TabMarkupSyntax.HINT_START)
                    if (profile.removeRepeats && !hint && chord == previous) {
                        ""
                    } else {
                        if (!hint) previous = chord
                        TabMarkupSyntax.chordTag(if (chord == name) written else chord, hint)
                    }
                }
            }

        private val URL_PATTERN = Regex(
            "(?:^|\\W)(((ht|f)tp(s?)://|www\\.)"
                    + "(([\\w\\-]+\\.)+([\\w\\-.~]+/?)*"
                    + "[\\p{Alnum}.,%_=?&#\\-+()\\[\\]*$~@!:/{};']*))",
            setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)
        )

        private val SCHEME_PATTERN = Regex("^[a-z][a-z0-9+.\\-]*://", RegexOption.IGNORE_CASE)

        /**
         * Trim the link and add an https:// scheme if it has none (e.g. www.example.com)
         */
        internal fun normalizeUrl(url: String): String {
            val trimmed = url.trim()
            return if (SCHEME_PATTERN.containsMatchIn(trimmed)) trimmed else "https://$trimmed"
        }
    }
}