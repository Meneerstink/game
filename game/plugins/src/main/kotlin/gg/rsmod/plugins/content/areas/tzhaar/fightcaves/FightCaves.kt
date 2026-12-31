package gg.rsmod.plugins.content.areas.tzhaar.fightcaves

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedChunkSet
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.instance.InstancedMapAttribute
import gg.rsmod.game.model.instance.InstancedMapConfiguration
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.diaries.DiaryResurrection

/**
 * DIARIES-OSRS 54, elite Karamja Diary: "Resurrect with full health and restored stats once per day when you reach 0 hitpoints in the
 * TzHaar Fight Cave, allowing you to continue on with the fight" (OSRS Wiki Karamja Diary).
 */
object FightCaveResurrection : DiaryResurrection(
    Diaries.Diary.KARAMJA,
    "fight_cave_resurrected_day",
    "Your Karamja Diary saves you from death. The fight goes on!",
)

/**
 * TzHaar Fight Cave (2011): a private instanced copy of region 9551 in which 63 waves of
 * TzHaar creatures spawn from five cave mouths; wave 63 is TzTok-Jad. Leaving, dying or
 * teleporting ends the attempt and awards TokKul; killing Jad awards a Fire cape.
 *
 * Ported from the Void donor (TzhaarFightCave, TzhaarFightCaveWaves, TzHaarHealers) with
 * Novite's Matrix-derived exit tiles. Wave state persists across logout (the player resumes
 * the wave they were on, like the 2011 "logged out at the end of the wave" behaviour).
 */
object FightCaves {
    const val REGION_BASE_X = 2368
    const val REGION_BASE_Z = 5056
    const val OVERLAY_INTERFACE = 316
    const val WAVE_VARBIT = 1549
    const val WAVE_DELAY_TICKS = 10

    /**
     * FC-TOKKUL-DOOD-1712: TokKul for [completed] waves (OSRS Wiki TzHaar Fight Cave, Mod Kieren: N*(N+1), +4000 for Jad).
     * Rule from Kronos FightCaves.java:108-135 stop(): it counts the waves before the current one (lastWave = wave - 1), nothing
     * for 0; Kronos' own formula 2 + (lastWave-50)*(3+lastWave) is negative below wave 50, so the Wiki formula is used.
     */
    fun tokkulFor(completed: Int, defeatedJad: Boolean): Int =
        if (completed <= 0) 0 else completed * (completed + 1) + if (defeatedJad) 4000 else 0

    /** Waves this session finished: the wave being fought is not done yet; between waves [Session.pendingWave] is the next one. */
    fun completedWaves(session: Session, defeatedJad: Boolean): Int = when {
        defeatedJad -> FightCaveWaves.TOTAL_WAVES
        session.pendingWave != -1 -> session.pendingWave - 1
        else -> session.wave - 1
    }

    /** The wave a logout saves: the pending one between waves, else the wave being fought (it has to be fought again). */
    fun resumeWave(session: Session): Int = if (session.pendingWave != -1) session.pendingWave else session.wave

    /** FC-JADPET-1712: set on the cave's Jad when the player had the TzHaar slayer task at spawn (OSRS Wiki: pet 1/100 on task). */
    val JAD_ON_TASK = AttributeKey<Boolean>()

    val CENTRE = Tile(2400, 5088)
    val ENTRANCE = Tile(2413, 5117)
    val OUTSIDE = Tile(2438, 5168)

    val WAVE_ATTR = AttributeKey<Int>(persistenceKey = "fight_cave_wave")
    val ROTATION_ATTR = AttributeKey<Int>(persistenceKey = "fight_cave_rotation")
    val LOGOUT_WARNED = AttributeKey<Boolean>()

    /** Ticks spent on this attempt before a logout (RuneLite pauses its Fight Caves timer there). */
    val ELAPSED_ATTR = AttributeKey<Int>(persistenceKey = "fight_cave_elapsed")

    /** Live sessions keyed by player. */
    private val sessions = HashMap<Player, Session>()

    class Session(val player: Player, val map: InstancedMap) {
        var wave = 1
        var remaining = 0
        var pendingWave = -1
        var pendingTicks = 0
        val npcs = ArrayList<Npc>()
        var jad: Npc? = null
        var healersSpawned = false
        var finished = false

        /** Cycle the attempt's clock counts from: set by the first wave message of this session (RuneLite), -1 before it. */
        var clockFrom = -1

