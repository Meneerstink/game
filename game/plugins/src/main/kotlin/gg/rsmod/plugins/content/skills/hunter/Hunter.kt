package gg.rsmod.plugins.content.skills.hunter

import gg.rsmod.plugins.content.combat.isAttacking
import gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilBalance
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils

/**
 * HUNTER-CORE (OPERATIE FINAL census 28-11; was a 'trap-and-wait' stub that picked the best creature for your level anywhere,
 * had no trap limit, ate the trap on every catch and gave Crimson swift at 9 / Grey chinchompa at 21):
 * - a laid bird snare / box trap tries every [HunterCreatures.ATTEMPT_TICKS] ticks to lure a REAL creature of its kind within
 *   [HunterCreatures.LURE_RANGE] tiles that the player has the level for; a catch hides that creature until it respawns;
 * - traps at once by Hunter level ([HunterCreatures.maxTraps], +1 in the Wilderness);
 * - Check gives the OSRS loot, the experience AND the trap back; Dismantle gives the trap back;
 * - a trap left alone for [COLLAPSE_TICKS] collapses: the trap lies on the ground for its owner (the catch in it is lost), so no
 *   trap item is ever destroyed.
 * Traps live in memory only (OSRS: traps do not survive a logout either); on logout the owner's traps collapse the same way.
 */
object Hunter {
    const val COLLAPSE_TICKS = 100
    private const val LAY_ANIM = 5208

    class ActiveTrap(
        val owner: Player,
        val trapItem: Int,
        val tile: Tile,
        var obj: GameObject,
        var caught: HunterCreature? = null,
        /** Items the trap gives back (Check, Dismantle) or drops (collapse). */
        val returns: List<Int> = listOf(trapItem),
        /** Net traps: the young tree the trap replaced (put back when the trap goes) and its objects. */
        val tree: GameObject? = null,
        val net: NetTree? = null,
        var bait: Int = 0,
    )

    private val traps = HashMap<GameObject, ActiveTrap>()

    fun trapsOf(player: Player): List<ActiveTrap> = traps.values.filter { it.owner == player }

    fun layTrap(
        player: Player,
        trapItem: Int,
        slot: Int,
    ) {
        val world = player.world
        val tile = Tile(player.tile)
        val level = player.skills.getCurrentLevel(Skills.HUNTER)
        val needed = when (trapItem) {
            Items.MAGIC_BOX -> HunterCreatures.byNpc(gg.rsmod.plugins.api.cfg.Npcs.IMP)!!.level
            Items.RABBIT_SNARE -> RabbitSnaring.LEVEL
            else -> 1
        }
        if (level < needed) {
            player.filterableMessage("You need a Hunter level of at least $needed to set up this trap.")
            return
        }
        val max = HunterCreatures.maxTraps(level, tile.getWildernessLevel() > 0)
        if (trapsOf(player).size >= max) {
            player.filterableMessage("You don't have a high enough Hunter level to set up more than $max traps.")
            return
        }
        if (traps.values.any { it.tile == tile } ||
            world.getObject(tile, gg.rsmod.game.model.collision.ObjectType.INTERACTABLE) != null
        ) {
            player.filterableMessage("You can't lay a trap here.")
            return
        }
        val held = player.inventory[slot]?.takeIf { it.id == trapItem } ?: return
        if (!player.inventory.remove(held.id, 1, beginSlot = slot, assureFullRemoval = true).hasSucceeded()) return
        player.animate(LAY_ANIM)
        val obj = DynamicObject(HunterCreatures.SET_OBJECTS.getValue(trapItem), 10, 0, tile)
        world.spawn(obj)
        val trap = ActiveTrap(player, trapItem, tile, obj)
        traps[obj] = trap
        player.filterableMessage(
            when (trapItem) {
                Items.BIRD_SNARE -> "You set up the bird snare."
                Items.MAGIC_BOX -> "You activate the magic box."
                Items.RABBIT_SNARE -> "You set up the rabbit snare."
                else -> "You set up the box trap."
            },
        )
        watch(world, trap)
    }

