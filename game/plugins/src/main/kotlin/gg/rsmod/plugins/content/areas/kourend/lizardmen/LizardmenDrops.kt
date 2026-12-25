package gg.rsmod.plugins.content.areas.kourend.lizardmen

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.areas.kourend.karuulm.KaruulmDrops
import gg.rsmod.plugins.content.drops.DropTableBuilder
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Rare

/**
 * Drops of the lizardman shaman: OSRS Wiki 23-12-2026. Not in this world, so an empty slot: Xerician fabric (40/500); the brimstone key
 * is Konar's.
 */
object LizardmenDrops {
    const val LIZARDMAN_FANG = 24919
    const val XERICS_TALISMAN_INERT = 24917

    private val herbs: DropTableBuilder.() -> Unit =
        DropTableFactory.build {
            main {
                total(32)
                listOf(Items.GRIMY_KWUARM to 5, Items.GRIMY_CADANTINE to 4, Items.GRIMY_DWARF_WEED to 4, Items.GRIMY_LANTADYME to 3)
                    .forEach { (herb, slots) -> (2..3).forEach { obj(herb, quantity = it, slots = slots) } }
            }
        }

    val shaman =
        DropTableFactory.build {
            guaranteed { obj(Items.BIG_BONES) }
            table("Dragon warhammer") {
                total(3000)
                obj(Items.DRAGON_WARHAMMER)
                nothing(2999)
            }
            main {
                total(1000) // x/500, doubled for the 2 or 3 herbs
                obj(Items.RUNE_MED_HELM, slots = 36)
                obj(Items.EARTH_BATTLESTAFF, slots = 34)
                obj(Items.MYSTIC_EARTH_STAFF, slots = 34)
                obj(Items.RUNE_WARHAMMER, slots = 32)
                obj(Items.RUNE_CHAINBODY, slots = 24)
                obj(Items.RED_DHIDE_VAMBRACES, slots = 20)
                obj(Items.AIR_RUNE, quantityRange = 60..80, slots = 50)
                obj(Items.CHAOS_RUNE, quantityRange = 40..60, slots = 50)
                obj(Items.DEATH_RUNE, quantityRange = 20..30, slots = 50)
                obj(Items.FIRE_RUNE, quantityRange = 60..80, slots = 50)
                obj(Items.COAL_NOTED, quantityRange = 20..25, slots = 40)
                obj(Items.IRON_ORE_NOTED, quantityRange = 30..35, slots = 40)
                obj(Items.RUNITE_ORE_NOTED, quantityRange = 3..5, slots = 16)
                table(herbs, slots = 90)
                table(KaruulmDrops.treeHerbSeeds, slots = 20)
                obj(Items.COINS_995, quantityRange = 100..6000, slots = 140)
                obj(LIZARDMAN_FANG, quantityRange = 10..14, slots = 80)
                obj(Items.CHILLI_POTATO, quantity = 2, slots = 60)
                obj(XERICS_TALISMAN_INERT, slots = 4)
                obj(KourendItems.XERICIAN_FABRIC, quantity = 2, slots = 80)
                table(Rare.rareTable, slots = 40) // Wiki: rune 2h sword 1/1,066.7
                nothing(10)
            }
            table("Hard clue") {
                total(200)
                obj(Items.CLUE_SCROLL_HARD)
                nothing(199)
            }
            table("Elite clue") {
                total(1200)
                obj(Items.CLUE_SCROLL_ELITE)
                nothing(1199)
            }
            table("Long bone") {
                total(400)
                obj(Items.LONG_BONE)
                nothing(399)
            }
            table("Curved bone") {
                total(10_025)
                obj(Items.CURVED_BONE, slots = 2)
                nothing(10_023)
            }
        }
}
