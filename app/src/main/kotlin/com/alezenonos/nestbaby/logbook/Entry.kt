package com.alezenonos.nestbaby.logbook

import java.io.Serializable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID

/** A new random entry id. Ids are made on the phone so an entry can be saved before it reaches the server. */
fun newId(): String = UUID.randomUUID().toString()

/** The tracker's groups of entries, used by the Timeline's filter chips. */
enum class Category { FEED, NAPPY, HEALTH }

/** The milk in a bottle. */
enum class Milk(
    val label: String,
) {
    FORMULA("Formula"),
    EXPRESSED("Expressed milk"),
    COW("Cow's milk"),
    GOAT("Goat's milk"),
    OAT("Oat drink"),
}

/** What a nappy held. */
enum class NappyKind(
    val label: String,
) {
    WET("wet"),
    DIRTY("dirty"),
    BOTH("wet and dirty"),
    DRY("dry"),
    ;

    /** Whether there is a [Texture] and [Colour] to describe. */
    val isDirty get() = this == DIRTY || this == BOTH
}

/** What a dirty nappy looked like, in the order the form offers them. */
enum class Texture(
    val label: String,
) {
    RUNNY("runny"),
    MUSHY("mushy"),
    SOFT("soft"),
    FIRM("firm"),
    PEBBLY("pebbly"),
    SLIMY("slimy"),
}

/** The colour of a dirty nappy, the everyday ones first. */
enum class Colour(
    val label: String,
) {
    YELLOW("yellow"),
    BROWN("brown"),
    GREEN("green"),
    BLACK("black"),
    RED("red"),
    GREY("pale or grey"),
    ;

    /**
     * Whether a nappy of this colour on [day] is worth a call to the doctor, for a baby [born] that day. Black is
     * normal on the first three days.
     */
    fun needsACall(
        born: LocalDate,
        day: LocalDate,
    ) = when (this) {
        RED, GREY -> true
        BLACK -> ChronoUnit.DAYS.between(born, day) !in 0 until FIRST_DAYS
        else -> false
    }

    private companion object {
        const val FIRST_DAYS = 3
    }
}

/** Roughly how much of a solid food was eaten, for a parent who did not weigh it. */
enum class Portion(
    val label: String,
) {
    TASTE("a taste"),
    LITTLE("a little"),
    HALF("about half"),
    ALL("all of it"),
}

/** The breast a feed was given from. */
enum class Side(
    val label: String,
) {
    LEFT("left"),
    RIGHT("right"),
}

/**
 * The unit a medicine dose is measured in, in the order the form offers them. [one] and [many] are its
 * words after an amount. More than [most] in one dose is asked about before it is saved ([doseQuestion]).
 */
enum class DoseUnit(
    val label: String,
    val most: Int,
    val one: String = label,
    val many: String = label,
) {
    ML("ml", most = 20),
    MG("mg", most = 500),
    DROPS("drops", most = 50, one = "drop"),
    SACHET("sachet", most = 5, many = "sachets"),
    TABLET("tablet", most = 5, many = "tablets"),
}

/**
 * One thing a parent logged about the baby.
 *
 * [title] and [detail] are the two lines a list row shows; [by] is who logged it and [changedBy] who last
 * changed it, or null if nobody has. [id] stays the same through every change.
 */
sealed interface Entry : Serializable {
    val id: String
    val at: LocalDateTime
    val by: String
    val changedBy: String?
    val category: Category
    val title: String
    val detail: String

    /** One line for a summary card, where the title is not shown. */
    val brief: String get() = detail

    /**
     * A bottle feed of [millilitres] of [milk]; 0 when an import had no amount. A formula bottle may
     * name its [brand] and the brand's [variation], from the pick-list or typed; both are blank when not given.
     * One from another app is [imported]; [event] is then the same for the parts of one bottle of two milks, and null
     * for one brought in before the app kept that.
     */
    data class Bottle(
        override val at: LocalDateTime,
        override val by: String,
        val millilitres: Int,
        val milk: Milk,
        val note: String = "",
        override val id: String = newId(),
        override val changedBy: String? = null,
        val brand: String = "",
        val variation: String = "",
        val imported: Boolean = false,
        val event: String? = null,
    ) : Entry {
        override val category = Category.FEED
        override val title get() = if (millilitres > 0) "Bottle · $millilitres ml" else "Bottle · amount not recorded"
        override val detail get() = withNote(if (formula.isBlank()) milk.label else "${milk.label} · $formula", note)

        private val formula get() = listOf(brand, variation).filter { it.isNotBlank() }.joinToString(" ")
    }

    /**
     * A breastfeed of [minutes] on one [side]. While it is being timed [minutes] is null; a timed side keeps
     * the moment the timer [ended] it, which a breastfeed logged by hand does not have. One brought in without
     * a length has 0 minutes and no end, and is [imported].
     */
    data class Breastfeed(
        override val at: LocalDateTime,
        override val by: String,
        val side: Side,
        val minutes: Int?,
        override val id: String = newId(),
        override val changedBy: String? = null,
        val ended: LocalDateTime? = null,
        val imported: Boolean = false,
    ) : Entry {
        override val category = Category.FEED
        override val title get() = "Breastfeed · ${side.label}"
        override val detail
            get() =
                when {
                    minutes == null -> "in progress"
                    minutes == 0 && ended == null -> "length not recorded"
                    else -> "$minutes min"
                }

        /** Whether this side is being timed now. */
        val running get() = minutes == null
    }

