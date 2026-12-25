package gg.rsmod.plugins.content.skills.prayer.burying

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.areas.kourend.catacombs.Catacombs
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.diaries.Diaries.Diary

/**
 * AUDIT-KLEIN-2312 / DIARIES-OSRS 41 + 44: the Bonecrusher (OSRS Wiki, read 25-12; donor Zenyte-NR Bonecrusher.java) and the necklace made of
 * it. Carried and switched on, it crushes the bones a monster drops for half the Prayer xp of burying them, all of it with the elite
 * Morytania diary; bones crushed in the Catacombs or with a worn dragonbone / bonecrusher necklace restore Prayer as buried ones do.
 * Not crushed: noted bones and the tertiary long and curved bones.
 * ADAPTED: OSRS charges it with ecto-tokens; the Ectofuntus does not work in this world (owner 23-12: not wanted), so it needs no charges,
 * as in the donor.
 */
object Bonecrusher {
    const val BONECRUSHER = 26388 // OSRS 13116
    const val NECKLACE = KourendItems.BONECRUSHER_NECKLACE

    /** The hard Morytania diary gives it, the elite one doubles the xp. */
    const val DIARY_TIER = 3
    const val FULL_XP_TIER = 4

    val OFF = AttributeKey<Boolean>(persistenceKey = "bonecrusher_off")
    private val TERTIARY = setOf(BoneData.LONG_BONE, BoneData.CURVED_BONE)

    fun carried(player: Player): Boolean =
        player.inventory.contains(BONECRUSHER) || player.inventory.contains(NECKLACE) || player.getEquipment(EquipmentType.AMULET)?.id == NECKLACE

    /** One bonecrusher or necklace per player, wherever it is. */
    fun owned(player: Player): Boolean = carried(player) || player.bank.contains(BONECRUSHER) || player.bank.contains(NECKLACE)

    fun factor(player: Player): Double = if (Diaries.claimed(player, Diary.MORYTANIA) >= FULL_XP_TIER) 1.0 else 0.5

    /** True when the dropped [item] was crushed. */
    fun crush(player: Player, item: Item): Boolean {
        val bone = BoneData.boneDefinitions[item.id] ?: return false
        if (bone in TERTIARY || player.attr[OFF] == true || !carried(player)) return false
        if (player.skills.getMaxLevel(Skills.PRAYER) < bone.level) return false
        player.addXp(Skills.PRAYER, bone.experience * factor(player) * item.amount)
        repeat(item.amount) {
            // "These two effects do not stack with each other": the Catacombs' own effect goes first.
            if (Catacombs.inside(player.tile)) Catacombs.buried(player, item.id) else DragonboneNecklace.onBury(player, item.id)
        }
        return true
    }

    fun check(player: Player) {
        player.message("Your bonecrusher is ${if (player.attr[OFF] == true) "not crushing bones" else "crushing bones"}. It needs no charges here.")
    }

    fun toggle(player: Player) {
        if (player.attr[OFF] == true) player.attr.remove(OFF) else player.attr[OFF] = true
        player.message(if (player.attr[OFF] == true) "Your bonecrusher is no longer crushing bones." else "Your bonecrusher is now crushing bones.")
    }

    /** Bonecrusher + dragonbone necklace + hydra tail; false when a part is missing. */
    fun combine(player: Player): Boolean {
        val parts = intArrayOf(BONECRUSHER, KourendItems.DRAGONBONE_NECKLACE, KourendItems.HYDRA_TAIL)
        if (parts.any { !player.inventory.contains(it) }) {
            player.message("You need a bonecrusher, a dragonbone necklace and a hydra tail to make a bonecrusher necklace.")
            return false
        }
        parts.forEach { player.inventory.remove(it) }
        player.inventory.add(NECKLACE)
        player.filterableMessage("You combine the bonecrusher, the dragonbone necklace and the hydra tail into a bonecrusher necklace.")
        return true
    }

    /** The necklace back into its three parts. */
    fun dismantle(player: Player, slot: Int) {
        if (player.inventory[slot]?.id != NECKLACE) return
        if (player.inventory.freeSlotCount < 2) return player.message("You need two free inventory spaces to dismantle the necklace.")
        if (!player.inventory.remove(NECKLACE, beginSlot = slot).hasSucceeded()) return
        intArrayOf(BONECRUSHER, KourendItems.DRAGONBONE_NECKLACE, KourendItems.HYDRA_TAIL).forEach { player.inventory.add(it) }
        player.filterableMessage("You dismantle the bonecrusher necklace.")
    }
}
