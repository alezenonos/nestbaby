package com.alezenonos.nestbaby.family

/**
 * Who a guest is to the baby (guest accounts design). [key] is what the server stores; [label] is
 * what people read.
 */
enum class Relationship(
    val key: String,
    val label: String,
) {
    GRANDFATHER("grandfather", "Grandfather"),
    GRANDMOTHER("grandmother", "Grandmother"),
    DAY_CARER("day_carer", "Day carer"),
    AUNT("aunt", "Aunt"),
    UNCLE("uncle", "Uncle"),
    GODFATHER("godfather", "Godfather"),
    GODMOTHER("godmother", "Godmother"),
}

/** The label for a relationship as the server stores it; null for none or one this app does not know. */
fun relationshipLabel(key: String?): String? = Relationship.entries.firstOrNull { it.key == key }?.label
