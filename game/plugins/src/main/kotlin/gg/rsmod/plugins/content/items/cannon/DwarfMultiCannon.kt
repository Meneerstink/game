package gg.rsmod.plugins.content.items.cannon

import gg.rsmod.game.message.impl.LocAnimMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.combat.isAttackedByOtherThan
import gg.rsmod.plugins.content.mechanics.pvp.CityGuards

/**
 * SPELER-20261219-4 (owner 19-12 'cannon kan niet geplaatst worden'): the Dwarf multicannon. There was no cannon code at all
 * (Set-up on the base: 'Nothing interesting happens.').
 *
 * Donors: Zenyte/Near-Reality `content/multicannon/DwarfMultiCannon.java` + `Multicannon.java` + `MulticannonDirection.java`
 * (Kris, OSRS behaviour: 4 set-up stages of 2 ticks with anim 827, 30 balls, 0-30 damage, 2 Ranged xp per damage, one rotation
 * step per tick, the OSRS firing polygons per direction, Nulodion
 * replaces a lost cannon, single-way combat rules); Darkan `content/DwarfMultiCannon.kt` (the OSRS no-cannon regions and their
 * messages, e.g. the Grand Exchange); Novite `content/cannon/CannonDirection.java` (the 667 object animation per direction;
 * Zenyte's 514-521 are OSRS sequence ids) and projectile gfx 53.
 * Our objects/items are the 667 ones: base 7, stand 8, barrels 9, cannon 6; items 6/8/10/12, cannonball 2.
 * OSRS Wiki "Dwarf multicannon" (31-12): broken after 25 minutes, gone 10 minutes later unless it is repaired by clicking it; the accuracy of the
 * weapon in hand against the heavy ranged defence ([RangedCombatFormula.cannonAccuracy]); in single-way combat only the monster that attacks
 * the owner. Lines: RuneLite TimersAndBuffsPlugin / CannonPlugin. The broken cannon (OSRS object 14916) is a rock in the 667 cache, so it keeps its look.
 * Logging out removes the cannon (Nulodion gives it back, the balls in it are lost - as a decayed cannon in OSRS).
 */
object DwarfMultiCannon {
    const val CANNONBALL = 2
    const val MAX_BALLS = 30
    const val MAX_HIT = 30
    /** 25 minutes. */
    const val BREAK_TICKS = 2500

    /** 10 minutes more. */
    const val DECAY_TICKS = 3500
    const val BROKEN_MESSAGE = "<col=ef1020>Your cannon has broken!"
    const val REPAIRED_MESSAGE = "You repair your cannon, restoring it to working order."
    const val OUT_OF_AMMO_MESSAGE = "Your cannon is out of ammo!"
    const val SETUP_ANIM = 827
    const val CANNONBALL_GFX = 53

    val PARTS = intArrayOf(6, 8, 10, 12)
    val OBJECTS = intArrayOf(7, 8, 9, 6)
    const val CANNON_OBJ = 6

    /** Persistent: a cannon that was lost (logged out / decayed) and can be collected from Nulodion. */
    val LOST = AttributeKey<Int>("dwarf_cannon_lost")

    val TICK = TimerKey("dwarf_cannon_tick")

    class Cannon(
        val owner: Player,
        var obj: GameObject,
    ) {
        val sw: Tile = obj.tile
        val centre: Tile = sw.transform(1, 1)
        var balls = 0
        var firing = false
        var direction = Direction.NORTH
        var age = 0
        var complete = false
        val broken: Boolean get() = age >= BREAK_TICKS
        val polygons: Map<Direction, IntArray> = Direction.values().associateWith { it.translated(centre) }
    }

