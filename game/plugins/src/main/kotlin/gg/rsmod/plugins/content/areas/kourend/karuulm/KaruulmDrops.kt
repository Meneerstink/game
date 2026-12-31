package gg.rsmod.plugins.content.areas.kourend.karuulm

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.drops.DropTableBuilder
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.TableBuilder
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Herbs
import gg.rsmod.plugins.content.drops.global.Rare
import gg.rsmod.plugins.content.drops.global.Seeds
import gg.rsmod.plugins.content.skills.fishing.FishingItems
import gg.rsmod.plugins.content.skills.slayer.BrimstoneChest

/**
 * Drops of the wyrm, drake and hydra: OSRS Wiki 23-12-2026. The uniques are five times as common on the matching Slayer task. Not in
 * these tables: the brimstone key, that is Konar's. Charms are our Summoning (rates of the
 * greater demon for the wyrm, of the nechryael for the drake and the hydra).
 */
object KaruulmDrops {
    /** Which brimstone ring part a player gets next: eye, fang, heart, and round again (Wiki: 'dropped in order'). */
    val NEXT_PART = AttributeKey<Int>(persistenceKey = "hydra_part_next")
    val PARTS = intArrayOf(KourendItems.HYDRAS_EYE, KourendItems.HYDRAS_FANG, KourendItems.HYDRAS_HEART)

    /** Turns a rolled ring part into the one [player] is due. */
    fun inOrder(player: Player, items: List<Item>): List<Item> =
        items.map { item ->
            if (item.id !in PARTS) return@map item
            val next = (player.attr[NEXT_PART] ?: 0).coerceIn(0, 2)
            player.attr[NEXT_PART] = (next + 1) % 3
            Item(PARTS[next], item.amount)
        }

    private fun TableBuilder.herbs(slots: Int, quantity: IntRange) {
        // HerbDropLines "1-2" / "1-3" = that many of the one herb the table lands on.
        val each = slots / (quantity.last - quantity.first + 1)
        quantity.forEach { table(Herbs.minorHerbTable, slots = each, quantity = it) }
    }

