package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.SlayerAssignment.*
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable
import gg.rsmod.plugins.content.unlocks.UnlockNpcRewards

/**
 * OSRS-GEBIED-WERKING-2412 (owner 24-12 '1309, 3784, 0 hier naast moet een slayer master zitten'): Konar quo Maten, Mount Karuulm
 * (OSRS Wiki, 25-12-2026). Her task comes with a location: after the monster a second roll gives every location of [LOCATIONS] an
 * equal chance; only kills in there count. Boss tasks have no location.
 *
 * A location is only given when the monster really stands there in this world ([locations] reads the npcs), so a dungeon the map does
 * not have (Chasm of Fire, Iorwerth Dungeon, Stronghold Slayer Cave ...) is never assigned; a monster without any location is no task.
 * Not here: Fossil Island wyverns and lesser naguas (no such monsters to kill).
 */
object Konar {
    /** The [Area] name of the current task; only there while the task is hers and has a location. */
    val AREA = AttributeKey<String>(persistenceKey = "slayer_konar_area")

    data class Box(val x: IntRange, val z: IntRange) {
        operator fun contains(tile: Tile): Boolean = tile.x in x && tile.z in z
    }

    private fun quest(name: String): (Player) -> Boolean = { QuestStatus.isCompleted(it, name) }

    /** [place] is how the task names it. The boxes are map squares of this world's npc spawns (census 25-12-2026). */
    enum class Area(val place: String, vararg val boxes: Box, val open: (Player) -> Boolean = { true }) {
        CATACOMBS("the Catacombs of Kourend", Box(1600..1727, 9984..10111)),
        SLAYER_TOWER("the Slayer Tower", Box(3392..3455, 3520..3583), open = quest("Priest in Peril")),
        ABYSS("the Abyss", Box(3008..3071, 4736..4927)),
        STRONGHOLD_OF_SECURITY("the Stronghold of Security", Box(1856..2367, 5184..5247)),
        GOD_WARS("the God Wars Dungeon", Box(2816..2943, 5248..5375), open = { p ->
            QuestStatus.isCompleted(p, "Death Plateau") && maxOf(p.skills.getMaxLevel(Skills.STRENGTH), p.skills.getMaxLevel(Skills.AGILITY)) >= 60
        }),
        FREMENNIK_SLAYER("the Fremennik Slayer Dungeon", Box(2688..2815, 9984..10047)),
        TAVERLEY("Taverley Dungeon", Box(2816..2943, 9728..9855)),
        BRIMHAVEN("Brimhaven Dungeon", Box(2624..2751, 9408..9599)),
        EVIL_CHICKEN("the Evil Chicken's Lair", Box(1536..1599, 4352..4415)),
        MEIYERDITCH("the Meiyerditch Laboratories", Box(3520..3647, 9728..9791)),
        BRINE_RAT_CAVERN("the Brine Rat Cavern", Box(2688..2751, 10112..10175)),
        KRAKEN_COVE("the Kraken Cove", Box(2240..2303, 9984..10047)),
        WATERBIRTH("Waterbirth Island", Box(2432..2559, 10112..10175), Box(2432..2495, 10048..10111), Box(1792..1919, 4352..4415), Box(2880..2943, 4416..4479)),
        LIGHTHOUSE("the Lighthouse", Box(2496..2559, 9984..10047)),
        MOURNER_TUNNELS("the Mourner Tunnels", Box(1984..2047, 4608..4671)),
        KARUULM("the Karuulm Slayer Dungeon", Box(1216..1407, 10112..10303)),
        SMOKE_DUNGEON("the Smoke Dungeon", Box(3200..3327, 9344..9407)),
        WATERFALL("the Waterfall Dungeon", Box(2560..2623, 9856..9919), open = quest("Waterfall Quest")),
        WITCHAVEN("the Witchaven Dungeon", Box(2688..2751, 9664..9727)),
        KALPHITE_LAIR("the Kalphite Lair", Box(3456..3519, 9472..9535)),
        ZANARIS("Zanaris", Box(2368..2495, 4352..4479), open = quest("Lost City")),
        POISON_WASTE("the Poison Waste Dungeon", Box(1920..2047, 4160..4287), open = quest("The Path of Glouphrie")),
        LIZARDMAN_CANYON("the Lizardman Canyon", Box(1408..1535, 3648..3775)),
        LIZARDMAN_SETTLEMENT("the Lizardman Settlement", Box(1280..1407, 3456..3647), Box(1280..1343, 9920..9983)),
        MOLCH("Molch", Box(1280..1343, 3648..3711), Box(1280..1343, 10048..10111)),
        LITHKREN("the Lithkren Vault", Box(1536..1599, 5056..5119), open = { it.attr[UnlockNpcRewards.DRAGON_SLAYER_II_UNLOCKED] == true }),
        FORTHOS("the Forthos Dungeon", Box(1792..1855, 9920..9983)),
        ASGARNIAN_ICE("the Asgarnian Ice Dungeon", Box(3008..3071, 9536..9599)),
        SMOKE_DEVILS("the Smoke Devil Dungeon", Box(2304..2431, 9408..9471)),
        TROLL_STRONGHOLD("the Troll Stronghold", Box(2816..2879, 3648..3775), Box(2816..2879, 10048..10111), open = quest("Death Plateau")),
        DEATH_PLATEAU("the Death Plateau", Box(2816..2943, 3584..3647), open = quest("Death Plateau")),
        KELDAGRIM("Keldagrim", Box(2752..2815, 10112..10175)),
        FREMENNIK_ISLES("the Fremennik Isles", Box(2304..2431, 3776..3903), Box(2368..2431, 10240..10303), open = quest("The Fremennik Isles")),
        QUIDAMORTEM("the area south of Mount Quidamortem", Box(1216..1279, 3456..3583)),
        DARKMEYER("Darkmeyer", Box(3584..3711, 3328..3391), open = quest("Darkness of Hallowvale")),
        ANCIENT_CAVERN("the Ancient Cavern", Box(1664..1791, 5248..5375)),
        ;

