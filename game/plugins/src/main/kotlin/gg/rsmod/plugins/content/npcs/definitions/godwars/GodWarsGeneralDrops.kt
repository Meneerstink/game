package gg.rsmod.plugins.content.npcs.definitions.godwars

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.drops.DropTableBuilder
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.TableBuilder
import gg.rsmod.plugins.content.drops.global.GodWarsRare

/**
 * AUDIT-NIEUWE-CONTENT-2612: the four God Wars generals drop the OSRS table (OSRS Wiki "General Graardor", "Kree'arra", "Commander
 * Zilyana", "K'ril Tsutsaroth"; donor OpenRune KrilTsutsarothDropTable.kt and the three others for the lines that fall together).
 *
 * Until 26-12 they rolled Void's 2011 table: the Staff of the Dead, the Armadyl crossbow and the Zamorakian spear had no
 * source although their bosses are here, the hilts were 1/762 (OSRS 1/508) and the rare drop table was missing. Owner 2026-12-26: an
 * imported item whose boss exists here drops at the OSRS chance (replaces "remove the osrs items" of 2026-09-13, from before the import).
 *
 * One roll of 127 on the wiki; here in [TOTAL] slots so 1/254, 1/508 and 1/762 fit exactly. Coins fill what is left. The clue scroll,
 * the pet, the frozen key piece and the Brimstone key are rolled elsewhere. Saradomin's light is not in this cache.
 */
object GodWarsGeneralDrops {
    const val TOTAL = 1524

    /** 1/127. */
    private const val ONE = TOTAL / 127
    private const val EIGHT = 8 * ONE

    private fun TableBuilder.hiltAndShards(hilt: Int) {
        obj(hilt, slots = TOTAL / 508)
        obj(Items.GODSWORD_SHARD_1, slots = TOTAL / 762)
        obj(Items.GODSWORD_SHARD_2, slots = TOTAL / 762)
        obj(Items.GODSWORD_SHARD_3, slots = TOTAL / 762)
    }

    /** The rare drop table (8/127), the gem drop table (2/127, missing until 30-12) and the coins on every slot nothing else uses. */
    private fun TableBuilder.rareTablesAndCoins(
        used: Int,
        rareCoins: IntRange = GodWarsRare.COINS,
    ) {
        table(GodWarsRare.table(rareCoins), slots = EIGHT, label = GodWarsRare.RARE_NAME)
        table(GodWarsRare.gems, slots = 2 * ONE, label = GodWarsRare.GEM_NAME)
        obj(Items.COINS_995, quantityRange = GodWarsRare.COINS, slots = TOTAL - EIGHT - 2 * ONE - used)
    }

    private fun DropTableBuilder.bones() {
        table("long_bone") { total(400); obj(Items.LONG_BONE); nothing(399) }
        table("curved_bone") { total(5000); obj(Items.CURVED_BONE); nothing(4999) }
    }

    val graardor =
        DropTableFactory.build {
            guaranteed { obj(Items.BIG_BONES) }
            main {
                total(TOTAL)
                obj(Items.BANDOS_CHESTPLATE, slots = TOTAL / 381)
                obj(Items.BANDOS_TASSETS, slots = TOTAL / 381)
                obj(Items.BANDOS_BOOTS, slots = TOTAL / 381)
                hiltAndShards(Items.BANDOS_HILT)
                obj(Items.RUNE_LONGSWORD, slots = EIGHT)
                obj(Items.RUNE_2H_SWORD, slots = EIGHT)
                obj(Items.RUNE_PLATEBODY, slots = EIGHT)
                obj(Items.RUNE_PICKAXE, slots = 6 * ONE)
                obj(Items.GRIMY_SNAPDRAGON_NOTED, quantity = 3, slots = EIGHT)
                obj(Items.SNAPDRAGON_SEED, slots = EIGHT)
                obj(Items.SUPER_RESTORE_4, quantity = 3, slots = EIGHT)
                obj(Items.ADAMANTITE_ORE_NOTED, quantityRange = 15..20, slots = EIGHT)
                obj(Items.COAL_NOTED, quantityRange = 115..120, slots = EIGHT)
                obj(Items.MAGIC_LOGS_NOTED, quantityRange = 15..20, slots = EIGHT)
                obj(Items.NATURE_RUNE, quantityRange = 65..70, slots = EIGHT)
                rareTablesAndCoins(used = 3 * (TOTAL / 381) + 9 + 10 * EIGHT + 6 * ONE, rareCoins = 20_100..20_600)
            }
            bones()
        }

