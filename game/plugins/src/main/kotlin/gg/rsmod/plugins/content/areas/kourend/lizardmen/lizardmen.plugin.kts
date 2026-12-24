package gg.rsmod.plugins.content.areas.kourend.lizardmen

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.content.combat.attack.NpcAttacks
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.skills.agility.Render
import gg.rsmod.plugins.content.skills.agility.exactMove
import gg.rsmod.plugins.content.skills.agility.face
import gg.rsmod.plugins.content.skills.agility.obstacle
import gg.rsmod.plugins.content.skills.agility.shortcut
import gg.rsmod.plugins.content.skills.agility.walkOverTile
import gg.rsmod.plugins.content.skills.agility.walkToTile

// DONOR-2312-KOUREND-MONSTERS: the lizardmen of the Kebos Lowlands and their shamans. Rules: OSRS Wiki 23-12-2026; places: the OSRS
// map, the Wiki's maps and the Skretzo shortest-path transports.

// ------------------------------------------------------------------------------------------------------------------ monsters

/** Lizardmen and brutes swing and spit; both can poison (3). */
mapOf(15487 to 7, 15488 to 7, 15489 to 9, 15490 to 9, 15491 to 11, 15492 to 11).forEach { (id, max) ->
    val name = if (id >= 15491) "Lizardman brute" else "Lizardman"
    NpcAttacks.register(
        NpcAttacks.Row(
            id = id, name = name, combatDef = "kourend_lizardman_$id", attackRange = 7,
            attacks =
                listOf(
                    NpcAttacks.Attack(
                        id = "melee", anim = 17601, sounds = listOf(NpcAttacks.Sound(611)), poison = 30, effectChance = 4,
                        hits = listOf(NpcAttacks.HitDef("crush", "crush", max = max * 10)),
                    ),
                    NpcAttacks.Attack(
                        id = "ranged", range = 7, anim = LizardmanShamans.RANGED, sounds = listOf(NpcAttacks.Sound(LizardmanShamans.SPIT_SOUND)),
                        poison = 30, effectChance = 4,
                        projectiles = listOf(NpcAttacks.Proj(id = LizardmanShamans.SPIT.gfx, defHeight = 50, defEndHeight = 36, defDelay = 41, defCurve = 5, timeOffset = 5, multiplier = 5)),
                        hits = listOf(NpcAttacks.HitDef("range", "range", max = max * 10)),
                    ),
                ),
        ),
    )
    NpcCombatAudio.register(NpcCombatAudio.Row(id = id, name = name, defend = 613, death = 612))
}
LizardmanShamans.ids.forEach { NpcCombatAudio.register(NpcCombatAudio.Row(id = it, name = "Lizardman shaman", defend = 613, death = 612)) }

LizardmanShamans.ids.forEach { id ->
    set_combat_def(id) {
        configs {
            attackSpeed = 4
            respawnDelay = 27
            attackStyle = StyleType.CRUSH
            poisonImmune = true
            venomImmune = true
        }
        aggro {
            radius = 8
            alwaysAggro()
        }
        stats {
            hitpoints = 1_500
            attack = 120
            strength = 120
            defence = 140
            magic = 130
            ranged = 120
        }
        bonuses {
            attackStab = 45
            attackSlash = 45
            attackCrush = 45
            strengthBonus = 38
            attackRanged = 45
            rangedStrengthBonus = 38
            defenceStab = -20
            defenceSlash = 40
            defenceCrush = 30
            defenceMagic = 50
            defenceRanged = 0 // OSRS: standard and heavy 0 (only light ammunition -10)
        }
        anims {
            attack = LizardmanShamans.MELEE
            block = LizardmanShamans.BLOCK
            death = LizardmanShamans.DEATH
        }
        slayer {
            assignment = SlayerAssignment.LIZARDMEN
            level = 1
            experience = 157.5
        }
    }
}

LizardmanShamans.ids.forEach { id -> on_npc_combat(npc = id) { npc.queue { LizardmanShamans.handleSpecialCombat(this) } } }
on_npc_combat(npc = LizardmanShamans.SPAWN) { npc.stopMovement() } // it only follows and bursts

DropTableFactory.register(LizardmenDrops.shaman, *LizardmanShamans.ids)
LizardmanShamans.ids.forEach { id ->
    on_npc_death(id) {
        val killer = npc.killer() ?: return@on_npc_death
        val items = DropTableFactory.getDrop(killer, npc.id, rate = DropTableFactory.killRate(killer, npcId = npc.id)) ?: return@on_npc_death
        DropTableFactory.giveDrop(world, killer, npc.id, npc.getCentreTile(), items)
    }
}

// The canyon's three stand in osrs-spawns.json. Caves: one per bay; temple: two per chamber.
listOf(1286 to 9942, 1290 to 9936, 1303 to 9929, 1307 to 9935, 1319 to 9933, 1324 to 9938, 1327 to 9954, 1330 to 9948)
    .forEachIndexed { i, (x, z) -> spawn_npc(npc = LizardmanShamans.CAVES[i % 2], x = x, z = z, walkRadius = 4) }
listOf(1290 to 10098, 1294 to 10094, 1312 to 10094, 1312 to 10098, 1327 to 10094, 1331 to 10098)
    .forEach { (x, z) -> spawn_npc(npc = LizardmanShamans.TEMPLE, x = x, z = z, walkRadius = 3) }