        val offsetX get() = map.area.bottomLeftX - REGION_BASE_X
        val offsetZ get() = map.area.bottomLeftZ - REGION_BASE_Z

        fun relative(tile: Tile): Tile = Tile(tile.x + offsetX, tile.z + offsetZ, tile.height)
    }

    enum class SpawnArea(val direction: Direction, val x: IntRange, val z: IntRange) {
        NORTH_WEST(Direction.NORTH_WEST, 2378..2385, 5102..5109),
        SOUTH_WEST(Direction.SOUTH_WEST, 2379..2385, 5070..5076),
        SOUTH(Direction.SOUTH, 2402..2408, 5070..5076),
        SOUTH_EAST(Direction.SOUTH_EAST, 2416..2422, 5080..5086),
        CENTRE(Direction.NONE, 2397..2403, 5085..5091),
        ;

        companion object {
            fun of(direction: Direction): SpawnArea = values().firstOrNull { it.direction == direction } ?: CENTRE
        }
    }

    fun session(player: Player): Session? = sessions[player]

    /** Client Timers & Buffs "Fight caves and inferno timers": ticks this attempt has lasted, 0 before its first wave message. */
    fun elapsedTicks(player: Player): Int {
        val from = sessions[player]?.clockFrom ?: return 0
        return if (from < 0) 0 else maxOf(1, player.world.currentCycle - from)
    }

    fun sessionFor(npc: Npc): Session? = sessions.values.firstOrNull { it.map.area.contains(npc.tile) }

    fun inCave(player: Player): Boolean = sessions[player]?.map?.area?.contains(player.tile) == true

    /** Allocates the instance and moves the player inside; [wave] is the wave to (re)start. */
    fun enter(player: Player, wave: Int, resume: Boolean) {
        gg.rsmod.plugins.content.diaries.Diaries.event(player, "fightcave:enter") // DIARIES-OSRS Karamja easy 9
        val world = player.world
        sessions.remove(player)?.let { it.finished = true }

        val chunks = InstancedChunkSet.Builder()
        for (x in 0 until 8) {
            for (z in 0 until 8) {
                for (height in 0..3) {
                    chunks.set(x, z, height, 0, Tile(REGION_BASE_X + x * 8, REGION_BASE_Z + z * 8, height))
                }
            }
        }
        val config = InstancedMapConfiguration.Builder()
            .setOwner(player.uid)
            .setExitTile(OUTSIDE)
            .addAttribute(InstancedMapAttribute.DEALLOCATE_ON_LOGOUT)
            .addAttribute(InstancedMapAttribute.DEALLOCATE_ON_DEATH)
            .build()
        val map = world.instanceAllocator.allocate(world, chunks.build(), config)
        if (map == null) {
            player.message("The cave is too crowded right now. Try again in a moment.")
            return
        }
        // N603 (15-11): no addMultiCombatRegion for the instance any more. Tile.isMulti already makes an instance tile multi through its
        // copy source, and the source region 9551 is listed in data/cfg/areas/multi.yml (ROOT_CAUSES #142). The old registration was
        // never removed, so every later instance allocated on those regions (e.g. a ToA party) became multi as well.
        val session = Session(player, map)
        session.wave = wave
        sessions[player] = session
        player.preventDeath = { inCave(player) && FightCaveResurrection.use(player) }
        player.attr[WAVE_ATTR] = wave
        if (wave == 1 || player.attr[ROTATION_ATTR] == null) {
            player.attr[ROTATION_ATTR] = 1 + world.random(FightCaveWaves.ROTATIONS - 1)
        }
        player.attr.remove(LOGOUT_WARNED)
        player.teleportTo(session.relative(if (resume) CENTRE else ENTRANCE))
        openOverlay(player, wave)
        session.pendingWave = wave
        session.pendingTicks = if (resume) 5 else WAVE_DELAY_TICKS
    }

    fun openOverlay(player: Player, wave: Int) {
        player.setVarbit(WAVE_VARBIT, wave)
        player.openInterface(dest = InterfaceDestination.PVP_OVERLAY, interfaceId = OVERLAY_INTERFACE)
    }

