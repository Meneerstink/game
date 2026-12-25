package gg.rsmod.plugins.content.areas.kourend

/** DONOR-2312-KOUREND-MONSTERS: local ids of the items this area brought in (OsrsItemImportTool batch 'kourend-items'); noted = id + 1. */
/** A file of `data/cfg`: next to the server, or - in a test, which runs from another folder - under `rsps.data`. */
fun kourendData(path: String): java.io.File =
    java.io.File("./data/cfg/$path").takeIf { it.exists() } ?: java.io.File(gg.rsmod.game.RspsPaths.DATA, "cfg/$path")

object KourendItems {
    /** OSRS-GEBIED-WERKING-2412, item batch 'kourend-skilling': what the lovakite rocks and furnace, redwoods and junipers give. */
    const val LOVAKITE_ORE = 26361
    const val LOVAKITE_BAR = 26362
    const val REDWOOD_LOGS = 26363
    const val JUNIPER_LOGS = 26365

    /** LIJST-2412-RESTEN, item batch 'kourend-resten'. */
    const val XERICIAN_FABRIC = 26375 // OSRS 13383
    const val RAW_BOAR_MEAT = 26377 // 25833
    const val CURSED_AMULET_OF_MAGIC = 26379 // 29486
    const val LIZARDKICKER = 26381 // 25826
    const val XERICIAN_HAT = 26035 // 13385
    const val XERICIAN_TOP = 26036 // 13387
    const val XERICIAN_ROBE = 26037 // 13389

    const val WYRM_BONES = 26183 // OSRS 22780
    const val DRAKE_BONES = 26185 // 22783
    const val HYDRA_BONES = 26187 // 22786
    const val DRAKES_TOOTH = 26189 // 22960
    const val DRAKES_CLAW = 26191 // 22957
    const val HYDRAS_EYE = 26193 // 22973
    const val HYDRAS_FANG = 26194 // 22971
    const val HYDRAS_HEART = 26195 // 22969
    const val HYDRA_TAIL = 26196 // 22988
    const val HYDRAS_CLAW = 26198 // 22966
    const val ALCHEMICAL_HYDRA_HEADS = 26200 // 23077
    const val JAR_OF_CHEMICALS = 26201 // 23064
    const val DRAGONBONE_NECKLACE = 26203 // 22111
    const val BONECRUSHER_NECKLACE = 26205 // 22986
    const val DRAGON_HARPOON = 26206 // 21028
    const val DARK_TOTEM_BASE = 26208 // 19679
    const val DARK_TOTEM_MIDDLE = 26209 // 19681
    const val DARK_TOTEM_TOP = 26210 // 19683
    const val DARK_TOTEM = 26211 // 19685
    const val DARK_CLAW = 26212 // 21275
    const val JAR_OF_DARKNESS = 26213 // 19701
    const val SARACHNIS_CUDGEL = 26215 // 23528
    const val JAR_OF_EYES = 26217 // 23525
    const val GIANT_EGG_SAC_FULL = 26219 // 23517
    const val GIANT_EGG_SAC = 26221 // 23520
    const val GRUBBY_KEY = 26243 // 23499, batch 'kourend-grubby'
    const val ORANGE_EGG_SAC = 26245 // 25844
    const val BLUE_EGG_SAC = 26246 // 25846

    /** KOUREND-RESTEN-2512, item batch 'kourend-library': OSRS 13513, 13524-13537, 19637 and 13571. */
    const val BOOK_OF_ARCANE_KNOWLEDGE = 26409
    const val VOLCANIC_SULPHUR = 26425

    /** OSRS id -> local id of the books of the Arceuus Library. */
    val LIBRARY_BOOKS: Map<Int, Int> = (13524..13537).associateWith { 26410 + it - 13524 } + (19637 to 26424)

    fun libraryBook(osrs: Int): Int = LIBRARY_BOOKS.getValue(osrs)

    fun isLibraryItem(item: Int): Boolean = item == BOOK_OF_ARCANE_KNOWLEDGE || item in 26410..26424

    /** Already in the game before this area opened. */
    const val DRAGON_SHORTSWORD = 26065
}