can_attack { attacker, target ->
    val line = if (attacker is Player && target is Npc) LizardmanShamans.refusal(attacker, target) else null
    if (line != null) (attacker as Player).message(line)
    line == null
}

// --------------------------------------------------------------------------------------------------------------------- the caves

fun Plugin.goTo(to: Tile, anim: Int = -1) =
    obstacle {
        if (anim != -1) player.animate(anim)
        wait(1)
        player.moveTo(to)
    }

val CAVE = 66559
shortcut(CAVE, "enter") { goTo(Tile(1305, 9973, 0), 844) }
intArrayOf(66552, 70143).forEach { lair ->
    shortcut(lair, "enter") { player.message("I don't think it would be wise for me to enter this lair. It sounds like a lot of lizardmen are down there.") }
}
shortcut(72079, "squeeze-through") { goTo(Tile(1309, 3574, 0), 844) }

/** Through a crack in the wall between two bays. */
fun Plugin.squeeze(a: Tile, b: Tile) {
    val back = player.tile.getDistance(b) < player.tile.getDistance(a)
    val from = if (back) b else a
    val to = if (back) a else b
    obstacle {
        walkToTile(player, from)
        face(player, Direction.between(from, to))
        wait(1)
        player.animate(844)
        exactMove(player, to, delay = 90, direction = Direction.between(from, to))
        player.animate(-1)
    }
}
intArrayOf(72080, 72081, 72082, 72083).forEach { crevice ->
    shortcut(crevice, "squeeze-through") {
        val at = player.getInteractingGameObj().tile
        when {
            at.x in 1303..1307 && at.z in 9952..9958 -> squeeze(Tile(1305, 9953, 0), Tile(1305, 9957, 0))
            at.x in 1316..1320 && at.z in 9955..9961 -> squeeze(Tile(1318, 9956, 0), Tile(1318, 9960, 0))
            at.x in 1294..1300 && at.z in 9957..9961 -> squeeze(Tile(1295, 9959, 0), Tile(1299, 9959, 0))
            at.x in 1318..1324 && at.z in 9964..9968 -> squeeze(Tile(1319, 9966, 0), Tile(1323, 9966, 0))
        }
    }
}

// -------------------------------------------------------------------------------------------------------------------- the temple

mapOf(70400 to Tile(1292, 10057, 0), 70401 to Tile(1314, 10063, 0), 70402 to Tile(1330, 10069, 0), 70403 to Tile(1312, 10086, 0))
    .forEach { (dwelling, to) -> shortcut(dwelling, "enter") { goTo(to, 844) } }
shortcut(72096, "jump-in") { goTo(Tile(1292, 3676, 0), 3067) }

MysticalBarrier.Barrier.values().forEach { spawn_obj(obj = MysticalBarrier.GREEN, x = it.tile.x, z = it.tile.z, type = 10, rot = it.rot) }

val COLOURS = TimerKey()
fun startColours(player: Player) {
    if (player.tile.regionId == 5277) player.timers[COLOURS] = 1
}
on_enter_region(5277) { startColours(player) }
on_login { startColours(player) }
on_timer(COLOURS) {
    if (player.tile.regionId != 5277) return@on_timer
    MysticalBarrier.show(player)
    player.timers[COLOURS] = 5
}

/** The southern one is passed north and south, the other four east and west. */
MysticalBarrier.COLOURS.forEach { id ->
    shortcut(id, "pass") {
        val at = player.getInteractingGameObj().tile
        val barrier = MysticalBarrier.Barrier.values().firstOrNull { it.tile.sameAs(at) } ?: return@shortcut
        val to =
            if (barrier == MysticalBarrier.Barrier.SOUTH) {
                Tile(player.tile.x.coerceIn(at.x, at.x + 1), if (player.tile.z >= at.z) at.z - 1 else at.z + 1, 0)
            } else {
                Tile(if (player.tile.x > at.x) at.x - 1 else at.x + 1, player.tile.z.coerceIn(at.z, at.z + 1), 0)
            }
        val hurt = MysticalBarrier.pass(player, barrier)
        obstacle {
            walkOverTile(player, to, Render.NONE)
            if (hurt > 0) player.hit(hurt, HitType.REGULAR_HIT)
        }
    }
}

// ---------------------------------------------------------------------------------------------------- the handholds by the canyon

fun Plugin.climbAcross(west: Tile, east: Tile) {
    val from = if (player.tile.x <= (west.x + east.x) / 2) west else east
    val to = if (from == west) east else west
    val direction = if (from == west) Direction.EAST else Direction.WEST
    obstacle {
        walkToTile(player, from)
        face(player, direction)
        wait(1)
        player.animate(1148)
        exactMove(player, to, delay = 120, direction = direction)
        player.animate(-1)
    }
}
intArrayOf(69161, 70691).forEach { holds ->
    shortcut(holds, "climb") {
        if (player.getInteractingGameObj().tile.x < 1465) climbAcross(Tile(1456, 3690, 0), Tile(1460, 3690, 0)) else climbAcross(Tile(1470, 3687, 0), Tile(1475, 3687, 0))
    }
}
