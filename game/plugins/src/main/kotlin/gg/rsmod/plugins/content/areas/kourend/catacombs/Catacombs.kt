package gg.rsmod.plugins.content.areas.kourend.catacombs

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.hasItem
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.drops.DropTableBuilder
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.skills.fishing.FishingItems

/** The Catacombs of Kourend: the dark totem, the shards, prayer from buried bones and Skotizo's loot. OSRS Wiki, 23-12-2026. */
object Catacombs {
    /** The four map squares of the dungeon; Skotizo's arena is our square 7066 (1728,9856; OSRS square 9048, import batch 'skotizo-arena'). */
    val REGIONS = intArrayOf(6556, 6557, 6812, 6813)
    const val ARENA = 7066

    fun inside(tile: Tile) = tile.regionId in REGIONS

    // ------------------------------------------------------------------------------------------------------------- dark totem

    val PIECES = intArrayOf(KourendItems.DARK_TOTEM_BASE, KourendItems.DARK_TOTEM_MIDDLE, KourendItems.DARK_TOTEM_TOP)

    /** Which piece somebody gets who already owns all three. */
    private val NEXT_PIECE = AttributeKey<Int>(persistenceKey = "dark_totem_next")

    /** Base, middle, top: the first one the player does not own yet, and round again when he has them all. */
    fun nextPiece(player: Player): Int {
        PIECES.firstOrNull { !player.hasItem(it) }?.let { return it }
        val next = (player.attr[NEXT_PIECE] ?: 0).coerceIn(PIECES.indices)
        player.attr[NEXT_PIECE] = (next + 1) % PIECES.size
        return PIECES[next]
    }

    /** One in this many kills gives a piece: 500 minus its hitpoints. */
    fun totemRate(hitpoints: Int) = 500 - hitpoints.coerceIn(0, 499)

    /** Three in this many kills give an ancient shard. */
    fun shardRate(hitpoints: Int) = 2 * (500 - hitpoints.coerceAtMost(400))

    fun extras(
        hitpoints: Int,
        charms: IntArray? = null,
    ): DropTableBuilder.() -> Unit =
        DropTableFactory.build {
            table("Catacombs: dark totem") {
                total(3 * totemRate(hitpoints))
                PIECES.forEach { obj(it, slots = 1) }
                nothing(3 * totemRate(hitpoints) - 3)
            }
            table("Catacombs: ancient shard") {
                total(shardRate(hitpoints))
                obj(Items.ANCIENT_SHARD, slots = 3)
                nothing(shardRate(hitpoints) - 3)
            }
            if (charms != null) {
                table("Charms") {
                    val (gold, green, crimson, blue) = charms
                    total(1000)
                    obj(Items.GOLD_CHARM, slots = gold)
                    obj(Items.GREEN_CHARM, slots = green)
                    obj(Items.CRIMSON_CHARM, slots = crimson)
                    obj(Items.BLUE_CHARM, slots = blue)
                    nothing(1000 - charms.sum())
                }
            }
        }

    /** Our Summoning charms (gold, green, crimson, blue of 1000): the rates of the monster each one is a version of. */
    val CHARMS: Map<Int, IntArray> =
        buildMap {
            fun put(ids: IntRange, vararg rates: Int) = ids.forEach { put(it, rates) }
            put(15436..15437, 21, 11, 44, 2)
            put(15438..15440, 70, 40, 260, 10)
            put(15441..15442, 20, 8, 30, 7)
            put(15449..15449, 690, 50, 50, 10)
            put(15450..15450, 240, 20, 20, 5)
            put(15454..15454, 150, 10, 10, 2)
            put(15455..15455, 360, 30, 30, 7)
            put(15465..15465, 3, 7, 1, 1)
            put(15469..15469, 90, 31, 50, 10)
            put(15471..15471, 90, 40, 310, 11)
            put(15472..15472, 120, 60, 40, 50)
        }

    // ------------------------------------------------------------------------------------------------------------------ prayer

    private val BONES = setOf(Items.BONES, Items.BURNT_BONES, Items.BAT_BONES, Items.WOLF_BONES)

