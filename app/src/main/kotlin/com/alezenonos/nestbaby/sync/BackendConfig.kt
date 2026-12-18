package com.alezenonos.nestbaby.sync

/**
 * Where the app finds the backend (sign-in and the authoritative database) and the sync service.
 * None of these is a secret: the publishable key only identifies the project, and the backend's
 * access rules decide what a signed-in parent may do.
 */
data class BackendConfig(
    val backendUrl: String,
    val publishableKey: String,
    val syncUrl: String,
) {
    companion object {
        /** The config, or null when a value is missing or an address is not https. */
        fun from(
            backendUrl: String,
            publishableKey: String,
            syncUrl: String,
        ): BackendConfig? {
            val config = BackendConfig(backendUrl.trim(), publishableKey.trim(), syncUrl.trim())
            val complete =
                config.publishableKey.isNotEmpty() &&
                    config.backendUrl.startsWith(SECURE) &&
                    config.syncUrl.startsWith(SECURE)
            return config.takeIf { complete }
        }

        private const val SECURE = "https://"
    }
}
