package com.alezenonos.nestbaby.family

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

private const val MAX_BABY_NAME = 100
private const val CODE_LENGTH = 10
private const val CODE_GROUP = 5

// The server's alphabet for invite codes: no 0, O, 1, I or L.
private const val CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

private const val DIGITS_ONLY_LENGTH = 8

// Strict, so 31-02 is refused instead of rolled over; "uuuu" is the year in strict mode.
private val BIRTH_DATE = DateTimeFormatter.ofPattern("d-M-uuuu").withResolverStyle(ResolverStyle.STRICT)
private val BIRTH_DATE_DIGITS = DateTimeFormatter.ofPattern("ddMMuuuu").withResolverStyle(ResolverStyle.STRICT)

/** The baby's name as saved: trimmed, 1 to 100 characters; null when it is not. */
fun cleanBabyName(text: String): String? = text.trim().takeIf { it.length in 1..MAX_BABY_NAME }

/**
 * The birth date typed as day-month-year, with hyphens ("05-11-2026") or as eight digits
 * ("05112026") for a keyboard that has no hyphen; null when it is not a date or is after [today].
 */
fun parseBirthDate(
    text: String,
    today: LocalDate,
): LocalDate? {
    val typed = text.trim()
    val digitsOnly = typed.length == DIGITS_ONLY_LENGTH && typed.all(Char::isDigit)
    return try {
        LocalDate.parse(typed, if (digitsOnly) BIRTH_DATE_DIGITS else BIRTH_DATE).takeIf { !it.isAfter(today) }
    } catch (_: DateTimeParseException) {
        null
    }
}

/** The invite code as the server expects it: no spaces, in capitals; null when it cannot be a code. */
fun cleanInviteCode(text: String): String? =
    text
        .filterNot(Char::isWhitespace)
        .uppercase()
        .takeIf { code -> code.length == CODE_LENGTH && code.all { it in CODE_ALPHABET } }

/** A code as shown to the parent, in two groups of five: "ABCDE FGHJK". */
fun groupedCode(code: String): String = code.chunked(CODE_GROUP).joinToString(" ")

/** What the share sheet sends with [code] to the other parent, or to a guest when [guest] is set. */
fun shareText(
    code: String,
    guest: Boolean = false,
): String {
    val role = if (guest) " as a guest" else ""
    return "Join our baby's log on NestBaby$role with this invite code: ${groupedCode(code)}. " +
        "It works once and lasts 72 hours."
}
