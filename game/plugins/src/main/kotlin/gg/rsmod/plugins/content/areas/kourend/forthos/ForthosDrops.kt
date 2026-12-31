package gg.rsmod.plugins.content.areas.kourend.forthos

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Seeds

/**
 * Drops of Sarachnis: OSRS Wiki 23-12-2026. Not in this world: the tattered pages, the brimstone key and the pristine
 * spider silk. The pet Sraracha (1/3000) rolls with the other boss pets (pet_tiers.tsv).
 */
object ForthosDrops {
    val sarachnis =
        DropTableFactory.build {
            table("pre_roll") {
                total(384)
                obj(Items.DRAGON_MED_HELM, slots = 2)
                obj(KourendItems.SARACHNIS_CUDGEL)
                nothing(381)
            }
            main {
                total(800) // x/100, times eight for the herbs
                obj(Items.BATTLESTAFF_NOTED, quantityRange = 8..10, slots = 16)
                obj(Items.RUNE_PLATEBODY, slots = 16)
                obj(Items.RUNE_MED_HELM, slots = 16)
                obj(Items.RUNE_2H_SWORD, slots = 16)
                obj(Items.BLOOD_RUNE, quantityRange = 80..100, slots = 40)
                obj(Items.CHAOS_RUNE, quantityRange = 175..200, slots = 40)
                obj(Items.COSMIC_RUNE, quantityRange = 125..150, slots = 40)
                obj(Items.DEATH_RUNE, quantityRange = 80..100, slots = 40)
                obj(Items.SOUL_RUNE, quantityRange = 80..100, slots = 40)
                obj(Items.MITHRIL_ARROW, quantityRange = 450..600, slots = 16)
                obj(Items.MITHRIL_BOLTS, quantityRange = 175..225, slots = 16)
                obj(Items.MAPLE_SEED, quantity = 2, slots = 8)
                obj(Items.PAPAYA_TREE_SEED, quantity = 2, slots = 8)
                obj(Items.YEW_SEED, slots = 8)
                table(Seeds.rareSeedTable, slots = 16, quantity = 3)
                table(Gems.gemTable, slots = 8) // Wiki: gem drop table 1/100
                obj(Items.GRIMY_KWUARM_NOTED, quantityRange = 10..15, slots = 15)
                obj(Items.GRIMY_DWARF_WEED_NOTED, quantityRange = 10..15, slots = 12)
                obj(Items.GRIMY_CADANTINE_NOTED, quantityRange = 10..15, slots = 12)
                obj(Items.GRIMY_AVANTOE_NOTED, quantityRange = 5..10, slots = 10)
                obj(Items.GRIMY_LANTADYME_NOTED, quantityRange = 10..15, slots = 9)
                obj(Items.GRIMY_SNAPDRAGON_NOTED, quantityRange = 5..10, slots = 8)
                obj(Items.GRIMY_RANARR_NOTED, quantityRange = 5..10, slots = 8)
                obj(Items.GRIMY_TORSTOL_NOTED, quantityRange = 5..10, slots = 6)
                obj(Items.MITHRIL_ORE_NOTED, quantityRange = 60..90, slots = 48)
                obj(Items.RED_DRAGONHIDE_NOTED, quantityRange = 15..25, slots = 40)
                obj(Items.UNCUT_SAPPHIRE_NOTED, quantityRange = 20..30, slots = 32)
                obj(Items.ADAMANTITE_ORE_NOTED, quantityRange = 30..40, slots = 24)
                obj(Items.UNCUT_EMERALD_NOTED, quantityRange = 20..30, slots = 24)
                obj(Items.ONYX_BOLT_TIPS, quantityRange = 8..10, slots = 16)
                obj(Items.UNCUT_RUBY_NOTED, quantityRange = 20..30, slots = 16)
                obj(Items.RUNITE_ORE_NOTED, quantityRange = 4..6, slots = 8)
                obj(Items.UNCUT_DIAMOND_NOTED, quantityRange = 20..30, slots = 8)
                obj(Items.COINS_995, quantityRange = 17_000..25_000, slots = 48)
                obj(Items.DRAGON_BONES_NOTED, quantityRange = 10..15, slots = 40)
                obj(Items.EGG_POTATO, quantityRange = 5..8, slots = 40)
                obj(Items.WEAPON_POISON_NOTED_5941, quantityRange = 4..6, slots = 16)
                obj(Items.CRYSTAL_KEY, slots = 8)
                obj(Items.SPIDER_CARCASS_NOTED, quantity = 10, slots = 8)
            }
            table("Giant egg sac") {
                total(20)
                obj(KourendItems.GIANT_EGG_SAC_FULL)
                nothing(19)
            }
            table("Grubby key") {
                total(15)
                obj(KourendItems.GRUBBY_KEY)
                nothing(14)
            }
            table("Hard clue") {
                total(40)
                obj(Items.CLUE_SCROLL_HARD)
                nothing(39)
            }
            table("Elite clue") {
                total(60)
                obj(Items.CLUE_SCROLL_ELITE)
                nothing(59)
            }
            table("Jar of eyes") {
                total(2000)
                obj(KourendItems.JAR_OF_EYES)
                nothing(1999)
            }
        }
}
