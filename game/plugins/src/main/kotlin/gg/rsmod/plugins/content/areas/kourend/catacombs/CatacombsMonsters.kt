package gg.rsmod.plugins.content.areas.kourend.catacombs

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.combat.attack.NpcAttacks
import gg.rsmod.plugins.content.combat.getCombatTarget
import java.io.File
import java.io.FileReader

/**
 * The monsters of the Catacombs of Kourend. Stats, drops and places come from the OSRS Wiki (data/cfg/npcs/osrs-*.json); this gives
 * them the attacks of the monster they are a stronger version of (npc-attacks.json: same sections, slayer equipment rules, effects
 * and sounds) with their own animations and max hits.
 */
object CatacombsMonsters {
    const val ABYSSAL_DEMON = 15435
    const val DUST_DEVIL = 15443
    const val BRONZE_DRAGON = 15446
    const val IRON_DRAGON = 15447
    const val STEEL_DRAGON = 15448
    const val KING_SAND_CRAB = 15459
    const val SANDY_BOULDER = 15460
    const val TWISTED_BANSHEE = 15465
    const val BRUTAL_BLUE = 15466
    const val BRUTAL_RED = 15467
    const val BRUTAL_BLACK = 15468
    const val MUTATED_BLOODVELD = 15469
    const val WARPED_JELLY = 15470
    const val GREATER_NECHRYAEL = 15471
    const val DEVIANT_SPECTRE = 15472
    val GHOSTS = intArrayOf(15456, 15457)

    /** Everything that lives here and drops the pieces and shards: "all monsters in the Catacombs except ghosts". */
    val DROPPERS: List<Int> = ((15435..15459) + (15461..15472)).filter { it !in GHOSTS }

    const val DRAGON_MELEE = 16160 // OSRS 80
    const val DRAGON_FIRE = 15610 // 81
    const val METAL_DRAGON_MELEE = 15611 // 91
    const val BRUTAL_CAST = 18168 // 6722
    /**
     * SPELER-20261228-14: the breath of the rev-667 dragons, out of the mouth of their model. These dragons wear that model since 28-12; the
     * OSRS breath (1) is made for the OSRS model and burned at their tail.
     */
    const val DRAGONFIRE_GFX = 2465
    // The magic of the brutal dragons: OSRS spot animations 133, 130 and 88 under their local ids. The rev-667 cache has other
    // graphics on the OSRS numbers (133 is a purple cloud).
    const val BLUE_BALL = 3105
    const val RED_BALL = 3114
    const val BLACK_BALL = 3155
    const val CRAB_ATTACK = 1312
    const val CRAB_BLOCK = 1313
    const val CRAB_DEATH = 1314
    const val DEATH_SPAWN_SOUND = 2418
    const val TELEPORT_SOUND = 2398
    const val MAX_DEATH_SPAWNS = 2

    /** Catacombs monster -> the rev-667 npc it is a version of, for its combat sounds (combat-sounds.json). */
    val SOUNDS: Map<Int, Int> =
        mapOf(
            15435 to 1615, 15436 to 84, 15437 to 84, 15438 to 83, 15439 to 83, 15440 to 83, 15441 to 82, 15442 to 82, 15443 to 1624,
            15444 to 110, 15445 to 110, 15446 to 1590, 15447 to 1591, 15448 to 1592, 15449 to 49, 15450 to 4381, 15454 to 117,
            15455 to 112, 15456 to 103, 15457 to 103, 15458 to 90, 15459 to 1267, 15465 to 1612, 15466 to 54, 15467 to 54, 15468 to 54,
            15469 to 1619, 15470 to 1637, 15471 to 1613, 15472 to 1604, 15479 to 4381, 15480 to 82,
        )

    private class Version(
        val id: Int,
        val of: Int,
        val name: String,
        val anim: Int,
        /** Section id -> max hit; a section that is not named keeps the hit of the monster it is a version of. */
        val max: Map<String, Int>,
        val anims: Map<String, Int> = emptyMap(),
    )

