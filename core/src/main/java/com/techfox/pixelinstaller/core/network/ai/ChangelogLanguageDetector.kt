package com.techfox.pixelinstaller.core.network.ai

/**
 * Lightweight, zero-token heuristic to skip translation calls when release notes
 * are clearly already written in the target app language (or contain no translatable text).
 *
 * Conservative by design: when unsure it returns `false` so the request falls through
 * to the LLM prompt's `[[SAME_LANGUAGE]]` sentinel check.
 */
object ChangelogLanguageDetector {

    private val FENCED_CODE_BLOCK = Regex("""```[\s\S]*?```""")
    private val INLINE_CODE = Regex("""`[^`\n]+`""")
    private val MARKDOWN_IMAGE = Regex("""!\[[^\]]*]\([^)]*\)""")
    private val MARKDOWN_LINK = Regex("""\[([^\]]+)]\([^)]*\)""")
    private val URL_REGEX = Regex("""https?://\S+""")
    private val HTML_TAG = Regex("""<[^>]+>""")
    private val WORD_SPLIT = Regex("""[^\p{L}]+""")

    private val VIETNAMESE_CHARS = setOf(
        'ă', 'â', 'đ', 'ê', 'ô', 'ơ', 'ư',
        'ả', 'ã', 'ạ',
        'ấ', 'ầ', 'ẩ', 'ẫ', 'ậ',
        'ắ', 'ằ', 'ẳ', 'ẵ', 'ặ',
        'ế', 'ề', 'ể', 'ễ', 'ệ',
        'ố', 'ồ', 'ổ', 'ỗ', 'ộ',
        'ớ', 'ờ', 'ở', 'ỡ', 'ợ',
        'ứ', 'ừ', 'ử', 'ữ', 'ự',
        'ỳ', 'ỷ', 'ỹ', 'ỵ',
    )

    private val ENGLISH_MARKERS = setOf(
        "the", "and", "for", "with", "from", "that", "this", "have", "has", "was", "were",
        "are", "not", "but", "when", "will", "now", "more", "new", "fix", "fixed", "fixes",
        "add", "added", "update", "updated", "updates", "bug", "bugs", "issue", "issues",
        "crash", "crashes", "support", "added", "removed", "remove", "improved", "improve",
        "improvements", "change", "changes", "changed", "release", "notes", "changelog",
        "version", "app", "error", "loading", "screen", "button", "settings", "feature",
    )

    private val OTHER_LATIN_STOPWORDS = mapOf(
        "de" to setOf("der", "die", "das", "und", "für", "mit", "von", "auf", "ist", "wurde", "nicht", "fehler", "behoben", "hinzugefügt", "aktualisiert"),
        "fr" to setOf("les", "des", "une", "pour", "avec", "dans", "sur", "est", "sont", "pas", "correction", "ajout", "mise", "jour", "améliorations"),
        "es" to setOf("los", "las", "una", "para", "con", "por", "del", "que", "más", "errores", "corrección", "añadido", "actualizado", "mejoras"),
        "pt" to setOf("dos", "das", "uma", "para", "com", "por", "que", "mais", "não", "correção", "adicionado", "atualizado", "melhorias", "versão"),
        "it" to setOf("gli", "delle", "degli", "una", "per", "con", "che", "non", "più", "corretto", "aggiunto", "aggiornato", "miglioramenti", "versione"),
        "tr" to setOf("ve", "bir", "için", "ile", "olarak", "daha", "giderildi", "eklendi", "güncellendi", "iyileştirmeler", "hata", "sürüm"),
        "id" to setOf("dan", "yang", "untuk", "dengan", "dari", "pada", "tidak", "lebih", "perbaikan", "ditambahkan", "diperbarui", "peningkatan", "versi"),
        "hu" to setOf("egy", "hogy", "nem", "van", "volt", "javítás", "hozzáadva", "frissítve", "fejlesztések", "verzió", "hiba"),
        "pl" to setOf("nie", "dla", "oraz", "jest", "się", "poprawiono", "dodano", "zaktualizowano", "ulepszenia", "wersja", "błąd"),
        "ro" to setOf("pentru", "care", "este", "sunt", "mai", "cu", "din", "fost", "corectat", "adăugat", "actualizat", "îmbunătățiri", "versiune"),
    )

    private val UKRAINIAN_UNIQUE_CHARS = setOf('і', 'ї', 'є', 'ґ')
    private val RUSSIAN_UNIQUE_CHARS = setOf('ы', 'э', 'ъ', 'ё')
    private val PERSIAN_UNIQUE_CHARS = setOf('پ', 'چ', 'ژ', 'گ')

    fun normalizeBaseLanguageCode(tag: String): String {
        val base = tag.trim().replace("_", "-").substringBefore("-").lowercase()
        return when (base) {
            "in" -> "id"
            "iw" -> "he"
            "ji" -> "yi"
            else -> base
        }
    }

    fun hasTranslatableText(rawText: String): Boolean {
        val cleaned = stripNonProse(rawText)
        val letterCount = cleaned.count { it.isLetter() }
        return letterCount >= 3
    }

