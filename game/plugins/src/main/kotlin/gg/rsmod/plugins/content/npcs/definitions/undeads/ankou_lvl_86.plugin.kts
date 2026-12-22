package gg.rsmod.plugins.content.npcs.definitions.undeads

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Herbs
import gg.rsmod.plugins.content.drops.global.Seeds

val ids = intArrayOf(Npcs.ANKOU_4383)
val table = DropTableFactory
val ankou =
    table.build {

        guaranteed {
            obj(Items.BONES)
        }
        main {
            // DROPS-OSRS-DIFF-REST2/49 (22-12): OSRS 'Ankou' level 86 x/100 = Wiki dropsline 16-12: the regular table with Law rune 3/100 and
            // Dark fishing bait 38/100, without Black robe, Coins x8 and Left skull half (Wiki alt rarity 'Never'). Hard clue via clue/npc-sources.json.
            total(total = 100)
            obj(Items.BLACK_KNIFE, quantity = 1, slots = 1)
            obj(Items.DEATH_RUNE, quantity = 10, slots = 10)
            obj(Items.BLOOD_RUNE, quantity = 11, slots = 6)
            obj(Items.LAW_RUNE, quantity = 2, slots = 3)
            obj(Items.ADAMANT_ARROW, quantityRange = 5..14, slots = 4)
            obj(Items.BLOOD_RUNE, quantity = 5, slots = 3)
            table(Herbs.minorHerbTable, slots = 3)
            table(Seeds.uncommonSeedTable, slots = 1)
            obj(Items.PURE_ESSENCE_NOTED, quantity = 15, slots = 5)
            obj(Items.MITHRIL_ORE_NOTED, quantityRange = 3..7, slots = 2)
            obj(Items.COINS_995, quantityRange = 5..204, slots = 10)
            obj(Items.DARK_FISHING_BAIT, quantity = 60, slots = 38)
            obj(Items.BASS, quantity = 1, slots = 2)
            obj(Items.WEAPON_POISON, quantity = 1, slots = 2)
            obj(Items.FRIED_MUSHROOMS, quantity = 1, slots = 1)
            table(Gems.gemTable, slots = 2)
            nothing(slots = 7)
        }
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 240)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 20)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 20)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 5)
            nothing(slots = 715)
        }
    }

table.register(ankou, *ids)

on_npc_pre_death(*ids) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.SKELETON_DEATH)
}

on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 50
        }
        stats {
            hitpoints = 700
            attack = 75
            strength = 75
            defence = 80
        }
        anims {
            attack = Anims.ATTACK_PUNCH
            block = Anims.BLOCK_UNARMED
            death = Anims.HUMAN_DEATH
        }
        aggro {
            radius = 4
        }
        slayer {
            assignment = SlayerAssignment.ANKOU
            level = 1
            experience = 70.0
        }
    }
}
