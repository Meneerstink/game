package gg.rsmod.plugins.content.areas.kourend.catacombs

import com.google.gson.Gson
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.NpcSpecies
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.combat.attack.NpcAttacks
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio
import gg.rsmod.plugins.content.combat.formula.ElementalWeakness
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.removeCombatTarget
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.prepareForTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.npcs.bulk.BulkNpcCombatDefs
import gg.rsmod.plugins.content.skills.agility.exactMove
import gg.rsmod.plugins.content.skills.agility.face
import gg.rsmod.plugins.content.skills.agility.hasAgility
import gg.rsmod.plugins.content.skills.agility.obstacle
import gg.rsmod.plugins.content.skills.agility.shortcut
import gg.rsmod.plugins.content.skills.mining.PickaxeType
import gg.rsmod.plugins.content.skills.slayer.SlayerSuperiors
import java.io.File
import java.io.FileReader

// DONOR-2312-KOUREND-MONSTERS: the Catacombs of Kourend and Skotizo. Rules: OSRS Wiki 23-12-2026; places: the OSRS map and Zenyte.

// ------------------------------------------------------------------------------------------------------------------ monsters

CatacombsMonsters.attackRows().forEach { NpcAttacks.register(it) }
CatacombsMonsters.SOUNDS.forEach { (npc, of) -> NpcCombatAudio.alias(npc, of) }
// The demons and nechryael of the Slayer Tower do the same as the ones here (OSRS Wiki "Abyssal demon", "Nechryael").
listOf("abyssal_demon", CatacombsMonsters.combatDef("abyssal_demon")).forEach { def ->
    NpcAttacks.onSwing(def) { npc, target, _ -> CatacombsMonsters.abyssalTeleport(npc, target) }
}
listOf("nechryael", CatacombsMonsters.combatDef("nechryael")).forEach { def ->
    NpcAttacks.onSwing(def) { npc, target, _ -> CatacombsMonsters.callDeathSpawn(npc, target) }
}

// Multicombat, except where the brutal dragons live: that corner is single (OSRS Wiki).
val DRAGONS_DEN_X = 1600..1639
val DRAGONS_DEN_Z = 10064..10111
Catacombs.REGIONS.forEach { region ->
    val baseX = (region shr 8) shl 6
    val baseZ = (region and 0xFF) shl 6
    for (x in baseX until baseX + 64 step 8) for (z in baseZ until baseZ + 64 step 8) {
        if (x in DRAGONS_DEN_X && z in DRAGONS_DEN_Z) continue
        set_multi_combat_chunk(Tile(x, z).chunkCoords.hashCode())
    }
}
set_multi_combat_region(Catacombs.ARENA)

fun crab(npc: Int, delay: Int, sight: Int) =
    set_combat_def(npc) {
        configs {
            attackSpeed = 4
            respawnDelay = delay
            attackStyle = StyleType.CRUSH
        }
        stats {
            hitpoints = 2_000
            attack = 50
            strength = 50
            defence = 100
        }
        anims {
            attack = CatacombsMonsters.CRAB_ATTACK
            block = CatacombsMonsters.CRAB_BLOCK
            death = CatacombsMonsters.CRAB_DEATH
        }
        aggro {
            searchDelay = 0
            radius = sight
            alwaysAggro()
        }
        slayer { experience = 200.0 }
    }
crab(CatacombsMonsters.KING_SAND_CRAB, delay = 0, sight = 4)
crab(CatacombsMonsters.SANDY_BOULDER, delay = 50, sight = 2)

