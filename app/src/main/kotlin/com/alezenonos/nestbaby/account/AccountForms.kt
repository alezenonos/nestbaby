package com.alezenonos.nestbaby.account

internal const val MAX_NAME = 50
private const val MIN_PASSWORD = 8
private const val CODE_DIGITS = 6
private val emailShape = Regex("""[^@\s]+@[^@\s.]+(\.[^@\s.]+)+""")

/** A parent's display name without outer spaces, or null unless it is 1 to 50 characters. */
fun cleanName(text: String): String? = text.trim().takeIf { it.length in 1..MAX_NAME }

/** An email address trimmed and lower-cased, or null when it does not look like one. */
fun cleanEmail(text: String): String? = text.trim().lowercase().takeIf(emailShape::matches)

/** Whether a password is long enough: at least 8 characters. */
fun validPassword(text: String): Boolean = text.length >= MIN_PASSWORD

/** An emailed code with spaces removed, or null unless it is exactly 6 digits. */
fun cleanCode(text: String): String? =
    text.filterNot(Char::isWhitespace).takeIf { code -> code.length == CODE_DIGITS && code.all { it in '0'..'9' } }
