package gg.rsmod.plugins.content.activity.pyramid_plunder

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.entity.Entity
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.api.ext.stun
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.mechanics.poison.Poison
import java.util.WeakHashMap

object PyramidPlunder {
    val rotationTimer = TimerKey()
    val playerTimer = TimerKey()

    /** Every room's entry is at most this far from its trap. */
    const val SPEAR_REACH = 6
    private const val OVERLAY = 428
    private const val ROOM_VARBIT = 2377
    private const val TIME_VARBIT = 2375
    private const val LEVEL_VARP = 822
    private const val SARCOPHAGUS_VARBIT = 2362
    private const val CHEST_VARBIT = 2363
    private const val SCEPTRE = Items.PHARAOHS_SCEPTRE_3

    private class Site {
        var entrance = 0
        var mummy: Npc? = null
        val doors = IntArray(8)
    }

    private val sites = WeakHashMap<World, Site>()
    private val runs = AttributeKey<PlunderRun>()
    private val hazards = AttributeKey<MutableList<Npc>>()
    private val target = AttributeKey<Player>()

    private fun World.pick(bound: Int) = random(bound - 1)

    fun sceptreLanding(world: World): Tile = mummyTile(world).transform(0, -1)

    private fun mummyTile(world: World): Tile = PlunderRules.mummyRooms[sites[world]?.entrance ?: 0]

    fun rotateEntrance(world: World) {
        val site = sites.getOrPut(world) { Site() }
        site.entrance = world.pick(PlunderRules.mummyRooms.size)
        val tile = mummyTile(world)
        val mummy = site.mummy
        if (mummy != null) {
            mummy.moveTo(tile)
        } else {
            val guardian = Npc(Npcs.GUARDIAN_MUMMY, tile, world)
            if (world.spawn(guardian)) site.mummy = guardian
        }
        world.timers[rotationTimer] = PlunderRules.ENTRANCE_ROTATION
    }

    fun enter(player: Player, entrance: Int) {
        if (entrance == sites[player.world]?.entrance) {
            if (!levelGate(player, 0)) return
            if (!PlunderRules.roll(thieving(player), 160, 250) { player.world.pick(it) }) {
                player.message("You trigger a trap as you try to enter.")
                player.hit(player.world.random(1..4))
                player.stun(3)
                return
            }
        }
        val tile = PlunderRules.mummyRooms[entrance]
        player.moveTo(tile.transform(0, -8))
    }

    fun start(player: Player, mummy: Npc) {
        val world = player.world
        val site = sites[world] ?: return
        if (mummy !== site.mummy || !levelGate(player, 0) || player.attr[runs] != null) return
        site.doors.indices.forEach { site.doors[it] = world.pick(4) }
        val run = PlunderRun(world.currentCycle + PlunderRules.DURATION)
        player.attr[runs] = run
        player.timers[playerTimer] = 1
        enterRoom(player, run)
        player.openInterface(OVERLAY, InterfaceDestination.MAIN_SCREEN_OVERLAY)
        updateTimer(player, run)
    }

    fun insideRoom(tile: Tile): Boolean = tile.regionId == PlunderRules.ROOM_REGION && tile.height == 0

    fun initializePlayer(player: Player) {
        if (insideRoom(player.tile)) player.moveTo(PlunderRules.outside.first())
    }

    fun tick(player: Player) {
        val run = player.attr[runs] ?: return
        val cycle = player.world.currentCycle
        when {
            player.isDead() || !insideRoom(player.tile) -> leave(player, moveOutside = false)
            !run.canAct(cycle) -> {
                player.message("Your five minutes are up. The guardian mummy throws you out.")
                leave(player)
            }
            else -> {
                val onSpearTile = player.tile in PlunderRules.spearTiles[run.room]
                if (onSpearTile && !run.onSpearTile && !run.disarmed) {
                    player.hit(player.world.random(1..(4 + run.room)))
                }
                run.onSpearTile = onSpearTile
                run.complete(cycle, player.tile)
                if (player.attr[runs] !== run) return
                if (cycle % 5 == 0) updateTimer(player, run)
                player.timers[playerTimer] = 1
            }
        }
    }