    /** Prayer points a bone buried here gives back: normal bones 1, big bones 2, dragon bones and better 4. */
    fun prayerFrom(bone: Int): Int =
        when (bone) {
            in BONES -> 1
            Items.BIG_BONES -> 2
            Items.DRAGON_BONES, Items.FROST_DRAGON_BONES, KourendItems.WYRM_BONES, KourendItems.DRAKE_BONES,
            KourendItems.HYDRA_BONES,
            -> 4
            else -> 0
        }

    fun buried(player: Player, bone: Int) {
        val points = if (inside(player.tile)) prayerFrom(bone) else 0
        if (points <= 0) return
        player.skills.alterCurrentLevel(Skills.PRAYER, points)
    }

    // ----------------------------------------------------------------------------------------------------------------- Skotizo

    /** OSRS Wiki 'Skotizo'. Not in this world, so left out: the ensouled demon head; the brimstone key is Konar's. */
    val skotizo =
        DropTableFactory.build {
            guaranteed {
                obj(Items.INFERNAL_ASHES)
                obj(Items.CLUE_SCROLL_HARD)
            }
            table("Ancient shards") {
                total(100)
                obj(Items.ANCIENT_SHARD, quantity = 1, slots = 75)
                obj(Items.ANCIENT_SHARD, quantity = 2, slots = 15)
                obj(Items.ANCIENT_SHARD, quantity = 3, slots = 5)
                obj(Items.ANCIENT_SHARD, quantity = 4, slots = 4)
                obj(Items.ANCIENT_SHARD, quantity = 5, slots = 1)
            }
            main {
                total(1000)
                obj(Items.UNCUT_DRAGONSTONE_NOTED, quantity = 10, slots = 9)
                obj(Items.UNCUT_ONYX, slots = 1)
                obj(Items.RUNE_PLATEBODY_NOTED, quantity = 3, slots = 70)
                obj(Items.RUNE_PLATELEGS_NOTED, quantity = 3, slots = 70)
                obj(Items.RUNE_PLATESKIRT_NOTED, quantity = 3, slots = 70)
                obj(Items.DEATH_RUNE, quantity = 500, slots = 70)
                obj(Items.SOUL_RUNE, quantity = 450, slots = 70)
                obj(Items.BLOOD_RUNE, quantity = 450, slots = 70)
                obj(Items.ADAMANTITE_ORE_NOTED, quantity = 75, slots = 70)
                obj(Items.GRIMY_SNAPDRAGON_NOTED, quantity = 20, slots = 70)
                obj(Items.GRIMY_TORSTOL_NOTED, quantity = 20, slots = 70)
                obj(Items.RUNE_BAR_NOTED, quantity = 20, slots = 70)
                obj(Items.MAHOGANY_PLANK_NOTED, quantity = 150, slots = 70)
                obj(Items.BATTLESTAFF_NOTED, quantity = 25, slots = 70)
                obj(Items.ONYX_BOLT_TIPS, quantity = 40, slots = 70)
                obj(Items.SHIELD_LEFT_HALF, slots = 10)
                obj(FishingItems.RAW_ANGLERFISH_NOTED, quantity = 60, slots = 70)
            }
            table("Elite clue") {
                total(5)
                obj(Items.CLUE_SCROLL_ELITE)
                nothing(4)
            }
            table("Dark claw") {
                total(25)
                obj(KourendItems.DARK_CLAW)
                nothing(24)
            }
            table("Jar of darkness") {
                total(200)
                obj(KourendItems.JAR_OF_DARKNESS)
                nothing(199)
            }
            table("Dark totem") {
                total(128)
                PIECES.forEach { obj(it) }
                obj(KourendItems.DARK_TOTEM)
                nothing(124)
            }
            // The rates of the black demon he counts as.
            table("Charms") {
                total(1000)
                obj(Items.GOLD_CHARM, slots = 21)
                obj(Items.GREEN_CHARM, slots = 11)
                obj(Items.CRIMSON_CHARM, slots = 44)
                obj(Items.BLUE_CHARM, slots = 2)
                nothing(922)
            }
        }
}