    private fun DropTableBuilder.charms(gold: Int, green: Int, crimson: Int, blue: Int) =
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, slots = gold)
            obj(Items.GREEN_CHARM, slots = green)
            obj(Items.CRIMSON_CHARM, slots = crimson)
            obj(Items.BLUE_CHARM, slots = blue)
            nothing(1000 - gold - green - crimson - blue)
        }

    val wyrm =
        DropTableFactory.build {
            guaranteed { obj(KourendItems.WYRM_BONES) }
            table("Uniques") {
                val s = if (KaruulmArea.onTask(player, SlayerAssignment.WYRMS)) 5 else 1
                total(10_000)
                obj(KourendItems.DRAGON_SHORTSWORD, slots = s)
                obj(KourendItems.DRAGON_HARPOON, slots = s)
                obj(Items.DRAGON_KNIFE, quantityRange = 75..150, slots = s)
                obj(Items.DRAGON_THROWNAXE, quantityRange = 75..150, slots = s)
                nothing(10_000 - 4 * s)
            }
            main {
                total(152) // x/76, doubled for the 1-2 herbs
                obj(Items.ADAMANT_HATCHET, slots = 4)
                obj(Items.RED_DHIDE_CHAPS, slots = 6)
                obj(Items.ADAMANT_SQ_SHIELD, slots = 4)
                obj(Items.ADAMANT_BATTLEAXE, slots = 4)
                obj(Items.ADAMANT_2H_SWORD, slots = 4)
                obj(Items.EARTH_BATTLESTAFF, slots = 2)
                obj(Items.RUNE_MED_HELM, slots = 4)
                obj(Items.RUNE_BATTLEAXE, slots = 2)
                obj(Items.DRAGON_DAGGER, slots = 2)
                obj(Items.FIRE_RUNE, quantity = 200, slots = 20)
                obj(Items.EARTH_RUNE, quantityRange = 75..150, slots = 20)
                obj(Items.SOUL_RUNE, quantityRange = 15..20, slots = 10)
                obj(Items.BLOOD_RUNE, quantityRange = 25..30, slots = 10)
                herbs(8, 1..2)
                table(Seeds.rareSeedTable, slots = 6)
                obj(Items.COINS_995, quantityRange = 950..1450, slots = 16)
                obj(Items.BASS, slots = 14)
                obj(Items.PURE_ESSENCE_NOTED, quantityRange = 200..300, slots = 6)
                obj(Items.RUNE_ARROWTIPS, quantityRange = 8..12, slots = 4)
                obj(Items.ADAMANT_ARROWTIPS, quantityRange = 8..12, slots = 4)
                table(Gems.gemTable, slots = 2)
            }
            table("Hard clue") {
                total(256)
                obj(Items.CLUE_SCROLL_HARD)
                nothing(255)
            }
            charms(70, 40, 260, 10)
        }

    /** The drake's own herbs, 6/93: useful and combat herbs, 1-3 at a time. */
    private val drakeHerbs: DropTableBuilder.() -> Unit =
        DropTableFactory.build {
            main {
                total(32)
                listOf(
                    Items.GRIMY_AVANTOE to 5, Items.GRIMY_KWUARM to 5, Items.GRIMY_RANARR to 4, Items.GRIMY_SNAPDRAGON to 4,
                    Items.GRIMY_CADANTINE to 4, Items.GRIMY_DWARF_WEED to 4, Items.GRIMY_LANTADYME to 3, Items.GRIMY_TORSTOL to 3,
                ).forEach { (herb, slots) -> obj(herb, quantityRange = 1..3, slots = slots) }
            }
        }

    val drake =
        DropTableFactory.build {
            guaranteed { obj(KourendItems.DRAKE_BONES) }
            table("Uniques") {
                val task = KaruulmArea.onTask(player, SlayerAssignment.DRAKES)
                val boot = if (task) 625 else 125 // 1/512, 1/2560
                val thrown = if (task) 160 else 32 // 1/2000, 1/10000
                total(320_000)
                obj(KourendItems.DRAKES_TOOTH, slots = boot)
                obj(KourendItems.DRAKES_CLAW, slots = boot)
                obj(Items.DRAGON_THROWNAXE, quantityRange = 100..200, slots = thrown)
                obj(Items.DRAGON_KNIFE, quantityRange = 100..200, slots = thrown)
                nothing(320_000 - 2 * boot - 2 * thrown)
            }
            main {
                total(186) // x/93, doubled for the shark table's 1.5
                obj(Items.RUNE_FULL_HELM, slots = 6)
                obj(Items.RED_DHIDE_BODY, slots = 4)
                obj(Items.BLACK_DHIDE_VAMBRACES, slots = 2)
                obj(Items.MYSTIC_EARTH_STAFF, slots = 2)
                obj(Items.DRAGON_MACE, slots = 2)
                obj(Items.FIRE_RUNE, quantityRange = 100..200, slots = 20)
                obj(Items.NATURE_RUNE, quantityRange = 30..60, slots = 20)
                obj(Items.LAW_RUNE, quantityRange = 25..50, slots = 20)
                obj(Items.DEATH_RUNE, quantityRange = 20..40, slots = 20)
                obj(Items.RUNE_ARROW, quantityRange = 35..65, slots = 20)
                table(Herbs.minorHerbTable, slots = 20)
                table(drakeHerbs, slots = 12)
                table(Seeds.rareSeedTable, slots = 2)
                obj(Items.RAW_SHARK_NOTED, quantityRange = 4..6, slots = 3)
                obj(FishingItems.RAW_ANGLERFISH_NOTED, quantityRange = 4..6, slots = 2)
                listOf(8, 10, 12).forEach { obj(BrimstoneChest.SHARK_LURE, quantity = it, slots = 1) } // Wiki: 8, 10 or 12
                obj(Items.COINS_995, quantityRange = 1000..2000, slots = 8)
                obj(Items.COINS_995, quantityRange = 5000..7000, slots = 2)
                obj(Items.DIAMOND_NOTED, quantityRange = 3..6, slots = 8)
                obj(Items.SWORDFISH, quantityRange = 1..2, slots = 8)
                table(Gems.gemTable, slots = 2)
            }
            table("Hard clue") {
                total(128)
                obj(Items.CLUE_SCROLL_HARD)
                nothing(127)
            }
            charms(90, 40, 310, 11)
        }

    private val hydraUsefulHerbs: DropTableBuilder.() -> Unit =
        DropTableFactory.build {
            main {
                total(15)
                obj(Items.GRIMY_AVANTOE_NOTED, quantity = 3, slots = 5)
                obj(Items.GRIMY_RANARR_NOTED, quantity = 3, slots = 4)
                obj(Items.GRIMY_SNAPDRAGON_NOTED, quantity = 3, slots = 3)
                obj(Items.GRIMY_TORSTOL_NOTED, quantity = 3, slots = 3)
            }
        }
    private val hydraBoltTips: DropTableBuilder.() -> Unit =
        DropTableFactory.build {
            main {
                total(40)
                obj(Items.DIAMOND_BOLT_TIPS, quantity = 20, slots = 10)
                obj(Items.RUBY_BOLT_TIPS, quantity = 20, slots = 9)
                obj(Items.EMERALD_BOLT_TIPS, quantity = 20, slots = 9)
                obj(Items.DRAGON_BOLT_TIPS, quantity = 20, slots = 7)
                obj(Items.ONYX_BOLT_TIPS, quantity = 20, slots = 3)
                obj(Items.SAPPHIRE_BOLT_TIPS, quantity = 20, slots = 2)
            }
        }

    val hydra =
        DropTableFactory.build {
            guaranteed { obj(KourendItems.HYDRA_BONES) }
            table("Uniques") {
                val task = KaruulmArea.onTask(player, SlayerAssignment.HYDRAS)
                val part = if (task) 9_241 else 1_851 // 1/360.72, 1/1800.72 for the three together; handed out in order (inOrder)
                val tail = if (task) 9_990 else 2_000 // 1/1001, 1/5001
                val axe = if (task) 5_000 else 1_000 // 1/2000, 1/10000
                val knife = if (task) 4_998 else 1_000 // 1/2001, 1/10001
                total(10_000_000)
                PARTS.forEach { obj(it, slots = part) }
                obj(KourendItems.HYDRA_TAIL, slots = tail)
                obj(Items.DRAGON_THROWNAXE, quantityRange = 200..400, slots = axe)
                obj(Items.DRAGON_KNIFE, quantityRange = 200..400, slots = knife)
                nothing(10_000_000 - 3 * part - tail - axe - knife)
            }
            main {
                total(384) // x/128, tripled for the 1-3 herbs
                obj(Items.BLACK_DHIDE_CHAPS, slots = 9)
                obj(Items.BATTLESTAFF_NOTED, quantityRange = 2..3, slots = 6)
                obj(Items.FIRE_BATTLESTAFF, slots = 15)
                obj(Items.WATER_BATTLESTAFF, slots = 15)
                obj(Items.RUNE_KITESHIELD, slots = 9)
                obj(Items.RUNE_PLATEBODY, slots = 3)
                obj(Items.MYSTIC_ROBE_BOTTOM, slots = 3)
                obj(Items.DRAGON_LONGSWORD, slots = 3)
                obj(Items.BLOOD_RUNE, quantityRange = 15..45, slots = 27)
                obj(Items.CHAOS_RUNE, quantityRange = 20..50, slots = 27)
                obj(Items.DEATH_RUNE, quantityRange = 30..60, slots = 27)
                obj(Items.FIRE_RUNE, quantityRange = 70..90, slots = 27)
                obj(Items.LAW_RUNE, quantityRange = 30..60, slots = 27)
                obj(Items.WATER_RUNE, quantityRange = 70..90, slots = 27)
                herbs(12, 1..3)
                table(hydraUsefulHerbs, slots = 6)
                table(Seeds.rareSeedTable, slots = 12)
                table(hydraBoltTips, slots = 6)
                obj(Items.COINS_995, quantityRange = 500..3500, slots = 48)
                obj(Items.MONKFISH, slots = 33)
                obj(Items.SUPER_COMBAT_POTION_1, slots = 12)
                obj(Items.DRAGON_BONES_NOTED, quantityRange = 3..5, slots = 9)
                obj(Items.SUPER_RESTORE_1, quantityRange = 1..2, slots = 18)
                table(Gems.gemTable, slots = 3)
            }
            table("Clues") {
                total(512)
                obj(Items.CLUE_SCROLL_HARD, slots = 4)
                obj(Items.CLUE_SCROLL_ELITE)
                nothing(507)
            }
            charms(90, 40, 310, 11)
        }

    val treeHerbSeeds: DropTableBuilder.() -> Unit =
        DropTableFactory.build {
            main {
                total(250) // OSRS 'tree-herb seed drop table'; the 50 for teak, mahogany, dragonfruit, celastrus and redwood seeds do not exist here
                obj(Items.RANARR_SEED, slots = 30)
                obj(Items.SNAPDRAGON_SEED, slots = 28)
                obj(Items.TORSTOL_SEED, slots = 22)
                obj(Items.WATERMELON_SEED, quantity = 15, slots = 21)
                obj(Items.WILLOW_SEED, slots = 20)
                obj(Items.MAPLE_SEED, slots = 18)
                obj(Items.YEW_SEED, slots = 18)
                obj(Items.PAPAYA_TREE_SEED, slots = 14)
                obj(Items.MAGIC_SEED, slots = 11)
                obj(Items.PALM_TREE_SEED, slots = 10)
                obj(Items.SPIRIT_SEED, slots = 8)
                nothing(50)
            }
        }
    private val bossHerbs: DropTableBuilder.() -> Unit =
        DropTableFactory.build {
            main {
                total(32)
                obj(Items.GRIMY_AVANTOE_NOTED, quantityRange = 10..15, slots = 5)
                obj(Items.GRIMY_KWUARM_NOTED, quantityRange = 25..30, slots = 5)
                obj(Items.GRIMY_RANARR_NOTED, quantityRange = 10..15, slots = 4)
                obj(Items.GRIMY_SNAPDRAGON_NOTED, quantityRange = 10..15, slots = 4)
                obj(Items.GRIMY_CADANTINE_NOTED, quantityRange = 25..30, slots = 4)
                obj(Items.GRIMY_DWARF_WEED_NOTED, quantityRange = 25..30, slots = 4)
                obj(Items.GRIMY_LANTADYME_NOTED, quantityRange = 25..30, slots = 3)
                obj(Items.GRIMY_TORSTOL_NOTED, quantityRange = 10..15, slots = 3)
            }
        }

    /** One roll of the boss's ordinary table: x/101 on the Wiki, doubled here for its half slots. */
    private fun TableBuilder.bossLoot() {
        total(202)
        objs(Item(Items.MYSTIC_FIRE_STAFF), Item(Items.MYSTIC_WATER_STAFF), slots = 16)
        obj(Items.BATTLESTAFF_NOTED, quantityRange = 8..12, slots = 10)
        obj(Items.BLACK_DHIDE_BODY, slots = 10)
        obj(Items.DRAGON_LONGSWORD, slots = 6)
        obj(Items.DRAGON_MED_HELM, slots = 6)
        objs(Item(Items.RUNE_PLATEBODY), Item(Items.RUNE_PLATELEGS), slots = 3)
        objs(Item(Items.RUNE_PLATEBODY), Item(Items.RUNE_PLATESKIRT), slots = 3)
        obj(Items.DRAGON_BATTLEAXE, slots = 4)
        objs(Item(Items.MYSTIC_ROBE_TOP_4111), Item(MYSTIC_ROBE_BOTTOM_LIGHT), slots = 2)
        obj(Items.CHAOS_RUNE, quantityRange = 150..300, slots = 12)
        obj(Items.DEATH_RUNE, quantityRange = 150..300, slots = 12)
        obj(Items.BLOOD_RUNE, quantityRange = 150..300, slots = 12)
        obj(Items.ASTRAL_RUNE, quantityRange = 150..300, slots = 12)
        obj(Items.DRAGON_BOLTS_E, quantityRange = 100..120, slots = 4)
        obj(Items.ONYX_BOLTS_E, quantityRange = 35..50, slots = 2)
        table(bossHerbs, slots = 20)
        table(treeHerbSeeds, slots = 2, quantity = 2)
        table(treeHerbSeeds, slots = 2, quantity = 3)
        obj(Items.COINS_995, quantityRange = 5_550..25_550, slots = 1)
        obj(Items.COINS_995, quantityRange = 40_000..60_000, slots = 19)
        obj(Items.SHARK, quantityRange = 2..4, slots = 14)
        objs(Item(Items.RANGING_POTION_3), Item(Items.SUPER_RESTORE_3, 2), slots = 14)
        obj(Items.DRAGON_BONES_NOTED, quantity = 30, slots = 12)
        obj(Items.CRYSTAL_KEY, slots = 2)
        table(Rare.rareTable, slots = 2, rolls = 2)
    }

    /** The Alchemical Hydra: two rolls of its table; a unique takes the place of the first one. */
    val alchemicalHydra =
        DropTableFactory.build {
            guaranteed { obj(KourendItems.HYDRA_BONES, quantity = 2) }
            table("pre_roll") {
                val part = 18_519 // 1/180 for the three together; handed out in order (inOrder)
                total(10_000_000)
                obj(Items.DRAGON_THROWNAXE, quantityRange = 500..1000, slots = 5_000)
                obj(Items.DRAGON_KNIFE, quantityRange = 500..1000, slots = 5_000)
                obj(KourendItems.HYDRAS_CLAW, slots = 10_000)
                obj(KourendItems.HYDRA_TAIL, slots = 19_531)
                obj(Items.HYDRA_LEATHER, slots = 19_531)
                PARTS.forEach { obj(it, slots = part) }
                nothing(10_000_000 - 59_062 - 3 * part)
            }
            main { bossLoot() }
            table("Second roll") { bossLoot() }
            table("Clues") {
                total(25_600)
                obj(Items.CLUE_SCROLL_HARD, slots = 256)
                obj(Items.CLUE_SCROLL_ELITE, slots = 100)
                nothing(25_244)
            }
            table("Heads") {
                total(256)
                obj(KourendItems.ALCHEMICAL_HYDRA_HEADS)
                nothing(255)
            }
            table("Jar") {
                total(2000)
                obj(KourendItems.JAR_OF_CHEMICALS)
                nothing(1999)
            }
        }

    private const val MYSTIC_ROBE_BOTTOM_LIGHT = 4113

    fun register() {
        DropTableFactory.register(alchemicalHydra, KaruulmHydraIds.HYDRA)
        DropTableFactory.register(wyrm, KaruulmIds.WYRM)
        DropTableFactory.register(drake, KaruulmIds.DRAKE)
        DropTableFactory.register(hydra, KaruulmIds.HYDRA)
    }
}
