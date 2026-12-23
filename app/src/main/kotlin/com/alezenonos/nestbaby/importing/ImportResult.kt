package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.logbook.LogContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import com.alezenonos.nestbaby.logbook.Milk as LoggedMilk

/**
 * What an import read from another app's export, before anything is saved.
 *
 * @property child the baby profile, if the export has one.
 * @property entries tracked events that map to nestbaby's first-release entry types.
 * @property memories free-form memories.
 * @property setAside rows of kinds nestbaby does not track yet, kept whole so they can be imported
 *   once it does.
 * @property skipped rows that could not be read, with the reason.
 * @property babies how many babies the rows belong to, as far as they say.
 */
data class ImportResult(
    val child: ImportedChild?,
    val entries: List<ImportedEntry>,
    val memories: List<ImportedMemory>,
    val setAside: List<SetAsideRow>,
    val skipped: List<SkippedRow>,
    override val babies: Int = 1,
) : ImportFile {
    override val baby: String? get() = child?.name
    override val photos: Int get() = matchPhotos(emptySet()).missing.size

    // The other app's row ids are never this app's record ids, so what is known here changes nothing.
    override fun rows(
        context: LogContext,
        importId: String,
        unsaidMilk: LoggedMilk?,
        known: Set<String>,
    ): ImportedRows = toRows(context, importId, unsaidMilk)

    /**
     * Compares the photos the imported entries and memories refer to with the file names the parent
     * saved out of the other app.
     */
    fun matchPhotos(available: Set<String>): PhotoMatch {
        val wanted = (entries.mapNotNull { it.photo } + memories.mapNotNull { it.photo }).toSet()
        return PhotoMatch(found = wanted intersect available, missing = wanted - available)
    }
}

/** Photos referred to by an import, split by whether a file with that name was supplied. */
data class PhotoMatch(
    val found: Set<String>,
    val missing: Set<String>,
)

/** The baby profile from an export. [sex] is kept as the export wrote it. */
data class ImportedChild(
    val name: String,
    val birthDate: LocalDate?,
    val sex: String?,
)

/**
 * One tracked event.
 *
 * @property sourceId the other app's identifier for the row; importing the same row twice yields the
 *   same id, so a repeated import can be recognised.
 * @property photo the file name of the photo the other app attached, if any.
 */
data class ImportedEntry(
    val sourceId: String,
    val occurredAt: Instant,
    val timeZone: ZoneId,
    val author: String,
    val note: String?,
    val photo: String?,
    val details: EntryDetails,
)

/** A free-form memory, dated by the day it happened where it happened. */
data class ImportedMemory(
    val sourceId: String,
    val title: String,
    val occurredOn: LocalDate,
    val author: String,
    val note: String?,
    val photo: String?,
)

/** A row kept whole because nestbaby does not track its [type] yet. */
data class SetAsideRow(
    val sourceId: String,
    val type: String,
    val fields: Map<String, String>,
)

/** A row that was not imported, and why. */
data class SkippedRow(
    val sourceId: String,
    val reason: String,
)

/** The fields that belong to one entry type, in the units the export uses: ml, °C, kg and cm. */
sealed interface EntryDetails

data class Bottle(
    val portions: List<MilkPortion>,
    val formulaName: String?,
) : EntryDetails

/** Milk given in one bottle; [ml] is absent when the amount was not recorded. */
data class MilkPortion(
    val milk: Milk,
    val ml: Double?,
)

enum class Milk { BREAST_MILK, FORMULA, UNSPECIFIED }

data class Breastfeed(
    val firstSide: Side?,
    val lastSide: Side?,
    val leftSeconds: Long,
    val rightSeconds: Long,
) : EntryDetails

enum class Side { LEFT, RIGHT }

data class Solids(
    val foods: List<String>,
    val meal: Meal?,
) : EntryDetails

enum class Meal { BREAKFAST, LUNCH, DINNER, SNACK }

data class Nappy(
    val kind: NappyKind,
    val blowout: Boolean,
    val colour: String?,
    val texture: String?,
) : EntryDetails

enum class NappyKind { WET, DIRTY, BOTH, DRY }

data class Medicine(
    val doses: List<Dose>,
) : EntryDetails

/** One medicine given; [amount] and [unit] are absent when no dose was recorded. */
data class Dose(
    val name: String,
    val amount: Double?,
    val unit: String?,
)

data class Temperature(
    val celsius: Double,
) : EntryDetails

/** Measurements taken together; at least one is there. */
data class Growth(
    val kilograms: Double?,
    val lengthCm: Double?,
    val headCm: Double?,
) : EntryDetails

data class Vaccine(
    val names: List<String>,
) : EntryDetails
