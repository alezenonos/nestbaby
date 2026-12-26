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
 * @property kinds for a formula variation, the ids of the [FoodCatalogue.formulaTypes] it is, such as
 *   goat's milk or anti-reflux; empty when it is none of them in particular.
 */
data class FoodOption(
    val id: String,
    val name: String,
    val aliases: List<String> = emptyList(),
    val kinds: Set<String> = emptySet(),
) {
    /** Every name it is found by, its own first. */
    val names: List<String> get() = listOf(name) + aliases
}

/**
 * A formula brand and the variations of it sold in shops, such as its goat's milk or comfort line.
 * Stage numbers are not variations. A brand with no variations listed is offered on its own and the
 * parent types the variation.
 */
data class FormulaBrand(
    val option: FoodOption,
    val variations: List<FoodOption> = emptyList(),
)

/** The groups solid foods are shown in, in display order. */
enum class FoodGroup(
    val label: String,
) {
    VEGETABLES("Vegetables"),
    FRUIT("Fruit"),
    CEREALS_BREAD_AND_PASTA("Cereals, bread and pasta"),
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
            FoodOption("organic_formula", "Organic", listOf("bio")),
            FoodOption("hungry_baby", "Hungry baby", listOf("extra hungry")),
            FoodOption("constipation", "Constipation relief", listOf("CR", "IT")),
            FoodOption("premature", "Premature", listOf("preterm", "post discharge")),
        )

    /**
     * Formula brands and their variations as sold in Cyprus, Greece, the UK, Ireland and the rest of Europe, from
     * pharmacy and supermarket listings read in December 2026. Anything else is typed in. Built on each
     * read (a few dozen small objects), so the code that builds it is checked by the mutation tests too.
     */
    val formulaBrands: List<FormulaBrand>
        get() =
            listOf(
                brand(
                    "brand_almiron",
                    "Almiron",
                    plain("Standard", "Pronutra", "Profutura") +
                        listOf(COMFORT, ANTI_REFLUX, LACTOSE_FREE, PEPTI) +
                        listOf("Prosyneo HA" to HA, "Nutriprem" to PREMATURE),
                ),
                brand(
                    "brand_aptamil",
                    "Aptamil",
                    plain("Standard", "Advanced", "Profutura") +
                        listOf(COMFORT, ANTI_REFLUX, LACTOSE_FREE, PEPTI, "Hungry" to HUNGRY) +
                        plain("Pronutra", "Care") +
                        listOf("HA" to HA),
                    aliases = listOf("Milupa"),
                ),
                brand(
                    "brand_babybio",
                    "Babybio",
                    listOf("Optima" to ORGANIC, "Caprea goat" to ORGANIC + GOAT),
                ),
                brand("brand_beba", "BEBA", emptyList(), aliases = listOf("Nestlé")),
                brand("brand_bebivita", "Bebivita", emptyList()),
                brand("brand_blemil", "Blemil", plain("Optimum")),
                brand("brand_bonya", "Bonya", plain("Standard")),
                brand("brand_buona", "Buona", plain("BBmilk")),
                brand("brand_capricare", "Capricare", listOf("Goat" to GOAT)),
                brand(
                    "brand_cow_and_gate",
                    "Cow & Gate",
                    plain("Standard") + listOf(COMFORT, ANTI_REFLUX, "Hungrier babies" to HUNGRY),
                ),
                brand(
                    "brand_frezylac",
                    "Frezylac",
                    plain("Silver") +
                        listOf("Gold" to ORGANIC, "Platinum" to ORGANIC + GOAT, "AR" to REFLUX, "AC Plus" to COLIC),
                ),
                brand(
                    "brand_frisolac",
                    "Frisolac",
                    plain("Standard") +
                        listOf(
                            COMFORT,
                            "AR" to REFLUX,
                            "AC" to COLIC + HA,
                            "HA" to HA,
                            LACTOSE_FREE,
                            "Post Discharge" to PREMATURE,
                            "Premature" to PREMATURE,
                        ),
                    aliases = listOf("NouNou", "Νουνού", "Frisomel", "Frisogrow"),
                ),
                brand(
                    "brand_hero_baby",
                    "Hero Baby",
                    plain("Standard", "Nutrasense") + listOf("Nutrasense Comfort+" to COLIC),
                ),
                brand(
                    "brand_hipp",
                    "HiPP",
                    listOf("Bio Combiotic" to ORGANIC, "HA Combiotic" to HA, COMFORT, ANTI_REFLUX, "Goat" to GOAT),
                ),
                brand(
                    "brand_holle",
                    "Holle",
                    listOf("Bio" to ORGANIC, "Bio A2" to ORGANIC, "Bio Goat" to ORGANIC + GOAT),
                ),
                brand(
                    "brand_humana",
                    "Humana",
                    plain("Standard", "Optimum", "Platinum") + listOf("AR Expert" to REFLUX, "AC Expert" to COLIC),
                ),
                brand("brand_kabrita", "Kabrita", listOf("Goat" to GOAT)),
                brand(
                    "brand_kendamil",
                    "Kendamil",
                    plain("Classic") + listOf("Organic" to ORGANIC, "Goat" to GOAT, COMFORT),
                ),
                brand("brand_korres", "Korres", listOf("Bio" to ORGANIC)),
                brand("brand_lebenswert", "Lebenswert", listOf("Bio" to ORGANIC)),
                brand("brand_lupilu", "Lupilu", plain("Standard"), aliases = listOf("Lidl")),
                brand("brand_mamia", "Mamia", plain("Standard"), aliases = listOf("Aldi")),
                brand("brand_milumil", "Milumil", plain("Standard")),
                brand("brand_nactalia", "Nactalia", plain("Gold")),
                brand(
                    "brand_nan",
                    "NAN",
                    plain("Optipro", "Supreme Pro") +
                        listOf(
                            "Expert Pro HA" to HA,
                            "Expert Pro Sensitive" to NONE,
                            "Expert Pro Lactose Free" to NO_LACTOSE,
                            "Expert Pro Comfort" to COLIC,
                            "AR" to REFLUX,
                            "CR" to CONSTIPATION,
                            "Bio+" to ORGANIC,
                        ),
                    aliases = listOf("Nestlé"),
                ),
                brand("brand_nannycare", "NANNYcare", listOf("Goat" to GOAT)),
                brand(
                    "brand_novalac",
                    "Novalac",
                    plain("Standard", "Premium") +
                        listOf(
                            "AC" to COLIC,
                            "AR" to REFLUX,
                            "AR Digest" to REFLUX,
                            "IT" to CONSTIPATION,
                            "AD" to NONE,
                            "Allernova AR+" to HA + REFLUX,
                        ),
                ),
                brand("brand_rontamil", "Rontamil", plain("Complete") + listOf("AR Complete" to REFLUX)),
                brand("brand_s26", "S-26", plain("Gold", "Progress Gold"), aliases = listOf("Wyeth")),
                brand(
                    "brand_sanilac",
                    "Sanilac",
                    plain("Standard") + listOf("AC" to COLIC, "AR" to REFLUX, "HA" to HA),
                ),
                brand("brand_similac", "Similac", emptyList()),
                brand(
                    "brand_sma",
                    "SMA",
                    plain("Standard", "Little Steps", "Advanced", "Pro") +
                        listOf(COMFORT, ANTI_REFLUX, LACTOSE_FREE, "Extra Hungry" to HUNGRY),
                ),
                brand("brand_topfer", "Töpfer", listOf("Bio" to ORGANIC)),
            )

    /** The listed variations of the brand called [brand], ignoring case and accents; empty when it has none. */
    fun variationsOf(brand: String): List<FoodOption> {
        val name = brand.foldForSearch()
        return formulaBrands.firstOrNull { it.option.name.foldForSearch() == name }?.variations.orEmpty()
    }

    /** Solid foods by group, in [FoodGroup] order. */
    val solids: Map<FoodGroup, List<FoodOption>> =
        linkedMapOf(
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
                    FoodOption("asparagus", "Asparagus", listOf("sparangia", "σπαράγγια")),
                    FoodOption("aubergine", "Aubergine", listOf("eggplant", "melitzana", "μελιτζάνα")),
                    FoodOption("beetroot", "Beetroot", listOf("beets", "pantzari", "παντζάρι")),
                    FoodOption("butternut_squash", "Butternut squash"),
                    FoodOption("cabbage", "Cabbage", listOf("lachano", "λάχανο")),
                    FoodOption("cauliflower", "Cauliflower", listOf("kounoupidi", "κουνουπίδι")),
                    FoodOption("celery", "Celery", listOf("selino", "σέλινο")),
                    FoodOption("cucumber", "Cucumber", listOf("angouri", "αγγούρι")),
                    FoodOption("kale", "Kale"),
                    FoodOption("leek", "Leek", listOf("praso", "πράσο")),
                    FoodOption("okra", "Okra", listOf("bamies", "μπάμιες")),
                    FoodOption("parsnip", "Parsnip", listOf("pastinaki", "παστινάκι")),
                    FoodOption("peas", "Peas", listOf("arakas", "αρακάς")),
                    FoodOption("pepper", "Pepper", listOf("capsicum", "piperia", "πιπεριά")),
                    FoodOption("spinach", "Spinach", listOf("spanaki", "σπανάκι")),
                    FoodOption("swede", "Swede", listOf("rutabaga")),
                    FoodOption("sweetcorn", "Sweetcorn", listOf("corn", "kalampoki", "καλαμπόκι")),
                    FoodOption("tomato", "Tomato", listOf("ntomata", "ντομάτα")),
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
                    FoodOption("blueberries", "Blueberries", listOf("blueberry", "μύρτιλα")),
                    FoodOption("cherries", "Cherries", listOf("cherry", "kerasia", "κεράσια")),
                    FoodOption("dates", "Dates", listOf("chourmades", "χουρμάδες")),
                    FoodOption("grapes", "Grapes", listOf("stafylia", "σταφύλια")),
                    FoodOption("kiwi", "Kiwi", listOf("kiwi fruit", "ακτινίδιο")),
                    FoodOption("mandarin", "Mandarin", listOf("clementine", "tangerine", "satsuma", "μανταρίνι")),
                    FoodOption("mango", "Mango", listOf("μάνγκο")),
                    FoodOption("nectarine", "Nectarine", listOf("nektarini", "νεκταρίνι")),
                    FoodOption("orange", "Orange", listOf("portokali", "πορτοκάλι")),
                    FoodOption("papaya", "Papaya", listOf("παπάγια")),
                    FoodOption("pineapple", "Pineapple", listOf("ananas", "ανανάς")),
                    FoodOption("plum", "Plum", listOf("damaskino", "δαμάσκηνο")),
                    FoodOption("pomegranate", "Pomegranate", listOf("rodi", "ρόδι")),
                    FoodOption("prunes", "Prunes", listOf("dried plums", "αποξηραμένα δαμάσκηνα")),
                    FoodOption("raspberries", "Raspberries", listOf("raspberry", "σμέουρα")),
                    FoodOption("strawberries", "Strawberries", listOf("strawberry", "fraoules", "φράουλες")),
                ),
            FoodGroup.CEREALS_BREAD_AND_PASTA to
                listOf(
                    FoodOption(
                        "baby_rice_cereal",
                        "Baby rice cereal",
                        listOf("rice cream", "krema ryzioy", "κρέμα ρυζιού"),
                    ),
                    FoodOption("milk_cereal", "Milk cereal (farine)", listOf("farine lactee", "φαρίν λακτέ")),
                    FoodOption("frutokrema", "Fruit cream with biscuit (frutokrema)", listOf("φρουτόκρεμα")),
                    FoodOption("bread", "Bread", listOf("psomi", "ψωμί")),
                    FoodOption("breadsticks", "Breadsticks", listOf("kritsinia", "κριτσίνια")),
                    FoodOption("chapatti", "Chapatti", listOf("chapati")),
                    FoodOption("couscous", "Couscous", listOf("κουσκούς")),
                    FoodOption("noodles", "Noodles"),
                    FoodOption("pancakes", "Pancakes", listOf("τηγανίτες")),
                    FoodOption("pasta", "Pasta", listOf("makaronia", "μακαρόνια")),
                    FoodOption("pitta_bread", "Pitta bread", listOf("pita", "πίτα")),
                    FoodOption("porridge_oats", "Porridge oats", listOf("oatmeal", "vromi", "βρώμη")),
                    FoodOption("quinoa", "Quinoa", listOf("κινόα")),
                    FoodOption("rice", "Rice", listOf("ryzi", "ρύζι")),
                    FoodOption("rice_cakes", "Rice cakes", listOf("ρυζογκοφρέτες")),
                    FoodOption("rusks", "Rusks", listOf("paximadia", "παξιμάδια")),
                    FoodOption("semolina", "Semolina", listOf("simigdali", "σιμιγδάλι")),
                    FoodOption("toast", "Toast"),
                    FoodOption("wheat_biscuits", "Wheat biscuits"),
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
                    FoodOption("fish_soup", "Fish soup", listOf("psarosoupa", "kakavia", "ψαρόσουπα")),
                    FoodOption("koupepia", "Koupepia", listOf("dolmades", "stuffed vine leaves", "κουπέπια")),
                    FoodOption("macaroni_cheese", "Macaroni cheese", listOf("mac and cheese")),
                    FoodOption("mashed_potato", "Mashed potato", listOf("poures", "πουρές")),
                    FoodOption("keftedes", "Meatballs (keftedes)", listOf("κεφτέδες")),
                    FoodOption("moussaka", "Moussaka", listOf("μουσακάς")),
                    FoodOption("omelette", "Omelette", listOf("omelet", "ομελέτα")),
                    FoodOption("pastitsio", "Pastitsio", listOf("makaronia tou fournou", "παστίτσιο")),
                    FoodOption("rizogalo", "Rice pudding (rizogalo)", listOf("ρυζόγαλο")),
                    FoodOption("risotto", "Risotto", listOf("ριζότο")),
                    FoodOption("spaghetti_bolognese", "Spaghetti bolognese", listOf("μακαρόνια με κιμά")),
                    FoodOption("spanakorizo", "Spinach rice (spanakorizo)", listOf("σπανακόρυζο")),
                    FoodOption("gemista", "Stuffed vegetables (gemista)", listOf("γεμιστά")),
                    FoodOption("tomato_soup", "Tomato soup", listOf("ντοματόσουπα")),
                    FoodOption("youvarlakia", "Youvarlakia", listOf("giouvarlakia", "γιουβαρλάκια")),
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
                    FoodOption("strained_yoghurt", "Strained yoghurt", listOf("Greek yoghurt", "giaourti", "γιαούρτι")),
                    FoodOption("almond_butter", "Almond butter", listOf("αμυγδαλοβούτυρο")),
                    FoodOption("beans", "Beans", listOf("baked beans", "fasolia", "φασόλια")),
                    FoodOption("cheddar", "Cheddar cheese"),
                    FoodOption("cottage_cheese", "Cottage cheese"),
                    FoodOption("halloumi", "Halloumi", listOf("χαλλούμι")),
                    FoodOption("kefir", "Kefir", listOf("κεφίρ")),
                    FoodOption("peanut_butter", "Peanut butter", listOf("φυστικοβούτυρο")),
                    FoodOption("pork", "Pork", listOf("choirino", "χοιρινό")),
                    FoodOption("prawns", "Prawns", listOf("shrimp", "garides", "γαρίδες")),
                    FoodOption("salmon", "Salmon", listOf("solomos", "σολομός")),
                    FoodOption("sardines", "Sardines", listOf("sardeles", "σαρδέλες")),
                    FoodOption("tofu", "Tofu"),
                    FoodOption("tuna", "Tuna", listOf("tonos", "τόνος")),
                    FoodOption("turkey", "Turkey", listOf("galopoula", "γαλοπούλα")),
                    FoodOption("yoghurt", "Yoghurt", listOf("yogurt", "giaourti", "γιαούρτι")),
                ),
        )
}

