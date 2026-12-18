package gg.rsmod.plugins.content.npcs.definitions.undeads

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Herbs
import gg.rsmod.plugins.content.drops.global.Seeds

val ids = intArrayOf(Npcs.ANKOU_4382)
val table = DropTableFactory
val ankou =
    table.build {

        guaranteed {
            obj(Items.BONES)
        }
        main {
            // DROPS-OSRS-DIFF-REST2/25 (18-12): OSRS 'Ankou#Regular' x/100 = donor oldschooljs Ankou.ts (limit 100) + Wiki dropsline
            // 16-12 (Law rune 7/100, Left skull half 3/100). The 667 lines (battlestaff, wizard hat, fire rune/talisman, rune essence,
            // starved ancient effigy, 25 adamant arrows, 1-500 coins) are gone. Clue scroll (hard) 1/512 rolls via clue/npc-sources.json.
            total(total = 100)
            obj(Items.BLACK_KNIFE, quantity = 1, slots = 1)
            obj(Items.BLACK_ROBE, quantity = 1, slots = 1)
            obj(Items.DEATH_RUNE, quantity = 10, slots = 10)
            obj(Items.BLOOD_RUNE, quantity = 11, slots = 6)
            obj(Items.LAW_RUNE, quantity = 2, slots = 7)
            obj(Items.ADAMANT_ARROW, quantityRange = 5..14, slots = 4)
            obj(Items.BLOOD_RUNE, quantity = 5, slots = 3)
            table(Herbs.minorHerbTable, slots = 3)
            table(Seeds.uncommonSeedTable, slots = 1)
            obj(Items.PURE_ESSENCE_NOTED, quantity = 15, slots = 5)
            obj(Items.MITHRIL_ORE_NOTED, quantityRange = 3..7, slots = 2)
            obj(Items.LEFT_SKULL_HALF, quantity = 1, slots = 3)
            obj(Items.COINS_995, quantity = 8, slots = 33)
            obj(Items.COINS_995, quantityRange = 5..204, slots = 10)
            obj(Items.BASS, quantity = 1, slots = 2)
            obj(Items.WEAPON_POISON, quantity = 1, slots = 2)
            obj(Items.FRIED_MUSHROOMS, quantity = 1, slots = 1)
            table(Gems.gemTable, slots = 2)
            nothing(slots = 4)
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
            hitpoints = 650
            attack = 80
            strength = 70
            defence = 70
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
            experience = 65.0
        }
    }
}