    fun leave(player: Player, moveOutside: Boolean = true) {
        val run = player.attr[runs]
        if (run != null) {
            player.attr.remove(runs)
            run.close()
            player.timers.remove(playerTimer)
            player.closeInterface(OVERLAY)
            clearHazards(player)
            resetObjects(player)
        }
        if (moveOutside) player.moveTo(PlunderRules.outside.first())
    }

    fun logout(player: Player) {
        if (player.attr[runs] != null) leave(player, moveOutside = insideRoom(player.tile))
    }

    fun permitsAttack(attacker: Pawn, defender: Pawn): Boolean {
        val intendedTarget = attacker.attr[target]
        val defenderOwner = defender.attr[target]
        return (intendedTarget == null || intendedTarget === defender) &&
            (defenderOwner == null || defenderOwner === attacker)
    }

    /** The tile from which [player] passes the trap: its near side. A wall runs across the middle of the trap tiles. */
    fun spearSide(player: Player): Tile? {
        val run = activeRun(player) ?: return null
        val sides = listOf(PlunderRules.spearEntryTiles[run.room], PlunderRules.safeSpearTiles[run.room])
        return sides.minByOrNull { player.tile.getDistance(it) }?.takeIf { player.tile.getDistance(it) <= SPEAR_REACH }
    }

    fun spear(player: Player) {
        val run = activeRun(player) ?: return
        val from = spearSide(player) ?: return
        if (!run.disarmed) {
            if (!PlunderRules.roll(thieving(player), 160, 250) { player.world.pick(it) }) {
                player.message("You fail to disarm the spear trap.")
                player.hit(player.world.random(1..4))
                return
            }
            run.disarmed = true
            player.addXp(Skills.THIEVING, 10.0)
        }
        val safeTile = PlunderRules.safeSpearTiles[run.room]
        player.moveTo(if (from == safeTile) PlunderRules.spearEntryTiles[run.room] else safeTile)
    }

    fun urn(player: Player, obj: GameObject, option: Int) {
        val run = activeRun(player) ?: return
        val bit = obj.getDef(player.world.definitions).varbit
        if (bit !in 2346..2360 || !run.containsLoot(obj.id)) return
        val state = player.getVarbit(bit)
        val xp = PlunderRules.rooms[run.room].urnXp
        val checkXp = PlunderRules.urnCheckXp[run.room]
        when (option) {
            1 -> schedule(player, run, animation = 4340, ticks = 3) {
                val low = if (state == 2) 130 else 100
                val high = if (state == 2) 220 else 180
                if (state == 3 || PlunderRules.roll(thieving(player), low - run.room, high - run.room, { bound -> player.world.pick(bound) })) {
                    if (!run.claim(obj.id, player.world.currentCycle)) return@schedule
                    player.setVarbit(bit, 1)
                    player.animate(4342)
                    player.addXp(Skills.THIEVING, if (state == 0) xp.toDouble() else (xp - checkXp).toDouble())
                    award(player, PlunderRules.urnArtefact(run.room, { bound -> player.world.pick(bound) }))
                } else {
                    val damage = player.world.random(1..4)
                    player.animate(4341)
                    player.hit(damage)
                    Poison.poison(player, damage)
                    player.message("A snake bites you!")
                }
            }
            2 -> if (state == 0) {
                schedule(player, run, animation = 4340, ticks = 2) {
                    if (PlunderRules.roll(thieving(player), 160 - run.room, 250 - run.room, { bound -> player.world.pick(bound) })) {
                        player.setVarbit(bit, 2)
                        player.addXp(Skills.THIEVING, checkXp.toDouble())
                    } else {
                        player.message("You fail to check the urn for snakes.")
                    }
                }
            }
            3 -> if (state == 2) {
                if (!player.inventory.contains(Items.SNAKE_CHARM)) {
                    player.message("You need a snake charm.")
                    return
                }
                schedule(player, run, animation = 1877, ticks = 2) {
                    if (player.inventory.contains(Items.SNAKE_CHARM)) player.setVarbit(bit, 3)
                }
            }
        }
    }

