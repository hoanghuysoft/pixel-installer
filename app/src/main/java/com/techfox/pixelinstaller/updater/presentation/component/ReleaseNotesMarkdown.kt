package com.techfox.pixelinstaller.updater.presentation.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.techfox.pixelinstaller.core.util.openUriSafely
import dev.jeziellago.compose.markdowntext.MarkdownText

/**
 * GitHub release notes often contain raw HTML (`<p align="center">`, `<br />`,
 * `<strong>`, …). The renderer handles HTML natively, but its treatment of e.g.
 * a centered intro paragraph is unverified and raw HTML inside tables can
 * misbehave — so the common cases are converted to Markdown (or plain text)
 * first as a safety net, keeping the rendered layout predictable. Only known
 * tag names are touched, so Markdown autolinks (`<https://…>`) and `<…>` inside
 * code spans are left alone. `<br>` becomes a space on purpose: a raw newline
 * could split a table row in half.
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
 * Uses jeziellago/compose-markdown (Markwon-based TextView renderer): headings, lists,
 * bold/italic, links (open in the browser), tables, task lists, HTML and images/GIFs
 * (Coil 3, default image loader). Typography is scaled down to match the dense
 * Updates UI (previously plain bodySmall text).
 *
 * Code blocks render as plain monospace: this library has no per-language syntax
 * highlighting — its "syntax highlight styling" is only a uniform code-block
 * background/text color, so the mikepenz + highlights coloring is lost with the swap.
 *
 * Raw HTML in the notes is converted first ([sanitizeReleaseNotesHtml]) as a safety
 * net (see its doc comment); the renderer also handles raw HTML natively, which is
 * what fixes the old blank-changelog issue where an HTML block swallowed the rest
 * of the notes.
 */
@Composable
fun ReleaseNotesMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
) {
    val safeMarkdown = remember(markdown) { sanitizeReleaseNotesHtml(markdown) }
    val context = LocalContext.current
    MarkdownText(
        markdown = safeMarkdown,
        modifier = modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodySmall.copy(
            color = MaterialTheme.colorScheme.onSurface,
        ),
        linkColor = MaterialTheme.colorScheme.primary,
        enableUnderlineForLink = true,
        onLinkClicked = { url -> context.openUriSafely(url) },
    )
}
