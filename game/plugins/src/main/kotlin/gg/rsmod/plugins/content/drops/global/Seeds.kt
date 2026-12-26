package gg.rsmod.plugins.content.drops.global

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.drops.DropTableFactory

object Seeds {
    /** Imported OSRS item (22879). */
    const val SNAPE_GRASS_SEED = 25380

    /**
     * DROPS-ALLOTMENT-SEED-TABEL (18-12): OSRS 'Fixed allotment seed drop table' (Guard, Hill Giant, Black/White Knight, H.A.M. Guard,
     * Cockatrice, Rockslug, unarmed Hobgoblin), copied from Zenyte near-reality AllotmentSeedTable.java:17-24 (x/263, fixed amounts;
     * Wiki dropsline Guard: potato 4 at 1/19 = 18/128 * 96/263). AUDIT-2612: with the snape grass seed (2/263).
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
                obj(SNAPE_GRASS_SEED, quantity = 2, slots = 2)
            }
        }

    /**
     * DROPS-ALLOTMENT-SEED-TABEL (18-12): OSRS 'Allotment seed drop table' with random amounts (Cave crawler, members Farmer,
     * Catablepon), copied from Zenyte near-reality AllotmentSeedDropTable.kt:8-15 (x/128; Wiki dropsline Cave crawler potato 1-4 at
     * 1/9.8 = 26/128 * 64/128). AUDIT-2612: with the snape grass seed (1/128).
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
                obj(SNAPE_GRASS_SEED, quantity = 1, slots = 1)
            }
        }

    /**
     * AUDIT-2612: OSRS 'Uncommon seed drop table' (x/1046, OSRS Wiki dropsline of Ice giant and Earth warrior, 26-12-2026). The potato cactus
     * seed (8) does not exist in our game -> nothing, so every other seed keeps its exact OSRS rate.
     */
    val uncommonSeedTable =
        DropTableFactory.build {
            main {
                total(1046)
                obj(Items.LIMPWURT_SEED, quantity = 1, slots = 137)
                obj(Items.STRAWBERRY_SEED, quantity = 1, slots = 131)
                obj(Items.MARRENTILL_SEED, quantity = 1, slots = 125)
                obj(Items.JANGERBERRY_SEED, quantity = 1, slots = 92)
                obj(Items.TARROMIN_SEED, quantity = 1, slots = 85)
                obj(Items.WILDBLOOD_SEED, quantity = 1, slots = 83)
                obj(Items.WATERMELON_SEED, quantity = 1, slots = 63)
                obj(Items.HARRALANDER_SEED, quantity = 1, slots = 56)
                obj(SNAPE_GRASS_SEED, quantity = 1, slots = 40)
                obj(Items.RANARR_SEED, quantity = 1, slots = 39)
                obj(Items.WHITEBERRY_SEED, quantity = 1, slots = 34)
                obj(Items.BITTERCAP_MUSHROOM_SPORE, quantity = 1, slots = 29)
                obj(Items.TOADFLAX_SEED, quantity = 1, slots = 27)
                obj(Items.BELLADONNA_SEED, quantity = 1, slots = 18)
                obj(Items.IRIT_SEED, quantity = 1, slots = 18)
                obj(Items.POISON_IVY_SEED, quantity = 1, slots = 13)
                obj(Items.AVANTOE_SEED, quantity = 1, slots = 12)
                obj(Items.CACTUS_SEED, quantity = 1, slots = 12)
                obj(Items.KWUARM_SEED, quantity = 1, slots = 9)
                obj(Items.SNAPDRAGON_SEED, quantity = 1, slots = 5)
                obj(Items.CADANTINE_SEED, quantity = 1, slots = 4)
                obj(Items.LANTADYME_SEED, quantity = 1, slots = 3)
                obj(Items.DWARF_WEED_SEED, quantity = 1, slots = 2)
                obj(Items.TORSTOL_SEED, quantity = 1, slots = 1)
                nothing(8)
            }
        }