// A sandy boulder is a king sand crab that waits for somebody to pass.
on_npc_combat(npc = CatacombsMonsters.SANDY_BOULDER) {
    val boulder = npc
    val target = boulder.getCombatTarget() as? Player ?: return@on_npc_combat
    val crab = Npc(CatacombsMonsters.KING_SAND_CRAB, boulder.tile, world)
    crab.walkRadius = 5
    crab.respawns = false
    boulder.stopMovement()
    boulder.removeCombatTarget()
    boulder.resetInteractions()
    boulder.resetFacePawn()
    val at = boulder.spawnTile
    world.remove(boulder)
    world.spawn(crab)
    world.queue {
        wait(1)
        if (crab.isSpawned() && !crab.isDead() && target.isOnline && !target.isDead()) {
            crab.facePawn(target)
            crab.attack(target)
        }
        // The boulder comes back 30 seconds after the crab is dead, or when nobody has fought it for a while.
        var idle = 0
        while (crab.isSpawned() && !crab.isDead()) {
            wait(1)
            idle = if (crab.getCombatTarget() == null) idle + 1 else 0
            if (idle >= 50) world.remove(crab)
        }
        if (idle < 50) wait(50)
        val next = Npc(CatacombsMonsters.SANDY_BOULDER, at, world)
        next.respawns = true
        world.spawn(next)
    }
}

// --------------------------------------------------------------------------------------------------------- totems and shards

val hitpoints: Map<Int, Int> =
    FileReader(gg.rsmod.plugins.content.areas.kourend.kourendData("npcs/osrs-combat-defs.json")).use { Gson().fromJson(it, Array<BulkNpcCombatDefs.Row>::class.java) }
        .associate { it.id to it.lifepoints / 10 }
CatacombsMonsters.DROPPERS.filter { it != CatacombsMonsters.SANDY_BOULDER }.forEach { npc ->
    DropTableFactory.registerExtras(Catacombs.extras(hitpoints[npc] ?: 200, Catacombs.CHARMS[npc]), npc)
}
DropTableFactory.registerInOrder(*Catacombs.PIECES) { Catacombs.nextPiece(it) }

// A superior killed down here always has a piece.
on_npc_killed { killer, npc ->
    if (npc.id in SlayerSuperiors.BY_ID && Catacombs.inside(npc.tile)) {
        DropTableFactory.giveDrop(world, killer, npc.id, npc.tile, mutableListOf(Item(Catacombs.nextPiece(killer))))
    }
}

fun combine(player: Player) {
    if (Catacombs.PIECES.any { !player.inventory.contains(it) }) {
        player.message("You need all three pieces to complete the totem.")
        return
    }
    Catacombs.PIECES.forEach { player.inventory.remove(it) }
    player.inventory.add(KourendItems.DARK_TOTEM)
    player.message("You bring the totem pieces together with a click. It looks kind of like an arcane key and pulses with dark power in your hand.")
}
on_item_on_item(KourendItems.DARK_TOTEM_BASE, KourendItems.DARK_TOTEM_MIDDLE) { combine(player) }
on_item_on_item(KourendItems.DARK_TOTEM_BASE, KourendItems.DARK_TOTEM_TOP) { combine(player) }
on_item_on_item(KourendItems.DARK_TOTEM_MIDDLE, KourendItems.DARK_TOTEM_TOP) { combine(player) }

// ----------------------------------------------------------------------------------------------------------------- the altar

val ALTAR = 71881
val NO_TOTEM = "You need a dark totem to teleport through the altar."

fun toSkotizo(player: Player) {
    if (!player.inventory.contains(KourendItems.DARK_TOTEM)) {
        player.message(NO_TOTEM)
        return
    }
    player.queue {
        messageBox("The totem crumbles when you step through. If you leave or die, what is still in there is lost.")
        if (options("Yes, take me to Skotizo.", "No.", title = "Use your dark totem?") != 1) return@queue
        if (!player.inventory.contains(KourendItems.DARK_TOTEM) || !player.canTeleport(TeleportType.MODERN)) return@queue
        player.lock = LockState.FULL
        player.animate(TeleportType.MODERN.animation)
        TeleportType.MODERN.graphic?.let { player.graphic(it) }
        wait(4)
        player.lock = LockState.NONE
        Skotizo.enter(player)
        player.animate(-1)
    }
}
on_obj_option(ALTAR, "teleport") { toSkotizo(player) }
on_item_on_obj(ALTAR, KourendItems.DARK_TOTEM) { toSkotizo(player) }
on_obj_option(Skotizo.EXIT_PORTAL, "use") { Skotizo.leave(player) }

