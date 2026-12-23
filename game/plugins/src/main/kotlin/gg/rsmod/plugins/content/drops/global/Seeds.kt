package gg.rsmod.plugins.content.drops.global

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.drops.DropTableFactory

object Seeds {
    /**
     * DROPS-ALLOTMENT-SEED-TABEL (18-12): OSRS 'Fixed allotment seed drop table' (Guard, Hill Giant, Black/White Knight, H.A.M. Guard,
     * Cockatrice, Rockslug, unarmed Hobgoblin), copied from Zenyte near-reality AllotmentSeedTable.java:17-24 (x/263, fixed amounts;
     * Wiki dropsline Guard: potato 4 at 1/19 = 18/128 * 96/263). Snape grass seed (2/263) is not plantable in our game yet -> nothing,
     * so every other seed keeps its exact OSRS rate (same as the rare seed table).
     */
    val allotmentSeedTable =
        DropTableFactory.build {
            main {
                total(263)
                obj(Items.POTATO_SEED, quantity = 4, slots = 96)
                obj(Items.ONION_SEED, quantity = 4, slots = 72)
                obj(Items.CABBAGE_SEED, quantity = 4, slots = 48)
                obj(Items.TOMATO_SEED, quantity = 3, slots = 24)
                obj(Items.SWEETCORN_SEED, quantity = 3, slots = 12)
                obj(Items.STRAWBERRY_SEED, quantity = 2, slots = 6)
                obj(Items.WATERMELON_SEED, quantity = 2, slots = 3)
                nothing(2)
            }
        }

    /**
     * DROPS-ALLOTMENT-SEED-TABEL (18-12): OSRS 'Allotment seed drop table' with random amounts (Cave crawler, members Farmer,
     * Catablepon), copied from Zenyte near-reality AllotmentSeedDropTable.kt:8-15 (x/128; Wiki dropsline Cave crawler potato 1-4 at
     * 1/9.8 = 26/128 * 64/128). Snape grass seed (1/128) not plantable yet -> nothing.
     */
    val variableAllotmentSeedTable =
        DropTableFactory.build {
            main {
                total(128)
                obj(Items.POTATO_SEED, quantityRange = 1..4, slots = 64)
                obj(Items.ONION_SEED, quantityRange = 1..3, slots = 32)
                obj(Items.CABBAGE_SEED, quantityRange = 1..3, slots = 16)
                obj(Items.TOMATO_SEED, quantityRange = 1..2, slots = 8)
                obj(Items.SWEETCORN_SEED, quantityRange = 1..2, slots = 4)
                obj(Items.STRAWBERRY_SEED, quantity = 1, slots = 2)
                obj(Items.WATERMELON_SEED, quantity = 1, slots = 1)
                nothing(1)
            }
        }

    val uncommonSeedTable =
        DropTableFactory.build {
            main {
                total(1048)
                obj(Items.LIMPWURT_SEED, quantity = 1, slots = 137)
                obj(Items.STRAWBERRY_SEED, quantity = 1, slots = 131)
                obj(Items.MARRENTILL_SEED, quantity = 1, slots = 125)
                obj(Items.JANGERBERRY_SEED, quantity = 1, slots = 92)
                obj(Items.TARROMIN_SEED, quantity = 1, slots = 85)
                obj(Items.WILDBLOOD_SEED, quantity = 1, slots = 83)
                obj(Items.WATERMELON_SEED, quantity = 1, slots = 83)
                obj(Items.HARRALANDER_SEED, quantity = 1, slots = 86)
                obj(Items.RANARR_SEED, quantity = 1, slots = 49)
                obj(Items.WHITEBERRY_SEED, quantity = 1, slots = 39)
                obj(Items.TOADFLAX_SEED, quantity = 1, slots = 27)
                obj(Items.BELLADONNA_SEED, quantity = 1, slots = 18)
                obj(Items.IRIT_SEED, quantity = 1, slots = 18)
                obj(Items.POISON_IVY_SEED, quantity = 1, slots = 13)
                obj(Items.AVANTOE_SEED, quantity = 1, slots = 18)
                obj(Items.CACTUS_SEED, quantity = 1, slots = 16)
                obj(Items.KWUARM_SEED, quantity = 1, slots = 13)
                obj(Items.SNAPDRAGON_SEED, quantity = 1, slots = 5)
                obj(Items.CADANTINE_SEED, quantity = 1, slots = 4)
                obj(Items.LANTADYME_SEED, quantity = 1, slots = 3)
                obj(Items.DWARF_WEED_SEED, quantity = 1, slots = 2)
                obj(Items.TORSTOL_SEED, quantity = 1, slots = 1)
            }
        }

    /**
     * N614 (15-11): OSRS rare seed drop table, OSRS Wiki 'Drop table#Rare seed drop table' (x/1090). Potato cactus seed (70) and
     * snape grass seed x3 (20) do not exist in our game -> their 90 slots drop nothing, so every other seed keeps its exact OSRS rate.
     */
    val rareSeedTable =
        DropTableFactory.build {
            main {
                total(1090)
                obj(Items.TOADFLAX_SEED, quantity = 1, slots = 216)
                obj(Items.IRIT_SEED, quantity = 1, slots = 148)
                obj(Items.BELLADONNA_SEED, quantity = 1, slots = 143)
                obj(Items.AVANTOE_SEED, quantity = 1, slots = 103)
                obj(Items.POISON_IVY_SEED, quantity = 1, slots = 101)
                obj(Items.CACTUS_SEED, quantity = 1, slots = 96)
                obj(Items.KWUARM_SEED, quantity = 1, slots = 69)
                obj(Items.SNAPDRAGON_SEED, quantity = 1, slots = 46)
                obj(Items.CADANTINE_SEED, quantity = 1, slots = 32)
                obj(Items.LANTADYME_SEED, quantity = 1, slots = 23)
                obj(Items.DWARF_WEED_SEED, quantity = 1, slots = 14)
                obj(Items.TORSTOL_SEED, quantity = 1, slots = 9)
                nothing(90)
            }
        }

    /**
     * OSRS tree-herb seed drop table, OSRS Wiki 'Drop table#Tree-herb seed drop table' (x/250). Mahogany (18), teak (18), dragonfruit
     * tree (6), celastrus (4) and redwood tree seed (4) do not exist in our game -> their 50 slots drop nothing, every other seed keeps
     * its exact OSRS rate.
     */
    val treeHerbSeedTable =
        DropTableFactory.build {
            main {
                total(250)
                obj(Items.RANARR_SEED, quantity = 1, slots = 30)
                obj(Items.SNAPDRAGON_SEED, quantity = 1, slots = 28)
                obj(Items.TORSTOL_SEED, quantity = 1, slots = 22)
                obj(Items.WATERMELON_SEED, quantity = 15, slots = 21)
                obj(Items.WILLOW_SEED, quantity = 1, slots = 20)
                obj(Items.MAPLE_SEED, quantity = 1, slots = 18)
                obj(Items.YEW_SEED, quantity = 1, slots = 18)
                obj(Items.PAPAYA_TREE_SEED, quantity = 1, slots = 14)
                obj(Items.MAGIC_SEED, quantity = 1, slots = 11)
                obj(Items.PALM_TREE_SEED, quantity = 1, slots = 10)
                obj(Items.SPIRIT_SEED, quantity = 1, slots = 8)
                nothing(50)
            }
        }
}
