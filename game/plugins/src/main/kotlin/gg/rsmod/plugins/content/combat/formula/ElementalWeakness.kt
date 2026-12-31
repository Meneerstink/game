package gg.rsmod.plugins.content.combat.formula

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * OSRS elemental weakness (OSRS Wiki "Elemental weakness", read 2026-09-24):
 * - "For every percentage point of elemental weakness that an NPC has, the player will gain an extra 1% magic damage and 1% magic
 *   accuracy."
 * - Max hit: "⌊⌊Base Max×(1+Magic Damage%)⌋×(1+Slayer or Salve%)⌋+⌊Base Max×Elemental Weakness%⌋" - added after every other source.
 * - Only standard-spellbook strike, bolt, blast, wave and surge spells count (not god spells, not Ancient Magicks).
 * Data: data/cfg/elemental_weakness.tsv (wiki infobox_monster, by monster name; by npc id where the variants of a name differ).
 */
object ElementalWeakness {
    enum class Element { AIR, WATER, EARTH, FIRE }

    data class Weakness(val element: Element, val percent: Int)

    private var table: Map<String, Weakness> = emptyMap()

    fun load(path: Path = Paths.get("./data/cfg/elemental_weakness.tsv")) {
        if (!Files.exists(path)) return
        val (ids, names) =
            Files.readAllLines(path)
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .map { it.split('\t') }
                .filter { it.size >= 3 }
                .partition { it[0].toIntOrNull() != null }
        table = names.mapNotNull { row -> weakness(row)?.let { row[0].lowercase() to it } }.toMap()
        // A row that starts with an npc id: that variant only. What the code sets for an npc itself stays.
        ids.forEach { row ->
            val id = row[0].toInt()
            if (!idOverrides.containsKey(id)) idOverrides[id] = weakness(row)
        }
    }

    private fun weakness(row: List<String>): Weakness? =
        Element.values().firstOrNull { it.name == row[1].trim().uppercase() }?.let { Weakness(it, row[2].trim().toInt()) }

    val size: Int get() = table.size

    fun of(name: String): Weakness? = table[name.lowercase().trim()]

    /**
     * Per npc id overrides of the by-name table (null = no weakness), for variants whose weakness differs from the regular monster
     * of the same name - the Deadman breach monsters' Annihilation infoboxes (breach conformance 2026-09-27).
     */
    val idOverrides: MutableMap<Int, Weakness?> = java.util.Collections.synchronizedMap(HashMap())

    /** The weakness of npc [npcId] named [name]: its id override when it has one, else the by-name table. */
    fun of(
        npcId: Int,
        name: String,
    ): Weakness? = if (idOverrides.containsKey(npcId)) idOverrides[npcId] else of(name)

    fun elementOf(spell: CombatSpell?): Element? {
        spell ?: return null
        if (CombatSpell.ELEMENTAL_TIERS.none { row -> row.any { it.first == spell } }) return null
        return Element.values().firstOrNull { spell.name.startsWith(it.name.replace("AIR", "WIND") + "_") }
    }

    /**
     * N462 (2026-11-06): a weakness for ONE spawned npc that changes with its phase (OSRS Wiki Kephri: shielded vs final phase differ;
     * set by the encounter code per phase). Present = wins over the id/name tables; a null value = no weakness for this npc right now.
     */
    val INSTANCE = gg.rsmod.game.model.attr.AttributeKey<Weakness>()
    /** Present-but-null marker for [INSTANCE] (attribute maps cannot hold a "present null"). */
    val INSTANCE_NONE = gg.rsmod.game.model.attr.AttributeKey<Boolean>()

    /** What [target] is weak to right now, null when nothing (players never are). */
    fun weaknessOf(target: Pawn): Weakness? {
        if (target !is Npc || target.attr[INSTANCE_NONE] == true) return null
        return target.attr[INSTANCE] ?: of(target.id, target.def.name)
    }

    /** The weakness percentage [spell] exploits on [target], 0 when none applies. */
    fun percent(target: Pawn, spell: CombatSpell?): Int {
        val element = elementOf(spell) ?: return 0
        val weakness = weaknessOf(target) ?: return 0
        return if (weakness.element == element) weakness.percent else 0
    }
}