    /** Order of rotation, OSRS polygons (Zenyte MulticannonDirection, offsets from the centre tile) + 667 animation (Novite). */
    enum class Direction(
        val anim: Int,
        private val points: Array<IntArray>,
    ) {
        NORTH_WEST(291, arrayOf(intArrayOf(-18, 18), intArrayOf(-18, 7), intArrayOf(-7, 7), intArrayOf(-7, 5), intArrayOf(-6, 5), intArrayOf(-6, 4), intArrayOf(-5, 4), intArrayOf(-5, 3), intArrayOf(-3, 3), intArrayOf(-3, 1), intArrayOf(-3, 1), intArrayOf(0, 1), intArrayOf(0, 4), intArrayOf(-2, 4), intArrayOf(-2, 6), intArrayOf(-3, 6), intArrayOf(-3, 7), intArrayOf(-4, 7), intArrayOf(-4, 8), intArrayOf(-6, 8), intArrayOf(-6, 18))),
        NORTH(303, arrayOf(intArrayOf(-5, 19), intArrayOf(-5, 8), intArrayOf(-2, 8), intArrayOf(-2, 7), intArrayOf(-4, 7), intArrayOf(-4, 6), intArrayOf(-3, 6), intArrayOf(-3, 5), intArrayOf(-2, 5), intArrayOf(-2, 4), intArrayOf(-1, 4), intArrayOf(-1, 2), intArrayOf(2, 2), intArrayOf(2, 4), intArrayOf(3, 4), intArrayOf(3, 5), intArrayOf(4, 5), intArrayOf(4, 6), intArrayOf(5, 6), intArrayOf(5, 7), intArrayOf(3, 7), intArrayOf(3, 8), intArrayOf(6, 8), intArrayOf(6, 19))),
        NORTH_EAST(305, arrayOf(intArrayOf(18, 19), intArrayOf(7, 19), intArrayOf(7, 8), intArrayOf(5, 8), intArrayOf(5, 7), intArrayOf(4, 7), intArrayOf(4, 6), intArrayOf(3, 6), intArrayOf(3, 4), intArrayOf(1, 4), intArrayOf(1, 4), intArrayOf(1, 1), intArrayOf(4, 1), intArrayOf(4, 3), intArrayOf(6, 3), intArrayOf(6, 4), intArrayOf(7, 4), intArrayOf(7, 5), intArrayOf(8, 5), intArrayOf(8, 7), intArrayOf(18, 7))),
        EAST(307, arrayOf(intArrayOf(19, 6), intArrayOf(8, 6), intArrayOf(8, 3), intArrayOf(7, 3), intArrayOf(7, 5), intArrayOf(6, 5), intArrayOf(6, 4), intArrayOf(5, 4), intArrayOf(5, 3), intArrayOf(4, 3), intArrayOf(4, 2), intArrayOf(2, 2), intArrayOf(2, -1), intArrayOf(4, -1), intArrayOf(4, -2), intArrayOf(5, -2), intArrayOf(5, -3), intArrayOf(6, -3), intArrayOf(6, -4), intArrayOf(7, -4), intArrayOf(7, -2), intArrayOf(8, -2), intArrayOf(8, -5), intArrayOf(19, -5))),
        SOUTH_EAST(289, arrayOf(intArrayOf(19, -17), intArrayOf(19, -6), intArrayOf(8, -6), intArrayOf(8, -4), intArrayOf(7, -4), intArrayOf(7, -3), intArrayOf(6, -3), intArrayOf(6, -2), intArrayOf(4, -2), intArrayOf(4, 0), intArrayOf(4, 0), intArrayOf(1, 0), intArrayOf(1, -3), intArrayOf(3, -3), intArrayOf(3, -5), intArrayOf(4, -5), intArrayOf(4, -6), intArrayOf(5, -6), intArrayOf(5, -7), intArrayOf(7, -7), intArrayOf(7, -17))),
        SOUTH(184, arrayOf(intArrayOf(6, -18), intArrayOf(6, -7), intArrayOf(3, -7), intArrayOf(3, -6), intArrayOf(5, -6), intArrayOf(5, -5), intArrayOf(4, -5), intArrayOf(4, -4), intArrayOf(3, -4), intArrayOf(3, -3), intArrayOf(2, -3), intArrayOf(2, -1), intArrayOf(-1, -1), intArrayOf(-1, -3), intArrayOf(-2, -3), intArrayOf(-2, -4), intArrayOf(-3, -4), intArrayOf(-3, -5), intArrayOf(-4, -5), intArrayOf(-4, -6), intArrayOf(-2, -6), intArrayOf(-2, -7), intArrayOf(-5, -7), intArrayOf(-5, -18))),
        SOUTH_WEST(182, arrayOf(intArrayOf(-17, -18), intArrayOf(-6, -18), intArrayOf(-6, -7), intArrayOf(-4, -7), intArrayOf(-4, -6), intArrayOf(-3, -6), intArrayOf(-3, -5), intArrayOf(-2, -5), intArrayOf(-2, -3), intArrayOf(0, -3), intArrayOf(0, -3), intArrayOf(0, 0), intArrayOf(-3, 0), intArrayOf(-3, -2), intArrayOf(-5, -2), intArrayOf(-5, -3), intArrayOf(-6, -3), intArrayOf(-6, -4), intArrayOf(-7, -4), intArrayOf(-7, -6), intArrayOf(-17, -6))),
        WEST(178, arrayOf(intArrayOf(-18, -5), intArrayOf(-7, -5), intArrayOf(-7, -2), intArrayOf(-6, -2), intArrayOf(-6, -4), intArrayOf(-5, -4), intArrayOf(-5, -3), intArrayOf(-4, -3), intArrayOf(-4, -2), intArrayOf(-3, -2), intArrayOf(-3, -1), intArrayOf(-1, -1), intArrayOf(-1, 2), intArrayOf(-3, 2), intArrayOf(-3, 3), intArrayOf(-4, 3), intArrayOf(-4, 4), intArrayOf(-5, 4), intArrayOf(-5, 5), intArrayOf(-6, 5), intArrayOf(-6, 3), intArrayOf(-7, 3), intArrayOf(-7, 6), intArrayOf(-18, 6)));

        /** Flattened absolute polygon x0,z0,x1,z1,... around [centre]. */
        fun translated(centre: Tile): IntArray {
            val out = IntArray(points.size * 2)
            points.forEachIndexed { i, p ->
                out[i * 2] = centre.x + p[0]
                out[i * 2 + 1] = centre.z + p[1]
            }
            return out
        }

        fun next(): Direction = values()[(ordinal + 1) % values().size]
    }

