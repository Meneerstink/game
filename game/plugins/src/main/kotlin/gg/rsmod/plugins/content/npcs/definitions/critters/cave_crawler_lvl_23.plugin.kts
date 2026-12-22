package gg.rsmod.plugins.content.npcs.definitions.critters

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.npc
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Herbs
import gg.rsmod.plugins.content.drops.global.Seeds

/**
 * @author Alycia <https://github.com/alycii>
 */

val ids = intArrayOf(Npcs.CAVE_CRAWLER, Npcs.CAVE_CRAWLER_1601, Npcs.CAVE_CRAWLER_1602, Npcs.CAVE_CRAWLER_1603)

val table = DropTableFactory
val caveCrawler =
    table.build {
        main {
            // DROPS-OSRS-DIFF-REST2 (18-12): OSRS Wiki 'Cave crawler' x/128. The 667 Vial of water 13 / Coins 3 (5) / Coins 8 (3) lines
            // were the Wiki Energy potion(3) 13, Energy potion(4) 5 and Vial of water 3; Nature rune 3, Earth rune 9, herb table 23
            // (Wiki Grimy guam 1/22.3), nothing 28.
            total(total = 128)

            obj(Items.BRONZE_BOOTS, slots = 1)

            obj(Items.NATURE_RUNE, quantity = 3, slots = 6)
            obj(Items.FIRE_RUNE, quantity = 12, slots = 5)
            obj(Items.EARTH_RUNE, quantity = 9, slots = 2)

            table(Seeds.variableAllotmentSeedTable, slots = 26)
            table(Herbs.minorHerbTable, slots = 23)

            obj(Items.ENERGY_POTION_3, slots = 13)
            obj(Items.ENERGY_POTION_4, slots = 5)
            obj(Items.WHITE_BERRIES, slots = 5)
            obj(Items.VIAL_OF_WATER, slots = 3)
            obj(Items.UNICORN_HORN_DUST, slots = 2)
            obj(Items.EYE_OF_NEWT, slots = 1)
            obj(Items.RED_SPIDERS_EGGS, slots = 1)
            obj(Items.LIMPWURT_ROOT, slots = 1)
            obj(Items.SNAPE_GRASS, slots = 1)

            obj(Items.COINS_995, quantity = 29, slots = 3)
            obj(Items.COINS_995, quantity = 10, slots = 1)

            nothing(slots = 28)

            table(Gems.gemTable, slots = 1)
        }
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 90)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 20)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 10)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 5)
            nothing(slots = 875)
        }
    }

table.register(caveCrawler, *ids)

on_npc_pre_death(Npcs.CAVE_CRAWLER_1601, Npcs.CAVE_CRAWLER_1602, Npcs.CAVE_CRAWLER_1603) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.CAVE_CRAWLER_DEATH)
}

on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        // SPELER-20261217-3: aggressive in OSRS (osrsbox monsters-complete / OSRS Wiki infobox "Aggressive: Yes").
        aggro {
            radius = 4
        }
        configs {
            attackSpeed = 4
            respawnDelay = 15
            attackStyle = StyleType.STAB
            poisonDamage = 8
        }
        stats {
            hitpoints = 220
            attack = 22
            strength = 18
            defence = 18
        }
        bonuses {
            defenceStab = 10
            defenceSlash = 10
            defenceCrush = 5
            defenceMagic = 5
            defenceRanged = 10
        }
        anims {
            attack = Anims.CAVE_CRAWLER_ATTACK
            block = Anims.CAVE_CRAWLER_BLOCK
            death = Anims.CAVE_CRAWLER_DEATH
        }
        slayer {
            assignment = SlayerAssignment.CAVE_CRAWLER
            experience = 22.0
            level = 10
        }
    }
}