    /**
     * N614 (15-11): OSRS rare seed drop table, OSRS Wiki 'Drop table#Rare seed drop table' (x/1090). Potato cactus seed (70)
     * does not exist in our game -> nothing, so every other seed keeps its exact OSRS rate.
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
                obj(SNAPE_GRASS_SEED, quantity = 3, slots = 20)
                nothing(70)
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

    /**
     * OSRS 'General seed drop table' at Obor's combat level (it shifts with the level): the rates of the Wiki page "Obor". Snape grass and potato cactus
     * seeds do not exist here -> nothing.
     */
    val generalSeedTableObor =
        DropTableFactory.build {
            main {
                total(1000000)
                obj(Items.POTATO_SEED, quantity = 4, slots = 169197)
                obj(Items.ONION_SEED, quantity = 4, slots = 126181)
                obj(Items.CABBAGE_SEED, quantity = 4, slots = 83648)
                obj(Items.TOMATO_SEED, quantity = 3, slots = 41590)
                obj(Items.SWEETCORN_SEED, quantity = 3, slots = 20737)
                obj(Items.STRAWBERRY_SEED, quantity = 2, slots = 10369)
                obj(Items.WATERMELON_SEED, quantity = 2, slots = 4957)
                obj(Items.BARLEY_SEED, quantity = 4, slots = 52427)
                obj(Items.HAMMERSTONE_SEED, quantity = 3, slots = 52061)
                obj(Items.ASGARNIAN_SEED, quantity = 3, slots = 39183)
                obj(Items.JUTE_SEED, quantity = 2, slots = 38977)
                obj(Items.YANILLIAN_SEED, quantity = 2, slots = 26030)
                obj(Items.KRANDORIAN_SEED, quantity = 2, slots = 12992)
                obj(Items.WILDBLOOD_SEED, quantity = 1, slots = 6600)
                obj(Items.MARIGOLD_SEED, quantity = 1, slots = 43033)
                obj(Items.NASTURTIUM_SEED, quantity = 1, slots = 28524)
                obj(Items.ROSEMARY_SEED, quantity = 1, slots = 18427)
                obj(Items.WOAD_SEED, quantity = 1, slots = 13610)
                obj(Items.LIMPWURT_SEED, quantity = 1, slots = 10868)
                obj(Items.REDBERRY_SEED, quantity = 1, slots = 36494)
                obj(Items.CADAVABERRY_SEED, quantity = 1, slots = 25495)
                obj(Items.DWELLBERRY_SEED, quantity = 1, slots = 18202)
                obj(Items.JANGERBERRY_SEED, quantity = 1, slots = 7270)
                obj(Items.WHITEBERRY_SEED, quantity = 1, slots = 2634)
                obj(Items.POISON_IVY_SEED, quantity = 1, slots = 999)
                obj(Items.GUAM_SEED, quantity = 1, slots = 14400)
                obj(Items.MARRENTILL_SEED, quantity = 1, slots = 9809)
                obj(Items.TARROMIN_SEED, quantity = 1, slots = 6701)
                obj(Items.HARRALANDER_SEED, quantity = 1, slots = 4542)
                obj(Items.RANARR_SEED, quantity = 1, slots = 3102)
                obj(Items.TOADFLAX_SEED, quantity = 1, slots = 2113)
                obj(Items.IRIT_SEED, quantity = 1, slots = 1439)
                obj(Items.AVANTOE_SEED, quantity = 1, slots = 989)
                obj(Items.KWUARM_SEED, quantity = 1, slots = 674)
                obj(Items.SNAPDRAGON_SEED, quantity = 1, slots = 450)
                obj(Items.CADANTINE_SEED, quantity = 1, slots = 315)
                obj(Items.LANTADYME_SEED, quantity = 1, slots = 225)
                obj(Items.DWARF_WEED_SEED, quantity = 1, slots = 135)
                obj(Items.TORSTOL_SEED, quantity = 1, slots = 90)
                obj(Items.BITTERCAP_MUSHROOM_SPORE, quantity = 1, slots = 27675)
                obj(Items.BELLADONNA_SEED, quantity = 1, slots = 16618)
                obj(Items.CACTUS_SEED, quantity = 1, slots = 11078)
                nothing(9140)
            }
        }

    /** The same table at the level of the Sulphur Lizard of Mount Karuulm (Wiki "Sulphur Lizard"): allotment seeds and a few hops. */
    val generalSeedTableSulphurLizard =
        DropTableFactory.build {
            main {
                total(1000000)
                obj(Items.POTATO_SEED, quantity = 4, slots = 353675)
                obj(Items.ONION_SEED, quantity = 4, slots = 266924)
                obj(Items.CABBAGE_SEED, quantity = 4, slots = 176837)
                obj(Items.TOMATO_SEED, quantity = 3, slots = 88419)
                obj(Items.SWEETCORN_SEED, quantity = 3, slots = 44072)
                obj(Items.STRAWBERRY_SEED, quantity = 2, slots = 22036)
                obj(Items.WATERMELON_SEED, quantity = 2, slots = 10534)
                obj(Items.BARLEY_SEED, quantity = 4, slots = 6834)
                obj(Items.HAMMERSTONE_SEED, quantity = 3, slots = 6805)
                obj(Items.ASGARNIAN_SEED, quantity = 3, slots = 5133)
                obj(Items.JUTE_SEED, quantity = 2, slots = 5104)
                obj(Items.YANILLIAN_SEED, quantity = 2, slots = 3402)
                obj(Items.KRANDORIAN_SEED, quantity = 2, slots = 1701)
                obj(Items.WILDBLOOD_SEED, quantity = 1, slots = 865)
                nothing(7659)
            }
        }
}
