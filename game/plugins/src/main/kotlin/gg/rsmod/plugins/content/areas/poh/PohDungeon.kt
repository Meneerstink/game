package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.AreaSound
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.isAttacking

/**
 * SPELER-20261231-17 (owner 'tangle vine poh niet ok ook teleport trap poh niet ok') and 'construction volledig afmaken': the house dungeon.
 * The guards and monsters were statues, the traps did nothing, the lever and the treasure chests only answered with a line.
 *
 * After the donor TSPS-241 `Dungeon.Construction.js` / `ThroneRoom.Construction.js` (OSRS Wiki and rsprox captures) and Darkan `HouseNPCs`
 * (rev 727: the npc of every guard). In OSRS the dungeon only hurts visitors, in the challenge mode of the throne room's lever. Nobody else
 * comes into a house here, so in challenge mode the OWNER runs his own dungeon: guards attack, traps spring, doors are locked and the
 * oubliette's floor hurts. Without challenge mode the guards stand still and nothing hurts, as for an OSRS owner.
 */
object PohDungeon {
    /** Statue loc (building mode) -> its npc (Darkan HouseNPCs, rev 727 = this cache). */
    val MONSTERS: Map<Int, Int> =
        mapOf(
            13366 to 3581, 13367 to 3582, 13368 to 3583, 13369 to 3584, 13370 to 3585, 2715 to 3586, 13372 to 3588,
            13378 to 3593, 13374 to 3589, 13377 to 3592, 13376 to 3591, 13375 to 3590, 13373 to 3594,
        )

    val GUARD_NPCS: Set<Int> = MONSTERS.values.toSet()

    /** Attack, block and death sequence of the guards whose definition had none (or another skeleton's), by their own names in the cache. */
    val ANIMS: Map<Int, Triple<Int, Int, Int>> =
        mapOf(
            3582 to Triple(6562, 6563, 6564),
            3584 to Triple(1158, 285, 287),
            3591 to Triple(1341, 1340, 1342),
            3592 to Triple(9245, 9242, 9239),
            3593 to Triple(64, 65, 67),
            3594 to Triple(3709, 3710, 3711),
        )

    /** The house's baby red dragon has the old skeleton (bdrag_*) and OSRS's 50 hitpoints; its shared row is that of the newer, bigger ones. */
    const val BABY_DRAGON = 3588

    enum class Trap(val loc: Int) {
        SPIKE(13356),
        MAN(13357),
        TANGLE(13358),
        MARBLE(13359),
        TELEPORT(13360),
    }

    private val TRAPS = Trap.values().associateBy { it.loc }

    /** Oubliette floors that hurt in challenge mode: loc -> damage in hitpoints (TSPS OUBLIETTE_FLOORS). */
    private val HAZARDS: Map<Int, IntRange> =
        mapOf(13334 to 1..5, 13335 to 1..5, 13336 to 1..5, 13331 to 1..3, 13332 to 1..3, 13333 to 1..3, 13337 to 2..8)

    private const val HAZARD_INTERVAL = 4

    private const val TANGLE_TICKS = 8
    private const val TANGLE_START_GFX = 617
    private const val TANGLE_LOOP_GFX = 619
    private const val TANGLE_END_GFX = 618
    private const val SPIKE_GFX = 615
    private const val MAN_GFX = 616
    private const val MARBLE_GFX = 620
    // The human side of each trap: human_spike_trap_hit / _miss, human_man_trap_hit, human_plant_trap_hit_start / _loop / _end, human_marble_trap_hit.
    private const val SPIKE_ANIM = 3626
    private const val AVOID_ANIM = 3627
    private const val MAN_ANIM = 3630
    private const val TANGLE_ANIM = 3634
    private const val TANGLE_LOOP_ANIM = 3636
    private const val TANGLE_END_ANIM = 3635
    private const val MARBLE_ANIM = 3639
    private const val PICK_ANIM = 3692
    private const val FORCE_ANIM = 3693
    private const val PULL_ANIM = 3611

    // Sounds by their official names (RuneLite SoundEffectID / osrs-dumps synth.sym).
    private const val POH_MAN_TRAP = 931
    private const val POH_MAN_TRAP_AVOID = 954
    private const val POH_FORCE_DOOR = 947
    private const val POH_MARBLES = 956
    private const val POH_MARBLES_AVOID = 957
    private const val POH_PITFALL_SPIKES = 959
    private const val POH_PORTAL_SHRINK = 967
    private const val POH_TANGLEVINE = 981
    private const val POH_TANGLEVINE_END = 980
    private const val POH_TELEPORT = 984
    private const val CHEST_OPEN = 52
    private const val UNLOCK = 2419

