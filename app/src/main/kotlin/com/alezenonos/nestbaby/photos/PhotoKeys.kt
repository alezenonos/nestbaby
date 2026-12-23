package com.alezenonos.nestbaby.photos

import java.util.Base64

/** A key the family's photo keys are locked with. Only the one [inUse] locks new photos. */
class FamilyKey(
    val id: String,
    val secret: ByteArray,
    val inUse: Boolean,
)

/** Encrypts with a key that cannot leave this phone. */
interface KeySafe {
    fun seal(plain: ByteArray): ByteArray

    /** Null when it cannot be opened any more, for example after the phone's key storage was reset. */
    fun open(sealed: ByteArray): ByteArray?
}

/** The family's keys on this phone, kept in [files] encrypted by [safe], so photos open without signal. */
class PhotoKeys(
    private val files: PhotoFiles,
    private val safe: KeySafe,
) {
    private class Held(
        val turn: Int,
        val family: String,
        val keys: List<FamilyKey>,
    )

    @Volatile private var held: Held? = null

    fun withId(
        familyId: String,
        keyId: String,
    ): FamilyKey? = of(familyId).firstOrNull { it.id == keyId }

    fun inUse(familyId: String): FamilyKey? = of(familyId).firstOrNull { it.inUse }

    /** Replaces the keys with the server's answer, unless the phone was cleared since it was asked ([began]). */
    fun save(
        familyId: String,
        keys: List<FamilyKey>,
        began: Int,
    ) {
        val lines = keys.map { "${it.id} ${Base64.getEncoder().encodeToString(it.secret)} ${it.inUse}" }
        val sealed = safe.seal((listOf(familyId) + lines).joinToString("\n").toByteArray())
        if (files.saveKeys(sealed, began)) held = Held(began, familyId, keys)
    }

    private fun of(familyId: String): List<FamilyKey> {
        val known = held?.takeIf { it.turn == files.turn } ?: load()?.also { held = it }
        return known?.takeIf { it.family == familyId }?.keys.orEmpty()
    }

    private fun load(): Held? {
        val turn = files.turn
        val lines = files.keys()?.let(safe::open)?.let { String(it).lines() } ?: return null
        val keys =
            lines.drop(1).map { line ->
                val (id, secret, inUse) = line.split(' ')
                FamilyKey(id, Base64.getDecoder().decode(secret), inUse.toBoolean())
            }
        return Held(turn, lines.first(), keys)
    }
}
