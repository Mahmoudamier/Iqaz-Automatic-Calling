package com.ranna.callingassistant.util

/**
 * Pure-Kotlin phone number helpers. Kept free of Android dependencies so they
 * can be covered by fast JVM unit tests.
 */
object PhoneNumbers {
    private const val MIN_DIGITS = 3
    private const val MAX_DIGITS = 20

    /**
     * Cleans a number for dialing: keeps an optional leading '+', digits, '*' and '#'.
     * Returns null when fewer than 3 digits remain.
     */
    fun cleanForDial(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val result = StringBuilder()
        for (ch in trimmed) {
            when {
                ch == '+' && result.isEmpty() -> result.append('+')
                ch.isDigit() -> result.append(ch)
                ch == '*' || ch == '#' -> result.append(ch)
                else -> Unit // separators and formatting characters are dropped
            }
        }
        val digitCount = result.count { it.isDigit() }
        if (digitCount < MIN_DIGITS) return null
        return result.toString()
    }

    /** Validates a number that will be saved as a contact. */
    fun cleanContactNumber(raw: String): String? {
        val cleaned = cleanForDial(raw) ?: return null
        if (cleaned.contains('*') || cleaned.contains('#')) return null
        val digitCount = cleaned.count { it.isDigit() }
        if (digitCount !in MIN_DIGITS..MAX_DIGITS) return null
        return cleaned
    }

    /** Digits-only key used for duplicate detection and contact name lookup. */
    fun dedupeKey(raw: String): String = raw.filter { it.isDigit() }

    fun initials(name: String): String {
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return "#"
        val first = words.first().firstOrNull()?.uppercaseChar()
        val second = words.getOrNull(1)?.firstOrNull()?.uppercaseChar()
        return buildString {
            if (first != null) append(first)
            if (second != null) append(second)
        }.ifEmpty { "#" }
    }
}