    private class State(val map: InstancedMap) {
        val monsters = ArrayList<Npc>()
        var challenge = false
        var last: Tile? = null
        val open = HashSet<Tile>()
    }

    private val STATE = AttributeKey<State>()
    val GUARD_ATTR = AttributeKey<Boolean>()
    val TICK = TimerKey()

    private fun state(player: Player): State? {
        val map = player.world.instanceAllocator.getMap(player.tile) ?: return null
        if (!PlayerHouse.ownsHouseAt(player)) return null
        player.attr[STATE]?.let { if (it.map === map) return it }
        return State(map).also { player.attr[STATE] = it }
    }

    fun inChallenge(player: Player): Boolean = state(player)?.challenge == true

    private fun loot(player: Player) = player.attr[TREASURE_ATTR] ?: 0

    /** Outside building mode every guard statue makes place for its npc; after entering, building or removing. */
    fun refresh(player: Player) {
        val world = player.world
        player.attr[STATE]?.monsters?.forEach { if (it.isSpawned()) world.remove(it) }
        player.attr[STATE]?.monsters?.clear()
        val state = state(player) ?: return
        if (PlayerHouse.isBuildMode(player)) {
            state.challenge = false
            return
        }
        val area = PlayerHouse.houseAreaOf(player) ?: return
        val style = PlayerHouse.styleOf(player)
        val built = PohRooms.furniture(player)
        PohRooms.rooms(player).filter { it.type.kind == PohRooms.Kind.DUNGEON }.forEach { room ->
            val corner = PohRooms.cornerOf(area.bottomLeftX, area.bottomLeftZ, room.x, room.z, room.plane)
            PohRooms.spots(world, style, room, corner).forEach spot@{ spot ->
                val loc = built[spot.key(room)]?.let { PohRooms.placedObj(it, style) } ?: return@spot
                val npcId = MONSTERS[loc] ?: return@spot
                val tile = spot.pieceTile(world, loc)
                PohRooms.objectsAt(world, tile).filter { it.id == loc }.forEach { world.remove(it) }
                val npc = Npc(npcId, tile, world)
                npc.walkRadius = 0
                npc.respawnOverride = false
                npc.setSpawnFacing(PohDummies.facing(spot.houseRot))
                npc.attr[GUARD_ATTR] = true
                world.spawn(npc)
                // After the spawn: the global spawn hook writes its own check. [tick] sends them at the owner in challenge mode.
                npc.aggroCheck = { _, _ -> false }
                if (npcId == BABY_DRAGON) {
                    npc.combatDef = npc.combatDef.copy(lifepoints = 50, attackAnimation = 25, blockAnimation = 26, deathAnimation = listOf(28))
                    npc.setCurrentLifepoints(50)
                }
                state.monsters.add(npc)
            }
        }
    }

    /** True when [npc] is a guard of a house: it only fights in challenge mode and drops nothing. */
    fun isGuard(npc: Npc): Boolean = npc.attr[GUARD_ATTR] == true

    // ---- the throne room lever ----

    fun lever(
        player: Player,
        option: String,
        lever: GameObject,
    ) {
        if (!PlayerHouse.ownsHouseAt(player)) {
            player.message("Only the owner of the house can pull the lever.")
            return
        }
        if (PlayerHouse.isBuildMode(player)) {
            player.message("You cannot do this while in building mode.")
            return
        }
        player.animate(PULL_ANIM)
        player.playSound(Sfx.LEVER)
        if (option == "challenge-mode") challenge(player) else trapdoor(player, lever)
    }

    private fun challenge(player: Player) {
        val state = state(player) ?: return
        state.challenge = !state.challenge
        state.last = player.tile
        if (state.challenge) {
            player.message("Challenge mode is on.")
            if (loot(player) > 0) player.message("Treasure: Coins x ${amount(loot(player))}")
            player.message("The dungeon now treats you as an intruder: its guards attack, its traps spring and its doors are locked.")
            player.timers[TICK] = 1
        } else {
            player.message("Challenge mode has ended.")
            state.monsters.forEach { if (it.isSpawned()) gg.rsmod.plugins.content.combat.Combat.reset(it) }
        }
    }

