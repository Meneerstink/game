package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.content.skills.fishing.FishingSpot
import gg.rsmod.plugins.content.skills.mining.PickaxeType
import gg.rsmod.plugins.content.skills.mining.RockType
import gg.rsmod.plugins.content.skills.woodcutting.AxeType
import gg.rsmod.plugins.content.skills.woodcutting.TreeType
import kotlin.random.Random

/**
 * FOTO-SCENES-2512 (owner 25-12 'bots aansturen om te fishen andere dingen haha', 'optie 1'): photo bots that look like they train a skill.
 * They stand at a real fishing spot, tree, rock, fire, anvil or furnace close to the director and repeat the player's own skilling
 * animation (which carries the tool) in the rhythm of the real action. No xp, no items, nothing in the world changes.
 */
object PhotoSkills {
    /** [ticks] = the rhythm of the real action (Fishing.kt, Woodcutting.kt, Mining.kt, ...); [needsSpot] false = done on the spot. */
    enum class Skill(val key: String, val label: String, val ticks: Int, val needsSpot: Boolean, val looksFor: String) {
        FISHING("fish", "fishing", 5, true, "fishing spot"),
        WOODCUTTING("chop", "chopping trees", 4, true, "tree"),
        MINING("mine", "mining", 16, true, "rock with ore"),
        COOKING("cook", "cooking", 4, true, "fire or range"),
        SMITHING("smith", "smithing", 5, true, "anvil"),
        SMELTING("smelt", "smelting", 5, true, "furnace"),
        FIREMAKING("fire", "lighting fires", 6, false, ""),
        FLETCHING("fletch", "fletching", 4, false, ""),
        CRAFTING("craft", "crafting leather", 4, false, ""),
        DIGGING("dig", "digging", 4, false, ""),
        HERBLORE("herb", "mixing potions", 3, false, ""),
        MAGIC("alch", "casting High Alchemy", 5, false, ""),
        PRAYER("pray", "praying", 5, false, ""),
        THIEVING("thieve", "pickpocketing", 4, false, ""),
        FARMING("farm", "raking and planting", 5, false, ""),
        RUNECRAFTING("runes", "crafting runes", 7, false, ""),
        SUMMONING("infuse", "infusing pouches", 8, false, ""),
    }

    fun skill(key: String?): Skill? = Skill.values().firstOrNull { it.key.equals(key, ignoreCase = true) }

    /** Something to work at: its south-west [tile], its size, and for a fishing spot the npc (it moves now and then). */
    class Spot(val tile: Tile, val width: Int, val length: Int, val animations: List<Int>, val npc: Npc? = null) {
        val centre: Tile get() = tile.transform((width - 1) / 2, (length - 1) / 2, 0)

        /** The tiles right next to it (not diagonal), where a player would stand. */
        fun sides(): List<Tile> =
            (0 until width).flatMap { dx -> listOf(tile.transform(dx, -1, 0), tile.transform(dx, length, 0)) } +
                (0 until length).flatMap { dz -> listOf(tile.transform(-1, dz, 0), tile.transform(width, dz, 0)) }
    }

    class Place(val spot: Spot, val stand: Tile)

    private val AXES = listOf(AxeType.DRAGON, AxeType.RUNE, AxeType.ADAMANT, AxeType.MITHRIL).map { it.animation }
    private val PICKAXES = listOf(PickaxeType.DRAGON, PickaxeType.RUNE, PickaxeType.ADAMANT, PickaxeType.MITHRIL).map { it.animation }
    private val BOWS = listOf(Anims.FLETCH_MAGIC_LONGBOW, Anims.FLETCH_YEW_LONGBOW, Anims.FLETCH_MAPLE_LONGBOW, Anims.FLETCH_WILLOW_SHORTBOW)
    private val TREES = TreeType.objects.toSet()
    private val ROCKS = RockType.objects.toSet()

    /** The animations of a skill that needs no spot. */
    fun loose(skill: Skill): List<Int> = when (skill) {
        Skill.FISHING -> FishingSpot.values().flatMap { it.tools }.map { it.animation }.distinct()
        Skill.FIREMAKING -> listOf(Anims.LIGHT_FIRE)
        Skill.FLETCHING -> BOWS
        Skill.CRAFTING -> listOf(Anims.CRAFT_LEATHER)
        Skill.DIGGING -> listOf(Anims.DIG_SPADE)
        Skill.HERBLORE -> listOf(Anims.MIX_POTION)
        Skill.MAGIC -> listOf(Anims.SPELL_ALCH)
        Skill.PRAYER -> listOf(Anims.ALTAR_PRAY)
        Skill.THIEVING -> listOf(Anims.PICKPOCKET)
        Skill.FARMING -> listOf(Anims.RAKE_PATCH, Anims.PLANT_SEED_DIBBER)
        Skill.RUNECRAFTING -> listOf(Anims.CRAFT_RUNES)
        Skill.SUMMONING -> listOf(Anims.SUMMONING_INFUSE)
        else -> emptyList()
    }

