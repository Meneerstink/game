package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.action.NpcDeathAction
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.items.osrs.DizanasQuiver
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable

/** Slayer-only requirements and equipment; never changes a monster's stats or drop table. Sources in docs/SLAYER99/sources. */
object SlayerEquipment {
    fun wornName(player: Player, slot: EquipmentType): String = player.equipment[slot.id]?.getDef(player.world.definitions)?.name?.lowercase().orEmpty()
    fun helmet(player: Player): Boolean = wornName(player, EquipmentType.HEAD).contains("slayer helmet")
    fun headProtection(player: Player, item: String): Boolean {
        val name = wornName(player, EquipmentType.HEAD)
        return helmet(player) || name == item || (item in setOf("earmuffs", "face mask") && name == "masked earmuffs")
    }
    fun mirror(player: Player): Boolean = wornName(player, EquipmentType.SHIELD) in setOf("mirror shield", "v's shield")
    fun insulated(player: Player): Boolean = wornName(player, EquipmentType.BOOTS) == "insulated boots"

    private val levels = mapOf(
        "crawling hand" to 5, "cave bug" to 7, "cave crawler" to 10, "banshee" to 15, "cave slime" to 17,
        "rockslug" to 20, "desert lizard" to 22, "small lizard" to 22, "lizard" to 22, "cockatrice" to 25,
        "pyrefiend" to 30, "harpie bug swarm" to 33, "wall beast" to 35, "killerwatt" to 37, "molanisk" to 39,
        "basilisk" to 40, "fever spider" to 42, "infernal mage" to 45, "brine rat" to 47, "bloodveld" to 50,
        "mutated bloodveld" to 50, "jelly" to 52, "turoth" to 55, "mutated zygomite" to 57, "cave horror" to 58,
        "aberrant spectre" to 60, "spiritual ranger" to 63, "dust devil" to 65, "spiritual warrior" to 68,
        "kurask" to 70, "skeletal wyvern" to 72, "gargoyle" to 75, "nechryael" to 80,
        "spiritual mage" to 83, "abyssal demon" to 85, "dark beast" to 90,
    )
    fun requiredLevel(npc: Npc): Int = maxOf(npc.combatDef.slayerReq, levels[npc.def.name.lowercase()] ?: 0)

    /** The normal fight can reach the finishing threshold, but cannot kill without the required item. Native units are x10. */
    enum class Finisher(val threshold: Int, val autoThreshold: Int, val unlock: String) {
        GARGOYLE(80, 90, "Gargoyle Smasher"), SALT(40, 30, "Slug Salter"), ICE(40, 40, "Reptile Freezer"), FUNGICIDE(80, 80, "'Shroom Sprayer")
    }
    fun finisher(npc: Npc): Finisher? = when (npc.def.name.lowercase()) {
        "gargoyle", "marble gargoyle" -> Finisher.GARGOYLE // OSRS-ONTBREKEND-2012/13: the superiors too
        "rockslug", "giant rockslug" -> Finisher.SALT
        "desert lizard", "small lizard", "lizard" -> Finisher.ICE
        "mutated zygomite" -> Finisher.FUNGICIDE
        else -> null
    }

    private fun hasHammer(player: Player): Boolean = player.inventory.any { it?.getDef(player.world.definitions)?.name?.lowercase() in setOf("rock hammer", "rock thrownhammer", "granite hammer") }
    private fun brineSabre(player: Player): Boolean = wornName(player, EquipmentType.WEAPON) == "brine sabre"
    private fun graniteHammer(player: Player): Boolean = wornName(player, EquipmentType.WEAPON) == "granite hammer"

    /** True only after the required consumable was successfully removed (or the non-consumable tool was found). */
    fun consume(player: Player, kind: Finisher): Boolean = when (kind) {
        Finisher.GARGOYLE -> hasHammer(player) || graniteHammer(player)
        Finisher.SALT -> player.inventory.remove(Items.BAG_OF_SALT, 1, assureFullRemoval = true).hasSucceeded()
        Finisher.ICE -> player.inventory.remove(Items.ICE_COOLER, 1, assureFullRemoval = true).hasSucceeded()
        Finisher.FUNGICIDE -> {
            val slot = (0 until player.inventory.capacity).firstOrNull { slot -> player.inventory[slot]?.id?.let { it in Items.FUNGICIDE_SPRAY_10..Items.FUNGICIDE_SPRAY_1 } == true }
            if (slot == null) false else {
                val item = player.inventory[slot]!!
                player.inventory[slot] = gg.rsmod.game.model.item.Item(item.id + 1)
                true
            }
        }
    }

    fun autoFinish(player: Player, npc: Npc, damage: Int): Boolean {
        val kind = finisher(npc) ?: return false
        if (damage <= 0 || npc.getCurrentLifepoints() - damage > kind.autoThreshold) return false
        if (kind == Finisher.SALT && brineSabre(player)) return damage >= npc.getCurrentLifepoints()
        if (kind == Finisher.GARGOYLE && graniteHammer(player)) return true
        if (player.attr[SlayerTaskTable.unlockKey(kind.unlock)] != true) return false
        return consume(player, kind)
    }

    fun finish(player: Player, npc: Npc): Boolean {
        val kind = finisher(npc) ?: return false
        if (Combat.slayerLevelTooLow(player, npc)) {
            player.message(Combat.SLAYER_LEVEL_MESSAGE)
            return false
        }
        if (npc.getCurrentLifepoints() <= 0 || npc.damageMap.getMostDamage() != player) {
            player.message("Someone else is fighting that.")
            return false
        }
        // Salt and coolers are also consumed when used too early, as the Wiki explicitly states.
        if (kind in setOf(Finisher.SALT, Finisher.ICE) && !consume(player, kind)) return false
        if (npc.getCurrentLifepoints() > kind.threshold) {
            player.message("The monster is not weak enough yet.")
            return false
        }
        if (kind !in setOf(Finisher.SALT, Finisher.ICE) && !consume(player, kind)) return false
        if (kind == Finisher.GARGOYLE) {
            player.animate(gg.rsmod.plugins.api.cfg.Anims.HAMMER_GARGOYLE)
            npc.setTransmogId(gg.rsmod.plugins.api.cfg.Npcs.GARGOYLE_1827)
        }
        npc.setCurrentLifepoints(0)
        npc.executePlugin(NpcDeathAction.deathPlugin)
        return true
    }

    fun canDamage(player: Player, npc: Npc, style: CombatClass, spellId: Int? = null): Boolean {
        val name = npc.def.name.lowercase()
        if (name == "harpie bug swarm" && wornName(player, EquipmentType.SHIELD) != "lit bug lantern") return false
        if (name !in setOf("turoth", "kurask", "king kurask", "spiked turoth")) return true
        return when (style) {
            CombatClass.MELEE -> wornName(player, EquipmentType.WEAPON) in setOf("leaf-bladed spear", "leaf-bladed sword", "leaf-bladed battleaxe", "leaf-bladed battle-axe")
            CombatClass.MAGIC -> spellId == CombatSpell.MAGIC_DART.uniqueId || player.attr[Combat.CASTING_SPELL] == CombatSpell.MAGIC_DART
            CombatClass.RANGED -> (gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo.fired(player)?.item?.id
                ?: gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo.spentThisCycle(player)) in
                setOf(Items.BROAD_ARROW, Items.BROADTIPPED_BOLTS, Items.AMETHYST_BROAD_BOLTS)
            else -> false
        }
    }
}