    fun chest(player: Player) {
        val run = activeRun(player) ?: return
        if (!run.claim(16537, player.world.currentCycle)) return
        player.setVarbit(CHEST_VARBIT, 1)
        Diaries.event(player, "plunder:chest:${run.room + 1}")
        if (rollSceptre(player, run)) return
        award(player, PlunderRules.containerArtefact(run.room, chest = true, { bound -> player.world.pick(bound) }))
        if (PlunderRules.roll(thieving(player), 130, 220, { bound -> player.world.pick(bound) })) {
            player.addXp(Skills.THIEVING, PlunderRules.rooms[run.room].containerXp.toDouble())
        } else {
            player.hit(player.world.random(1..4))
            spawnHazard(player, Npcs.SCARAB_SWARM)
        }
    }

    fun sarcophagus(player: Player) {
        val run = activeRun(player) ?: return
        if (!run.containsLoot(16547)) return
        if (player.getVarbit(SARCOPHAGUS_VARBIT) == 1) {
            if (!run.claim(16547, player.world.currentCycle)) return
            player.setVarbit(SARCOPHAGUS_VARBIT, 2)
            award(player, PlunderRules.containerArtefact(run.room, chest = false, { bound -> player.world.pick(bound) }))
            return
        }
        val low = 80 - PlunderRules.thievingLevel(run.room)
        val strength = player.skills.getCurrentLevel(Skills.STRENGTH)
        if (PlunderRules.successThreshold(strength, low, low + 190) <= 0) {
            player.message("You are not strong enough to open the sarcophagus.")
            return
        }
        schedule(player, run, animation = 4345, ticks = 5) {
            if (rollSceptre(player, run)) {
                Diaries.event(player, "plunder:sarcophagus:${run.room + 1}")
                return@schedule
            }
            val currentStrength = player.skills.getCurrentLevel(Skills.STRENGTH)
            if (!PlunderRules.roll(currentStrength, low, low + 190, { bound -> player.world.pick(bound) })) {
                player.message("You fail to open the sarcophagus.")
                sarcophagus(player)
                return@schedule
            }
            player.setVarbit(SARCOPHAGUS_VARBIT, 1)
            Diaries.event(player, "plunder:sarcophagus:${run.room + 1}")
            player.addXp(Skills.STRENGTH, PlunderRules.rooms[run.room].containerXp / 2.0)
            if (player.world.pick(9) <= run.room) spawnHazard(player, Npcs.MUMMY_2015)
        }
    }

    fun tombDoor(player: Player, obj: GameObject) {
        val run = activeRun(player) ?: return
        // ObjectPathAction runs a wall loc's option without a route too, so a door behind the trap or in another room got here.
        if (player.tile.getDistance(obj.tile) > 1) {
            player.message(Entity.YOU_CANT_REACH_THAT)
            return
        }
        val next = run.room + 1
        if (next == PlunderRules.rooms.size) {
            leave(player)
            return
        }
        val door = obj.id - 16539
        if (door !in 0..3) return
        val lockpick = player.inventory.contains(Items.LOCKPICK)
        if (door !in run.searchedDoors) {
            val bonus = if (lockpick) 30 else 0
            if (!PlunderRules.roll(thieving(player), 130 + bonus - run.room, 220 + bonus - run.room, { bound -> player.world.pick(bound) })) {
                player.message("You fail to pick the lock.")
                return
            }
            player.animate(832)
            player.addXp(Skills.THIEVING, PlunderRules.rooms[run.room].containerXp / if (lockpick) 2.0 else 1.0)
            player.setVarbit(2366 + door, 1)
        }
        val currentDoor = sites[player.world]?.doors?.get(run.room)
        val fourthDoor = door !in run.searchedDoors && run.searchedDoors.size == 3
        run.searchedDoors.add(door)
        if (door == currentDoor || fourthDoor) {
            if (!levelGate(player, next)) return
            clearHazards(player)
            run.nextRoom()
            enterRoom(player, run)
        } else {
            player.message("The door leads nowhere.")
        }
    }

    private fun enterRoom(player: Player, run: PlunderRun) {
        resetObjects(player)
        player.moveTo(PlunderRules.rooms[run.room].entry)
        player.setVarbit(ROOM_VARBIT, run.room + 1)
        player.setVarp(LEVEL_VARP, PlunderRules.thievingLevel(run.room))
    }

