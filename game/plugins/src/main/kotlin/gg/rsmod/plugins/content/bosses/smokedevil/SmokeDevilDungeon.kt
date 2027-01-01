package gg.rsmod.plugins.content.bosses.smokedevil

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.SLAYER_AMOUNT
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.combat.attack.NpcAttacks
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.skills.slayer.Krystilia
import gg.rsmod.plugins.content.skills.slayer.SlayerEquipment
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment

/**
 * The Smoke Devil Dungeon south of Castle Wars with the lair of the Thermonuclear smoke devil (DONOR-2312-BAZEN-KLEIN). Tiles and doors:
 * OSRS map cache and Kronos-184 (SmokeDevilDungeon.java); spawns: OpenRune-242; numbers and text: OSRS Wiki.
 */
object SmokeDevilDungeon {
    val REGIONS = listOf(9363, 9619)
    const val NPC_SMOKE_DEVIL = 498
    const val NPC_THERMY = 499
    const val NPC_BREIVE = 7654
    const val LOC_SMOKY_CAVE = 30176
    const val LOC_EXIT = 534
    const val LOC_LAIR_IN = 535
    const val LOC_LAIR_OUT = 536

    const val DEF_SMOKE_DEVIL = "smoke_devil"
    const val DEF_THERMY = "thermonuclear_smoke_devil"
    private const val SEQ_ATTACK = 3847
    const val SEQ_BLOCK = 3848
    const val SEQ_DEATH = 3849
    private const val SPOT_SMOKE_HIT = 643
    private const val SPOT_SMOKE_PROJ = 644
    const val REACH = 8

    /** Max hits in the x10 unit of the attack rows (OSRS Wiki: 8 and 20; without a facemask the smoke chokes for up to 18). */
    const val MAX_THERMY = 80
    const val MAX_SMOKE_DEVIL = 200
    const val MAX_CHOKE = 180

    /** Kronos-184: 20 damage for anyone in the dungeon without protection; here every 20 ticks. */
    const val SMOKE_DAMAGE = 20
    const val SMOKE_TICKS = 20

    /** South-west tile of the 3x2 smoky cave on the surface. */
    val MOUTH = Tile(2411, 3061)
    val BREIVE = Tile(2410, 3060)

    /** Rev 667 'Plant' 1394 (2x2) around the mouth: in the cave, under Breive and on the tiles south of the cave. */
    const val LOC_PLANT = 1394
    val PLANTS = listOf(Tile(2410, 3060), Tile(2412, 3061), Tile(2412, 3059))
    private val SURFACE = Tile(2412, 3060)
    /** OSRS lands on 2404,9415 next to the crevice; six tiles further in here, where the camera is clear of the back of the cave wall. */
    private val DUNGEON = Tile(2404, 9421)
    private val LAIR = Tile(2376, 9452)
    private val OUTSIDE_LAIR = Tile(2379, 9452)
    val THERMY = Tile(2360, 9452)

    val SMOKE_DEVILS = listOf(2351 to 9448, 2354 to 9455, 2358 to 9445, 2367 to 9455, 2368 to 9442, 2370 to 9449, 2380 to 9429, 2382 to 9458,
        2382 to 9465, 2383 to 9444, 2384 to 9434, 2384 to 9452, 2390 to 9459, 2391 to 9422, 2391 to 9443, 2393 to 9437, 2395 to 9450,
        2396 to 9430, 2398 to 9442, 2399 to 9459, 2401 to 9421, 2402 to 9448, 2404 to 9454, 2405 to 9438, 2406 to 9433, 2409 to 9461,
        2410 to 9452, 2412 to 9421, 2412 to 9427, 2413 to 9433, 2413 to 9444, 2417 to 9455, 2419 to 9424, 2419 to 9435, 2421 to 9460,
        2422 to 9448)

    const val STICK_TO_TASK = "Breive wants you to stick to your Slayer assignments."
    const val BREIVE_WARNING = "Hey you don't *cough* wanna go in there without *cough* some kind of protection from the smoke. " +
        "Your lungs aren't as tough as *wheeze* mine."
    const val DIARY_TASK = "WES_EL2"

    private val NO_LAIR_WARNING = AttributeKey<Boolean>(persistenceKey = "smoke_devil_lair_no_warning")

    fun inDungeon(tile: Tile) = tile.height == 0 && tile.regionId in REGIONS
    fun inLair(tile: Tile) = tile.height == 0 && tile.x in 2350..2377 && tile.z in 9436..9462

    fun ready() = BossIds.ready(npcs = listOf(NPC_SMOKE_DEVIL, NPC_THERMY, NPC_BREIVE), regions = REGIONS,
        locs = listOf(LOC_SMOKY_CAVE, LOC_EXIT, LOC_LAIR_IN, LOC_LAIR_OUT))