    /** "Pull": the floor trap under the throne room works on whoever stands on it - here the owner himself never does, so it says so. */
    private fun trapdoor(
        player: Player,
        lever: GameObject,
    ) {
        val room = PohRooms.builtAt(player, lever.tile) ?: return
        val floor =
            PohRooms.furniture(player).entries.firstOrNull { (key, value) ->
                key.startsWith("${room.x},${room.z},${room.plane}:") && PohRooms.decoKey(value) in FLOOR_TRAPS
            }?.let { PohRooms.decoKey(it.value) }
        when {
            floor == null -> player.message("There is no fiendish mechanism for the lever to activate.")
            floor == "FLOOR_TRAP" ->
                if (PohRooms.roomAt(player, room.x, room.z, PohRooms.DUNGEON)?.type == PohRooms.RoomType.OUBLIETTE) {
                    player.message("The trapdoor opens, but nobody is standing on it.")
                } else {
                    player.message("You must build an oubliette below your throne room for the trapdoor to function.")
                }
            else -> player.message("The cage drops, but nobody is standing under it.")
        }
    }

    private val FLOOR_TRAPS = setOf("STEEL_CAGE", "FLOOR_TRAP", "MAGIC_CIRCLE", "MAGIC_CAGE")

    // ---- every tick of a challenge ----

    fun tick(player: Player) {
        val state = player.attr[STATE] ?: return
        if (!state.challenge) return
        val here = state(player)
        if (here !== state || player.isDead()) {
            state.challenge = false
            return
        }
        player.timers[TICK] = 1
        val tile = player.tile
        val objects = PohRooms.objectsAt(player.world, tile)
        val moved = state.last != tile
        val from = state.last
        state.last = tile
        if (moved) objects.firstNotNullOfOrNull { TRAPS[it.id] }?.let { spring(player, it, from) }
        PohRooms.builtAt(player, tile)?.let { room ->
            state.monsters.filter { it.isSpawned() && !it.isDead() && !it.isAttacking() && PohRooms.builtAt(player, it.tile) == room }.forEach { it.attack(player) }
        }
        if (player.world.random(HAZARD_INTERVAL - 1) == 0) objects.firstNotNullOfOrNull { HAZARDS[it.id] }?.let { hurt(player, it) }
    }

    private fun hurt(
        player: Player,
        range: IntRange,
    ) {
        player.hit(damage = player.world.random(range))
    }

    private fun sound(
        player: Player,
        id: Int,
    ) = player.world.spawn(AreaSound(player.tile, id, 5, 1))

    /** One trap under [player]; Agility avoids it more often the higher it is (OSRS Wiki). */
    internal fun spring(
        player: Player,
        trap: Trap,
        from: Tile?,
    ) {
        if (player.world.random(199) < player.skills.getCurrentLevel(Skills.AGILITY)) {
            sound(player, if (trap == Trap.MARBLE) POH_MARBLES_AVOID else POH_MAN_TRAP_AVOID)
            player.animate(AVOID_ANIM)
            player.message("You avoid the trap.")
            return
        }
        player.stopMovement()
        when (trap) {
            Trap.SPIKE -> {
                sound(player, POH_PITFALL_SPIKES)
                player.animate(SPIKE_ANIM)
                player.graphic(SPIKE_GFX)
                hurt(player, 2..6)
                player.message("Spikes shoot out of the floor!")
                if (from != null && from != player.tile && from.isWithinRadius(player.tile, 1)) later(player, 2) { player.moveTo(from) }
            }
            Trap.MAN -> {
                sound(player, POH_MAN_TRAP)
                player.animate(MAN_ANIM)
                player.graphic(MAN_GFX)
                hurt(player, 9..12)
                player.message("A trap snaps shut on your leg!")
            }
            Trap.TANGLE -> {
                sound(player, POH_TANGLEVINE)
                player.animate(TANGLE_ANIM)
                player.graphic(TANGLE_START_GFX)
                player.message("Vines tangle around your legs!")
                player.lock = LockState.DELAY_ACTIONS
                player.world.queue {
                    wait(2)
                    if (player.isOnline) {
                        player.animate(TANGLE_LOOP_ANIM)
                        player.graphic(TANGLE_LOOP_GFX)
                    }
                    wait(TANGLE_TICKS - 2)
                    if (player.isOnline) {
                        player.animate(TANGLE_END_ANIM)
                        player.graphic(TANGLE_END_GFX)
                        sound(player, POH_TANGLEVINE_END)
                    }
                    player.unlock()
                }
            }
            Trap.MARBLE -> {
                sound(player, POH_MARBLES)
                player.animate(MARBLE_ANIM)
                player.graphic(MARBLE_GFX)
                player.skills.decrementCurrentLevel(Skills.AGILITY, 3, capped = false)
                player.message("A marble block falls on you, leaving you bruised.")
            }
            Trap.TELEPORT -> {
                sound(player, POH_TELEPORT)
                val spot = oubliette(player)
                if (spot == null) {
                    player.message("The trap flickers, but there is no oubliette for it to take you to.")
                    return
                }
                player.graphic(gg.rsmod.plugins.api.cfg.Gfx.SMOKE_PUFF_TELEPORT)
                player.message("You are teleported into the oubliette!")
                later(player, 1) { player.moveTo(spot) }
            }
        }
    }

