package gg.rsmod.plugins.content.mechanics.poison

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.plugins.api.cfg.Items

/**
 * AUDIT-2612: a vial of weapon poison on a weapon or on ammunition, and a cleaning cloth to wipe it off again. The poisoned items worked
 * ([WeaponPoison]), but nobody could make one. OSRS Wiki "Weapon poison": "A single vial of weapon poison can poison only 5 arrows, bolts,
 * darts, or throwing knives", one vial per melee weapon; "Cleaning cloth": "it will remove the poison from the entire stack", and the cloth
 * is kept. The empty vial and "You poison the ...": 2009scape-530 PoisonedWeaponListeners; the cleaning message: Zenyte
 * PoisonedWeaponCleaningAction.
 */
object WeaponPoisoning {
    const val PER_VIAL = 5

    /** The vials and the mark each one leaves in the item's name. */
    val VIALS = linkedMapOf(Items.WEAPON_POISON to "p", Items.WEAPON_POISON_5937 to "p+", Items.WEAPON_POISON_5940 to "p++")

    private val MARK = Regex("""\s?\((p|p\+|p\+\+)\)$""")

    /** OSRS Wiki "Poison": "Only spears, hastae, daggers, arrows, bolts, darts, throwing knives, and javelins can be poisoned" (and the keris). */
    private val KINDS = Regex("""\b(spear|hasta|dagger|arrows?|bolts?|dart|knife|javelin|keris)\b""", RegexOption.IGNORE_CASE)

    /** The items of Daemonheim have their own poisons. */
    private val DAEMONHEIM = 15750..19999

    data class Coated(val clean: Int, val mark: String, val poisoned: Int)

    /**
     * Every clean item with its poisoned form, from the item names (no notes, no lent items). Two items can share a name (the 667 and the
     * OSRS javelins): the poisoned form belongs to the last clean one before it.
     */
    fun pairs(names: Map<Int, String>): List<Coated> {
        val byName = names.entries.groupBy({ it.value.lowercase() }, { it.key })
        return names.entries.sortedBy { it.key }.mapNotNull { (id, name) ->
            val mark = MARK.find(name) ?: return@mapNotNull null
            if (id in DAEMONHEIM) return@mapNotNull null
            val base = name.substring(0, mark.range.first).trim().replace("jav'n", "javelin")
            if (!KINDS.containsMatchIn(base)) return@mapNotNull null
            val clean = byName[base.lowercase()].orEmpty().filter { it < id && it !in DAEMONHEIM }.maxOrNull() ?: return@mapNotNull null
            Coated(clean, mark.groupValues[1], id)
        }.distinctBy { it.clean to it.mark }
    }

    /** The names [pairs] works on: no notes, placeholders, lent or recoloured copies. */
    fun names(definitions: DefinitionSet): Map<Int, String> {
        val names = HashMap<Int, String>()
        for (id in 0 until definitions.getCount(ItemDef::class.java)) {
            val def = definitions.getNullable(ItemDef::class.java, id) ?: continue
            if (def.noted || def.isPlaceholder || def.lendTemplateId > 0 || def.recolourTemplateId > 0) continue
            names[id] = def.name
        }
        return names
    }

    /** One vial over what lies in the bag: one melee weapon, or up to five of a stack. Returns how many were poisoned; 0 = no space. */
    fun coat(inventory: ItemContainer, vial: Int, clean: Int, poisoned: Int): Int {
        val held = inventory.getItemCount(clean)
        if (held == 0 || !inventory.contains(vial)) return 0
        val stack = stacks(inventory, clean)
        val count = if (stack) minOf(held, PER_VIAL) else 1
        // The empty vial takes the slot of the full one; the poisoned stack needs its own when part of the clean stack stays.
        if (stack && held > count && !inventory.contains(poisoned) && inventory.freeSlotCount == 0) return 0
        if (inventory.remove(vial, 1, assureFullRemoval = true).hasFailed()) return 0
        inventory.remove(clean, count, assureFullRemoval = true)
        inventory.add(poisoned, count)
        inventory.add(Items.VIAL, 1)
        return count
    }

    /** Wipes one weapon, or the whole stack. Returns how many were cleaned. */
    fun clean(inventory: ItemContainer, poisoned: Int, clean: Int): Int {
        val count = if (stacks(inventory, poisoned)) inventory.getItemCount(poisoned) else minOf(1, inventory.getItemCount(poisoned))
        if (count == 0 || inventory.remove(poisoned, count, assureFullRemoval = true).hasFailed()) return 0
        inventory.add(clean, count)
        return count
    }

    private fun stacks(inventory: ItemContainer, item: Int) = inventory.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, item).stackable
}