    private val VERSIONS =
        listOf(
            Version(ABYSSAL_DEMON, 1615, "abyssal_demon", 15638, mapOf("melee" to 8)),
            Version(DUST_DEVIL, 1624, "dust_devil", 18055, mapOf("attack" to 10)),
            Version(BRONZE_DRAGON, 1590, "bronze_dragon", METAL_DRAGON_MELEE, mapOf("melee" to 14), mapOf("dragonfire" to DRAGON_FIRE, "fireball" to DRAGON_FIRE)),
            Version(IRON_DRAGON, 1591, "iron_dragon", METAL_DRAGON_MELEE, mapOf("melee" to 19), mapOf("dragonfire" to DRAGON_FIRE, "fireball" to DRAGON_FIRE)),
            Version(STEEL_DRAGON, 1592, "steel_dragon", METAL_DRAGON_MELEE, mapOf("melee" to 24), mapOf("dragonfire" to DRAGON_FIRE, "fireball" to DRAGON_FIRE)),
            Version(TWISTED_BANSHEE, 1612, "banshee", 18178, mapOf("attack" to 9)),
            Version(MUTATED_BLOODVELD, 1619, "bloodveld", 18050, mapOf("attack" to 12)),
            Version(WARPED_JELLY, 1637, "jelly", 15654, mapOf("attack" to 10)),
            Version(GREATER_NECHRYAEL, 1613, "nechryael", 18181, mapOf("melee" to 21)),
            Version(DEVIANT_SPECTRE, 1604, "spectre", 18185, mapOf("goo" to 8, "special" to 14)),
        )

    fun combatDef(name: String) = "catacombs_$name"

    /** The attack rows; the versions they copy are read from [source], so the load order of the scripts does not matter. */
    fun attackRows(source: File = gg.rsmod.plugins.content.areas.kourend.kourendData("npcs/npc-attacks.json")): List<NpcAttacks.Row> {
        val gson = Gson()
        val rows: Map<Int, JsonObject> =
            FileReader(source).use { gson.fromJson(it, JsonArray::class.java) }.map { it.asJsonObject }.associateBy { it["id"].asInt }
        val versions =
            VERSIONS.map { v ->
                val row = (rows[v.of] ?: error("npc-attacks.json has no row ${v.of} for ${v.name}")).deepCopy()
                row.addProperty("id", v.id)
                row.addProperty("combat_def", combatDef(v.name))
                row["attacks"].asJsonArray.map { it.asJsonObject }.forEach { section ->
                    val id = section["id"].asString
                    section.addProperty("anim", v.anims[id] ?: v.anim)
                    v.max[id]?.let { max -> section["hits"].asJsonArray.forEach { it.asJsonObject.addProperty("max", max * 10) } }
                }
                gson.fromJson(row, NpcAttacks.Row::class.java)
            }
        return versions + brutal(BRUTAL_BLUE, "brutal_blue_dragon", 21, BLUE_BALL) + brutal(BRUTAL_RED, "brutal_red_dragon", 22, RED_BALL) +
            brutal(BRUTAL_BLACK, "brutal_black_dragon", 29, BLACK_BALL) +
            NpcAttacks.Row(
                id = KING_SAND_CRAB, name = "King Sand Crab", combatDef = combatDef("king_sand_crab"),
                attacks = listOf(NpcAttacks.Attack(id = "melee", anim = CRAB_ATTACK, hits = listOf(NpcAttacks.HitDef("crush", "crush", max = 60)))),
            )
    }