        operator fun contains(tile: Tile): Boolean = boxes.any { tile in it }
    }

    /** OSRS Wiki 'Konar quo Maten' assignments, the locations this map can have (the rest is named in the class note). */
    val LOCATIONS: Map<SlayerAssignment, List<Area>> = mapOf(
        ABERRANT_SPECTRE to listOf(Area.CATACOMBS, Area.SLAYER_TOWER),
        ABYSSAL_DEMON to listOf(Area.CATACOMBS, Area.ABYSS, Area.SLAYER_TOWER),
        ANKOU to listOf(Area.STRONGHOLD_OF_SECURITY, Area.CATACOMBS),
        AVIANSIE to listOf(Area.GOD_WARS),
        BASILISKS to listOf(Area.FREMENNIK_SLAYER),
        BLACK_DEMON to listOf(Area.CATACOMBS, Area.TAVERLEY, Area.BRIMHAVEN),
        BLACK_DRAGON to listOf(Area.CATACOMBS, Area.EVIL_CHICKEN, Area.TAVERLEY),
        BLOODVELD to listOf(Area.CATACOMBS, Area.GOD_WARS, Area.MEIYERDITCH, Area.SLAYER_TOWER),
        BLUE_DRAGONS to listOf(Area.CATACOMBS, Area.TAVERLEY),
        BRINE_RATS to listOf(Area.BRINE_RAT_CAVERN),
        CAVE_KRAKEN to listOf(Area.KRAKEN_COVE),
        DAGANNOTH to listOf(Area.CATACOMBS, Area.LIGHTHOUSE, Area.WATERBIRTH),
        DARK_BEASTS to listOf(Area.MOURNER_TUNNELS),
        DRAKES to listOf(Area.KARUULM),
        DUST_DEVIL to listOf(Area.CATACOMBS, Area.SMOKE_DUNGEON),
        FIRE_GIANT to listOf(Area.BRIMHAVEN, Area.CATACOMBS, Area.KARUULM, Area.WATERFALL),
        GARGOYLE to listOf(Area.SLAYER_TOWER),
        GREATER_DEMON to listOf(Area.CATACOMBS, Area.KARUULM, Area.BRIMHAVEN),
        HELLHOUNDS to listOf(Area.KARUULM, Area.CATACOMBS, Area.TAVERLEY, Area.WITCHAVEN),
        HYDRAS to listOf(Area.KARUULM),
        JELLY to listOf(Area.FREMENNIK_SLAYER, Area.CATACOMBS),
        KALPHITE to listOf(Area.KALPHITE_LAIR),
        KURASK to listOf(Area.FREMENNIK_SLAYER),
        LIZARDMEN to listOf(Area.LIZARDMAN_CANYON, Area.LIZARDMAN_SETTLEMENT, Area.MOLCH),
        METAL_DRAGONS to listOf(Area.BRIMHAVEN, Area.CATACOMBS, Area.LITHKREN),
        SlayerAssignment.MUTATED_ZYGOMITES to listOf(Area.ZANARIS),
        NECHRYAEL to listOf(Area.CATACOMBS, Area.SLAYER_TOWER),
        RED_DRAGONS to listOf(Area.BRIMHAVEN, Area.CATACOMBS, Area.FORTHOS),
        SKELETAL_WYVERNS to listOf(Area.ASGARNIAN_ICE),
        SlayerAssignment.SMOKE_DEVILS to listOf(Area.SMOKE_DEVILS),
        TROLLS to listOf(Area.TROLL_STRONGHOLD, Area.KELDAGRIM, Area.DEATH_PLATEAU, Area.QUIDAMORTEM, Area.FREMENNIK_ISLES),
        TUROTH to listOf(Area.FREMENNIK_SLAYER),
        VAMPYRES to listOf(Area.DARKMEYER),
        SlayerAssignment.WARPED_CREATURES to listOf(Area.POISON_WASTE),
        WATERFIENDS to listOf(Area.ANCIENT_CAVERN, Area.KRAKEN_COVE),
        WYRMS to listOf(Area.KARUULM),
    )

