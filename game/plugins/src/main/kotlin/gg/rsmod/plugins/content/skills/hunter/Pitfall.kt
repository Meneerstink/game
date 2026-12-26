package gg.rsmod.plugins.content.skills.hunter

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.skills.agility.exactMove
import java.lang.ref.WeakReference

/**
 * HUNTER-GATEN: PITFALL (OSRS Pitfall trap wiki; donor 2009scape skill/hunter/pitfall/HunterPitfall.kt). The pits in the map are 2x2
 * multilocs (19253-19268) whose per-player varbit (2958-2973) shows: 0 Pit (Trap), 1 Spiked pit (Jump, Dismantle), 2 falling,
 * 3 Collapsed trap with the beast (Dismantle = loot). The parent group decides the beast: 19253-19258 kyatt (Rellekka), 19259-19263
 * larupia (Feldip), 19264-19268 graahk (Karamja). Trap = Hunter 31, knife + logs (one log used). Tease a beast with a teasing stick:
 * it chases the player (no combat defs in our cache: it follows, it does not hit - BUGLIJST sectie 3 PITFALL-KEUZES); jump the
 * spiked pit with the beast close behind = level roll, success = the beast falls in. A set pit collapses after 2 minutes unused.
 */
object Pitfall {
    enum class Beast(val npc: Int, val level: Int, val xp: Double, val fur: Int, val tatty: Int, val parents: IntRange) {
        LARUPIA(Npcs.SPINED_LARUPIA, 31, 180.0, Items.LARUPIA_FUR, Items.TATTY_LARUPIA_FUR, 19259..19263),
        GRAAHK(Npcs.HORNED_GRAAHK, 41, 240.0, Items.GRAAHK_FUR, Items.TATTY_GRAAHK_FUR, 19264..19268),
        KYATT(Npcs.SABRETOOTHED_KYATT, 55, 300.0, Items.KYATT_FUR, Items.TATTY_KYATT_FUR, 19253..19258),
        ;

        val label get() = when (this) { LARUPIA -> "spined larupia"; GRAAHK -> "horned graahk"; KYATT -> "sabre-toothed kyatt" }

        companion object {
            fun byNpc(id: Int) = values().firstOrNull { it.npc == id }
            fun byParent(id: Int) = values().firstOrNull { id in it.parents }
        }
    }

    const val LEVEL = 31
    const val PIT = 19227
    const val SPIKED = 19228
    val CAUGHT = listOf(19231, 19232, 19233)
    const val STATE_SET = 1
    const val STATE_CAUGHT = 3
    const val COLLAPSE_TICKS = 200
    const val CHASE_TICKS = 100
    const val JUMP_ANIM = 1603
    const val BEAST_JUMP_ANIM = 5232

    private val TEASED = AttributeKey<WeakReference<Npc>>()
    private val LAST_PIT = AttributeKey<Tile>()
    private val SET_AT = AttributeKey<HashMap<Tile, Int>>()

    private fun varbit(p: Player, pit: GameObject): Int = pit.getDef(p.world.definitions).varbit

    private fun setState(p: Player, pit: GameObject, state: Int) {
        val vb = varbit(p, pit)
        if (vb > 0) p.setVarbit(vb, state)
    }

    private fun state(p: Player, pit: GameObject): Int = varbit(p, pit).let { if (it > 0) p.getVarbit(it) else 0 }

    private fun setPits(p: Player): HashMap<Tile, Int> = p.attr[SET_AT] ?: HashMap<Tile, Int>().also { p.attr[SET_AT] = it }

    /** Login: the pit varbits are saved with the varps but the traps are not - every pit starts empty again (no ghost catch). */
    fun login(p: Player) {
        for (vb in 2958..2973) if (p.getVarbit(vb) != 0) p.setVarbit(vb, 0)
    }

    /** 'Trap' on a Pit. */
    fun trap(p: Player, pit: GameObject) {
        if (state(p, pit) != 0) return
        if (p.skills.getCurrentLevel(Skills.HUNTER) < LEVEL) {
            p.filterableMessage("You need a Hunter level of $LEVEL to set a pitfall trap.")
            return
        }
        val max = HunterCreatures.maxTraps(p.skills.getCurrentLevel(Skills.HUNTER), false)
        if (setPits(p).size >= max) {
            p.filterableMessage("You can't set up more than $max pitfall traps at your Hunter level.")
            return
        }
        if (!p.inventory.contains(Items.KNIFE)) {
            p.filterableMessage("You need some logs and a knife to set a pitfall trap.")
            return
        }
        val log = Deadfalls.LOGS.firstOrNull { p.inventory.contains(it) }
        if (log == null || !p.inventory.remove(log, 1, assureFullRemoval = true).hasSucceeded()) {
            p.filterableMessage("You need some logs and a knife to set a pitfall trap.")
            return
        }
        p.animate(5208)
        p.playSound(Sfx.HUNTING_PLACEBRANCHES)
        setState(p, pit, STATE_SET)
        val tile = Tile(pit.tile)
        val stamp = p.world.currentCycle
        setPits(p)[tile] = stamp
        p.filterableMessage("You set up the pitfall trap.")
        p.world.queue {
            wait(COLLAPSE_TICKS)
            if (p.isOnline && setPits(p)[tile] == stamp && state(p, pit) == STATE_SET) {
                setPits(p).remove(tile)
                setState(p, pit, 0)
                p.filterableMessage("Your pitfall trap has collapsed.")
            }
        }
    }