    /** java.awt.Polygon.contains semantics (even-odd), what Zenyte's RSPolygon uses. */
    fun polygonContains(poly: IntArray, x: Int, z: Int): Boolean {
        val n = poly.size / 2
        var inside = false
        var j = n - 1
        for (i in 0 until n) {
            val xi = poly[i * 2].toDouble()
            val zi = poly[i * 2 + 1].toDouble()
            val xj = poly[j * 2].toDouble()
            val zj = poly[j * 2 + 1].toDouble()
            if ((zi > z) != (zj > z) && x < (xj - xi) * (z - zi) / (zj - zi) + xi) inside = !inside
            j = i
        }
        return inside
    }

    /** The wyrm hall of the Karuulm Slayer Dungeon (x, z pairs). */
    private val KARUULM_WYRMS = intArrayOf(1246, 10162, 1255, 10143, 1281, 10156, 1281, 10175, 1296, 10189, 1296, 10211, 1277, 10206, 1257, 10205)

    /** Darkan BannedArea (OSRS no-cannon regions) with their OSRS messages. */
    private const val DEFAULT_BAN = "You can't set up a cannon here."
    val BANNED_REGIONS: Map<Int, String> =
        buildMap {
            fun ban(message: String, vararg regions: Int) = regions.forEach { put(it, message) }
            ban(DEFAULT_BAN, 12108, 12109) // Abyss
            ban("It's far too damp for you to set up a cannon here.", 6995, 6994, 6738, 6482) // Ancient Cavern
            ban(DEFAULT_BAN, 13105) // Al Kharid palace
            ban("An ancient power won't let you set up a cannon here.", 6556, 6557, 6812, 6813) // Catacombs of Kourend
            ban("A mysterious presence won't let you set up a cannon here.", 7322, 7323) // Forthos Dungeon
            ban("The ground is too marshy here.", 5275) // Lizardman Caves
            ban("This ancient structure is too unstable to handle the idea of a cannon firing at its walls.", 5277) // Lizardman Temple
            ban("It is not permitted to set up a cannon this close to the Dwarf Black Guard.", 11830, 11829, 12085, 12086)
            ban("The dwarves won't be happy if you set up a cannon here.", 11929, 12185, 12184) // Dwarven Mine
            ban(DEFAULT_BAN, 12102) // Enchanted Valley
            ban(DEFAULT_BAN, 11060, 11316) // Entrana
            ban("The air is too dank for you to set up a cannon here.", 11164, 10908, 10907)
            ban(DEFAULT_BAN, 10029) // Feldip Hills
            ban("The Grand Exchange staff prefer not to have heavy artillery operated around their premises.", 12598)
            ban("The electricity is too powerful for you to set up a cannon here.", 10577)
            ban("This temple is ancient and would probably collapse if you started firing a cannon.", 12615, 12616)
            ban(DEFAULT_BAN, 13621, 13877, 14133, 13620, 13876, 13619, 13875, 13874, 13618, 13363, 14131, 14130) // Mort Myre
            ban(DEFAULT_BAN, 13131) // Ouriana altar
            ban("A strange magical force won't let you set up a cannon here.", 13623) // Slayer Tower
            ban(DEFAULT_BAN, 12446) // Revenant cave
            ban(DEFAULT_BAN, 11319) // Warriors' Guild
            ban("Fungi start eating into the legs of your cannon; you quickly decide not to set it up here.", 12181) // Wyvern cave
            ban(DEFAULT_BAN, 13972) // Kalphite Queen
            ban(DEFAULT_BAN, 9033) // King Black Dragon
            ban("Your cannon would melt if you set it up here.", 4883, 5139, 5140, 5395) // Cerberus' Lair
            ban("Lieve McCracken won't be happy if you set up a cannon here.", 9116) // Kraken Cove
            ban(DEFAULT_BAN, 9363, 9619) // Smoke Devil Dungeon
            ban(DEFAULT_BAN, 9520, 9620, 10536, 10537) // Castle Wars, Pest Control (OSRS Wiki list)
            ban("The TzHaar won't be happy if you set up a cannon here.", 9552, 9808, 17743, 18255, 18511, 18512, 18766, 18767, 18768, 19023, 19024) // TzHaar City
            ban(DEFAULT_BAN, 4708, 4964) // Crash Site Cavern (OSRS squares 8280 and 8536)
        }

