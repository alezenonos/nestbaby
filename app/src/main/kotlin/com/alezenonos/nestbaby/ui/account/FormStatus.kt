package com.alezenonos.nestbaby.ui.account

/** What every account form shows besides its own fields: the line under them and whether it is waiting. */
internal data class FormStatus(
    val message: String? = null,
    val busy: Boolean = false,
)

/** What the parent can do on the code screen. */
internal class CodeActions(
    val onChangeEmail: () -> Unit,
    val onUsedLink: () -> Unit,
    val onResend: () -> Unit,
    val onSubmit: (code: String) -> Unit,
)