    /** Per-tick bookkeeping bound to a world timer. */
    fun cycle(world: World) {
        val iterator = sessions.values.iterator()
        while (iterator.hasNext()) {
            val session = iterator.next()
            val player = session.player
            if (session.finished) {
                iterator.remove()
                continue
            }
            if (!player.isOnline) {
                session.finished = true
                iterator.remove()
                continue
            }
            if (!session.map.area.contains(player.tile)) {
                // Left the cave (teleport, death teleport, exit cave).
                iterator.remove()
                leave(session, defeatedJad = false, alreadyOutside = true)
                continue
            }
            if (session.pendingWave != -1) {
                if (--session.pendingTicks <= 0) {
                    val wave = session.pendingWave
                    session.pendingWave = -1
                    startWave(session, wave)
                }
                continue
            }
            session.npcs.removeAll { !it.isSpawned() || it.isDead() }
            retarget(session)
            if (session.remaining <= 0 && session.npcs.isEmpty()) {
                onWaveCleared(session)
            }
        }
    }

    fun startWave(session: Session, wave: Int) {
        val player = session.player
        val world = player.world
        session.wave = wave
        player.attr[WAVE_ATTR] = wave
        openOverlay(player, wave)
        // FIGHTCAVES-CONTROLE (20-12): OSRS chat = a red "Wave: N" per wave (RuneLite's wave/timer plugins read it), "Final Challenge!"
        // and TzHaar-Mej-Jal's "Look out, here comes TzTok-Jad!" for Jad (Kronos FightCaves.java beginWave). The entry line
        // "You're on your own now" is only Mej-Jal's dialogue at the entrance, not a chat message.
        player.message("<col=ef1020>Wave: $wave")
        if (wave == FightCaveWaves.TOTAL_WAVES) {
            player.message("<col=ef1020>Final Challenge!")
            player.queue {
                chatNpc("Look out, here comes TzTok-Jad!", npc = Npcs.TZHAARMEJJAL, facialExpression = gg.rsmod.plugins.api.cfg.FacialExpression.ANGRY)
            }
        }
        if (session.clockFrom < 0) {
            session.clockFrom = world.currentCycle - if (wave == 1) 0 else player.attr[ELAPSED_ATTR] ?: 0
            player.attr.remove(ELAPSED_ATTR)
        }
        val ids = FightCaveWaves.npcs(wave)
        val directions = FightCaveWaves.spawns(wave, player.attr[ROTATION_ATTR] ?: 1)
        session.remaining = ids.sumOf { id -> val n: Int = if (id == Npcs.TZKEK_2736 || id == Npcs.TZKEK_2737) 3 else 1; n }
        session.healersSpawned = false
        session.jad = null
        for (i in ids.indices) {
            val id = ids[i]
            val direction = directions.getOrElse(i) { Direction.NONE }
            val tile = randomTile(session, SpawnArea.of(direction), world, size = world.definitions.get(gg.rsmod.game.fs.def.NpcDef::class.java, id).size)
            val npc = spawn(session, id, tile)
            if (id == Npcs.TZTOKJAD) {
                session.jad = npc
                if (gg.rsmod.plugins.content.skills.slayer.SlayerJad.active(player)) npc.attr[JAD_ON_TASK] = true
            }
        }
    }

    /**
     * FC-MONSTER-STIL-1712: every wave monster keeps hunting the player across the whole cave. Kronos FightCaves.java:216-222 gives
     * each spawn npc.targetPlayer(player, false).attackTargetPlayer() - a lasting target - and the Void donor has hunt_range 64.
     * Ours attacked once a tick after the spawn; a far corner spawn lost that attack (path/range) and stood still, so the wave
     * never cleared. A wave monster without a target attacks the player again; healers are left alone (they heal Jad until hit).
     */
    fun retarget(session: Session) {
        val player = session.player
        if (player.isDead()) return
        for (npc in session.npcs) {
            if (npc.id == Npcs.YTHURKOT || npc.isDead() || !npc.isSpawned()) continue
            if (npc.getCombatTarget() == null) npc.attack(player)
        }
    }