    private val cannons = HashMap<String, Cannon>()

    fun of(player: Player): Cannon? = cannons[player.username.lowercase()]

    /** RuneLite's "Cannon" timer (25 minutes): until it breaks; 0 = no cannon, or a broken one. */
    fun ticksToBreak(player: Player): Int = of(player)?.let { (BREAK_TICKS - it.age).coerceAtLeast(0) } ?: 0

    /** RuneLite's "Broken Cannon" timer (10 minutes): until a broken one decays. */
    fun ticksToDecay(player: Player): Int = of(player)?.takeIf { it.broken }?.let { (DECAY_TICKS - it.age).coerceAtLeast(0) } ?: 0

    fun ownerOf(obj: GameObject): Cannon? = cannons.values.firstOrNull { it.obj === obj || it.obj.tile == obj.tile && it.obj.id == obj.id }

    /** Why the cannon can't go here, or null when it can. */
    fun placementRefusal(player: Player): String? {
        val world = player.world
        if (of(player) != null) return "You already have a dwarf multicannon setup."
        if ((player.attr[LOST] ?: 0) > 0) return "A cannon of yours has decayed. Speak to Nulodion to retrieve it."
        if (PARTS.any { !player.inventory.contains(it) }) return "You need a cannon base, stand, barrels and a furnace to setup a dwarf multicannon."
        BANNED_REGIONS[player.tile.regionId]?.let { return it }
        if (polygonContains(KARUULM_WYRMS, player.tile.x, player.tile.z)) return "The electricity bursting through this part of the cavern would render the cannon useless."
        if (world.instanceAllocator.getMap(player.tile) != null) return DEFAULT_BAN
        val sw = player.tile.transform(-1, -1)
        if (!areaFree(world, sw)) return "There isn't enough space to set up here."
        return null
    }

    fun areaFree(world: World, sw: Tile): Boolean {
        for (dx in 0..2) {
            for (dz in 0..2) {
                val t = sw.transform(dx, dz)
                if (world.collision.isClipped(t)) return false
                if (world.getObject(t, ObjectType.INTERACTABLE) != null || world.getObject(t, ObjectType.DIAGONAL_INTERACTABLE) != null) return false
            }
        }
        return cannons.values.none { kotlin.math.abs(it.centre.x - (sw.x + 1)) < 3 && kotlin.math.abs(it.centre.z - (sw.z + 1)) < 3 && it.centre.height == sw.height }
    }