    /** Monsters whose npcs only appear once somebody is there (cave krakens hide in whirlpools, zygomites are fungi): their location always counts. */
    private val HIDDEN = setOf(CAVE_KRAKEN, SlayerAssignment.MUTATED_ZYGOMITES)

    /** Tests put the locations in here; otherwise filled from the world's npcs at the first request (spawns do not change after boot). */
    internal val present = HashMap<SlayerAssignment, List<Area>>()

    private fun present(world: World, assignment: SlayerAssignment): List<Area> = present.getOrPut(assignment) {
        val all = LOCATIONS[assignment].orEmpty()
        if (assignment in HIDDEN) return@getOrPut all
        val found = HashSet<Area>()
        world.npcs.forEach { npc -> if (npc.owner == null && SlayerTaskTable.matches(assignment, npc)) all.forEach { if (npc.tile in it) found += it } }
        all.filter { it in found }
    }

    /** The locations [player] can get for this monster. */
    fun locations(player: Player, assignment: SlayerAssignment): List<Area> = present(player.world, assignment).filter { it.open(player) }

    fun offers(player: Player, assignment: SlayerAssignment): Boolean = assignment == BOSS || locations(player, assignment).isNotEmpty()

    /** The second roll; the caller has committed the task ([SlayerTasks.assign]). */
    fun roll(player: Player, assignment: SlayerAssignment) {
        val options = locations(player, assignment)
        player.attr[AREA] = options[player.world.random(options.size - 1)].name
    }

    /** Is the current task hers (with or without a location)? */
    fun active(player: Player): Boolean = player.attr.has(SLAYER_ASSIGNMENT) && player.attr[Krystilia.TASK] != true &&
        SlayerMaster.getMaster(player.attr[SLAYER_MASTER] ?: -1) == SlayerMaster.KONAR

    fun area(player: Player): Area? = if (active(player)) player.attr[AREA]?.let { name -> Area.values().firstOrNull { it.name == name } } else null

    /** Every kill counts without a location; with one only there. */
    fun counts(player: Player, npc: Npc): Boolean = area(player)?.let { npc.tile in it } ?: true

    fun summary(player: Player): String? = area(player)?.let { area ->
        "You're currently assigned to bring balance to ${player.getSlayerAssignment()?.identifier?.lowercase()} in ${area.place}; you have ${player.attr[SLAYER_AMOUNT] ?: 0} more to go."
    }
}
