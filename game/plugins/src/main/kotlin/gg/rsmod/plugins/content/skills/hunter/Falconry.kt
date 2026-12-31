package gg.rsmod.plugins.content.skills.hunter

import gg.rsmod.game.message.impl.HintArrowMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import java.util.concurrent.ConcurrentHashMap

/**
 * HUNTER-GATEN: FALCONRY (OSRS Wiki 'Falconry'; donor 2009scape skill/hunter/falconry: FalconCatch, FalconryCatchPulse,
 * FalconryActivityPlugin, PiscFalconryListener). Piscatoris falconry area: Matthias lends a falcon for 500 coins (Hunter 43, hands,
 * weapon and shield slots free). 'Catch' on a kebbit sends the falcon (glove 10024 with bird -> 10023 empty glove); after the flight a
 * success roll: caught = a Gyr Falcon (5094) sits on the prey for its owner, 'Retrieve' gives the fur + bones + Hunter xp and the bird
 * back on the glove; missed = bird back at once. An unretrieved falcon leaves after 100 ticks (donor) and flies back to Matthias.
 * Leaving the area (any way but logout) takes the glove away (donor PiscFalconryListener; OSRS: the falcon is returned).
 */
object Falconry {
    enum class Catch(val npc: Int, val level: Int, val xp: Double, val fur: Int, val low: Int, val high: Int) {
        SPOTTED(Npcs.SPOTTED_KEBBIT, 43, 104.0, Items.SPOTTED_KEBBIT_FUR, 26, 310),
        DARK(Npcs.DARK_KEBBIT, 57, 132.0, Items.DARK_KEBBIT_FUR, 0, 253),
        DASHING(Npcs.DASHING_KEBBIT, 69, 156.0, Items.DASHING_KEBBIT_FUR, 0, 205),
        ;

        companion object {
            fun byNpc(id: Int) = values().firstOrNull { it.npc == id }
        }
    }

    const val COST = 500
    const val LEVEL = 43
    const val GLOVE_FALCON = Items.FALCONERS_GLOVE_10024
    const val GLOVE_EMPTY = Items.FALCONERS_GLOVE
    const val FALCON_NPC = Npcs.GYR_FALCON
    const val FALCON_GFX = 918
    const val LEAVE_TICKS = 100
    const val HINT_SLOT = 2
    val AREA_TIMER = TimerKey()

    /** Donor FalconryZone (2364,3573)-(2394,3620), plane 0. */
    fun inArea(t: Tile) = t.height == 0 && t.x in 2364..2394 && t.z in 3573..3620

    /** Falcon npc -> (owner, catch). */
    private val falcons = ConcurrentHashMap<Npc, Pair<String, Catch>>()

    fun hasGlove(p: Player) =
        p.equipment.contains(GLOVE_FALCON) || p.equipment.contains(GLOVE_EMPTY) || p.inventory.contains(GLOVE_FALCON) || p.inventory.contains(GLOVE_EMPTY)

    private fun falconOut(p: Player) = falcons.values.any { it.first.equals(p.username, ignoreCase = true) }

    /** OSRS Wiki "Falconry": a falcon that left its prey is with Matthias, who gives it back "without cost". */
    private fun returnLostFalcon(p: Player): Boolean {
        if (falconOut(p)) return false
        if (p.equipment[EquipmentType.WEAPON.id]?.id == GLOVE_EMPTY) {
            p.equipment[EquipmentType.WEAPON.id] = Item(GLOVE_FALCON)
            return true
        }
        return p.inventory.remove(GLOVE_EMPTY, 1, assureFullRemoval = true).hasSucceeded() && p.inventory.add(GLOVE_FALCON, 1).hasSucceeded()
    }

    /** Matthias 'Falconry' / dialogue: lend the falcon (500 coins). Returns the message the player gets. */
    fun lend(p: Player): String {
        if (returnLostFalcon(p)) return "Matthias hands you back your falcon."
        if (hasGlove(p)) return "You already have a falcon."
        if (p.skills.getCurrentLevel(Skills.HUNTER) < LEVEL) return "You need a Hunter level of at least $LEVEL to use a falcon."
        if (p.equipment[EquipmentType.WEAPON.id] != null || p.equipment[EquipmentType.SHIELD.id] != null || p.equipment[EquipmentType.GLOVES.id] != null) {
            return "Sorry, free your hands, weapon, and shield slot first."
        }
        if (!p.inventory.remove(Items.COINS_995, COST, assureFullRemoval = true).hasSucceeded()) return "You need $COST coins to borrow a falcon."
        p.equipment[EquipmentType.WEAPON.id] = Item(GLOVE_FALCON)
        p.timers[AREA_TIMER] = 3
        return "You give Matthias $COST coins and he hands you a falcon."
    }

    /** Out of 256: the 'catch chance' chart of each kebbit on the OSRS Wiki (31-12-2026). */
    fun chance(level: Int, kebbit: Catch): Int = interpolate(kebbit.low, kebbit.high, level)