/** The options whose name or aliases match [query], as [findNames] finds them. A blank query returns every option. */
fun List<FoodOption>.search(query: String): List<FoodOption> = findNames(query, emptyList(), this) { it.names }

// The formula kinds a variation can carry, as ids of FoodCatalogue.formulaTypes.
private val NONE = emptySet<String>()
private val GOAT = setOf("goats_milk_formula")
private val ORGANIC = setOf("organic_formula")
private val HA = setOf("hypoallergenic")
private val HUNGRY = setOf("hungry_baby")
private val CONSTIPATION = setOf("constipation")
private val PREMATURE = setOf("premature")
private val COLIC = setOf("comfort_formula")
private val REFLUX = setOf("anti_reflux")
private val NO_LACTOSE = setOf("lactose_free")

// Variations many brands sell under the same name.
private val COMFORT = "Comfort" to COLIC
private val ANTI_REFLUX = "Anti-reflux" to REFLUX
private val LACTOSE_FREE = "Lactose-free" to NO_LACTOSE
private val PEPTI = "Pepti" to HA

/** Variations that are none of the formula kinds in particular. */
private fun plain(vararg names: String): List<Pair<String, Set<String>>> = names.map { it to NONE }

/**
 * A brand and its [variations], each a name with its formula kinds. A variation's id is the brand id
 * without its `brand_` prefix, then the name in lower snake case, so it stays the same once released.
 */
private fun brand(
    id: String,
    name: String,
    variations: List<Pair<String, Set<String>>>,
    aliases: List<String> = emptyList(),
): FormulaBrand {
    val stem = id.removePrefix("brand_")
    return FormulaBrand(
        FoodOption(id, name, aliases),
        variations.map { (label, kinds) -> FoodOption("${stem}_${label.toSnake()}", label, kinds = kinds) },
    )
}

private fun String.toSnake(): String =
    foldForSearch()
        .replace("+", " plus")
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')

private val combiningMarks = Regex("\\p{Mn}+")

/** Folds case and accents, and Greek final sigma (ς) to σ, so a search matches however it was typed. */
internal fun String.foldForSearch(): String =
    Normalizer
        .normalize(trim().lowercase(), Normalizer.Form.NFD)
        .replace(combiningMarks, "")
        .replace('ς', 'σ')