    /**
     * A solid food. How much was eaten is optional: a rough [size], and [grams] if it was weighed. The food
     * is blank when an import did not name one. [marks] say how some of its foods went down.
     */
    data class Solids(
        override val at: LocalDateTime,
        override val by: String,
        val food: String,
        val grams: Int? = null,
        override val id: String = newId(),
        override val changedBy: String? = null,
        val size: Portion? = null,
        val marks: List<FoodMark> = emptyList(),
    ) : Entry {
        override val category = Category.FEED
        override val title get() = "Solids"
        override val detail
            get() =
                listOfNotNull(food.ifBlank { "food not recorded" }, size?.label, grams?.let { "$it g" }, reactionText)
                    .joinToString(" · ")

        // Names the foods, unless the meal was that one food.
        private val reactionText: String?
            get() {
                val foods = marks.filter { it.reaction != null }.joinToString(", ") { it.food }
                return when (foods) {
                    "" -> null
                    food -> "had a reaction"
                    else -> "had a reaction ($foods)"
                }
            }
    }

    /** A nappy change. A dirty one may say what it looked like: its [texture] and [colour]. */
    data class Nappy(
        override val at: LocalDateTime,
        override val by: String,
        val kind: NappyKind,
        val rash: Boolean,
        val note: String = "",
        override val id: String = newId(),
        override val changedBy: String? = null,
        val texture: Texture? = null,
        val colour: Colour? = null,
    ) : Entry {
        override val category = Category.NAPPY
        override val title get() = "Nappy · ${kind.label}"
        override val detail get() = withNote(listOfNotNull(look, rashText).joinToString(" · "), note)

        private val rashText get() = if (rash) "Rash" else "No rash"

        private val look
            get() =
                listOfNotNull(texture?.label, colour?.label)
                    .joinToString(", ")
                    .replaceFirstChar { it.uppercase() }
                    .ifEmpty { null }
    }

    /**
     * A dose of the medicine [name]: [amount] (as typed, see [parseAmount]) of [unit]. The amount is blank
     * when an import had no dose.
     */
    data class Medicine(
        override val at: LocalDateTime,
        override val by: String,
        val name: String,
        val amount: String,
        val unit: DoseUnit,
        override val id: String = newId(),
        override val changedBy: String? = null,
    ) : Entry {
        override val category = Category.HEALTH
        override val title get() = "Medicine · $name"
        override val detail get() = if (amount.isBlank()) "dose not recorded" else doseText(amount, unit)
        override val brief get() = "$name $detail"
    }

    /** A temperature reading in tenths of a degree Celsius (37.8 °C is 378), so it always shows one decimal. */
    data class Temperature(
        override val at: LocalDateTime,
        override val by: String,
        val tenths: Int,
        override val id: String = newId(),
        override val changedBy: String? = null,
    ) : Entry {
        override val category = Category.HEALTH
        override val title get() = "Temperature"
        override val detail get() = "${temperatureText(tenths)} °C"
    }

    /** A vaccine, by the [name] the parent typed, given at [at]. */
    data class Vaccine(
        override val at: LocalDateTime,
        override val by: String,
        val name: String,
        override val id: String = newId(),
        override val changedBy: String? = null,
    ) : Entry {
        override val category = Category.HEALTH
        override val title get() = "Vaccine"
        override val detail get() = name
    }

    /** A cream put on the baby, by its [name] only: guests see it, so it never says what it is for. */
    data class Cream(
        override val at: LocalDateTime,
        override val by: String,
        val name: String,
        override val id: String = newId(),
        override val changedBy: String? = null,
    ) : Entry {
        override val category = Category.HEALTH
        override val title get() = "Cream"
        override val detail get() = name
    }

    /**
     * Measurements taken together: weight in [grams], length or height and head size in millimetres. Any
     * of them may be missing, but not all.
     */
    data class Growth(
        override val at: LocalDateTime,
        override val by: String,
        val grams: Int? = null,
        val lengthMm: Int? = null,
        val headMm: Int? = null,
        override val id: String = newId(),
        override val changedBy: String? = null,
    ) : Entry {
        init {
            require(grams != null || lengthMm != null || headMm != null) { "nothing measured" }
        }

        override val category = Category.HEALTH
        override val title get() = "Growth"
        override val detail get() = growthText { it.of(this) }.orEmpty()
    }
}

/** How a record from an import says where it came from. */
internal const val BROUGHT_IN = "Brought in from another app"

/** This nappy with the look picked on the form, which only a dirty one keeps. */
fun Entry.Nappy.looking(
    texture: Texture?,
    colour: Colour?,
): Entry.Nappy = copy(texture = texture.takeIf { kind.isDirty }, colour = colour.takeIf { kind.isDirty })

/** Whether the signed-in member can change or delete this entry: a [guest] only what they logged. */
fun Entry.changeableBy(guest: Boolean): Boolean = !guest || by == YOU

/** Who logged this entry and, once someone else has changed it, who changed it last: "Logged by Sam". */
fun Entry.authorLines(): List<String> {
    val other = changedBy?.takeIf { it != by }
    val from = if (by == ANOTHER_APP) BROUGHT_IN else "Logged by $by"
    return listOfNotNull(from, other?.let { "Last changed by $it" })
}

/** This entry as changed by [by]: the same id, author and time, with [Entry.changedBy] set. */
fun Entry.changed(by: String): Entry =
    when (this) {
        is Entry.Bottle -> copy(changedBy = by)
        is Entry.Breastfeed -> copy(changedBy = by)
        is Entry.Solids -> copy(changedBy = by)
        is Entry.Nappy -> copy(changedBy = by)
        is Entry.Medicine -> copy(changedBy = by)
        is Entry.Temperature -> copy(changedBy = by)
        is Entry.Vaccine -> copy(changedBy = by)
        is Entry.Growth -> copy(changedBy = by)
        is Entry.Cream -> copy(changedBy = by)
    }

private fun withNote(
    detail: String,
    note: String,
) = if (note.isBlank()) detail else "$detail · ${note.trim()}"