    /** HUNTER-GATEN: 'Set-trap' on a young tree (OSRS Net trap): Hunter 29, a rope and a small fishing net. */
    fun layNetTrap(
        player: Player,
        treeObj: GameObject,
    ) {
        val net = NetTraps.byTree(treeObj.id) ?: return
        val world = player.world
        if (player.skills.getCurrentLevel(Skills.HUNTER) < NetTraps.LEVEL) {
            player.filterableMessage("You need a Hunter level of at least ${NetTraps.LEVEL} to set up a net trap.")
            return
        }
        val max = HunterCreatures.maxTraps(player.skills.getCurrentLevel(Skills.HUNTER), treeObj.tile.getWildernessLevel() > 0)
        if (trapsOf(player).size >= max) {
            player.filterableMessage("You don't have a high enough Hunter level to set up more than $max traps.")
            return
        }
        if (traps.values.any { it.tile == treeObj.tile } || !world.isSpawned(treeObj)) return
        if (!player.inventory.contains(Items.ROPE) || !player.inventory.contains(Items.SMALL_FISHING_NET)) {
            player.filterableMessage("You need a rope and a small fishing net to set up a net trap.")
            return
        }
        if (!player.inventory.remove(Items.ROPE, 1, assureFullRemoval = true).hasSucceeded()) return
        if (!player.inventory.remove(Items.SMALL_FISHING_NET, 1, assureFullRemoval = true).hasSucceeded()) {
            player.inventory.add(Items.ROPE, 1)
            return
        }
        player.animate(LAY_ANIM)
        world.remove(treeObj)
        val obj = DynamicObject(treeObj, net.set)
        world.spawn(obj)
        val trap = ActiveTrap(player, NetTraps.TRAP_ITEM, Tile(treeObj.tile), obj, returns = NetTraps.RETURNS, tree = treeObj, net = net)
        traps[obj] = trap
        player.filterableMessage("You set up the net trap.")
        watch(world, trap)
    }

    /** HUNTER-GATEN: 'Set-trap' on a Boulder (OSRS Deadfall): Hunter 23, a knife and logs (one log is used up). */
    fun layDeadfall(
        player: Player,
        boulder: GameObject,
    ) {
        val spot = Deadfalls.byBoulder(boulder.id) ?: return
        val world = player.world
        if (player.skills.getCurrentLevel(Skills.HUNTER) < Deadfalls.LEVEL) {
            player.filterableMessage("You need a Hunter level of at least ${Deadfalls.LEVEL} to set up a deadfall.")
            return
        }
        val max = HunterCreatures.maxTraps(player.skills.getCurrentLevel(Skills.HUNTER), boulder.tile.getWildernessLevel() > 0)
        if (trapsOf(player).size >= max) {
            player.filterableMessage("You don't have a high enough Hunter level to set up more than $max traps.")
            return
        }
        if (traps.values.any { it.tile == boulder.tile } || !world.isSpawned(boulder)) return
        if (!player.inventory.contains(Items.KNIFE)) {
            player.filterableMessage("You need a knife in order to set a deadfall trap.")
            return
        }
        val log = Deadfalls.LOGS.firstOrNull { player.inventory.contains(it) }
        if (log == null) {
            player.filterableMessage("You need logs in order to set a deadfall trap.")
            return
        }
        if (!player.inventory.remove(log, 1, assureFullRemoval = true).hasSucceeded()) return
        player.animate(LAY_ANIM)
        world.remove(boulder)
        val obj = DynamicObject(boulder, spot.set)
        world.spawn(obj)
        val trap = ActiveTrap(player, Deadfalls.TRAP_ITEM, Tile(boulder.tile), obj, returns = emptyList(), tree = boulder, net = spot)
        traps[obj] = trap
        player.filterableMessage("You set up the deadfall trap.")
        watch(world, trap)
    }

    /** Distance from [t] to the trap object's footprint (a deadfall boulder is 2x1; a box/snare/net 1x1 = plain chebyshev). */
    private fun reach(
        world: World,
        trap: ActiveTrap,
        t: Tile,
    ): Int {
        val def = trap.obj.getDef(world.definitions)
        val rotated = trap.obj.rot and 1 == 1
        val w = if (rotated) def.length else def.width
        val l = if (rotated) def.width else def.length
        val dx = maxOf(trap.tile.x - t.x, 0, t.x - (trap.tile.x + w - 1))
        val dz = maxOf(trap.tile.z - t.z, 0, t.z - (trap.tile.z + l - 1))
        return maxOf(dx, dz)
    }