    fun catch(p: Player, npc: Npc) {
        val c = Catch.byNpc(npc.id) ?: return
        if (npc.invisible) return
        if (!p.equipment.contains(GLOVE_FALCON)) {
            p.filterableMessage(if (p.equipment.contains(GLOVE_EMPTY)) "Your falcon is still out hunting." else "You need a falcon to catch a kebbit.")
            return
        }
        if (p.skills.getCurrentLevel(Skills.HUNTER) < c.level) {
            p.filterableMessage("You need a Hunter level of at least ${c.level} to catch this kebbit.")
            return
        }
        val dist = maxOf(Math.abs(p.tile.x - npc.tile.x), Math.abs(p.tile.z - npc.tile.z))
        if (dist > 15) {
            p.filterableMessage("You can't catch a kebbit that far away.")
            return
        }
        p.equipment[EquipmentType.WEAPON.id] = Item(GLOVE_EMPTY)
        p.facePawn(npc)
        npc.stopMovement()
        val start = npc.tile
        val flight = 2 + dist / 2
        p.world.spawn(
            Projectile.Builder().setTiles(start = p.tile, target = npc).setGfx(gfx = FALCON_GFX)
                .setHeights(startHeight = 26, endHeight = 1).setSlope(angle = 16, steepness = 64)
                .setTimes(delay = 0, lifespan = flight * 30).build(),
        )
        p.playSound(Sfx.HUNTING_FALCON_FLY)
        p.queue {
            wait(flight)
            p.resetFacePawn()
            // Donor: a kebbit that moved meanwhile is a 1-in-3; otherwise the level roll.
            val roll = if (npc.tile != start) p.world.random(2) == 1 else p.world.random(255) < chance(gg.rsmod.plugins.content.skills.summoning.SummoningBoosts.effectiveLevel(p, Skills.HUNTER), c)
            if (npc.invisible || !roll) {
                if (p.equipment.contains(GLOVE_EMPTY)) p.equipment[EquipmentType.WEAPON.id] = Item(GLOVE_FALCON)
                p.filterableMessage("The falcon swoops down on the kebbit, but just misses catching it.")
                return@queue
            }
            p.filterableMessage("The falcon successfully swoops down and captures the kebbit.")
            p.playSound(Sfx.HUNTING_FALCON_SWOOP)
            val at = npc.tile
            npc.invisible = true
            p.world.queue {
                wait(HunterCreatures.RESPAWN_TICKS)
                npc.teleportTo(npc.spawnTile)
                npc.invisible = false
            }
            val falcon = Npc(FALCON_NPC, at, p.world)
            p.world.spawn(falcon)
            falcons[falcon] = p.username to c
            p.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_NPC, target = falcon.index))
            p.world.queue {
                wait(LEAVE_TICKS)
                if (falcons.remove(falcon) != null) {
                    p.world.remove(falcon)
                    if (p.isOnline) {
                        p.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_CLEAR))
                        p.filterableMessage("Your falcon has left its prey. You see it heading back toward the falconer.")
                    }
                }
            }
        }
    }

    fun retrieve(p: Player, falcon: Npc) {
        val (owner, c) = falcons[falcon] ?: return
        if (!owner.equals(p.username, ignoreCase = true)) {
            p.filterableMessage("This isn't your falcon.")
            return
        }
        if (p.inventory.freeSlotCount < 2) {
            p.filterableMessage("You don't have enough inventory space.")
            return
        }
        if (falcons.remove(falcon) == null) return
        p.world.remove(falcon)
        p.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_CLEAR))
        p.addXp(Skills.HUNTER, c.xp, checkBrawlingGloves = true)
        p.inventory.add(c.fur, 1)
        p.inventory.add(Items.BONES, 1)
        if (p.equipment.contains(GLOVE_EMPTY)) {
            p.equipment[EquipmentType.WEAPON.id] = Item(GLOVE_FALCON)
        } else if (p.inventory.remove(GLOVE_EMPTY, 1).hasSucceeded()) {
            p.inventory.add(GLOVE_FALCON, 1)
        }
        p.filterableMessage("You retrieve the falcon as well as the fur of the dead kebbit.")
        gg.rsmod.plugins.content.diaries.Diaries.event(p, "hunt:falconry:${c.name.lowercase()}")
        gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilDrops.rollGathering(p)
    }

    /** Glove (with or without the bird) leaves the player everywhere: equipment + inventory. */
    fun takeGloves(p: Player) {
        listOf(GLOVE_FALCON, GLOVE_EMPTY).forEach { id ->
            if (p.equipment[EquipmentType.WEAPON.id]?.id == id) p.equipment[EquipmentType.WEAPON.id] = null
            while (p.inventory.contains(id)) p.inventory.remove(id, 1)
        }
        falcons.entries.filter { it.value.first.equals(p.username, ignoreCase = true) }.forEach { (n, _) ->
            falcons.remove(n)
            p.world.remove(n)
        }
    }

    /** Logout: an unretrieved falcon flies home onto the glove (no lost bird, no falcon npc left behind). */
    fun logout(p: Player) {
        falcons.entries.filter { it.value.first.equals(p.username, ignoreCase = true) }.forEach { (n, _) ->
            falcons.remove(n)
            p.world.remove(n)
        }
        if (p.equipment[EquipmentType.WEAPON.id]?.id == GLOVE_EMPTY) p.equipment[EquipmentType.WEAPON.id] = Item(GLOVE_FALCON)
    }

    /** Login: glove held outside the area (e.g. a teleport during logout) = taken; inside = the area check runs again. */
    fun login(p: Player) {
        if (!hasGlove(p)) return
        if (inArea(p.tile)) p.timers[AREA_TIMER] = 3 else takeGloves(p)
    }

    /** AREA_TIMER (every 3 ticks while a glove is held): outside the falconry area = the falcon goes back (donor areaLeave). */
    fun areaTick(p: Player) {
        if (!hasGlove(p)) return
        if (!inArea(p.tile)) {
            takeGloves(p)
            p.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_CLEAR))
            p.filterableMessage("You leave the falconry area and the falcon returns to Matthias.")
            return
        }
        p.timers[AREA_TIMER] = 3
    }
}