    fun isProbablySameLanguage(rawText: String, targetLanguageTag: String): Boolean {
        val cleaned = stripNonProse(rawText)
        if (cleaned.isBlank()) return true

        val targetBase = normalizeBaseLanguageCode(targetLanguageTag)
        val letters = cleaned.filter { it.isLetter() }
        if (letters.length < 3) return true

        var latinCount = 0
        var cjkCount = 0
        var kanaCount = 0
        var hangulCount = 0
        var cyrillicCount = 0
        var arabicCount = 0
        var greekCount = 0
        var devanagariCount = 0
        var bengaliCount = 0

        for (ch in letters) {
            when {
                ch.code in 0x0041..0x024F || ch.code in 0x1E00..0x1EFF -> latinCount++
                ch.code in 0x3040..0x30FF -> kanaCount++
                ch.code in 0xAC00..0xD7AF || ch.code in 0x1100..0x11FF -> hangulCount++
                ch.code in 0x4E00..0x9FFF -> cjkCount++
                ch.code in 0x0400..0x04FF -> cyrillicCount++
                ch.code in 0x0600..0x06FF || ch.code in 0x0750..0x077F -> arabicCount++
                ch.code in 0x0370..0x03FF -> greekCount++
                ch.code in 0x0900..0x097F -> devanagariCount++
                ch.code in 0x0980..0x09FF -> bengaliCount++
            }
        }

        val total = letters.length.toDouble()
        val nonLatinCount = total - latinCount

        // Non-Latin target checks
        when (targetBase) {
            "ja" -> return kanaCount >= 3 && (kanaCount + cjkCount) / total >= 0.45
            "ko" -> return hangulCount >= 3 && hangulCount / total >= 0.45
            "el" -> return greekCount >= 4 && greekCount / total >= 0.5
            "hi" -> return devanagariCount >= 4 && devanagariCount / total >= 0.5
            "bn" -> return bengaliCount >= 4 && bengaliCount / total >= 0.5
            "ru" -> {
                if (cyrillicCount < 4 || cyrillicCount / total < 0.5) return false
                val hasUk = letters.any { it.lowercaseChar() in UKRAINIAN_UNIQUE_CHARS }
                val hasRu = letters.any { it.lowercaseChar() in RUSSIAN_UNIQUE_CHARS }
                return !hasUk && (hasRu || cyrillicCount >= 25)
            }
            "uk" -> {
                if (cyrillicCount < 4 || cyrillicCount / total < 0.5) return false
                val hasUk = letters.any { it.lowercaseChar() in UKRAINIAN_UNIQUE_CHARS }
                return hasUk
            }
            "ar" -> {
                if (arabicCount < 4 || arabicCount / total < 0.5) return false
                return letters.none { it.lowercaseChar() in PERSIAN_UNIQUE_CHARS }
            }
            "fa" -> {
                if (arabicCount < 4 || arabicCount / total < 0.5) return false
                return letters.any { it.lowercaseChar() in PERSIAN_UNIQUE_CHARS }
            }
            // Leave zh / zh-TW to the model's [[SAME_LANGUAGE]] check to avoid
            // skipping Simplified <-> Traditional conversion.
            "zh" -> return false
        }

        // If the text is clearly in a non-Latin script, it cannot match a Latin target.
        if (nonLatinCount / total >= 0.25) return false

        val words = cleaned
            .split(WORD_SPLIT)
            .map { it.lowercase() }
            .filter { it.length >= 2 }
        if (words.isEmpty()) return true

        val vietnameseWordCount = words.count { w -> w.any { it in VIETNAMESE_CHARS } }

        return when (targetBase) {
            "vi" -> vietnameseWordCount >= 2 && vietnameseWordCount.toDouble() / words.size >= 0.18
            "en" -> {
                if (vietnameseWordCount > 0) return false
                val asciiLatinRatio = letters.count { it.code in 0x0041..0x007A }.toDouble() / total
                if (asciiLatinRatio < 0.94) return false
                val enHits = words.count { it in ENGLISH_MARKERS }
                val bestOtherHits = OTHER_LATIN_STOPWORDS.values.maxOfOrNull { set ->
                    words.count { it in set }
                } ?: 0
                enHits >= 2 && enHits >= bestOtherHits * 2
            }
            else -> {
                val targetMarkers = OTHER_LATIN_STOPWORDS[targetBase] ?: return false
                val targetHits = words.count { it in targetMarkers }
                val enHits = words.count { it in ENGLISH_MARKERS }
                targetHits >= 3 && targetHits.toDouble() / words.size >= 0.12 && targetHits > enHits
            }
        }
    }

    internal fun stripNonProse(text: String): String = text
        .replace(FENCED_CODE_BLOCK, " ")
        .replace(INLINE_CODE, " ")
        .replace(MARKDOWN_IMAGE, " ")
        .replace(MARKDOWN_LINK, "$1")
        .replace(URL_REGEX, " ")
        .replace(HTML_TAG, " ")
        .trim()
}
