package com.alezenonos.nestbaby.reminders

/** [KeyValues] kept in a map, standing in for the phone's preferences in tests. */
class MemoryKeyValues : KeyValues {
    private val values = mutableMapOf<String, String>()

    override fun get(key: String): String? = values[key]

    override fun put(
        key: String,
        value: String?,
    ) {
        if (value == null) values.remove(key) else values[key] = value
    }

    override fun clear() = values.clear()
}
