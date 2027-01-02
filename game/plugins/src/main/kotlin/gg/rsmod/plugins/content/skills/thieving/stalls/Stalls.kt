package gg.rsmod.plugins.content.skills.thieving.stalls

import gg.rsmod.plugins.content.scrolls.TreasureTrailSherlock as ClueTasks

import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.isAttacking
import gg.rsmod.plugins.content.combat.isBeingAttacked
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType

object Stalls {
    private const val waitTime = 2

    /** The market guard of Draynor never misses it; a guard in the crowd of Ardougne does most of the time (2009scape: 4 in 15). */
    private const val CROWD_CHANCE = 4
    private const val CROWD_ROLL = 15

    suspend fun stealFromStall(
        task: QueueTask,
        target: GameObject,
        targetInfo: StallTarget,
    ) {
        val player = task.player
        if (canSteal(player, target, targetInfo) && !caughtByGuard(player, targetInfo)) {
            player.animate(Anims.REACH_OUT_GRAB)
            player.playSound(Sfx.PICK2)
            task.wait(waitTime)
            // OSRS Wiki "Food Stall" and the four others of Ape Atoll: "Unlike most thievable stalls, the player has a chance to fail"; no guard comes.
            if (misses(targetInfo, gg.rsmod.plugins.content.skills.summoning.SummoningBoosts.effectiveLevel(player, Skills.THIEVING), player.world.random(255))) {
                player.filterableMessage("You attempt to steal from the stall but you miss your chance...")
                return
            }
            handleSuccess(player, target, targetInfo)
        }
    }

    fun misses(
        targetInfo: StallTarget,
        level: Int,
        roll: Int,
    ): Boolean = targetInfo.highChance > 0 && roll >= interpolate(targetInfo.lowChance, targetInfo.highChance, level)

    fun handleSuccess(
        player: Player,
        target: GameObject,
        targetInfo: StallTarget,
    ) {
        player.world.let { world ->
            world.queue {
                if (world.isSpawned(target)) {
                    val emptyStall = DynamicObject(target, targetInfo.getEmpty(target.id) ?: Objs.MARKET_STALL)
                    world.remove(target)
                    world.spawn(emptyStall)
                    wait(targetInfo.respawnTicks)
                    world.remove(emptyStall)
                    world.spawn(DynamicObject(target))
                }
            }
            DropTableFactory.createDropInventory(player, target.id, DropTableType.STALL)
            player.addXp(Skills.THIEVING, targetInfo.xp, checkBrawlingGloves = true)
            if (targetInfo == StallTarget.GemStall && ClueTasks.ardougneGem(target.tile)) ClueTasks.succeeded(player, ClueTasks.Action.ARDOUGNE_GEM_STALL)
            gg.rsmod.plugins.content.skills.summoning.SkillingPets.stall(player, targetInfo)
            player.filterableMessage(targetInfo.message)
        }
    }

    private fun caughtByGuard(
        player: Player,
        targetInfo: StallTarget,
    ): Boolean {
        if (Npcs.MARKET_GUARD_2236 !in targetInfo.guards && WARRENS_THIEF !in targetInfo.guards && player.world.random(CROWD_ROLL - 1) >= CROWD_CHANCE) return false
        val near = mutableListOf<Npc>()
        player.world.npcs.forEach { npc ->
            if (npc.id in targetInfo.guards && npc.tile.isWithinRadius(player.tile, 8) && !npc.isAttacking() && !npc.invisible && npc.sees(player, 8)) near.add(npc)
        }
        val guard = near.minByOrNull { it.tile.getDistance(player.tile) }
        return if (guard == null) {
            false
        } else {
            guard.attack(player)
            guard.forceChat("Hey! Get your hands off there!")
            true
        }
    }

    private fun canSteal(
        player: Player,
        target: GameObject,
        targetInfo: StallTarget,
    ): Boolean {
        if (!player.world.isSpawned(target)) {
            return false
        }
        if (player.skills.getCurrentLevel(Skills.THIEVING) < targetInfo.level) {
            player.message("You need a Thieving level of ${targetInfo.level} to do that.")
            return false
        }
        if (!targetInfo.hasInventorySpace(player)) {
            player.message("You don't have enough inventory space to do that.")
            return false
        }
        if (player.isBeingAttacked()) {
            player.message("You can't steal from the market stall during combat")
            return false
        }
        return true
    }
}
