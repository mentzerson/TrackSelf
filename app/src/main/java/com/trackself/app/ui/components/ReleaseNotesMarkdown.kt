package com.trackself.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackself.app.ui.theme.TrackSelfThemeTokens

sealed interface ReleaseNoteBlock {
    data class Heading(val level: Int, val text: String) : ReleaseNoteBlock
    data class BulletItem(
        val text: String,
        val indentLevel: Int = 0,
        val marker: String = "•"
    ) : ReleaseNoteBlock

    data class Paragraph(val text: String) : ReleaseNoteBlock
    data object Divider : ReleaseNoteBlock
}

internal enum class InlineStyleKind {
    BOLD,
    ITALIC,
    CODE,
    LINK
}

internal data class InlineMarkdownSpan(
    val start: Int,
    val end: Int,
    val kind: InlineStyleKind,
    val url: String? = null
)

internal data class ParsedInlineMarkdown(
    val plainText: String,
    val spans: List<InlineMarkdownSpan>
)

private val HEADING_REGEX = Regex("^(#{1,4})\\s+(.+)$")
private val UNORDERED_BULLET_REGEX = Regex("^([-*•])\\s+(.+)$")
private val ORDERED_BULLET_REGEX = Regex("^(\\d+\\.)\\s+(.+)$")
private val DIVIDER_REGEX = Regex("^([-*_])(?:\\s*\\1){2,}\\s*$")

fun parseReleaseNotesMarkdown(raw: String): List<ReleaseNoteBlock> {
    if (raw.isBlank()) return emptyList()

    val lines = raw
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .split('\n')

    val blocks = mutableListOf<ReleaseNoteBlock>()

    for (rawLine in lines) {
        val leadingSpaces = countLeadingIndentSpaces(rawLine)
        val trimmed = rawLine.trim()

        if (trimmed.isEmpty()) {
            // Skip blank lines completely to avoid tall vertical gaps between sections.
            continue
        }

        if (DIVIDER_REGEX.matches(trimmed)) {
            if (blocks.isNotEmpty() && blocks.last() !is ReleaseNoteBlock.Divider) {
                blocks += ReleaseNoteBlock.Divider
            }
            continue
        }

        val headingMatch = HEADING_REGEX.matchEntire(trimmed)
        if (headingMatch != null) {
            val level = headingMatch.groupValues[1].length.coerceIn(1, 4)
            val text = headingMatch.groupValues[2].trim().trimEnd('#').trim()
            if (text.isNotEmpty()) {
                blocks += ReleaseNoteBlock.Heading(level = level, text = text)
            }
            continue
        }

        val unorderedMatch = UNORDERED_BULLET_REGEX.matchEntire(trimmed)
        if (unorderedMatch != null) {
            val indentLevel = (leadingSpaces / 2).coerceIn(0, 2)
            val text = unorderedMatch.groupValues[2].trim()
            if (text.isNotEmpty()) {
                blocks += ReleaseNoteBlock.BulletItem(
                    text = text,
                    indentLevel = indentLevel,
                    marker = "•"
                )
            }
            continue
        }

        val orderedMatch = ORDERED_BULLET_REGEX.matchEntire(trimmed)
        if (orderedMatch != null) {
            val indentLevel = (leadingSpaces / 2).coerceIn(0, 2)
            val marker = orderedMatch.groupValues[1]
            val text = orderedMatch.groupValues[2].trim()
            if (text.isNotEmpty()) {
                blocks += ReleaseNoteBlock.BulletItem(
                    text = text,
                    indentLevel = indentLevel,
                    marker = marker
                )
            }
            continue
        }

        blocks += ReleaseNoteBlock.Paragraph(trimmed)
    }

    while (blocks.lastOrNull() is ReleaseNoteBlock.Divider) {
        blocks.removeAt(blocks.lastIndex)
    }

    return blocks
}

private fun countLeadingIndentSpaces(line: String): Int {
    var spaces = 0
    for (ch in line) {
        when (ch) {
            ' ' -> spaces += 1
            '\t' -> spaces += 2
            else -> break
        }
    }
    return spaces
}

