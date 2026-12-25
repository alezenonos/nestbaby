package com.alezenonos.nestbaby.account

/**
 * What the sign-in service holds about the signed-in account: its [email], whether it signs in
 * [withGoogle], the name Google gave, the one kept for NestBaby and the policy version agreed to.
 */
data class AccountDetails(
    val email: String,
    val withGoogle: Boolean,
    val googleName: String? = null,
    val displayName: String? = null,
    val agreedPolicy: String? = null,
)

/**
 * An account made with Google whose owner has not agreed to NestBaby keeping health information yet: Google's
 * sheet skips the form that asks. [name] is the one to start from, asked for only when [asksName].
 */
data class UnfinishedAccount(
    val email: String,
    val name: String,
    val asksName: Boolean,
)

/** What [details]' owner still has to finish; null when nothing, as for every account made with an email. */
fun unfinishedAccount(details: AccountDetails): UnfinishedAccount? {
    if (!details.withGoogle || details.agreedPolicy != null) return null
    val kept = details.displayName?.takeIf(String::isNotBlank)
    val name = kept ?: details.googleName.orEmpty().take(MAX_NAME)
    return UnfinishedAccount(details.email, name, asksName = kept == null)
}