    /** What a loc offers for [skill]: the animations, or empty when it is something else (a depleted rock, a stump, a table). */
    internal fun animationsFor(skill: Skill, id: Int, name: String, options: List<String?>): List<Int> {
        val opts = options.mapNotNull { it?.lowercase() }
        val label = name.lowercase()
        return when (skill) {
            Skill.WOODCUTTING -> if (id in TREES && "chop down" in opts) AXES else emptyList()
            Skill.MINING -> if (id in ROCKS && "mine" in opts) PICKAXES else emptyList()
            Skill.COOKING -> when {
                label == "fire" -> listOf(Anims.COOK_FIRE)
                opts.any { it == "cook" || it == "cook-at" } || label in COOKERS -> listOf(Anims.COOK_RANGE)
                else -> emptyList()
            }
            Skill.SMITHING -> if (label == "anvil" || "smith" in opts) listOf(Anims.SMITH_ANVIL) else emptyList()
            Skill.SMELTING -> if (label == "furnace" || "smelt" in opts) listOf(Anims.SMELT_FURNACE) else emptyList()
            else -> emptyList()
        }
    }

    private val COOKERS = setOf("range", "cooking range", "stove", "clay oven", "cooking pot")

    /** Everything to work at within [radius] of [around], in the same map. */
    fun spots(world: World, around: Tile, radius: Int, skill: Skill): List<Spot> {
        val map = world.instanceAllocator.getMap(around)
        if (skill == Skill.FISHING) {
            return world.npcs.entries.filterNotNull().filter { it.isSpawned() && !it.invisible && it.tile.isWithinRadius(around, radius) && world.instanceAllocator.getMap(it.tile) === map }
                .mapNotNull { npc -> fishing(npc) }
        }
        val out = mutableListOf<Spot>()
        val chunks = ((around.x - radius) / 8..(around.x + radius) / 8).flatMap { x -> ((around.z - radius) / 8..(around.z + radius) / 8).map { z -> Tile(x * 8, z * 8, around.height) } }
        for (corner in chunks) {
            val chunk = world.chunks.get(corner, createIfNeeded = false) ?: continue
            for (obj in chunk.getEntities<GameObject>(EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT)) {
                // 10 / 11 = the ordinary loc shapes: walls, roofs and floor pieces are nothing to work at.
                if (obj.type !in 10..11 || obj.tile.height != around.height || !obj.tile.isWithinRadius(around, radius)) continue
                val def = world.definitions.getNullable(ObjectDef::class.java, obj.id) ?: continue
                val animations = animationsFor(skill, obj.id, def.name, def.options.toList())
                if (animations.isEmpty() || world.instanceAllocator.getMap(obj.tile) !== map) continue
                val turned = obj.rot % 2 == 1
                out += Spot(obj.tile, if (turned) def.length else def.width, if (turned) def.width else def.length, animations)
            }
        }
        return out
    }

    fun fishing(npc: Npc): Spot? =
        FishingSpot.values().firstOrNull { npc.id in it.objectIds }?.let { Spot(npc.tile, npc.getSize(), npc.getSize(), it.tools.map { tool -> tool.animation }.distinct(), npc) }

    /**
     * A place for the next worker: next to a spot, on one of the [open] tiles, away from everyone in [taken]; first the spots with the
     * fewest workers in [busy], then the ones closest to [around]. [spacing] tiles apart when that fits, closer together when it is full.
     */
    fun place(spots: List<Spot>, open: Set<Tile>, taken: List<Tile>, busy: Map<Tile, Int>, around: Tile, spacing: Int): Place? {
        for (gap in spacing downTo 1) {
            spots.sortedWith(compareBy({ busy[it.tile] ?: 0 }, { it.centre.getDistance(around) })).forEach { spot ->
                spot.sides().filter { it in open && taken.none { other -> other.isWithinRadius(it, gap - 1) } }
                    .minByOrNull { it.getDistance(around) }?.let { return Place(spot, it) }
            }
        }
        return null
    }

    /** The free tile next to a firemaker for its fire. */
    fun fireTile(world: World, stand: Tile, taken: List<Tile>): Tile? =
        listOf(Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH).filter { world.collision.canStep(stand, it) }.map { stand.step(it) }
            .firstOrNull { tile ->
                tile !in taken && world.chunks.get(tile, createIfNeeded = false)?.getEntities<GameObject>(tile, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT).isNullOrEmpty()
            }

    fun animation(options: List<Int>, random: Random = Random): Int = options.random(random)
}