    fun spawn(session: Session, id: Int, tile: Tile): Npc {
        val world = session.player.world
        val npc = Npc(id, tile, world)
        npc.respawns = false
        npc.walkRadius = 3
        // FC-MONSTER-STIL-1712 (B3): hunts across the whole cave, also from 16+ tiles (Darkan FightCavesNPC setNoDistanceCheck(true)).
        npc.attr[gg.rsmod.plugins.content.combat.Combat.NO_DISTANCE_CHECK_ATTR] = true
        if (id == Npcs.TZKEK_2736 || id == Npcs.TZKEK_2737 || id == Npcs.TZKEK_2738) {
            // Tz-Kek recoil (OSRS Wiki "Tz-Kek": "if attacked with melee, it will reflect 1 point of damage (regardless of the damage
            // inflicted and distance)"). Was 10 - the x10 life-point value left over after hitpoints became 1:1 (ROOT_CAUSES #72).
            npc.hitModifier = { hit ->
                if (hit.hitmarks.any { it.type == gg.rsmod.plugins.api.HitType.MELEE.id && it.damage > 0 }) {
                    session.player.hit(1, gg.rsmod.plugins.api.HitType.REGULAR_HIT)
                }
            }
        }
        world.spawn(npc)
        session.npcs.add(npc)
        world.queue {
            wait(1)
            if (npc.isSpawned() && !npc.isDead()) npc.attack(session.player)
        }
        return npc
    }

    private fun randomTile(session: Session, area: SpawnArea, world: World, size: Int): Tile {
        repeat(30) {
            val x = world.random(area.x)
            val z = world.random(area.z)
            val tile = session.relative(Tile(x, z, 0))
            var clear = true
            loop@ for (dx in 0 until size) {
                for (dz in 0 until size) {
                    if (world.collision.isClipped(tile.transform(dx, dz))) { clear = false; break@loop }
                }
            }
            if (clear) return tile
        }
        return session.relative(Tile(area.x.first, area.z.first, 0))
    }

    /** Called from the plugin when a wave npc dies. */
    fun onNpcDeath(npc: Npc) {
        val session = sessionFor(npc) ?: return
        session.npcs.remove(npc)
        session.remaining--
        if (npc.id == Npcs.TZTOKJAD) {
            session.remaining = 0
            session.npcs.filter { it.id == Npcs.YTHURKOT }.forEach { healer ->
                if (healer.isSpawned()) npc.world.remove(healer)
            }
            session.npcs.removeAll { it.id == Npcs.YTHURKOT }
            leave(session, defeatedJad = true, alreadyOutside = false)
            return
        }
        if (npc.id == Npcs.TZKEK_2736 || npc.id == Npcs.TZKEK_2737) {
            // A Tz-Kek splits into two smaller Tz-Keks.
            val world = npc.world
            val tiles = listOf(Tile(npc.tile), Tile(npc.tile).transform(1, 0))
            tiles.forEach { spawn(session, Npcs.TZKEK_2738, it) }
        }
    }

    private fun onWaveCleared(session: Session) {
        if (session.wave >= FightCaveWaves.TOTAL_WAVES) return
        val player = session.player
        if (player.attr[LOGOUT_WARNED] == true) {
            // 2011 behaviour: the player asked to log out and is logged out at the end of the wave.
            player.attr[WAVE_ATTR] = session.wave + 1
            player.requestLogout()
            return
        }
        session.pendingWave = session.wave + 1
        session.pendingTicks = WAVE_DELAY_TICKS
    }

    /** OSRS Wiki "Yt-HurKot": "They spawn when TzTok-Jad falls below 150 hitpoints". */
    const val HEALERS_BELOW = 150
    const val HEALERS = 4

    /** How many healers come now: up to four in all, and none while this set is still out ([healersOut]) or Jad has [HEALERS_BELOW] or more. */
    fun healersDue(
        jadLifepoints: Int,
        healersOut: Boolean,
        alive: Int,
    ): Int = if (healersOut || jadLifepoints >= HEALERS_BELOW) 0 else (HEALERS - alive).coerceAtLeast(0)

    /**
     * Spawns the Yt-HurKot healers once Jad drops below [HEALERS_BELOW]. "If they manage to heal him to full health ... the healers that have
     * died will respawn once he is reduced to below 150 health again."
     */
    fun checkJadHealers(session: Session) {
        val jad = session.jad ?: return
        if (jad.isDead()) return
        if (jad.getCurrentLifepoints() >= jad.getMaximumLifepoints()) session.healersSpawned = false
        val due = healersDue(jad.getCurrentLifepoints(), session.healersSpawned, session.npcs.count { it.id == Npcs.YTHURKOT && it.isSpawned() && !it.isDead() })
        if (due == 0) return
        session.healersSpawned = true
        val world = jad.world
        repeat(due) {
            val tile = world.findRandomTileAround(jad.getCentreTile(), radius = 4) ?: return@repeat
            val healer = Npc(Npcs.YTHURKOT, tile, world)
            healer.respawns = false
            healer.walkRadius = 6
            healer.attr[gg.rsmod.plugins.content.combat.Combat.NO_DISTANCE_CHECK_ATTR] = true
            world.spawn(healer)
            session.npcs.add(healer)
            world.queue {
                wait(1)
                if (healer.isSpawned() && !healer.isDead()) FightCaveCombatScripts.YtHurKot.startHealing(healer, jad)
            }
        }
    }

