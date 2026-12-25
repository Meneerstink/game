package gg.rsmod.plugins.content.objs

import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*

/**
 * AUDIT 25-12: the 302 Kharidian cacti of the desert answered nothing. OSRS Wiki "Kharidian cactus": a knife or slash weapon, chance
 * 30..252 out of 255 by Woodcutting level, 10 experience (0.4 on a miss), one dose in one waterskin, healthy again after a minute.
 */
object KharidianCactus {
    const val DRY = 2671
    const val DRY_TICKS = 100

    /** Waterskin -> the same one with one dose more; the emptiest is filled first. */
    val SKINS =
        listOf(
            Items.WATERSKIN_0 to Items.WATERSKIN_1,
            Items.WATERSKIN_1 to Items.WATERSKIN_2,
            Items.WATERSKIN_2 to Items.WATERSKIN_3,
            Items.WATERSKIN_3 to Items.WATERSKIN_4,
        )

    fun canCut(player: Player): Boolean =
        player.inventory.contains(Items.KNIFE) || WebSlash.SLASHING.any { player.hasWeaponType(it) }

    fun succeeds(level: Int, roll: Int): Boolean = interpolate(30, 252, level) > roll

    fun cut(player: Player, cactus: GameObject) {
        if (!canCut(player)) {
            player.message("You need a knife or a slashing weapon to cut the cactus.")
            return
        }
        player.queue {
            player.faceTile(cactus.tile)
            player.animate(Anims.ATTACK_SLASH)
            wait(2)
            if (!player.world.isSpawned(cactus)) return@queue
            if (!succeeds(player.skills.getCurrentLevel(Skills.WOODCUTTING), player.world.random(254))) {
                player.addXp(Skills.WOODCUTTING, 0.4)
                player.message("You fail to cut the cactus correctly and it gives no water this time.")
                return@queue
            }
            player.world.spawnTemporaryObject(DynamicObject(DRY, cactus.type, cactus.rot, cactus.tile), DRY_TICKS, cactus)
            water(player)
        }
    }

    /** The water of a cut cactus. True when a waterskin took it. */
    fun water(player: Player): Boolean {
        val (skin, fuller) =
            SKINS.firstOrNull { player.inventory.contains(it.first) } ?: run {
                player.message("You have no empty waterskins to put the water in.")
                return false
            }
        val slot = player.inventory.getItemIndex(skin, skipAttrItems = false)
        if (!player.inventory.remove(skin, 1, beginSlot = slot).hasSucceeded()) return false
        player.inventory.add(fuller, 1, beginSlot = slot)
        player.addXp(Skills.WOODCUTTING, 10.0)
        player.message("You top up your skin with water from the cactus.")
        gg.rsmod.plugins.content.diaries.Diaries.event(player, "cactus:water") // DIARIES-OSRS Desert easy 10
        return true
    }
}