    /** Takes the trap object out of the world; a net trap puts its young tree back. */
    private fun clear(
        world: World,
        trap: ActiveTrap,
    ) {
        traps.remove(trap.obj)
        if (world.isSpawned(trap.obj)) world.remove(trap.obj)
        trap.tree?.let { world.spawn(DynamicObject(it)) }
    }

    private fun watch(
        world: World,
        trap: ActiveTrap,
    ) {
        world.queue {
            var ticks = 0
            while (traps[trap.obj] === trap && ticks < COLLAPSE_TICKS) {
                wait(HunterCreatures.ATTEMPT_TICKS)
                ticks += HunterCreatures.ATTEMPT_TICKS
                if (traps[trap.obj] !== trap) return@queue
                if (!trap.owner.isOnline) break
                if (trap.caught == null) {
                    val npc = lure(world, trap) ?: continue
                    val creature = HunterCreatures.byNpc(npc.id) ?: continue
                    // HUNTER-GATEN 29-11: the trap blocks its own tile, so the creature's path ends NEXT to it, often diagonally;
                    // getDistance is euclidean (diagonal = 2) and the trap never caught anything (testclient: 2 traps collapsed
                    // with black chins beside them). Adjacent incl. diagonal = in reach.
                    if (reach(world, trap, npc.tile) > 1) {
                        npc.walkTo(trap.tile)
                        continue
                    }
                    val chance = interpolate(creature.low, creature.high, gg.rsmod.plugins.content.skills.summoning.SummoningBoosts.effectiveLevel(trap.owner, Skills.HUNTER))
                    if (chance > RANDOM.nextInt(256)) {
                        catch(world, trap, npc, creature)
                        ticks = 0 // a full trap stays COLLAPSE_TICKS from the catch
                    }
                }
            }
            if (traps[trap.obj] === trap) collapse(world, trap)
        }
    }

    /** The nearest visible creature of this trap's kind in lure range that the owner has the level for. */
    private fun lure(
        world: World,
        trap: ActiveTrap,
    ): Npc? {
        val level = trap.owner.skills.getCurrentLevel(Skills.HUNTER)
        var best: Npc? = null
        var bestDistance = Int.MAX_VALUE
        world.npcs.forEach { npc ->
            if (npc.invisible || npc.tile.height != trap.tile.height) return@forEach
            val creature = HunterCreatures.byNpc(npc.id) ?: return@forEach
            if (creature.trapItem != trap.trapItem || creature.level > level || creature.bait != trap.bait) return@forEach
            // An imp in a fight stays in the fight.
            if (npc.isDead() || (creature.trapItem == Items.MAGIC_BOX && npc.isAttacking())) return@forEach
            val d = npc.tile.getDistance(trap.tile)
            if (d <= HunterCreatures.LURE_RANGE && d < bestDistance) {
                best = npc
                bestDistance = d
            }
        }
        return best
    }

    private fun catch(
        world: World,
        trap: ActiveTrap,
        npc: Npc,
        creature: HunterCreature,
    ) {
        npc.invisible = true
        npc.stopMovement()
        world.queue {
            wait(HunterCreatures.RESPAWN_TICKS)
            npc.teleportTo(npc.spawnTile)
            npc.invisible = false
        }
        traps.remove(trap.obj)
        if (world.isSpawned(trap.obj)) world.remove(trap.obj)
        // Net trap: the tree's own caught object; deadfall (net.caught -1): the kebbit's 'Boulder - Check' in the boulder's place.
        val full = trap.net?.let { DynamicObject(trap.obj, if (it.caught >= 0) it.caught else creature.caughtObj) }
            ?: DynamicObject(creature.caughtObj, 10, 0, trap.tile)
        world.spawn(full)
        trap.obj = full
        trap.caught = creature
        traps[full] = trap
    }

