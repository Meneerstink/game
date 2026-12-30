package gg.rsmod.plugins.content.activity.sorceress_garden

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.mechanics.run.RunEnergy

/**
 * Core Sorceress's Garden logic, ported from Void's `SorceressGarden.kt`/`Elementals.kt`. See
 * [GardenSeason]/[GardenElementals] for the sourced data this operates on.
 *
 * Presentation: no screen fade. An elemental sees you when you stand one or two tiles in front of it with nothing in between (Void's
 * hunt mode; OSRS Wiki: "The elementals can only 'see' and teleport the player when there are two or fewer squares between them").
 */
object SorceressGardenHandler {
    private const val SIGHT = 2
    private const val POINT_ANIMATION = 5803 // Void sorceress_garden.anims.toml
    private const val FOUNTAIN_ANIMATION = 5796
    private const val PICK_ANIMATION = 2280 // Void farming.anims.toml [picking_high]
    private const val GATE_SOUND = 67
    private val PATROL_POINT = AttributeKey<Int>()

    fun enter(
        player: Player,
        season: GardenSeason,
    ) {
        if (player.skills.getCurrentLevel(Skills.THIEVING) < season.thievingLevelReq) {
            player.filterableMessage("You need a Thieving level of ${season.thievingLevelReq} to pick the lock of this gate.")
            return
        }
        player.moveTo(otherSide(player.tile, season))
        player.playSound(GATE_SOUND)
    }

    /** A gate works both ways: whoever stands on the garden's side walks out of it. */
    internal fun otherSide(tile: Tile, season: GardenSeason): Tile =
        if (tile.getDistance(season.inside) < tile.getDistance(season.outside)) season.outside else season.inside

    /** Void SorceressGarden.kt "Drink-from": the drink, and then back to the Sorceress's house. A teleport like any other, so it asks the Deadman gate. */
    fun drinkFromFountain(player: Player) {
        player.canTeleport(TeleportType.MODERN) { drinkAndLeave(player) }
    }

    private fun drinkAndLeave(player: Player) {
        player.queue(TaskPriority.STRONG) {
            player.lock = LockState.FULL
            player.animate(FOUNTAIN_ANIMATION)
            wait(3)
            player.lock = LockState.NONE
            player.teleport(GardenSeason.HOUSE_TILE, TeleportType.MODERN)
        }
    }

    /** The garden sends you away with what you picked; until then you stand still and cannot pick again. */
    private fun pickAndLeave(player: Player, animation: Int) {
        player.queue(TaskPriority.STRONG) {
            player.lock = LockState.FULL
            player.animate(animation)
            wait(2)
            player.filterableMessage("An elemental force emanating from the garden teleports you away.")
            player.moveTo(GardenSeason.EXIT_TILE)
            player.lock = LockState.NONE
        }
    }

    fun pickFruit(
        player: Player,
        season: GardenSeason,
    ) {
        if (!player.inventory.add(season.sqirkItem).hasSucceeded()) {
            player.filterableMessage("I cannot carry any more.")
            return
        }
        player.addXp(Skills.FARMING, season.fruitXp) // OSRS Wiki: picking a sq'irk gives Farming experience, Osman gives the Thieving
        pickAndLeave(player, PICK_ANIMATION)
    }

    fun pickHerb(
        player: Player,
        season: GardenSeason,
    ) {
        if (player.inventory.freeSlotCount < 2) {
            player.filterableMessage("I cannot carry any more.")
            return
        }
        // Void rolls its weighted herb table twice per pick (2 herbs/pick) - ported verbatim below.
        repeat(2) {
            val herb = rollHerb(season)
            player.inventory.add(herb)
        }
        player.addXp(Skills.FARMING, season.farmingXp)
        pickAndLeave(player, 827)
    }

    /** Weighted pick over [GardenSeason.herbTable] - sums to [GardenSeason.herbTableTotal] exactly, so every roll yields an item (no "nothing" slot, matching Void's own table). */
    private fun rollHerb(season: GardenSeason): Int {
        var roll = RANDOM_GARDEN.nextInt(season.herbTableTotal)
        for ((item, chance) in season.herbTable) {
            if (roll < chance) {
                return item
            }
            roll -= chance
        }
        return season.herbTable.last().first
    }

    /** One tick of an elemental: it walks its whole round, point by point, and sends away whoever walks into its sight. */
    fun patrolTick(npc: Npc) {
        val patrol = GardenElementals.ALL[npc.id]?.patrol ?: return
        val point = npc.attr[PATROL_POINT] ?: 0
        if (npc.tile.sameAs(patrol[point]) || !npc.hasMoveDestination()) {
            val next = if (npc.tile.sameAs(patrol[point])) (point + 1) % patrol.size else point
            npc.attr[PATROL_POINT] = next
            npc.walkTo(patrol[next])
        }
        val sight = (1..SIGHT).map { npc.tile.step(npc.faceDirection, it) }
        npc.world.players.forEach { player ->
            if (player.lock.canMove() && sight.any { it.sameAs(player.tile) } &&
                npc.world.collision.raycast(npc.tile, player.tile, projectile = true)
            ) {
                catchPlayer(npc, player)
            }
        }
    }

    private fun catchPlayer(
        npc: Npc,
        player: Player,
    ) {
        player.interruptQueues()
        player.stopMovement()
        npc.animate(POINT_ANIMATION)
        player.queue(TaskPriority.STRONG) {
            player.lock = LockState.FULL
            player.filterableMessage("You've been spotted by an elemental and teleported out of its garden.")
            wait(2)
            player.moveTo(GardenSeason.EXIT_TILE)
            player.lock = LockState.NONE
        }
    }

    fun drinkSqirkJuice(
        player: Player,
        season: GardenSeason,
    ) {
        val boost =
            when (season) {
                GardenSeason.SPRING -> 1
                GardenSeason.AUTUMN -> 2
                GardenSeason.SUMMER -> 3
                GardenSeason.WINTER -> 0
            }
        if (boost > 0) {
            player.skills.alterCurrentLevel(Skills.THIEVING, boost, boost)
        }
        val energyGain =
            when (season) {
                GardenSeason.WINTER -> 5.0
                GardenSeason.SPRING -> 10.0
                GardenSeason.AUTUMN -> 15.0
                GardenSeason.SUMMER -> 20.0
            }
        RunEnergy.renew(player, energyGain)
        player.filterableMessage("You drink some sq'irk juice.")
    }
}

private val RANDOM_GARDEN = java.util.concurrent.ThreadLocalRandom.current()
