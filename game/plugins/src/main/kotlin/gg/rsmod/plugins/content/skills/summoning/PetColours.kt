package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.SkinColours
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.sync.block.UpdateBlockBuffer.NpcColour
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import java.io.File

/**
 * The colours a player gives his battle pet in the character customizer (owner 2026-12-29: "extra vinkje in de character customization waar je je pet
 * ziet en dan de verschillende huidskleuren kan selecteren dan save", plus hair and beard). Every pet keeps its own. Which colour words of its model are
 * skin, hair or beard stands in `data/cfg/pets/pet_colours.tsv`; a pet without a row there has nothing to colour.
 * Owner, same evening: "de premium kleuren mogen niet op de battle pet tenzij de character ze heeft": the rules of the player's own skin
 * ([CharacterCreatorRules.skinAllowed]), also later: a right he lost gives the pet its own colour back until he has it again.
 */
object PetColours {
    enum class Part(val label: String) { SKIN("skin"), HAIR("hair"), BEARD("beard") }

    /** The first word is the main colour; the others keep their difference in lightness. [below]: see [NpcColour.beardBelow]. */
    class Words(val words: List<Int>, val below: Int)

    class Look(val parts: Map<Part, Words>)

    /** A choice: [ORIGINAL], an index of [SkinColours], or [HAIR_FIRST] + one of the sixteen hair colours (hair and beard only). */
    const val ORIGINAL = -1
    const val HAIR_FIRST = 100

    /** The twelve plain skins and, in the order of the customizer, the sixteen hair colours: the palette of the client (GraphicsDefaults, slots 4 and 0). */
    val PLAIN_SKINS = listOf(4550, 4537, 5681, 5673, 5790, 6806, 8076, 4574, 4444, 4328, 7052, 4490)
    val HAIR_COLOURS = listOf(908, 571, 10438, 200, 4797, 7744, 3650, 4634, 6798, 5799, 21830, 22433, 28946, 43691, 33697, 38214)
    val HAIR_NAMES =
        listOf(
            "Dark Auburn", "Crimson", "Copper Red", "Rosewood", "Honey Brown", "Golden Blond", "Ginger", "Chestnut",
            "Dark Brown", "Bronze", "Fern Green", "Emerald", "Dark Teal", "Indigo", "Teal", "Sky Blue",
        )

    private val CHOICES = AttributeKey<String>(persistenceKey = "battle_pet_colours")

    private const val PATH = "./data/cfg/pets/pet_colours.tsv"
    private var looks: Map<String, Look> = emptyMap()

    fun parse(lines: List<String>): Map<String, Look> =
        lines.filter { it.isNotBlank() && !it.startsWith("#") }.associate { line ->
            val fields = line.split('\t')
            val parts =
                Part.values().mapNotNull { part ->
                    val text = fields.getOrElse(part.ordinal + 1) { "" }.trim()
                    if (text.isEmpty() || text == "-") return@mapNotNull null
                    part to Words(text.substringBefore('@').split(',').map { it.trim().toInt() }, text.substringAfter('@', "0").trim().toInt())
                }.toMap()
            require(parts.isNotEmpty()) { "pet_colours.tsv: '${fields[0]}' has nothing to colour" }
            fields[0].trim() to Look(parts)
        }

    fun load(file: File = File(PATH)) {
        looks = if (file.exists()) parse(file.readLines()) else emptyMap()
    }

    fun names(): Set<String> = looks.keys

    fun look(pet: String): Look? = looks[pet]

    /** The battle pet beside [player] that has something to colour, by its name (the Prime version is the same pet). */
    fun nameOf(npc: Npc): String? = Pets.variantOfNpc(npc.id)?.name?.takeIf { it in looks }

    fun following(player: Player): String? = Pets.current(player)?.let { nameOf(it) }

    fun colour(choice: Int): Int? =
        when {
            choice >= HAIR_FIRST -> HAIR_COLOURS.getOrNull(choice - HAIR_FIRST)
            choice in PLAIN_SKINS.indices -> PLAIN_SKINS[choice]
            else -> SkinColours.byIndex(choice)?.hsl?.let { (h, s, l) -> (h shl 10) or (s shl 7) or l }
        }

    fun allowed(
        part: Part,
        choice: Int,
        rights: CharacterCreatorRules.Rights,
    ): Boolean =
        when {
            choice == ORIGINAL -> true
            choice >= HAIR_FIRST -> part != Part.SKIN && choice - HAIR_FIRST in HAIR_COLOURS.indices
            else -> CharacterCreatorRules.skinAllowed(choice, rights)
        }

    private fun all(player: Player): LinkedHashMap<String, IntArray> {
        val out = LinkedHashMap<String, IntArray>()
        player.attr[CHOICES].orEmpty().split(';').filter { it.isNotBlank() }.forEach { entry ->
            val values = entry.substringAfter('=', "").split(',').map { it.toIntOrNull() ?: ORIGINAL }
            if (values.size == Part.values().size) out[entry.substringBefore('=')] = values.toIntArray()
        }
        return out
    }

    /** What he chose for [pet], per [Part]. */
    fun choices(
        player: Player,
        pet: String,
    ): IntArray = all(player)[pet]?.copyOf() ?: IntArray(Part.values().size) { ORIGINAL }

    fun save(
        player: Player,
        pet: String,
        choices: IntArray,
    ) {
        val all = all(player)
        if (choices.all { it == ORIGINAL }) all.remove(pet) else all[pet] = choices.copyOf()
        if (all.isEmpty()) {
            player.attr.remove(CHOICES)
        } else {
            player.attr[CHOICES] = all.entries.joinToString(";") { (name, values) -> "$name=${values.joinToString(",")}" }
        }
        refresh(player)
    }

    /** [choices] as pairs of colours of the model; the beard goes first, it may share its colour word with the hair. */
    fun changes(
        pet: String,
        choices: IntArray,
    ): List<NpcColour> {
        val look = looks[pet] ?: return emptyList()
        return listOf(Part.BEARD, Part.HAIR, Part.SKIN).flatMap { part ->
            val words = look.parts[part] ?: return@flatMap emptyList()
            val target = colour(choices[part.ordinal])
            when {
                target != null ->
                    words.words.map { word ->
                        val light = (target and 127) + (word and 127) - (words.words[0] and 127)
                        NpcColour(word, (target and 127.inv()) or light.coerceIn(2, 126), words.below)
                    }
                // Its own beard under coloured hair of the same word: said, or the hair would take it.
                words.below > 0 && look.parts[Part.HAIR] != null && choices[Part.HAIR.ordinal] != ORIGINAL -> words.words.map { NpcColour(it, it, words.below) }
                else -> emptyList()
            }
        }
    }

    /** What the pet really wears now: a colour he may not use (any more) is the pet's own. */
    fun worn(
        player: Player,
        pet: String,
    ): List<NpcColour> {
        val rights = CharacterCreatorRules.rights(player)
        val chosen = choices(player, pet)
        return changes(pet, IntArray(chosen.size) { chosen[it].takeIf { c -> allowed(Part.values()[it], c, rights) } ?: ORIGINAL })
    }

    /** Brings the pet beside him up to date; cheap when nothing changed ([Pets.tick] asks every cycle, so a lost right shows at once). */
    fun refresh(
        player: Player,
        npc: Npc? = Pets.current(player),
    ) {
        val pet = npc?.let { nameOf(it) } ?: return
        if (player.attr[CHOICES] == null && npc.blockBuffer.npcColours.isEmpty()) return
        npc.setColours(worn(player, pet))
    }
}