    /** The trap falls over: removed from the world, the trap item on the ground for its owner. */
    private fun collapse(
        world: World,
        trap: ActiveTrap,
    ) {
        clear(world, trap)
        returnsOf(trap).forEach { world.spawn(GroundItem(it, 1, trap.tile, trap.owner)) }
        // Trap timed out without a catch: only an online, living owner nearby is told (a dying owner gets no message mid-death).
        if (trap.owner.isOnline && !trap.owner.isDead() && trap.owner.tile.getDistance(trap.tile) < 16) {
            trap.owner.filterableMessage("Your trap has collapsed.")
        }
    }

    /** The trap itself plus bait nobody ate; a magic box with an imp in it is gone (the imp comes along in it). */
    internal fun returnsOf(trap: ActiveTrap): List<Int> =
        (if (trap.caught?.keepsTrap == true) emptyList() else trap.returns) + (if (trap.bait != 0 && trap.caught == null) listOf(trap.bait) else emptyList())

    /** A papaya or raw pawya meat used on your own empty box trap (donor darkan BoxStyleTrap.tryBait). */
    fun bait(player: Player, obj: GameObject, item: Int) {
        val trap = traps[obj] ?: return
        if (trap.owner != player) {
            player.filterableMessage("This isn't your trap.")
            return
        }
        if (trap.caught != null) return
        if (trap.bait != 0) {
            player.filterableMessage("This trap has already been baited.")
            return
        }
        if (!player.inventory.remove(item, 1, assureFullRemoval = true).hasSucceeded()) return
        trap.bait = item
        player.filterableMessage("You bait the trap with the ${player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, item).name.lowercase()}.")
    }

    /** A rabbit that ran into a set snare: the snare tightens around it. */
    internal fun snareRabbit(world: World, tile: Tile): Boolean {
        val trap = traps.values.firstOrNull { it.trapItem == Items.RABBIT_SNARE && it.caught == null && it.tile == tile } ?: return false
        traps.remove(trap.obj)
        if (world.isSpawned(trap.obj)) world.remove(trap.obj)
        val full = DynamicObject(RabbitSnaring.SNARE_FULL, 10, 0, trap.tile)
        world.spawn(full)
        trap.obj = full
        trap.caught = RabbitSnaring.RABBIT
        traps[full] = trap
        return true
    }

    /** Logout: every trap of the player collapses (OSRS - nothing is lost, the traps lie on the ground). */
    fun logout(player: Player) {
        trapsOf(player).forEach { collapse(player.world, it) }
    }

    /**
     * HUNTER-GATEN/06: 'Investigate' on a set bird snare, box trap or deadfall (option 2 in the cache). Donor Void (OSRS) BirdSnare.kt:
     * "Your scent lingers around this trap." (unsmoked - trap smoking does not exist here); another player's trap: "This isn't your
     * trap." (donor 2009scape TrapSetting.investigate, same text as our Dismantle).
     */
    fun investigate(
        player: Player,
        obj: GameObject,
    ): String {
        val trap = traps[obj]
        val text = if (trap != null && trap.owner != player) "This isn't your trap." else "Your scent lingers around this trap."
        player.filterableMessage(text)
        return text
    }