internal fun parseInlineMarkdownSpans(raw: String): ParsedInlineMarkdown {
    val out = StringBuilder(raw.length)
    val spans = mutableListOf<InlineMarkdownSpan>()
    parseInlineInto(raw, out, spans)
    return ParsedInlineMarkdown(plainText = out.toString(), spans = spans)
}

private fun parseInlineInto(
    input: String,
    out: StringBuilder,
    spans: MutableList<InlineMarkdownSpan>
) {
    var i = 0
    val len = input.length
    while (i < len) {
        val ch = input[i]

        // Inline code: `...` (highest priority so markers inside code stay literal)
        if (ch == '`') {
            val close = input.indexOf('`', startIndex = i + 1)
            if (close > i + 1) {
                val start = out.length
                out.append(input, i + 1, close)
                val end = out.length
                spans += InlineMarkdownSpan(start = start, end = end, kind = InlineStyleKind.CODE)
                i = close + 1
                continue
            }
        }

        // Markdown link: [label](url)
        if (ch == '[') {
            val closeBracket = input.indexOf(']', startIndex = i + 1)
            if (closeBracket > i + 1 && closeBracket + 1 < len && input[closeBracket + 1] == '(') {
                val closeParen = findClosingParen(input, closeBracket + 2)
                if (closeParen > closeBracket + 2) {
                    val label = input.substring(i + 1, closeBracket)
                    val url = input.substring(closeBracket + 2, closeParen).trim()
                    val start = out.length
                    parseInlineInto(label, out, spans)
                    val end = out.length
                    if (end > start) {
                        spans += InlineMarkdownSpan(
                            start = start,
                            end = end,
                            kind = InlineStyleKind.LINK,
                            url = url
                        )
                    }
                    i = closeParen + 1
                    continue
                }
            }
        }

        // Bold + Italic: ***...***
        if (input.startsWith("***", i)) {
            val close = input.indexOf("***", startIndex = i + 3)
            if (close > i + 3) {
                val start = out.length
                parseInlineInto(input.substring(i + 3, close), out, spans)
                val end = out.length
                if (end > start) {
                    spans += InlineMarkdownSpan(start, end, InlineStyleKind.BOLD)
                    spans += InlineMarkdownSpan(start, end, InlineStyleKind.ITALIC)
                }
                i = close + 3
                continue
            }
        }

        // Bold: **...** or __...__
        if (input.startsWith("**", i) || input.startsWith("__", i)) {
            val delim = input.substring(i, i + 2)
            val close = input.indexOf(delim, startIndex = i + 2)
            if (close > i + 2) {
                val start = out.length
                parseInlineInto(input.substring(i + 2, close), out, spans)
                val end = out.length
                if (end > start) {
                    spans += InlineMarkdownSpan(start, end, InlineStyleKind.BOLD)
                }
                i = close + 2
                continue
            }
        }

        // Italic: *...* (must not be a double ** delimiter and not empty/space-padded)
        if (ch == '*' && !input.startsWith("**", i)) {
            val close = findSingleAsteriskClose(input, i + 1)
            if (close > i + 1 && !input[i + 1].isWhitespace() && !input[close - 1].isWhitespace()) {
                val start = out.length
                parseInlineInto(input.substring(i + 1, close), out, spans)
                val end = out.length
                if (end > start) {
                    spans += InlineMarkdownSpan(start, end, InlineStyleKind.ITALIC)
                }
                i = close + 1
                continue
            }
        }

        out.append(ch)
        i += 1
    }
}

private fun findClosingParen(input: String, startIndex: Int): Int {
    var depth = 0
    for (idx in startIndex until input.length) {
        when (input[idx]) {
            '(' -> depth += 1
            ')' -> {
                if (depth == 0) return idx
                depth -= 1
            }
        }
    }
    return -1
}