    val kreearra =
        DropTableFactory.build {
            guaranteed {
                obj(Items.BIG_BONES)
                obj(Items.FEATHER, quantityRange = 1..16)
            }
            main {
                total(TOTAL)
                obj(Items.ARMADYL_HELMET, slots = TOTAL / 381)
                obj(Items.ARMADYL_CHESTPLATE, slots = TOTAL / 381)
                obj(Items.ARMADYL_CHAINSKIRT, slots = TOTAL / 381)
                hiltAndShards(Items.ARMADYL_HILT)
                obj(Items.BLACK_DHIDE_BODY, slots = EIGHT)
                obj(Items.RUNE_CROSSBOW, slots = EIGHT)
                obj(Items.MIND_RUNE, quantityRange = 586..601, slots = EIGHT)
                obj(Items.RUNE_ARROW, quantityRange = 100..105, slots = EIGHT)
                obj(Items.RUNITE_BOLTS, quantityRange = 20..25, slots = EIGHT)
                obj(Items.DRAGON_BOLTS_E, quantityRange = 5..10, slots = EIGHT)
                objs(Item(Items.RANGING_POTION_3, 3), Item(Items.SUPER_DEFENCE_3, 3), slots = EIGHT)
                obj(Items.GRIMY_DWARF_WEED_NOTED, quantityRange = 8..13, slots = EIGHT)
                obj(Items.DWARF_WEED_SEED, quantity = 2, slots = EIGHT)
                obj(Items.CRYSTAL_KEY, slots = ONE)
                obj(Items.YEW_SEED, slots = ONE)
                rareTablesAndCoins(used = 3 * (TOTAL / 381) + 9 + 9 * EIGHT + 2 * ONE, rareCoins = 20_500..21_000)
            }
            bones()
        }

    val zilyana =
        DropTableFactory.build {
            guaranteed { obj(Items.BONES) }
            main {
                total(TOTAL)
                obj(Items.SARADOMIN_SWORD, slots = ONE)
                obj(Items.ARMADYL_CROSSBOW, slots = TOTAL / 508)
                hiltAndShards(Items.SARADOMIN_HILT)
                obj(Items.ADAMANT_PLATEBODY, slots = EIGHT)
                obj(Items.RUNE_DART, quantityRange = 35..40, slots = EIGHT)
                obj(Items.RUNE_KITESHIELD, slots = EIGHT)
                obj(Items.RUNE_PLATESKIRT, slots = EIGHT)
                obj(Items.PRAYER_POTION_4, quantity = 3, slots = EIGHT)
                objs(Item(Items.SARADOMIN_BREW_3, 3), Item(Items.SUPER_RESTORE_4, 3), slots = 6 * ONE)
                objs(Item(Items.SUPER_DEFENCE_3, 3), Item(Items.MAGIC_POTION_3, 3), slots = EIGHT)
                obj(Items.DIAMOND_NOTED, quantity = 6, slots = EIGHT)
                obj(Items.LAW_RUNE, quantityRange = 95..100, slots = EIGHT)
                obj(Items.GRIMY_RANARR_NOTED, quantity = 5, slots = EIGHT)
                obj(Items.RANARR_SEED, quantity = 2, slots = EIGHT)
                obj(Items.MAGIC_SEED, slots = ONE)
                rareTablesAndCoins(used = ONE + 3 + 9 + 10 * EIGHT + 7 * ONE)
            }
        }

    val kril =
        DropTableFactory.build {
            guaranteed { obj(Items.INFERNAL_ASHES_22312) }
            main {
                total(TOTAL)
                obj(Items.STEAM_BATTLESTAFF, slots = ONE)
                obj(Items.ZAMORAKIAN_SPEAR, slots = ONE)
                obj(Items.STAFF_OF_THE_DEAD, slots = TOTAL / 508)
                hiltAndShards(Items.ZAMORAK_HILT)
                obj(Items.ADAMANT_ARROW_P_5626, quantityRange = 295..300, slots = EIGHT)
                obj(Items.RUNE_SCIMITAR, slots = EIGHT)
                obj(Items.ADAMANT_PLATEBODY, slots = EIGHT)
                obj(Items.RUNE_PLATELEGS, slots = 7 * ONE)
                obj(Items.DRAGON_DAGGER_P_5698, slots = 2 * ONE)
                objs(Item(Items.SUPER_ATTACK_3, 3), Item(Items.SUPER_STRENGTH_3, 3), slots = EIGHT)
                objs(Item(Items.SUPER_RESTORE_3, 3), Item(Items.ZAMORAK_BREW_3, 3), slots = EIGHT)
                obj(Items.GRIMY_LANTADYME_NOTED, quantity = 10, slots = EIGHT)
                obj(Items.LANTADYME_SEED, quantity = 3, slots = EIGHT)
                obj(Items.DEATH_RUNE, quantityRange = 120..125, slots = EIGHT)
                obj(Items.BLOOD_RUNE, quantityRange = 80..85, slots = EIGHT)
                rareTablesAndCoins(used = 2 * ONE + 3 + 9 + 9 * EIGHT + 9 * ONE)
            }
        }

    val TABLES: Map<Int, DropTableBuilder.() -> Unit> =
        mapOf(
            Npcs.GENERAL_GRAARDOR to graardor,
            Npcs.KREEARRA to kreearra,
            Npcs.COMMANDER_ZILYANA to zilyana,
            Npcs.KRIL_TSUTSAROTH to kril,
        )
}