    /** Check a full trap or Dismantle a set one. */
    fun collect(
        player: Player,
        obj: GameObject,
    ) {
        val trap = traps[obj] ?: return
        if (trap.owner != player) {
            player.filterableMessage("This isn't your trap.")
            return
        }
        val world = player.world
        val creature = trap.caught
        if (creature == null) {
            if (player.inventory.freeSlotCount < returnsOf(trap).size) {
                player.filterableMessage("You don't have enough inventory space.")
                return
            }
            clear(world, trap)
            returnsOf(trap).forEach { player.inventory.add(it, 1) }
            player.filterableMessage("You dismantle the trap.")
            return
        }
        // The rolls first, then one space check for everything (trap + loot), so a full pack never half-pays.
        val rewards = creature.loot.map { (item, amounts) -> item to catchAmount(player, item, amounts) } + returnsOf(trap).map { it to 1 }
        val needed = rewards.count { (item, _) -> !(player.inventory.contains(item) && world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, item).stackable) }
        if (player.inventory.freeSlotCount < needed) {
            player.filterableMessage("You don't have enough inventory space.")
            return
        }
        clear(world, trap)
        rewards.forEach { (item, amount) -> player.inventory.add(item, amount) }
        player.addXp(Skills.HUNTER, creature.xp, checkBrawlingGloves = true)
        when (creature.loot.first().first) {
            Items.CHINCHOMPA -> gg.rsmod.plugins.content.skills.summoning.SkillingPets.chinchompa(player, red = false)
            Items.RED_CHINCHOMPA -> gg.rsmod.plugins.content.skills.summoning.SkillingPets.chinchompa(player, red = true)
        }
        player.filterableMessage("You've caught ${creature.name.lowercase().prefixAn()}.")
        gg.rsmod.plugins.content.diaries.Diaries.event(player, "hunt:${creature.name.lowercase()}")
        gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilDrops.rollGathering(player) // ONTBREKEND 25
    }

    internal fun catchAmount(player: Player, item: Int, amounts: IntRange): Int {
        val chinchompa = item == Items.CHINCHOMPA || item == Items.RED_CHINCHOMPA || item == Items.BLACK_CHINCHOMPA
        val caught = player.world.random(amounts)
        val extra = chinchompa && Sigils.effective(player, Sigil.THE_HUNTER) && player.world.randomDouble() < SigilBalance.HUNTER_EXTRA_CHANCE
        return caught + if (extra) 1 else 0
    }

    /** OSRS Wiki "Butterfly (Hunter)": with a net at the creature's level, barehanded ten levels higher. */
    fun butterflyLevel(butterfly: Butterfly, net: Boolean): Int = if (net) butterfly.level else butterfly.level + 10

    /** OSRS butterflies: a butterfly net in the hands or barehanded; a butterfly jar keeps it, without a jar it is released, which boosts at once. */
    fun catchButterfly(
        player: Player,
        npc: Npc,
    ) {
        val butterfly = Butterflies.byNpc(npc.id) ?: return
        val net = player.hasEquipped(EquipmentType.WEAPON, Items.BUTTERFLY_NET, Items.MAGIC_BUTTERFLY_NET)
        val level = butterflyLevel(butterfly, net)
        if (player.skills.getCurrentLevel(Skills.HUNTER) < level) {
            player.filterableMessage("You need a Hunter level of $level to catch a ${butterfly.name.lowercase()}${if (net) "" else " barehanded"}.")
            return
        }
        val magic = player.hasEquipped(EquipmentType.WEAPON, Items.MAGIC_BUTTERFLY_NET)
        player.animate(6606)
        player.queue {
            wait(2)
            if (npc.invisible) return@queue
            val chance = if (magic) interpolate(40, 316, gg.rsmod.plugins.content.skills.summoning.SummoningBoosts.effectiveLevel(player, Skills.HUNTER)) else interpolate(20, 296, gg.rsmod.plugins.content.skills.summoning.SummoningBoosts.effectiveLevel(player, Skills.HUNTER))
            if (chance <= RANDOM.nextInt(256)) {
                player.filterableMessage("You fail to catch the butterfly.")
                return@queue
            }
            npc.invisible = true
            player.world.queue {
                wait(HunterCreatures.RESPAWN_TICKS)
                npc.teleportTo(npc.spawnTile)
                npc.invisible = false
            }
            player.addXp(Skills.HUNTER, butterfly.xp, checkBrawlingGloves = true)
            if (player.inventory.remove(Items.BUTTERFLY_JAR, 1).hasSucceeded()) {
                player.inventory.add(butterfly.jarred, 1)
                player.filterableMessage("You manage to catch the butterfly.")
            } else {
                HunterRelease.boost(player, butterfly.jarred)
                player.filterableMessage("You catch the butterfly and release it, as you have no jar to keep it in.")
            }
            gg.rsmod.plugins.content.diaries.Diaries.event(player, "hunt:${butterfly.name.lowercase()}")
            gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilDrops.rollGathering(player) // ONTBREKEND 25
        }
    }
}
