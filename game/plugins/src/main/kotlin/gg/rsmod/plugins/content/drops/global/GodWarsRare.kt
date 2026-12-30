package gg.rsmod.plugins.content.drops.global

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.drops.DropTableFactory

/**
 * The God Wars Dungeon's own rare and gem drop tables (audit 30-12), OSRS Wiki "God Wars Dungeon-variant rare drop table": a rune
 * shortsword for the runite bar, coins of the boss itself for the 3,000, coins wherever the ordinary tables give nothing (so a ring of
 * wealth changes nothing here), and ranges for the runes and ammunition.
 */
object GodWarsRare {
    /** What the generals drop on every slot nothing else uses. */
    val COINS = 19_500..20_000

    private val mega =
        DropTableFactory.build {
            main {
                total(128)
                obj(Items.RUNE_SPEAR, slots = 8)
                obj(Items.SHIELD_LEFT_HALF, slots = 4)
                obj(Items.DRAGON_SPEAR, slots = 3)
                obj(Items.COINS_995, quantityRange = COINS, slots = 113)
            }
        }

    val gems =
        DropTableFactory.build {
            main {
                total(128)
                obj(Items.UNCUT_SAPPHIRE, slots = 32)
                obj(Items.UNCUT_EMERALD, slots = 16)
                obj(Items.UNCUT_RUBY, slots = 8)
                obj(Items.CHAOS_TALISMAN, slots = 3)
                obj(Items.UNCUT_DIAMOND, slots = 2)
                obj(Items.RUNE_JAVELIN, quantity = 5, slots = 1)
                obj(Items.LOOP_HALF_OF_A_KEY, slots = 1)
                obj(Items.TOOTH_HALF_OF_A_KEY, slots = 1)
                obj(Items.COINS_995, quantityRange = COINS, slots = 63)
                table(mega, slots = 1, label = MEGA_NAME)
            }
        }

    const val RARE_NAME = "Rare drop table"
    const val GEM_NAME = "Gem drop table"
    private const val MEGA_NAME = "Mega-rare drop table"

    /** [coins]: 20,100-20,600 from Graardor, 20,500-21,000 from Kree'arra. */
    fun table(coins: IntRange = COINS) =
        DropTableFactory.build {
            main {
                total(128)
                obj(Items.NATURE_RUNE, quantityRange = 62..67, slots = 3)
                obj(Items.ADAMANT_JAVELIN, quantityRange = 15..20, slots = 2)
                obj(Items.DEATH_RUNE, quantityRange = 40..45, slots = 2)
                obj(Items.LAW_RUNE, quantityRange = 40..45, slots = 2)
                obj(Items.RUNE_ARROW, quantityRange = 38..43, slots = 2)
                obj(Items.STEEL_ARROW, quantityRange = 145..150, slots = 2)
                obj(Items.RUNE_2H_SWORD, slots = 3)
                obj(Items.RUNE_BATTLEAXE, slots = 3)
                obj(Items.RUNE_SQ_SHIELD, slots = 2)
                obj(Items.DRAGON_MED_HELM, slots = 1)
                obj(Items.RUNE_KITESHIELD, slots = 1)
                obj(Items.RUNE_SWORD, slots = 5)
                obj(Items.DRAGONSTONE, slots = 2)
                obj(Items.SILVER_ORE_NOTED, quantity = 100, slots = 2)
                obj(Items.LOOP_HALF_OF_A_KEY, slots = 21)
                obj(Items.TOOTH_HALF_OF_A_KEY, slots = 20)
                obj(Items.COINS_995, quantityRange = coins, slots = 20)
                table(gems, slots = 20, label = GEM_NAME)
                table(mega, slots = 15, label = MEGA_NAME)
            }
        }
}
