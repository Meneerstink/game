package gg.rsmod.plugins.content.areas.godwars

import gg.rsmod.plugins.api.ext.takeCoins
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedChunkSet
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.instance.InstancedMapAttribute
import gg.rsmod.game.model.instance.InstancedMapConfiguration
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.areas.godwars.GodWars.God

/**
 * Solo rooms for the original generals. Copy only the chunks around the sealed chamber. Its exit tile lets the
 * existing instance allocator and gravestone service return the player or their grave to the public doorway.
 */
object GodWarsPrivateChambers {
    const val ESSENCE = 40
    const val RENT = 150_000
    const val LOOT_TICKS = 3 * 60 * 60 * 1000 / 600
    val EXIT_CHECK = TimerKey()
    private val currentRoom = AttributeKey<InstancedMap>()

    data class Chamber(val god: God, val general: Int, val spawn: Tile) {
        private val baseX = (minOf(god.chamberX.first, god.chamberExit.x) and -8)
        private val baseZ = (minOf(god.chamberZ.first, god.chamberExit.z) and -8)

        fun chunks(): InstancedChunkSet {
            val builder = InstancedChunkSet.Builder()
            val right = maxOf(god.chamberX.last, god.chamberExit.x)
            val top = maxOf(god.chamberZ.last, god.chamberExit.z)
            for (x in baseX..right step 8) {
                for (z in baseZ..top step 8) {
                    builder.set(1 + (x - baseX) / 8, 1 + (z - baseZ) / 8, god.chamberHeight, 0, Tile(x, z, god.chamberHeight))
                }
            }
            return builder.build()
        }

        fun localTile(source: Tile): Tile = Tile(8 + source.x - baseX, 8 + source.z - baseZ, source.height)

        fun destination(map: InstancedMap, source: Tile): Tile {
            val local = localTile(source)
            return Tile(map.area.bottomLeftX + local.x, map.area.bottomLeftZ + local.z, local.height)
        }
    }

    val chambers = listOf(
        Chamber(God.BANDOS, Npcs.GENERAL_GRAARDOR, Tile(2872, 5358, 2)),
        Chamber(God.ARMADYL, Npcs.KREEARRA, Tile(2832, 5302, 2)),
        Chamber(God.SARADOMIN, Npcs.COMMANDER_ZILYANA, Tile(2899, 5265, 0)),
        Chamber(God.ZAMORAK, Npcs.KRIL_TSUTSAROTH, Tile(2925, 5322, 2)),
    )

    fun sourceTile(world: World, tile: Tile): Tile {
        val map = world.instanceAllocator.getMap(tile)
        if (map == null || chambers.none { it.god.chamberExit == map.exitTile }) return tile
        return map.sourceTile(tile) ?: tile
    }

    fun isInside(player: Player): Boolean {
        val map = player.attr[currentRoom] ?: return false
        return player.world.instanceAllocator.getMap(player.tile) === map
    }

    /** He died in here (asked right after the respawn teleport): he respawns like after any other death, not in the dungeon (boss_fights.plugin.kts). */
    fun died(player: Player): Boolean = player.attr[currentRoom] != null

    fun finishExit(player: Player) {
        player.attr.remove(currentRoom)
        player.timers.remove(EXIT_CHECK)
    }

    fun enter(player: Player, chamber: Chamber) {
        val god = chamber.god
        if (!player.tile.sameAs(god.chamberExit) || player.isDead() || isInside(player)) return

        if (!EcumenicalKey.canEnter(player, god, ESSENCE)) {
            player.message("You don't have enough kills to enter the lair of the gods.")
            return
        }
        if (player.inventory.getItemCount(Items.COINS_995) < RENT) {
            player.message("You need 150,000 coins in your inventory to rent a private chamber.")
            return
        }

        val world = player.world
        val config = InstancedMapConfiguration.Builder()
            .setExitTile(god.chamberExit)
            .setOwner(player.uid)
            .addAttribute(InstancedMapAttribute.DEALLOCATE_ON_LOGOUT, InstancedMapAttribute.OBJECTS_OVERFLOW_INTO_NEIGHBOUR_CHUNK)
            .setGroundItemDespawnCycles(LOOT_TICKS)
            .build()
        val map = world.instanceAllocator.allocate(world, chamber.chunks(), config)
        if (map == null) {
            player.message("There is no private chamber available right now.")
            return
        }

        val boss = Npc(chamber.general, chamber.destination(map, chamber.spawn), world)
        boss.walkRadius = GodWarsBodyguards.WALK_RADIUS
        if (!world.spawn(boss)) {
            world.instanceAllocator.release(world, map)
            player.message("There is no private chamber available right now.")
            return
        }
        val entry = chamber.destination(map, god.chamberEntry)
        player.moveTo(entry)
        if (!player.tile.sameAs(entry)) {
            world.instanceAllocator.release(world, map)
            return
        }
        player.attr[currentRoom] = map
        player.takeCoins(RENT)
        EcumenicalKey.pay(player, god, ESSENCE)
        player.timers[EXIT_CHECK] = 1
    }
}