    private fun later(
        player: Player,
        ticks: Int,
        action: () -> Unit,
    ) {
        val state = player.attr[STATE] ?: return
        player.world.queue {
            wait(ticks)
            if (player.isOnline && !player.isDead() && state(player) === state) action()
        }
    }

    /** A free tile in the first oubliette of the house. */
    private fun oubliette(player: Player): Tile? {
        val room = PohRooms.rooms(player).firstOrNull { it.type == PohRooms.RoomType.OUBLIETTE } ?: return null
        val area = PlayerHouse.houseAreaOf(player) ?: return null
        val corner = PohRooms.cornerOf(area.bottomLeftX, area.bottomLeftZ, room.x, room.z, room.plane)
        return listOf(3 to 3, 4 to 4, 3 to 4, 4 to 3, 2 to 2, 5 to 5).map { (x, z) -> corner.transform(x, z) }.let { tiles ->
            // isClipped is also true beside the cage bars: the middle is the way out when the whole floor lies behind them.
            tiles.firstOrNull { !player.world.collision.isClipped(it) } ?: tiles.first()
        }
    }

    // ---- locked doors ----

    private class Lock(val low: Double, val high: Double, val pickLow: Double, val pickHigh: Double, val xp: Double)

    private val OAK = Lock(4.0, 98.0, 24.0, 98.0, 10.0)
    private val STEEL = Lock(2.3, 49.2, 21.9, 49.2, 15.0)
    private val MARBLE = Lock(1.17, 19.92, 20.7, 19.92, 20.0)
    private val LOCKS: Map<Int, Lock> =
        mapOf(
            13344 to OAK, 13345 to OAK, 13346 to STEEL, 13347 to STEEL, 13348 to MARBLE, 13349 to MARBLE,
            13314 to OAK, 13317 to STEEL, 13320 to STEEL, 13323 to MARBLE, 13326 to MARBLE,
        )

    /** A dungeon or cage door clicked in challenge mode; true when the player may pass now. OSRS Wiki odds, from level 1 to 99. */
    fun mayPass(
        player: Player,
        door: GameObject,
        option: String,
    ): Boolean {
        val state = state(player) ?: return true
        val lock = LOCKS[door.id] ?: return true
        if (!state.challenge || door.tile in state.open) return true
        val skill =
            when (option) {
                "pick-lock" -> Skills.THIEVING
                "force" -> Skills.STRENGTH
                else -> {
                    player.message("The door is locked.")
                    return false
                }
            }
        val withPick = skill == Skills.THIEVING && player.inventory.contains(Items.LOCKPICK)
        val low = if (withPick) lock.pickLow else lock.low
        val high = if (withPick) lock.pickHigh else lock.high
        val chance = low + (high - low) * (player.skills.getCurrentLevel(skill).coerceAtMost(99) - 1) / 98
        player.animate(if (skill == Skills.THIEVING) PICK_ANIM else FORCE_ANIM)
        player.playSound(if (skill == Skills.THIEVING) UNLOCK else POH_FORCE_DOOR)
        if (player.world.randomDouble() * 100 >= chance) {
            player.message(if (skill == Skills.THIEVING) "You fail to pick the lock." else "You fail to force the door open.")
            return false
        }
        state.open.add(door.tile)
        player.addXp(skill, lock.xp)
        player.message(if (skill == Skills.THIEVING) "You pick the lock." else "You force the door open.")
        return true
    }

    // ---- the treasure room's chests ----