    /** Stage 0 = base. Returns false when the set-up has to stop (part gone, cannon removed). */
    fun placeStage(player: Player, stage: Int, sw: Tile): Boolean {
        val world = player.world
        if (!player.inventory.contains(PARTS[stage])) return false
        if (stage == 0) {
            if (of(player) != null || !areaFree(world, sw)) return false
        } else if (of(player) == null) {
            return false
        }
        if (!player.inventory.remove(PARTS[stage], 1).hasSucceeded()) return false
        player.animate(SETUP_ANIM)
        val obj = DynamicObject(OBJECTS[stage], ObjectType.INTERACTABLE.value, 0, sw)
        if (stage == 0) {
            world.spawn(obj)
            cannons[player.username.lowercase()] = Cannon(player, obj)
            player.timers[TICK] = 1
            player.filterableMessage("You place the cannon base on the ground.")
        } else {
            val cannon = of(player)!!
            world.remove(cannon.obj)
            world.spawn(obj)
            cannon.obj = obj
            when (stage) {
                1 -> player.filterableMessage("You add the stand.")
                2 -> player.filterableMessage("You add the barrels.")
                3 -> {
                    player.filterableMessage("You add the furnace.")
                    cannon.complete = true
                    load(player, cannon)
                }
            }
        }
        return true
    }

    fun load(player: Player, cannon: Cannon): Int {
        val space = MAX_BALLS - cannon.balls
        if (space <= 0) return 0
        val amount = minOf(space, player.inventory.getItemCount(CANNONBALL))
        if (amount <= 0) return 0
        if (!player.inventory.remove(CANNONBALL, amount, assureFullRemoval = true).hasSucceeded()) return 0
        cannon.balls += amount
        player.message("You load the cannon with $amount cannonball${if (amount == 1) "." else "s."}")
        return amount
    }

    /** Zenyte DwarfMultiCannon.handleCannon "Fire". */
    fun fire(player: Player, cannon: Cannon) {
        if (!cannon.complete) return
        if (cannon.broken) {
            cannon.age = 0
            player.message(REPAIRED_MESSAGE)
            return
        }
        if (cannon.firing || cannon.balls == 0) {
            if (!player.inventory.contains(CANNONBALL)) {
                if (cannon.balls == 0) {
                    player.message("You need some cannonballs to load the cannon.")
                } else {
                    player.message("Your cannon is already firing.")
                }
                return
            }
            load(player, cannon)
            if (cannon.balls > 0 && !cannon.firing) {
                player.message("You fire the dwarf multicannon.")
                cannon.firing = true
            }
            return
        }
        player.message("You fire the dwarf multicannon.")
        cannon.firing = true
    }

    /** Zenyte DwarfMultiCannon.take: parts (as far as built) + balls back; 4 (+1 for balls) free slots. */
    fun pickUp(player: Player, cannon: Cannon): Boolean {
        val builtParts = OBJECTS.indexOf(cannon.obj.id) + 1
        var space = builtParts
        if (cannon.balls > 0 && !player.inventory.contains(CANNONBALL)) space++
        if (player.inventory.freeSlotCount < space) {
            player.message("You need at least $space free inventory slots to pick the cannon up.")
            return false
        }
        remove(player.world, cannon)
        player.message("You pick up the cannon. It's really heavy.")
        for (i in 0 until builtParts) player.inventory.add(PARTS[i], 1)
        if (cannon.balls > 0) player.inventory.add(CANNONBALL, cannon.balls)
        cannon.balls = 0
        return true
    }

    fun remove(world: World, cannon: Cannon) {
        cannons.remove(cannon.owner.username.lowercase())
        if (world.isSpawned(cannon.obj)) world.remove(cannon.obj)
        cannon.firing = false
        cannon.owner.timers.remove(TICK)
    }

    /** Logged out or decayed: the cannon is gone, Nulodion gives the parts back. */
    fun lose(player: Player) {
        val cannon = of(player) ?: return
        remove(player.world, cannon)
        player.attr[LOST] = 1
    }

    /** Nulodion "Replace-cannon". */
    fun replace(player: Player) {
        if ((player.attr[LOST] ?: 0) <= 0) {
            player.message("Nulodion doesn't have a cannon of yours.")
            return
        }
        if (player.inventory.freeSlotCount < PARTS.size) {
            player.message("You need at least ${PARTS.size} free inventory slots to take your cannon back.")
            return
        }
        player.attr.remove(LOST)
        PARTS.forEach { player.inventory.add(it, 1) }
        player.message("Nulodion gives you your dwarf multicannon back.")
    }

