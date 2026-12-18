package com.alezenonos.nestbaby.feeding

import java.text.Normalizer

/**
 * One choice in a feeding pick-list.
 *
 * @property id stable key stored with an entry; never renamed once released, so saved entries keep
 *   pointing at the same option.
 * @property name the English label shown to the parent.
 * @property aliases other names the option is found by, such as the Greek name in Greek or Latin
 *   letters, or the American English name.
 */
data class FoodOption(
    val id: String,
    val name: String,
    val aliases: List<String> = emptyList(),
)

/** The groups solid foods are shown in, in display order. */
enum class FoodGroup(
    val label: String,
) {
    FIRST_FOODS("First foods"),
    VEGETABLES("Vegetables"),
    FRUIT("Fruit"),
    SOUPS_AND_DISHES("Soups and dishes"),
    PROTEIN_AND_DAIRY("Protein and dairy"),
}

/**
 * The built-in pick-lists for bottle feeds and solids: common options in the EU and the UK, with
 * Cypriot and Greek baby foods well covered. It ships with the app so it works offline. It holds
 * food names only and gives no age or allergy advice.
 */
object FoodCatalogue {
    /** What a bottle held. */
    val milks: List<FoodOption> =
        listOf(
            FoodOption("expressed_breast_milk", "Expressed breast milk", listOf("EBM", "pumped milk")),
            FoodOption("formula", "Formula", listOf("milk powder", "infant milk")),
            FoodOption("cows_milk", "Cow's milk", listOf("whole milk")),
        )

    /** Kinds of formula, independent of brand. */
    val formulaTypes: List<FoodOption> =
        listOf(
            FoodOption("first_infant_milk", "First infant milk", listOf("stage 1", "newborn")),
            FoodOption("follow_on_milk", "Follow-on milk", listOf("stage 2")),
            FoodOption("growing_up_milk", "Growing-up milk", listOf("stage 3", "toddler milk")),
            FoodOption("comfort_formula", "Comfort", listOf("colic")),
            FoodOption("anti_reflux", "Anti-reflux", listOf("AR", "thickened")),
            FoodOption("lactose_free", "Lactose-free", listOf("LF")),
            FoodOption("hypoallergenic", "Hypoallergenic", listOf("HA", "hydrolysed", "pepti")),
            FoodOption("goats_milk_formula", "Goat's milk", listOf("goat")),
            FoodOption("soya_formula", "Soya", listOf("soy")),
        )

    /** Formula brands commonly sold in Cyprus, Greece and the UK. Anything else is typed in. */
    val formulaBrands: List<FoodOption> =
        listOf(
            FoodOption("brand_almiron", "Almiron"),
            FoodOption("brand_aptamil", "Aptamil"),
            FoodOption("brand_cow_and_gate", "Cow & Gate"),
            FoodOption("brand_frezylac", "Frezylac"),
            FoodOption("brand_hipp", "HiPP"),
            FoodOption("brand_holle", "Holle"),
            FoodOption("brand_humana", "Humana"),
            FoodOption("brand_kabrita", "Kabrita"),
            FoodOption("brand_kendamil", "Kendamil"),
            FoodOption("brand_nan", "NAN"),
            FoodOption("brand_novalac", "Novalac"),
            FoodOption("brand_similac", "Similac"),
            FoodOption("brand_sma", "SMA"),
        )

