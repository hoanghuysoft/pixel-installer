package com.techfox.pixelinstaller.updater.presentation.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.mikepenz.markdown.coil3.Coil3ImageTransformerImpl
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownHighlightedCodeBlock
import com.mikepenz.markdown.compose.elements.MarkdownHighlightedCodeFence
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownTypography
import dev.snipme.highlights.Highlights
import dev.snipme.highlights.model.SyntaxThemes

/**
 * GitHub release notes often contain raw HTML (`<p align="center">`, `<br />`,
 * `<strong>`, …) which the markdown renderer does not support: an HTML block is
 * dropped entirely, so its text silently disappears from the changelog. Convert
 * the common cases to Markdown (or plain text) before rendering so nothing is
 * lost. Only known tag names are touched, so Markdown autolinks (`<https://…>`)
 * and `<…>` inside code spans are left alone. `<br>` becomes a space on purpose:
 * a raw newline could split a table row in half.
 */
private fun sanitizeReleaseNotesHtml(markdown: String): String {
    var text = markdown
    // <img src="…" alt="…"> -> Markdown image, so Coil can load it.
    text = Regex("""<img[^>]*src=["']([^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
        .replace(text) { match ->
            val alt = Regex("""alt=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
                .find(match.value)?.groupValues?.getOrNull(1).orEmpty()
            "![$alt](${match.groupValues[1]})"
        }
    // <a href="…">text</a> -> Markdown link.
    text = Regex(
        """<a[^>]*href=["']([^"']+)["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    ).replace(text) { "[${it.groupValues[2]}](${it.groupValues[1]})" }
    // Inline formatting.
    text = text
        .replace(
            Regex("""<(strong|b)>(.*?)</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
        ) { "**${it.groupValues[2]}**" }
        .replace(
            Regex("""<(em|i)>(.*?)</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
        ) { "*${it.groupValues[2]}*" }
        .replace(
            Regex("""<(del|s|strike)>(.*?)</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
        ) { "~~${it.groupValues[2]}~~" }
        .replace(
            Regex("""<code>(.*?)</code>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
        ) { "`${it.groupValues[2]}`" }
    // Line breaks -> space (see the doc comment above).
    text = text.replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), " ")
    // <hr> -> thematic break.
    text = text.replace(Regex("""<hr\s*/?>""", RegexOption.IGNORE_CASE), "\n\n---\n\n")
    // Block tags -> paragraph breaks, then drop the tags.
    text = text.replace(
        Regex("""</?(p|div|center|blockquote|pre|table|tr|h[1-6])[^>]*>""", RegexOption.IGNORE_CASE),
        "\n\n",
    )
    // Any other known tag -> drop it, keep the inner text.
    text = text.replace(
        Regex("""</?(span|font|u|sub|sup|details|summary|thead|tbody|td|th|ul|ol|li|img)[^>]*>""", RegexOption.IGNORE_CASE),
        "",
    )
    // Entities.
    text = text
        .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
    // Collapse the blank lines left behind by removed tags.
    text = text.replace(Regex("\n{3,}"), "\n\n")
    return text
}

/**
 * Renders release notes / changelog Markdown (GitHub, GitLab and Codeberg release bodies).
 *
 * Uses mikepenz multiplatform-markdown-renderer (M3), GFM flavour by default: headings,
 * lists, bold/italic, links (open in browser via the default link handling), code blocks
 * with syntax highlighting, tables and task lists. Images load through Coil 3.
 * Typography is scaled down to match the dense Updates UI (previously plain bodySmall text).
 *
 * Raw HTML in the notes is converted first ([sanitizeReleaseNotesHtml]): the renderer
 * drops HTML blocks entirely, so without this step e.g. a `<p align="center">` intro
 * line would vanish from the changelog.
 *
 * The highlight theme follows the app's resolved theme: the app lets the user force
 * Light/Dark mode, so the system dark state would be wrong here — it is derived from
 * the MaterialTheme background instead.
 */
@Composable
fun ReleaseNotesMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
) {
    val safeMarkdown = remember(markdown) { sanitizeReleaseNotesHtml(markdown) }
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val highlightsBuilder = remember(isDarkTheme) {
        Highlights.Builder().theme(SyntaxThemes.atom(darkMode = isDarkTheme))
    }
    Markdown(
        content = safeMarkdown,
        typography = markdownTypography(
            h1 = MaterialTheme.typography.titleLarge,
            h2 = MaterialTheme.typography.titleMedium,
            h3 = MaterialTheme.typography.titleSmall,
            h4 = MaterialTheme.typography.titleSmall,
            h5 = MaterialTheme.typography.bodyMedium,
            h6 = MaterialTheme.typography.bodyMedium,
            text = MaterialTheme.typography.bodySmall,
            paragraph = MaterialTheme.typography.bodySmall,
            ordered = MaterialTheme.typography.bodySmall,
            bullet = MaterialTheme.typography.bodySmall,
            list = MaterialTheme.typography.bodySmall,
            textLink = TextLinkStyles(
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Bold,
                    textDecoration = TextDecoration.Underline,
                ).toSpanStyle(),
            ),
        ),
        components = markdownComponents(
            codeBlock = {
                MarkdownHighlightedCodeBlock(
                    content = it.content,
                    node = it.node,
                    highlightsBuilder = highlightsBuilder,
                    showHeader = true,
                )
            },
            codeFence = {
                MarkdownHighlightedCodeFence(
                    content = it.content,
                    node = it.node,
                    highlightsBuilder = highlightsBuilder,
                    showHeader = true,
                )
            },
        ),
        imageTransformer = Coil3ImageTransformerImpl,
        modifier = modifier.fillMaxWidth(),
    )
}