    /** Zenyte Multicannon.process: one call per tick for every placed cannon (the owner's timer). */
    fun tick(player: Player) {
        val cannon = of(player) ?: return
        val world = player.world
        cannon.age++
        if (cannon.age == BREAK_TICKS) {
            cannon.firing = false
            player.message(BROKEN_MESSAGE)
        } else if (cannon.age >= DECAY_TICKS) {
            lose(player)
            player.message("<col=ff0000>Your dwarf multicannon has decayed! Speak with Nulodion to retrieve it.")
            return
        }
        player.timers[TICK] = 1
        if (!cannon.firing || !cannon.complete) return
        val target = findTarget(player, cannon)
        if (target != null) {
            shoot(player, cannon, target)
            cannon.balls--
            if (cannon.balls <= 0) {
                cannon.firing = false
                player.message(OUT_OF_AMMO_MESSAGE)
            }
        }
        animate(world, cannon)
        cannon.direction = cannon.direction.next()
    }

    private fun animate(world: World, cannon: Cannon) {
        val msg = LocAnimMessage(cannon.obj, cannon.direction.anim)
        world.players.forEach { p -> if (p.tile.isWithinRadius(cannon.centre, 32)) p.write(msg) }
    }

    fun canTarget(player: Player, cannon: Cannon, npc: Npc): Boolean {
        val world = player.world
        if (!npc.isSpawned() || npc.isDead() || npc.invisible) return false
        if (CannonImmunity.isImmune(npc.id)) return false
        if (npc.tile.height != cannon.centre.height) return false
        if (!polygonContains(cannon.polygons.getValue(cannon.direction), npc.tile.x, npc.tile.z)) return false
        if (npc.owner != null || CityGuards.isGuard(npc)) return false
        if (!npc.lock.canBeAttacked()) return false
        if (!Combat.attackOptionDef(npc).isAttackable() || npc.combatDef.lifepoints == -1) return false
        if (Combat.slayerLevelTooLow(player, npc)) return false
        // Single-way combat: not an npc that is fighting someone else (Zenyte Multicannon.canAttack), and while a monster attacks the owner
        // only that one ("In a single-combat zone, the cannon fires at the monster the player is being attacked by", OSRS Wiki).
        if (!npc.tile.isMulti(world)) {
            if (player.isAttackedByOtherThan(npc) || npc.isAttackedByOtherThan(player)) return false
            val focus = npc.attr[COMBAT_TARGET_FOCUS_ATTR]?.get()
            if (focus != null && focus !== player && !focus.isDead()) return false
        }
        return world.collision.raycast(cannon.centre, 1, 1, npc.tile, npc.getSize(), npc.getSize(), projectile = true)
    }

    private fun findTarget(player: Player, cannon: Cannon): Npc? {
        var found: Npc? = null
        player.world.npcs.forEach { npc ->
            if (found == null && npc.tile.isWithinRadius(cannon.centre, 20) && canTarget(player, cannon, npc)) found = npc
        }
        return found
    }

    private fun shoot(player: Player, cannon: Cannon, npc: Npc) {
        val world = player.world
        val distance = cannon.centre.getDistance(npc.tile)
        val lifespan = 25 + distance * 5
        val projectile =
            Projectile.Builder()
                .setTiles(start = cannon.centre, target = npc)
                .setGfx(gfx = CANNONBALL_GFX)
                .setHeights(startHeight = 36, endHeight = 35)
                .setSlope(angle = 3, steepness = 11)
                .setTimes(delay = 0, lifespan = lifespan)
                .build()
        world.spawn(projectile)
        val accuracy = RangedCombatFormula.cannonAccuracy(player, npc)
        val damage = if (world.randomDouble() < accuracy) world.random(MAX_HIT) else 0
        val delay = (lifespan + 29) / 30
        npc.hit(damage = damage, type = if (damage == 0) HitType.BLOCK else HitType.CANNON, delay = delay, source = player)
        if (damage > 0) player.addXp(Skills.RANGED, damage * 2.0)
        val focus = npc.attr[COMBAT_TARGET_FOCUS_ATTR]?.get()
        if (focus == null || focus.isDead()) npc.attack(player, notifyRefusal = false)
    }
}
