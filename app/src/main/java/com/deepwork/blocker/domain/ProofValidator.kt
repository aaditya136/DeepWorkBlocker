package com.deepwork.blocker.domain

import java.io.File

data class ProofValidationResult(
    val isValid: Boolean,
    val errors: List<String> = emptyList()
)

object ProofValidator {

    const val MIN_EXPLANATION_CHARS = 40
    const val MIN_WORD_COUNT = 7
    const val MIN_UNIQUE_WORDS = 5
    const val MANDATORY_COOLDOWN_SECONDS = 30

    val REASON_CATEGORIES = listOf(
        "Client Work",
        "CA Study",
        "Emergency",
        "Academic / Research",
        "Official Communication"
    )

    private val KEYBOARD_MASH_PATTERNS = listOf(
        "asdf", "sdfg", "dfgh", "fghj", "ghjk", "hjkl",
        "qwer", "wert", "erty", "rtyu", "tyui", "yuio", "uiop",
        "zxcv", "xcvb", "cvbn", "vbnm",
        "12345", "abcdef", "qwerty"
    )

    private val REPEATED_CHAR_REGEX = Regex("(.)\\1{3,}")
    private val URL_REGEX = Regex("^https?://[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}(/.*)?$")
    private val REFERENCE_ID_REGEX = Regex("^[a-zA-Z0-9#/_.:-]{6,80}$")

    fun validate(
        category: String,
        explanation: String,
        proofImagePath: String?,
        proofReference: String?,
        imageFileChecker: (String) -> Boolean = { path ->
            val file = File(path)
            file.exists() && file.isFile && file.length() > 1024L
        }
    ): ProofValidationResult {
        val errors = mutableListOf<String>()

        if (category.isBlank()) {
            errors += "Select a valid reason category."
        }

        val cleaned = explanation.trim().replace(Regex("\\s+"), " ")
        if (cleaned.length < MIN_EXPLANATION_CHARS) {
            errors += "Explanation must be at least $MIN_EXPLANATION_CHARS characters (${cleaned.length}/$MIN_EXPLANATION_CHARS)."
        }

        val words = cleaned
            .split(" ")
            .map { it.trim { ch -> !ch.isLetterOrDigit() } }
            .filter { it.length >= 2 }

        if (words.size < MIN_WORD_COUNT) {
            errors += "Write at least $MIN_WORD_COUNT meaningful words explaining why access is needed now."
        }

        val uniqueWords = words.map { it.lowercase() }.toSet()
        if (words.size >= MIN_WORD_COUNT && uniqueWords.size < MIN_UNIQUE_WORDS) {
            errors += "Avoid repeating the same words; provide a specific explanation."
        }

        if (isLikelyGibberish(cleaned, words)) {
            errors += "Explanation appears to contain gibberish or repeated characters."
        }

        val hasValidImage = !proofImagePath.isNullOrBlank() && imageFileChecker(proofImagePath)
        val hasValidReference = isValidReference(proofReference)

        if (!hasValidImage && !hasValidReference) {
            errors += "Attach a valid proof photo/screenshot OR enter a verifiable link/reference ID."
        }

        return ProofValidationResult(
            isValid = errors.isEmpty(),
            errors = errors
        )
    }

    fun isValidReference(reference: String?): Boolean {
        val ref = reference?.trim().orEmpty()
        if (ref.length < 6) return false
        if (REPEATED_CHAR_REGEX.containsMatchIn(ref)) return false
        if (URL_REGEX.matches(ref)) return true
        // Accept structured ticket/invoice/case/roll IDs that contain at least one digit and one letter
        val hasLetter = ref.any { it.isLetter() }
        val hasDigit = ref.any { it.isDigit() }
        return REFERENCE_ID_REGEX.matches(ref) && hasLetter && hasDigit
    }

    internal fun isLikelyGibberish(cleanedText: String, words: List<String>): Boolean {
        if (cleanedText.isBlank()) return true
        val lower = cleanedText.lowercase()

        if (REPEATED_CHAR_REGEX.containsMatchIn(lower)) {
            return true
        }

        if (KEYBOARD_MASH_PATTERNS.any { lower.contains(it) }) {
            return true
        }

        val letters = lower.filter { it.isLetter() }
        if (letters.length < 20) return true

        val vowels = letters.count { it in "aeiou" }
        val vowelRatio = vowels.toDouble() / letters.length.toDouble()
        if (vowelRatio < 0.15 || vowelRatio > 0.85) {
            return true
        }

        // Check for overly long unspaced gibberish tokens (not URLs)
        val hasOverlongNonsenseWord = words.any { word ->
            word.length > 22 && !word.startsWith("http", ignoreCase = true)
        }
        if (hasOverlongNonsenseWord) return true

        return false
    }
}