    /** Closed chest -> how many coins the treasure may be (OSRS Wiki); every chest of the house holds the same treasure. */
    val CHESTS: Map<Int, Int> = mapOf(13283 to 10_000, 13285 to 20_000, 13287 to 50_000, 13289 to 75_000, 13291 to 100_000)
    private val TREASURE_ATTR = AttributeKey<Int>(persistenceKey = "poh_treasure")
    private const val CHEST_ANIM = 537
    private const val OPEN_TICKS = 9

    private fun amount(coins: Int) = "%,d".format(java.util.Locale.US, coins)

    fun fillChest(
        player: Player,
        chest: Int,
    ) {
        val limit = CHESTS[chest] ?: return
        if (!PlayerHouse.ownsHouseAt(player)) return
        val room = limit - loot(player)
        if (room <= 0) {
            player.message("The chest can't hold a treasure of more than ${amount(limit)} coins.")
            return
        }
        val coins = minOf(room, player.inventory.getItemCount(Items.COINS_995))
        if (coins <= 0 || !player.inventory.remove(Items.COINS_995, coins).hasSucceeded()) return
        player.attr[TREASURE_ATTR] = loot(player) + coins
        player.message("You put ${amount(coins)} coins into the treasure chest.")
    }

    /** Open: the chest stands open for a moment; its treasure comes out once the room's guardian is dead (or without challenge mode). */
    fun openChest(
        player: Player,
        chest: GameObject,
    ) {
        val state = state(player) ?: return
        val world = player.world
        if (state.challenge && guardianAlive(player, state, chest.tile)) {
            player.message("The guardian won't let you near the treasure.")
            return
        }
        player.animate(CHEST_ANIM)
        player.playSound(CHEST_OPEN)
        val open = DynamicObject(chest.id + 1, chest.type, chest.rot, chest.tile)
        world.remove(chest)
        world.spawn(open)
        world.queue {
            wait(OPEN_TICKS)
            if (PohRooms.objectsAt(world, open.tile).any { it.id == open.id }) {
                world.remove(open)
                world.spawn(DynamicObject(chest.id, chest.type, chest.rot, chest.tile))
            }
        }
        takeTreasure(player)
    }

    fun takeTreasure(player: Player) {
        val coins = loot(player)
        if (coins <= 0) {
            player.message("The chest is empty. Use coins on it to put a treasure inside.")
            return
        }
        // The whole treasure or none: a full inventory or a nearly full coin stack must not swallow a part of it.
        if (!player.inventory.add(Items.COINS_995, coins, assureFullInsertion = true).hasSucceeded()) {
            player.message("You don't have enough inventory space.")
            return
        }
        player.attr[TREASURE_ATTR] = 0
        player.message("In the chest you find ${amount(coins)} coins!")
    }

    /** The treasure of a chest that is taken down, for the owner to get back. */
    fun emptyChest(player: Player): Int = loot(player).also { player.attr[TREASURE_ATTR] = 0 }

    private val GUARDIANS = setOf(3593, 3589, 3592, 3591, 3590)

    private fun guardianAlive(
        player: Player,
        state: State,
        at: Tile,
    ): Boolean {
        val room = PohRooms.builtAt(player, at) ?: return false
        return state.monsters.any { it.isSpawned() && !it.isDead() && it.id in GUARDIANS && PohRooms.builtAt(player, it.tile) == room }
    }

    // ---- the oubliette cage ----

    /** "Build-in" on an oubliette cage (OSRS op 4): the floor inside the cage, whose tiles cannot be reached through the bars. */
    suspend fun buildInCage(
        task: QueueTask,
        cage: GameObject,
    ) {
        val player = task.player
        if (!PohBuild.requireBuildMode(player)) return
        val room = PohRooms.builtAt(player, cage.tile) ?: return
        val corner = PlayerHouse.cellCorner(cage.tile) ?: return
        val floors = PohRooms.spots(player.world, PlayerHouse.styleOf(player), room, corner).filter { it.hotspot.key in FLOOR_HOTSPOTS }
        if (floors.isEmpty()) return
        val built = PohRooms.furniture(player)
        if (floors.any { built[it.key(room)] != null }) PohConstruct.removeFurniture(task, room, floors.first { built[it.key(room)] != null })
        else PohConstruct.buildFurniture(task, room, floors.first())
    }

    private val FLOOR_HOTSPOTS = setOf("FLOOR_MID", "FLOOR_SIDE", "FLOOR_CORNER", "OUBLIETTE_FLOOR", "OUBLIETTE_FLOOR_1")
}