/** One shard brings you to the end of the dungeon you choose. */
val SECTIONS =
    listOf(
        "Demon's Run" to Tile(1719, 10101, 0),
        "Dragon's Den" to Tile(1617, 10101, 0),
        "Reeking Cove" to Tile(1650, 9987, 0),
        "The Shallows" to Tile(1725, 9993, 0),
    )
on_item_on_obj(ALTAR, Items.ANCIENT_SHARD) {
    player.queue {
        val chosen = SECTIONS.getOrNull(options(*SECTIONS.map { it.first }.toTypedArray(), title = "Where do you want to go?") - 1) ?: return@queue
        player.canTeleport(TeleportType.MODERN) {
            if (player.inventory.remove(Items.ANCIENT_SHARD).hasSucceeded()) {
                player.prepareForTeleport()
                player.teleport(chosen.second, TeleportType.MODERN)
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------------------------ passages

val CLIMB_UP = 828
val CLIMB_DOWN = 827

fun climb(player: Player, anim: Int, to: Tile, line: String) {
    player.lockingQueue(lockState = LockState.DELAY_ACTIONS) {
        player.animate(anim)
        wait(2)
        player.moveTo(to)
        player.filterableMessage(line)
    }
}

/** A way out by vine: what it leads to and the hole that shows up there once somebody has climbed it. */
class Vine(val id: Int, val below: Tile, val hole: Tile, val above: Tile) {
    val found = gg.rsmod.game.model.attr.AttributeKey<Boolean>(persistenceKey = "catacombs_way_$id")
}
val VINES =
    listOf(
        Vine(71876, Tile(1617, 10101, 0), Tile(1563, 3791, 0), Tile(1563, 3790, 0)),
        Vine(71877, Tile(1650, 9987, 0), Tile(1470, 3653, 0), Tile(1470, 3652, 0)),
        Vine(71878, Tile(1726, 9994, 0), Tile(1804, 9967, 0), Tile(1803, 9967, 0)), // the Strange passage of the Forthos Dungeon
        Vine(71879, Tile(1719, 10101, 0), Tile(1696, 3865, 0), Tile(1696, 3864, 0)),
    )
val HOLE = 61525
val PASSAGE = 72403

VINES.forEach { vine ->
    shortcut(vine.id, "climb-up") {
        player.attr[vine.found] = true
        climb(player, CLIMB_UP, vine.above, "You climb up the vine.")
    }
}
on_world_init { VINES.forEach { world.spawn(DynamicObject(if (it.id == 71878) PASSAGE else HOLE, 10, 0, it.hole)) } }

fun Plugin.down() {
    val vine = VINES.firstOrNull { it.hole.sameAs(player.getInteractingGameObj().tile) } ?: return
    if (player.attr[vine.found] != true) {
        player.message("There is nothing to hold on to. If you climb up from below first, you can use this way too.")
        return
    }
    climb(player, CLIMB_DOWN, vine.below, "You climb down.")
}
shortcut(HOLE, "climb-down") { down() }
shortcut(PASSAGE, "enter") { down() }

val STATUE = 69434
val INSIDE = Tile(1666, 10050, 0)
shortcut(STATUE, "investigate") {
    player.lockingQueue(lockState = LockState.DELAY_ACTIONS) {
        player.animate(CLIMB_DOWN)
        player.filterableMessage("You investigate what looks like hinges on the plaque and find it opens.")
        wait(2)
        player.moveTo(INSIDE)
        player.filterableMessage("You climb down the hole.")
    }
}
val POEM =
    listOf(
        "Kourend the magnificent,<br>Kourend the resplendent,<br>Kourend, the most powerful<br>of the nations in the world.",
        "Kourend is our citadel,<br>Kourend is our homeland.<br>We will live and die for Kourend,<br>for the kingdom of our birth.",
        "From the rugged mountains,<br>to the foaming seas,<br>here we make our home in Kourend,<br>all together, all in peace.",
        "Kourend is a monument,<br>Kourend is a triumph;<br>it shall stand here forever<br>in the shadow of our King.",
    )
shortcut(STATUE, "read") { player.queue { POEM.forEach { messageBox(it) } } }
listOf(71875, 71883).forEach { id -> shortcut(id, "climb-up") { climb(player, CLIMB_UP, Tile(1639, 3673, 0), "You climb up to the courtyard.") } }

class Squeeze(val level: Int, val a: Tile, val aFront: Tile, val b: Tile, val bFront: Tile)
val CRACKS =
    listOf(
        Squeeze(17, Tile(1646, 10001, 0), Tile(1646, 10000, 0), Tile(1648, 10008, 0), Tile(1648, 10009, 0)),
        Squeeze(34, Tile(1706, 10077, 0), Tile(1706, 10078, 0), Tile(1716, 10057, 0), Tile(1716, 10056, 0)),
    )
shortcut(71873, "squeeze-through") {
    val at = player.getInteractingGameObj().tile
    val crack = CRACKS.firstOrNull { it.a.sameAs(at) || it.b.sameAs(at) } ?: return@shortcut
    if (!player.hasAgility(crack.level, "You need an Agility level of ${crack.level} to squeeze through this crack.")) return@shortcut
    val to = if (crack.a.sameAs(at)) crack.bFront else crack.aFront
    obstacle {
        player.animate(746)
        wait(2)
        player.moveTo(to)
        player.animate(748)
        wait(1)
    }
}

// The stones over the water between the steel dragons and the brutal red dragons: every stone is one jump.
shortcut(71874, "jump-to", lineOfSightDistance = 2) {
    if (!player.hasAgility(28, "You need an Agility level of 28 to jump over these stones.")) return@shortcut
    val stone = player.getInteractingGameObj().tile
    if (player.tile.sameAs(stone)) return@shortcut
    val direction = Direction.between(player.tile, stone)
    obstacle {
        face(player, direction)
        player.animate(741)
        exactMove(player, Tile(stone.x, stone.z, player.tile.height), delay = 30, direction = direction)
    }
}

// The rocks between the skeletons and the possessed pickaxes: mined away, they fall again five seconds later.
val ROCKS = 71872
val ROCKS_GONE = 8
shortcut(ROCKS, "mine") {
    val rocks = player.getInteractingGameObj()
    val pickaxe =
        PickaxeType.values.reversed().firstOrNull {
            player.skills.getMaxLevel(Skills.MINING) >= it.level && (player.equipment.contains(it.item) || player.inventory.contains(it.item))
        }
    if (pickaxe == null) {
        player.message("You need a pickaxe to mine these rocks.")
        return@shortcut
    }
    player.lockingQueue(lockState = LockState.DELAY_ACTIONS) {
        player.animate(pickaxe.animation)
        wait(3)
        player.animate(-1)
        if (!world.isSpawned(rocks)) return@lockingQueue
        world.remove(rocks)
        world.queue {
            wait(ROCKS_GONE)
            // Whoever still stands underneath is pushed to the side they are nearest to.
            val under = { tile: Tile -> tile.x in rocks.tile.x..rocks.tile.x + 1 && tile.z in rocks.tile.z..rocks.tile.z + 1 }
            world.players.forEach { p -> if (under(p.tile)) p.moveTo(Tile(p.tile.x, if (p.tile.z == rocks.tile.z) rocks.tile.z - 1 else rocks.tile.z + 2, p.tile.height)) }
            world.spawn(DynamicObject(rocks))
        }
    }
}

// ------------------------------------------------------------------------------------------------------------------- Skotizo

fun demon(id: Int, hp: Int, att: Int, str: Int, def: Int, speed: Int, attackAnim: Int, blockAnim: Int, deathAnim: Int, style: StyleType, demon: Boolean) =
    set_combat_def(id) {
        configs {
            attackSpeed = speed
            respawnDelay = 0
            attackStyle = style
        }
        species { if (demon) +NpcSpecies.DEMON else +NpcSpecies.UNDEAD }
        stats {
            hitpoints = hp * 10
            attack = att
            strength = str
            defence = def
        }
        anims {
            attack = attackAnim
            block = blockAnim
            death = deathAnim
        }
        aggro {
            radius = 32
            alwaysAggro()
        }
    }

set_combat_def(Skotizo.SKOTIZO) {
    configs {
        attackSpeed = 5
        respawnDelay = 0
        attackStyle = StyleType.SLASH
        poisonImmune = true
        venomImmune = true
    }
    species { +NpcSpecies.DEMON }
    stats {
        hitpoints = 4_500
        attack = 240
        strength = 250
        defence = 200
        magic = 280
    }
    bonuses {
        attackBonus = 160
        strengthBonus = 31
        defenceStab = 80
        defenceSlash = 80
        defenceCrush = 80
        defenceMagic = 80
        defenceRanged = 130
    }
    anims {
        attack = Skotizo.MELEE
        block = Skotizo.BLOCK
        death = Skotizo.DEATH
    }
    slayer {
        assignment = SlayerAssignment.BLACK_DEMON
        experience = 618.5
    }
}
ElementalWeakness.idOverrides[Skotizo.SKOTIZO] = ElementalWeakness.Weakness(ElementalWeakness.Element.WATER, 40)
// FIX-LIJST-2412: the name table leaves these two out (their wiki variants disagree); the Catacombs ones (OSRS 7273, 7265) are
// water 50% and earth 35% (OSRS Wiki / dps-calc monsters.json).
ElementalWeakness.idOverrides[15466] = ElementalWeakness.Weakness(ElementalWeakness.Element.WATER, 50)
ElementalWeakness.idOverrides[15458] = ElementalWeakness.Weakness(ElementalWeakness.Element.EARTH, 35)

set_combat_def(Skotizo.ALTAR) {
    configs {
        attackSpeed = 4
        respawnDelay = 0
        poisonImmune = true
        venomImmune = true
    }
    stats {
        hitpoints = 1_000
        attack = 1
        strength = 1
        defence = 1
    }
    // It has no death animation of its own; the builder wants one.
    anims { death = 0 }
}
demon(Skotizo.DARK_ANKOU, 60, 100, 70, 100, 4, 18188, 16113, 15707, StyleType.CRUSH, demon = false)
demon(Skotizo.DEMON, 85, 80, 70, 71, 4, 16154, 16155, 16156, StyleType.SLASH, demon = true)

on_npc_combat(npc = Skotizo.SKOTIZO) { npc.queue { Skotizo.handleSpecialCombat(this) } }
on_npc_combat(npc = Skotizo.ALTAR) { npc.removeCombatTarget() } // it does not fight back
on_npc_pre_death(Skotizo.ALTAR) { Skotizo.altarBroken(npc) }
on_npc_pre_death(Skotizo.SKOTIZO) { Skotizo.died(npc) }

DropTableFactory.register(Catacombs.skotizo, Skotizo.SKOTIZO)
on_npc_death(Skotizo.SKOTIZO) {
    val killer = npc.killer() ?: return@on_npc_death
    val items = DropTableFactory.getDrop(killer, npc.id, rate = DropTableFactory.killRate(killer, npcId = npc.id)) ?: return@on_npc_death
    DropTableFactory.giveDrop(world, killer, npc.id, npc.getCentreTile(), items)
}
