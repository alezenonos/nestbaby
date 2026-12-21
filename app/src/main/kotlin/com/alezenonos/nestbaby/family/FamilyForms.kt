package com.alezenonos.nestbaby.family

private const val MAX_BABY_NAME = 100
private const val CODE_LENGTH = 10
private const val CODE_GROUP = 5

// The server's alphabet for invite codes: no 0, O, 1, I or L.
private const val CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

/** The baby's name as saved: trimmed, 1 to 100 characters; null when it is not. */
fun cleanBabyName(text: String): String? = text.trim().takeIf { it.length in 1..MAX_BABY_NAME }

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