private fun findSingleAsteriskClose(input: String, startIndex: Int): Int {
    var idx = startIndex
    while (idx < input.length) {
        if (input[idx] == '*') {
            val prevIsStar = idx > 0 && input[idx - 1] == '*'
            val nextIsStar = idx + 1 < input.length && input[idx + 1] == '*'
            if (!prevIsStar && !nextIsStar) {
                return idx
            }
            if (nextIsStar) {
                idx += 2
                continue
            }
        }
        idx += 1
    }
    return -1
}

private fun isSafeHttpUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val lower = url.trim().lowercase()
    return lower.startsWith("https://") || lower.startsWith("http://")
}

fun parseInlineMarkdown(
    raw: String,
    codeBgColor: Color,
    codeTextColor: Color,
    linkColor: Color
): AnnotatedString {
    val parsed = parseInlineMarkdownSpans(raw)
    return buildAnnotatedString {
        append(parsed.plainText)
        for (span in parsed.spans) {
            when (span.kind) {
                InlineStyleKind.BOLD -> {
                    addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), span.start, span.end)
                }

                InlineStyleKind.ITALIC -> {
                    addStyle(SpanStyle(fontStyle = FontStyle.Italic), span.start, span.end)
                }

                InlineStyleKind.CODE -> {
                    addStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            background = codeBgColor,
                            color = codeTextColor
                        ),
                        span.start,
                        span.end
                    )
                }

                InlineStyleKind.LINK -> {
                    val url = span.url
                    if (isSafeHttpUrl(url)) {
                        addLink(
                            LinkAnnotation.Url(
                                url = url!!.trim(),
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = linkColor,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            ),
                            start = span.start,
                            end = span.end
                        )
                    } else {
                        addStyle(
                            SpanStyle(
                                color = linkColor,
                                fontWeight = FontWeight.Medium
                            ),
                            span.start,
                            span.end
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReleaseNotesMarkdownContent(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val colors = TrackSelfThemeTokens.colors
    val blocks = remember(markdown) { parseReleaseNotesMarkdown(markdown) }
    val codeBgColor = colors.surfaceHighlight.copy(alpha = 0.72f)
    val codeTextColor = colors.textPrimary
    val linkColor = colors.accent

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                is ReleaseNoteBlock.Heading -> {
                    val topPadding = if (index == 0) 0.dp else 6.dp
                    val annotated = remember(block.text, codeBgColor, codeTextColor, linkColor) {
                        parseInlineMarkdown(
                            raw = block.text,
                            codeBgColor = codeBgColor,
                            codeTextColor = codeTextColor,
                            linkColor = linkColor
                        )
                    }
                    val style = if (block.level <= 2) {
                        MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 17.sp
                        )
                    } else {
                        MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Text(
                        text = annotated,
                        style = style,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(top = topPadding, bottom = 1.dp)
                    )
                }

                is ReleaseNoteBlock.BulletItem -> {
                    val annotated = remember(block.text, codeBgColor, codeTextColor, linkColor) {
                        parseInlineMarkdown(
                            raw = block.text,
                            codeBgColor = codeBgColor,
                            codeTextColor = codeTextColor,
                            linkColor = linkColor
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indentLevel * 12).dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        if (block.marker == "•") {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(if (block.indentLevel == 0) 4.dp else 3.5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (block.indentLevel == 0) colors.accent else colors.textMuted
                                    )
                            )
                            Spacer(Modifier.width(7.dp))
                        } else {
                            Text(
                                text = block.marker,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 16.sp
                                ),
                                color = colors.accent,
                                modifier = Modifier.padding(end = 5.dp)
                            )
                        }
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                            color = colors.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is ReleaseNoteBlock.Paragraph -> {
                    val annotated = remember(block.text, codeBgColor, codeTextColor, linkColor) {
                        parseInlineMarkdown(
                            raw = block.text,
                            codeBgColor = codeBgColor,
                            codeTextColor = codeTextColor,
                            linkColor = linkColor
                        )
                    }
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                        color = colors.textSecondary
                    )
                }

                ReleaseNoteBlock.Divider -> {
                    HorizontalDivider(
                        color = colors.border,
                        modifier = Modifier.padding(vertical = 3.dp)
                    )
                }
            }
        }
    }
}