    /** Brutal dragons use melee, magic and their long range fire as often as each other; out of melee distance only the last two. */
    private fun brutal(id: Int, name: String, max: Int, projectile: Int) =
        NpcAttacks.Row(
            id = id,
            name = name,
            combatDef = combatDef(name),
            attackRange = BRUTAL_RANGE,
            attacks =
                listOf(
                    NpcAttacks.Attack(
                        id = "melee", anim = DRAGON_MELEE, targetSounds = listOf(NpcAttacks.Sound(408)),
                        hits = listOf(NpcAttacks.HitDef("slash", "slash", max = max * 10)),
                    ),
                    NpcAttacks.Attack(
                        id = "magic", range = BRUTAL_RANGE, anim = BRUTAL_CAST, originX = 2, originY = 2, targetSounds = listOf(NpcAttacks.Sound(408)),
                        projectiles = listOf(NpcAttacks.Proj(id = projectile, defHeight = -4, defDelay = 51, timeOffset = -5, multiplier = 10)),
                        hits = listOf(NpcAttacks.HitDef("magic", "magic", max = max * 10)),
                    ),
                    NpcAttacks.Attack(
                        id = "dragonfire", range = BRUTAL_RANGE, anim = DRAGON_FIRE, targetSounds = listOf(NpcAttacks.Sound(3750)),
                        gfx = listOf(NpcAttacks.Gfx(id = DRAGONFIRE_GFX)),
                        hits = listOf(NpcAttacks.HitDef("dragonfire", "dragonfire", special = true, max = 500)),
                    ),
                ),
        )

    const val BRUTAL_RANGE = 8

    // ------------------------------------------------------------------------------------------------ what the attacks do besides damage

    val DEATH_SPAWNS = AttributeKey<MutableList<Npc>>()

    /** A free tile next to [pawn], or null. */
    fun besideTile(pawn: Pawn): Tile? =
        listOf(0 to -1, -1 to 0, 0 to 1, 1 to 0).shuffled().map { (x, z) -> pawn.tile.transform(x, z) }.firstOrNull { !pawn.world.collision.isClipped(it) }

    /**
     * Abyssal demons now and then put themselves or their target next to the other. OSRS Wiki "Abyssal demon" (Mod Ash): each hit, also
     * one of 0, is "a 1/6 chance of teleporting themselves, and if that fails they call a 1/3 chance of teleporting the player".
     */
    fun abyssalTeleport(npc: Npc, target: Pawn) {
        val world = npc.world
        val moves = if (world.random(5) == 0) npc else if (world.random(2) == 0) target else return
        val to = besideTile(if (moves === npc) target else npc) ?: return
        if (!moves.lock.canMove() || (moves is Player && !moves.lock.canTeleport())) return
        world.spawn(gg.rsmod.game.model.TileGraphic(tile = to, id = 409, height = 0))
        world.spawn(gg.rsmod.game.model.entity.AreaSound(to, TELEPORT_SOUND, 5, 1))
        if (moves is Npc) moves.teleportNpc(to) else moves.teleportTo(to)
    }

    /** A nechryael can call up to two death spawns to the fight. */
    fun callDeathSpawn(npc: Npc, target: Pawn) {
        val world = npc.world
        val spawns = npc.attr[DEATH_SPAWNS] ?: mutableListOf<Npc>().also { npc.attr[DEATH_SPAWNS] = it }
        spawns.removeAll { it.isDead() || !it.isSpawned() }
        if (spawns.size >= MAX_DEATH_SPAWNS || world.random(5) != 0) return
        val at = besideTile(target) ?: return
        val spawn = Npc(gg.rsmod.plugins.api.cfg.Npcs.DEATH_SPAWN, at, world)
        spawn.walkRadius = 5
        if (!world.spawn(spawn)) return
        spawns += spawn
        world.spawn(gg.rsmod.game.model.entity.AreaSound(at, DEATH_SPAWN_SOUND, 5, 1))
        spawn.attack(target)
        world.queue {
            // They leave with their nechryael, and never outlive the fight.
            var idle = 0
            while (spawn.isSpawned() && !spawn.isDead()) {
                wait(1)
                idle = if (npc.isDead() || !npc.isSpawned() || spawn.getCombatTarget() == null) idle + 1 else 0
                if (idle >= DEATH_SPAWN_IDLE) world.remove(spawn)
            }
        }
    }

    const val DEATH_SPAWN_IDLE = 25
}