    private fun resetObjects(player: Player) {
        for (bit in 2346..2363) player.setVarbit(bit, 0)
        for (bit in 2366..2369) player.setVarbit(bit, 0)
    }

    private fun updateTimer(player: Player, run: PlunderRun) {
        player.setVarbit(TIME_VARBIT, PlunderRules.DURATION - run.remaining(player.world.currentCycle))
    }

    private fun activeRun(player: Player): PlunderRun? =
        player.attr[runs]?.takeIf { it.canAct(player.world.currentCycle) && insideRoom(player.tile) && player.isAlive() }

    private fun thieving(player: Player) = player.skills.getCurrentLevel(Skills.THIEVING)

    private fun levelGate(player: Player, room: Int): Boolean {
        val level = PlunderRules.thievingLevel(room)
        if (player.skills.getMaxLevel(Skills.THIEVING) >= level) return true
        player.message("You need a Thieving level of $level to enter.")
        return false
    }

    private fun schedule(player: Player, run: PlunderRun, animation: Int, ticks: Int, complete: () -> Unit) {
        val cycle = player.world.currentCycle
        if (run.begin(PlunderRun.Action(player.tile, cycle + ticks, complete), cycle)) player.animate(animation)
    }

    internal fun award(player: Player, item: Int) {
        if (!player.inventory.add(item, 1).hasSucceeded()) {
            player.message("Your inventory is full. The item falls at your feet.")
            player.world.spawn(GroundItem(item, 1, player.tile, player))
        }
    }

    private fun rollSceptre(player: Player, run: PlunderRun): Boolean {
        val world = player.world
        if (world.definitions.getNullable(ItemDef::class.java, SCEPTRE) == null) return false
        if (world.pick(PlunderRules.rooms[run.room].sceptreChance) != 0) return false
        player.message("You find a Pharaoh's sceptre! The guardian mummy throws you out.")
        leave(player)
        award(player, SCEPTRE)
        return true
    }

    private fun spawnHazard(player: Player, npcId: Int) {
        val npc = Npc(npcId, player.tile, player.world)
        npc.attr[target] = player
        npc.aggroCheck = { _, candidate -> candidate === player }
        npc.respawnOverride = false
        if (!player.world.spawn(npc)) return
        configureHazard(npc)
        val spawned = player.attr[hazards] ?: mutableListOf<Npc>().also { player.attr[hazards] = it }
        spawned.add(npc)
        npc.attack(player)
    }

    private fun configureHazard(npc: Npc) {
        val scarab = npc.id == Npcs.SCARAB_SWARM
        val stats = if (scarab) listOf(255, 5, 30, 1, 1) else listOf(90, 30, 90, 1, 1)
        npc.combatDef = npc.combatDef.copy(
            lifepoints = if (scarab) 25 else 90,
            stats = stats,
            aggressiveRadius = 4,
            attackSpeed = if (scarab) 1 else 4,
            attackStyleType = if (scarab) StyleType.SLASH else StyleType.CRUSH,
            poisonDamage = if (scarab) 3 else 0,
        )
        npc.setCurrentLifepoints(npc.combatDef.lifepoints)
        stats.forEachIndexed { index, value ->
            npc.stats.setMaxLevel(index, value)
            npc.stats.setCurrentLevel(index, value)
        }
        npc.equipmentBonuses[BonusSlot.DEFENCE_STAB.id] = 90
        npc.equipmentBonuses[BonusSlot.DEFENCE_SLASH.id] = 90
        npc.equipmentBonuses[BonusSlot.DEFENCE_CRUSH.id] = if (scarab) 5 else 30
        npc.equipmentBonuses[BonusSlot.DEFENCE_MAGIC.id] = 90
        npc.equipmentBonuses[BonusSlot.DEFENCE_RANGED.id] = if (scarab) 90 else 0
        npc.equipmentBonuses[BonusSlot.STRENGTH_BONUS.id] = if (scarab) 0 else 30
    }

    private fun clearHazards(player: Player) {
        player.attr[hazards]?.forEach { npc ->
            if (npc.isSpawned()) player.world.remove(npc)
        }
        player.attr.remove(hazards)
    }
}