    /** 'Tease' on a beast: it chases the player for a while. */
    fun tease(p: Player, npc: Npc) {
        val beast = Beast.byNpc(npc.id) ?: return
        if (p.skills.getCurrentLevel(Skills.HUNTER) < beast.level) {
            p.filterableMessage("You need a Hunter level of ${beast.level} to hunt ${beast.label}s.")
            return
        }
        if (!p.inventory.contains(Items.TEASING_STICK) && !p.equipment.contains(Items.TEASING_STICK)) {
            p.filterableMessage("You need a teasing stick to hunt ${beast.label}s.")
            return
        }
        p.attr[TEASED] = WeakReference(npc)
        p.playSound(Sfx.HUNTING_TEASE_FELINE)
        p.filterableMessage("You tease the ${beast.label}.")
        npc.facePawn(p)
        p.world.queue {
            var t = 0
            while (t < CHASE_TICKS && p.isOnline && !npc.invisible && p.attr[TEASED]?.get() === npc) {
                if (maxOf(Math.abs(npc.tile.x - p.tile.x), Math.abs(npc.tile.z - p.tile.z)) > 1) npc.walkTo(p.tile)
                wait(2)
                t += 2
            }
            if (p.attr[TEASED]?.get() === npc) p.attr.remove(TEASED)
            npc.resetFacePawn()
        }
    }

    /** The 2x2 pit side the player stands on decides the jump: across the pit to the far side (3 tiles). */
    private fun jumpDir(p: Player, pit: GameObject): Direction? {
        val x0 = pit.tile.x
        val z0 = pit.tile.z
        val px = p.tile.x
        val pz = p.tile.z
        return when {
            px == x0 - 1 && pz in z0..z0 + 1 -> Direction.EAST
            px == x0 + 2 && pz in z0..z0 + 1 -> Direction.WEST
            pz == z0 - 1 && px in x0..x0 + 1 -> Direction.NORTH
            pz == z0 + 2 && px in x0..x0 + 1 -> Direction.SOUTH
            else -> null
        }
    }

    /** 'Jump' on a Spiked pit (state 1). */
    fun jump(p: Player, pit: GameObject) {
        if (state(p, pit) != STATE_SET) return
        val dir = jumpDir(p, pit)
        if (dir == null) {
            p.filterableMessage("You can't jump the pit from here.")
            return
        }
        val start = Tile(p.tile)
        val dest = start.step(dir, 3)
        val npc = p.attr[TEASED]?.get()
        val beast = npc?.let { Beast.byNpc(it.id) }
        p.queue {
            p.playSound(Sfx.HUNTING_JUMP)
            p.animate(JUMP_ANIM)
            exactMove(p, dest, delay = 40, direction = dir)
            if (npc == null || beast == null || npc.invisible || Beast.byParent(pit.id) != beast ||
                maxOf(Math.abs(npc.tile.x - start.x), Math.abs(npc.tile.z - start.z)) > 3
            ) {
                return@queue
            }
            if (npc.attr[LAST_PIT] == pit.tile) {
                p.filterableMessage("The ${beast.label} won't jump the same pit twice in a row.")
                return@queue
            }
            val chance = interpolate(128, 250, (gg.rsmod.plugins.content.skills.summoning.SummoningBoosts.effectiveLevel(p, Skills.HUNTER) - beast.level + 1).coerceIn(1, 99))
            if (p.world.random(255) < chance) {
                p.attr.remove(TEASED)
                npc.attr.remove(LAST_PIT)
                npc.stopMovement()
                npc.invisible = true
                p.world.queue {
                    wait(HunterCreatures.RESPAWN_TICKS)
                    npc.teleportTo(npc.spawnTile)
                    npc.invisible = false
                }
                setPits(p).remove(Tile(pit.tile))
                setState(p, pit, STATE_CAUGHT)
                p.playSound(Sfx.HUNTING_PITFALL_COLLAPSE)
                p.filterableMessage("The ${beast.label} falls into the pit!")
            } else {
                npc.teleportTo(dest.step(dir, 1))
                npc.animate(BEAST_JUMP_ANIM)
                p.playSound(Sfx.HUNTING_BIGCAT_JUMP)
                npc.attr[LAST_PIT] = Tile(pit.tile)
                p.filterableMessage("The ${beast.label} leaps over the pit.")
            }
        }
    }

    /** 'Dismantle' on a Spiked pit (nothing back) or on a Collapsed trap (the catch). */
    fun dismantle(p: Player, pit: GameObject) {
        val s = state(p, pit)
        if (s == STATE_SET) {
            setPits(p).remove(Tile(pit.tile))
            setState(p, pit, 0)
            p.playSound(Sfx.HUNTING_TAKEBRANCHES)
            p.filterableMessage("You dismantle the pitfall trap.")
            return
        }
        if (s != STATE_CAUGHT) return
        val beast = Beast.byParent(pit.id) ?: return
        if (p.inventory.freeSlotCount < 2) {
            p.filterableMessage("You don't have enough inventory space. You need 2 more free slots.")
            return
        }
        setState(p, pit, 0)
        p.playSound(Sfx.HUNTING_TAKEBRANCHES)
        p.addXp(Skills.HUNTER, beast.xp, checkBrawlingGloves = true)
        p.inventory.add(Items.BIG_BONES, 1)
        val good = p.world.random(255) < interpolate(128, 250, (gg.rsmod.plugins.content.skills.summoning.SummoningBoosts.effectiveLevel(p, Skills.HUNTER) - beast.level + 1).coerceIn(1, 99))
        p.inventory.add(if (good) beast.fur else beast.tatty, 1)
        p.filterableMessage("You've caught a ${beast.label}!")
        gg.rsmod.plugins.content.diaries.Diaries.event(p, "hunt:${beast.label}")
        gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilDrops.rollGathering(p)
    }
}
