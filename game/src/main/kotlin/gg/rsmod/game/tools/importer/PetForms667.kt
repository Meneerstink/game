package gg.rsmod.game.tools.importer

import java.io.File

/**
 * HANDIG-0101 (owner 2027-01-01: "wisselen tussen baby en volwassen vorm, zoals Metamorphosis"): which 667 pets are one pet in several forms, from
 * `data/cfg/pets/rs667_pets.tsv` (item, npc, family, stage). Shared by the server and [UsefulItemsCacheTool], which gives these npcs the menu option.
 *
 * Every young animal of the 78 Store changes between its own colour's stages. Raven, Vulture and Rune guardian are sold once, so their colours
 * are in the same round. A cat is not in it: a kitten comes from Gertrude.
 */
object PetForms667 {
    const val PATH = "./data/cfg/pets/rs667_pets.tsv"
    const val OPTION = "Metamorphosis"

    private val STAGED =
        setOf(
            "HELLCAT", "BABY_DRAGON", "PENGUIN", "RACCOON", "GECKO", "SQUIRREL", "CHAMELEON", "MONKEY", "GIANT_CRAB", "PLATYPUS", "TERRIER",
            "GREYHOUND", "LABRADOR", "DALMATIAN", "SHEEPDOG", "BULLDOG", "SARADOMIN_OWL", "ZAMORAK_HAWK", "GUTHIX_RAPTOR",
        )
    private val COLOURED = setOf("RAVEN", "VULTURE", "RUNE_GUARDIAN")

    /** The sold form where that is not the youngest: a round starts with what the player bought, and the pet is known by it. */
    private val SOLD = setOf(12470, 12472, 12474, 12476, 12485, 12499, 12505, 12508, 12511)

    data class Form(val item: Int, val npc: Int)

    /** The rounds, each with its sold form first and then the order of growing up. */
    fun parse(lines: List<String>): List<List<Form>> =
        lines.filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
            .mapNotNull { c ->
                val species = c[2].replace(Regex("_\\d+$"), "")
                val round = if (species in COLOURED) species else c[2].takeIf { species in STAGED }
                round?.let { it to Form(c[0].toInt(), c[1].toInt()) }
            }.groupBy({ it.first }, { it.second }).values
            .filter { it.size > 1 }
            .map { forms ->
                val first = forms.indexOfFirst { it.item in SOLD }.coerceAtLeast(0)
                forms.drop(first) + forms.take(first)
            }

    fun load(file: File = File(PATH)): List<List<Form>> = if (file.isFile) parse(file.readLines()) else emptyList()
}