    /** Solid foods by group, in [FoodGroup] order. */
    val solids: Map<FoodGroup, List<FoodOption>> =
        linkedMapOf(
            FoodGroup.FIRST_FOODS to
                listOf(
                    FoodOption(
                        "baby_rice_cereal",
                        "Baby rice cereal",
                        listOf("rice cream", "krema ryzioy", "κρέμα ρυζιού"),
                    ),
                    FoodOption("milk_cereal", "Milk cereal (farine)", listOf("farine lactee", "φαρίν λακτέ")),
                    FoodOption("frutokrema", "Fruit cream with biscuit (frutokrema)", listOf("φρουτόκρεμα")),
                    FoodOption("strained_yoghurt", "Strained yoghurt", listOf("Greek yoghurt", "giaourti", "γιαούρτι")),
                ),
            FoodGroup.VEGETABLES to
                listOf(
                    FoodOption("courgette", "Courgette", listOf("zucchini", "kolokythaki", "κολοκυθάκι")),
                    FoodOption("carrot", "Carrot", listOf("karoto", "καρότο")),
                    FoodOption("potato", "Potato", listOf("patata", "πατάτα")),
                    FoodOption("sweet_potato", "Sweet potato", listOf("glykopatata", "γλυκοπατάτα")),
                    FoodOption("pumpkin", "Pumpkin", listOf("squash", "kolokytha", "κολοκύθα")),
                    FoodOption("kolokasi", "Taro (kolokasi)", listOf("colocasia", "κολοκάσι")),
                    FoodOption("green_beans", "Green beans", listOf("fasolakia", "φασολάκια")),
                    FoodOption("broccoli", "Broccoli", listOf("brokolo", "μπρόκολο")),
                    FoodOption("avocado", "Avocado", listOf("αβοκάντο")),
                ),
            FoodGroup.FRUIT to
                listOf(
                    FoodOption("banana", "Banana", listOf("μπανάνα")),
                    FoodOption("apple", "Apple", listOf("milo", "μήλο")),
                    FoodOption("pear", "Pear", listOf("achladi", "αχλάδι")),
                    FoodOption("peach", "Peach", listOf("rodakino", "ροδάκινο")),
                    FoodOption("apricot", "Apricot", listOf("verikoko", "βερίκοκο")),
                    FoodOption("orange_juice", "Orange juice", listOf("portokali", "πορτοκάλι")),
                    FoodOption("watermelon", "Watermelon", listOf("karpouzi", "καρπούζι")),
                    FoodOption("melon", "Melon", listOf("peponi", "πεπόνι")),
                    FoodOption("figs", "Figs", listOf("syka", "σύκα")),
                    FoodOption("carob_syrup", "Carob syrup", listOf("charoupomelo", "χαρουπόμελο")),
                ),
            FoodGroup.SOUPS_AND_DISHES to
                listOf(
                    FoodOption("vegetable_soup", "Vegetable soup", listOf("lachanosoupa", "λαχανόσουπα")),
                    FoodOption("chicken_soup", "Chicken soup", listOf("kotosoupa", "κοτόσουπα")),
                    FoodOption("trahanas", "Trahanas", listOf("trachanas", "τραχανάς")),
                    FoodOption("avgolemono", "Avgolemono", listOf("egg and lemon soup", "αυγολέμονο")),
                    FoodOption("fakes", "Lentils (fakes)", listOf("lentil soup", "φακές")),
                    FoodOption("fasolada", "Bean soup (fasolada)", listOf("φασολάδα")),
                    FoodOption("chickpeas", "Chickpeas", listOf("revithia", "ρεβίθια")),
                    FoodOption("kritharaki", "Orzo (kritharaki)", listOf("κριθαράκι")),
                    FoodOption("pourgouri", "Bulgur pilaf (pourgouri)", listOf("bulgur", "πουργούρι")),
                    FoodOption("fides_soup", "Vermicelli soup (fides)", listOf("φιδές")),
                ),
            FoodGroup.PROTEIN_AND_DAIRY to
                listOf(
                    FoodOption("chicken", "Chicken", listOf("kotopoulo", "κοτόπουλο")),
                    FoodOption("beef", "Beef", listOf("moschari", "μοσχάρι")),
                    FoodOption("lamb", "Lamb", listOf("arni", "αρνί")),
                    FoodOption("white_fish", "White fish", listOf("cod", "psari", "ψάρι")),
                    FoodOption("egg", "Egg", listOf("avgo", "αυγό")),
                    FoodOption("anari", "Anari cheese", listOf("αναρή")),
                    FoodOption("myzithra", "Myzithra cheese", listOf("mizithra", "μυζήθρα")),
                    FoodOption("feta", "Feta cheese", listOf("φέτα")),
                    FoodOption("hummus", "Hummus", listOf("houmous", "χούμους")),
                    FoodOption("tahini", "Tahini", listOf("tahinosalata", "ταχίνι")),
                ),
        )
}

/**
 * The options whose name or any alias contains [query], ignoring case, accents and surrounding
 * spaces, in their original order. A blank query returns every option.
 */
fun List<FoodOption>.search(query: String): List<FoodOption> {
    val needle = query.foldForSearch()
    if (needle.isEmpty()) return this
    return filter { option -> (listOf(option.name) + option.aliases).any { needle in it.foldForSearch() } }
}

private val combiningMarks = Regex("\\p{Mn}+")

private fun String.foldForSearch(): String =
    Normalizer
        .normalize(trim().lowercase(), Normalizer.Form.NFD)
        .replace(combiningMarks, "")
