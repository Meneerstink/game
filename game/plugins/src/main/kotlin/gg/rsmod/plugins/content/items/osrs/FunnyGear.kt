package gg.rsmod.plugins.content.items.osrs

import java.io.File

/**
 * GRAPPIG-2912 (owner 2026-12-29: "importeer 50 hilarische dingen jij mag zelf kiezen waaronder zoiezo de clown outfit"): fifty funny OSRS items to wear.
 * Their OSRS sources (holiday events, clue rewards, random events) are not here, so Nigel sells them for Deadman Points, a costume at a time
 * (rule of 2026-12-20, [gg.rsmod.plugins.content.mechanics.deadman.NigelWares]). They give no bonuses that help in a fight, as in OSRS.
 * The local ids come from the import's own table, `data/cfg/funny_gear.tsv` (item, OSRS item, name).
 */
object FunnyGear {
    const val TABLE = "./data/cfg/funny_gear.tsv"

    /** Points for each piece of a costume. */
    const val PIECE_PRICE = 250

    class Piece(val item: Int, val osrs: Int, val name: String)

    enum class Costume(val named: String, vararg val osrs: Int) {
        CLOWN("Clown outfit", 22689, 22692, 22695, 22698, 22701),
        COW("Cow outfit", 11919, 12956, 12957, 12958, 12959),
        EVIL_CHICKEN("Evil chicken outfit", 20439, 20436, 20442, 20433),
        SNOW_IMP("Snow imp costume", 21847, 21849, 21851, 21853, 21855, 21857),
        SANDWICH_LADY("Sandwich lady outfit", 23312, 23315, 23318),
        BUNNY("Bunnyman outfit", 23448, 13663, 13664, 13665, 13182),
        BANANA("Banana hat and cape", 25840, 25502),
        CURSED_BANANA("Cursed banana", 25500),
        BEACH_GLOVES("Beach boxing gloves", 11705),
        BEACH_GLOVES_2("Beach boxing gloves (other colour)", 11706),
        PROPELLER_HAT("Propeller hat", 25606),
        HEADLESS_HEAD("Headless head", 24975),
        CAKE_HAT("Cake hat", 27804),
        SNOWGLOBE_HELMET("Snowglobe helmet", 28788),
        SAUCEPAN("Saucepan", 26254),
        GIANT_BOULDER("Giant boulder", 25314),
        GIANT_PRESENT("Giant present", 20836),
        SKIS("Skis", 26649),
        STALE_BAGUETTE("Stale baguette", 20590),
        EASTDOOR("Gregg's eastdoor", 25604),
        CARROT_SWORD("Carrot sword", 24537),
        MOLE_SLIPPERS("Mole slippers", 23285),
        FROG_SLIPPERS("Frog slippers", 23288),
        JESTER_CAPE("Jester cape", 23297),
        CABBAGE_CAPE("Cabbage cape", 13679),
        SHOULDER_PARROT("Shoulder parrot", 23300),
        ANTI_PANTIES("Anti-panties", 13288),
        ;

        val price: Int get() = osrs.size * PIECE_PRICE

        /** The items as this server knows them; empty when the import is missing, and then it is not for sale. */
        val items: List<Int> get() = osrs.map { id(it) ?: return emptyList() }
    }

    fun parse(lines: List<String>): List<Piece> =
        lines.filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }.map { Piece(it[0].trim().toInt(), it[1].trim().toInt(), it[2].trim()) }

    val ALL: List<Piece> by lazy { listOf(TABLE, "../../$TABLE").map(::File).firstOrNull { it.isFile }?.let { parse(it.readLines()) }.orEmpty() }
    private val byOsrs: Map<Int, Int> by lazy { ALL.associate { it.osrs to it.item } }
    private val sequences: Map<Int, Int> by lazy {
        listOf(SEQUENCES, "../../$SEQUENCES").map(::File).firstOrNull { it.isFile }?.readLines().orEmpty()
            .filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }.associate { it[0].trim().toInt() to it[1].trim().toInt() }
    }

    /** OSRS sequence, local sequence: the attacks and blocks of the skis, the carrot sword and the cursed banana. */
    const val SEQUENCES = "./data/cfg/funny_gear_seqs.tsv"

    fun id(osrs: Int): Int? = byOsrs[osrs]

    fun ids(vararg osrs: Int): List<Int> = osrs.toList().mapNotNull { byOsrs[it] }

    fun seq(osrs: Int): Int = sequences[osrs] ?: -1

    val FOR_SALE: List<Costume> by lazy { Costume.values().filter { it.items.isNotEmpty() } }
}
