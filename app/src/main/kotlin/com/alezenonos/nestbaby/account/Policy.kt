package com.alezenonos.nestbaby.account

private const val PAGES = "https://github.com/alezenonos/nestbaby/blob/main/docs/legal"

/** Where a parent reads the privacy policy. */
const val PRIVACY_POLICY_URL = "$PAGES/privacy-policy.md"

/** Where a parent reads the terms of use. */
const val TERMS_URL = "$PAGES/terms.md"

/**
 * The "Last updated" date of the policy and terms a new account agrees to, kept with the account.
 * Change it together with the pages.
 */
const val POLICY_VERSION = "2026-12-25"
