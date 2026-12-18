package com.alezenonos.nestbaby.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class BackendConfigTest {
    private val url = "https://project.example.com"
    private val key = "publishable-key"
    private val syncUrl = "https://sync.example.com"

    @Test
    fun `builds a config when every value is present and secure`() {
        assertEquals(BackendConfig(url, key, syncUrl), BackendConfig.from(url, key, syncUrl))
    }

    @Test
    fun `trims surrounding spaces`() {
        assertEquals(BackendConfig(url, key, syncUrl), BackendConfig.from(" $url ", " $key", "$syncUrl "))
    }

    @Test
    fun `is absent when any value is missing`() {
        assertNull(BackendConfig.from("", key, syncUrl))
        assertNull(BackendConfig.from(url, " ", syncUrl))
        assertNull(BackendConfig.from(url, key, ""))
    }

    @Test
    fun `is absent when an address is not https`() {
        assertNull(BackendConfig.from("http://project.example.com", key, syncUrl))
        assertNull(BackendConfig.from(url, key, "http://sync.example.com"))
    }
}