    /**
     * Ends the attempt: TokKul for the waves completed, a Fire cape for defeating Jad, and a
     * teleport outside. [alreadyOutside] means the player left by other means (teleport/death).
     */
    fun leave(session: Session, defeatedJad: Boolean, alreadyOutside: Boolean) {
        if (session.finished) return
        session.finished = true
        sessions.remove(session.player)
        val player = session.player
        player.preventDeath = null
        val world = player.world
        val completed = completedWaves(session, defeatedJad)
        if (!defeatedJad) gg.rsmod.plugins.content.skills.slayer.SlayerJad.failed(player)
        session.npcs.forEach { if (it.isSpawned()) world.remove(it) }
        session.npcs.clear()
        player.attr.remove(WAVE_ATTR)
        player.attr.remove(ROTATION_ATTR)
        player.attr.remove(ELAPSED_ATTR)
        player.attr.remove(LOGOUT_WARNED)
        // FC-COOLDOWN-1712: no re-entry wait (OSRS Wiki TzHaar Fight Cave, 12 August 2026: "You can now re-enter the Fight Caves
        // immediately after leaving, with no cooldown"; Kronos FightCaves.java has none either).
        player.closeInterface(dest = InterfaceDestination.PVP_OVERLAY)
        if (!alreadyOutside) {
            player.teleportTo(OUTSIDE)
        }
        var tokkul = tokkulFor(completed, defeatedJad)
        if (defeatedJad) {
            addOrDrop(player, Item(Items.FIRE_CAPE))
            runCatching { gg.rsmod.plugins.content.quests.tab.CollectionLog.record(player, gg.rsmod.plugins.content.quests.tab.DropSources.forNpc(player, 2745)?.key ?: "jad", listOf(Items.FIRE_CAPE to 1)) }
        }
        // DIARIES-OSRS Karamja elite (OSRS Wiki "Karamja Diary"): "Double Tokkul from the TzHaar Fight Cave".
        if (gg.rsmod.plugins.content.diaries.Diaries.hasClaimed(player, gg.rsmod.plugins.content.diaries.Diaries.Diary.KARAMJA, gg.rsmod.plugins.content.diaries.Diaries.Tier.ELITE)) tokkul *= 2
        if (tokkul > 0) addOrDrop(player, Item(Items.TOKKUL, tokkul))
        world.queue {
            wait(1)
            if (!player.isOnline) return@queue
            if (defeatedJad) {
                player.message("<col=ff0000>You were victorious!!")
                player.message("TzHaar-Mej-Jal: You even defeated TzTok-Jad, I am most impressed! Please accept this gift as a reward.")
            } else if (tokkul > 0) {
                player.message("TzHaar-Mej-Jal: Well done in the cave, here, take TokKul as a reward.")
            } else {
                player.message("TzHaar-Mej-Jal: Well I suppose you tried... better luck next time.")
            }
        }
        world.instanceAllocator.release(world, session.map)
    }

    private fun addOrDrop(player: Player, item: Item) {
        val result = player.inventory.add(item)
        if (!result.hasSucceeded()) {
            val left = item.amount - result.completed
            if (left > 0) {
                player.world.spawn(GroundItem(item.id, left, player.tile, player))
            }
        }
    }

    /** Logout: drop the live session without rewards; the saved wave attribute resumes it later. */
    fun clearSession(player: Player) {
        val session = sessions.remove(player) ?: return
        session.finished = true
        player.preventDeath = null
        val world = player.world
        session.npcs.forEach { if (it.isSpawned()) world.remove(it) }
        session.npcs.clear()
        world.instanceAllocator.release(world, session.map)
    }

    fun clearAll() {
        sessions.values.forEach { it.finished = true }
        sessions.clear()
    }
}