    fun masked(player: Player) = SlayerEquipment.headProtection(player, "face mask")

    /** Breive only lets his devils be fought on a task for them; a Wilderness task is only for the Wilderness. */
    fun onTask(player: Player): Boolean = gg.rsmod.plugins.content.skills.slayer.SlayerFreePass.has(player) || (player.attr[SLAYER_AMOUNT] ?: 0) > 0 && player.attr[Krystilia.TASK] != true &&
        player.getSlayerAssignment().let { it == SlayerAssignment.SMOKE_DEVILS || it == SlayerAssignment.THERMONUCLEAR_SMOKE_DEVIL }

    /** OSRS: the boss may be killed off-task until the Western Provinces diary has its kill. */
    fun mayAttack(player: Player, thermy: Boolean) = onTask(player) || (thermy && !Diaries.isDone(player, DIARY_TASK))

    // ------------------------------------------------------------------ attacks

    /** The smoke attack of both devils: ranged against a facemask, choking (stat drain, always felt) without one. */
    fun attackRow(id: Int, name: String, def: String, max: Int): NpcAttacks.Row {
        val anim = BossIds.seq(SEQ_ATTACK) ?: -1
        val proj = listOfNotNull(BossIds.spot(SPOT_SMOKE_PROJ)).map {
            NpcAttacks.Proj(id = it, defHeight = 43, defEndHeight = 31, defDelay = 51, defCurve = 16, timeOffset = 5, multiplier = 5)
        }
        val impact = listOfNotNull(BossIds.spot(SPOT_SMOKE_HIT)).map { NpcAttacks.Gfx(id = it, defHeight = 60) }
        return NpcAttacks.Row(id = id, name = name, combatDef = def, attackRange = REACH, attacks = listOf(
            NpcAttacks.Attack(id = "smoke", range = REACH, condition = "face_mask", anim = anim, projectiles = proj, impactGfx = impact,
                hits = listOf(NpcAttacks.HitDef(offense = "range", max = max))),
            NpcAttacks.Attack(id = "choke", range = REACH, condition = "no_face_mask", anim = anim, projectiles = proj, impactGfx = impact,
                impactRegardless = true, hits = listOf(NpcAttacks.HitDef(offense = "range", max = MAX_CHOKE)), drains = CHOKE_DRAINS),
        ))
    }

    /** The dust devil's drains (data/cfg/npcs/npc-attacks.json, Void 'special'). */
    private val CHOKE_DRAINS = listOf("attack" to 1.0, "strength" to 1.0, "ranged" to 1.0, "magic" to 1.0, "defence" to 0.5, "prayer" to 0.5,
        "agility" to 0.5).map { (skill, multiplier) -> NpcAttacks.Drain(skill = skill, multiplier = multiplier) }

    // ------------------------------------------------------------------ ways in and out

    fun enter(player: Player) {
        if (!ready()) {
            println("PROBLEM BOSS smoke devil: the import is not complete, the dungeon stays closed")
            player.message("The cave is blocked at the moment.")
            return
        }
        if (masked(player)) {
            player.moveTo(DUNGEON)
            return
        }
        player.queue {
            BossIds.npc(NPC_BREIVE)?.let { chatNpc(BREIVE_WARNING, npc = it) }
            if (options("Enter anyway.", "Stay outside.") == 1) player.moveTo(DUNGEON)
        }
    }

    fun leave(player: Player) = player.moveTo(SURFACE)

    fun enterLair(player: Player) {
        if (player.attr[NO_LAIR_WARNING] == true) {
            player.moveTo(LAIR)
            return
        }
        player.queue {
            messageBox("<col=7f0000>WARNING!</col>", "This is the lair of the Smoke Devil boss.", "Are you sure you want to enter?")
            when (options("Yes.", "Yes, and don't warn me again.", "No.", title = "Enter the boss area?")) {
                1 -> player.moveTo(LAIR)
                2 -> {
                    player.attr[NO_LAIR_WARNING] = true
                    player.moveTo(LAIR)
                }
            }
        }
    }

    fun leaveLair(player: Player) = player.moveTo(OUTSIDE_LAIR)

    fun peekText(inside: Int) = when (inside) {
        0 -> "You look inside the crevice and see no adventurers inside the cave."
        1 -> "You look inside the crevice and see 1 adventurer inside the cave."
        else -> "You look inside the crevice and see $inside adventurers inside the cave."
    }

    fun peek(player: Player) =
        player.message(peekText(player.world.players.entries.count { it != null && it.isOnline && !it.isDead() && inLair(it.tile) }))
}
