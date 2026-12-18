package gg.rsmod.plugins.content.npcs.definitions.humanoids

import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.DARK_WIZARD, Npcs.DARK_WIZARD_8873, Npcs.DARK_WIZARD_8874)

val table = DropTableFactory
val wizard =
    table.build {
        guaranteed {
            obj(Items.BONES)
        }

        main {
            // DROPS-OSRS-DIFF-REST2 (18-12): OSRS Wiki 'Dark wizard' level 20 table x/128 (here x8 of 1024). The 667 Chaos rune 2 /
            // Nature rune 2 / Coins 29 lines were the Wiki Energy potion lines; Wizard hat 6/128.
            total(1024)
            obj(Items.STAFF, slots = 32)
            obj(Items.WIZARD_HAT_1017, slots = 48)
            obj(Items.BLACK_ROBE, slots = 24)
            obj(Items.EARTH_RUNE, quantity = 36, slots = 32)
            obj(Items.AIR_RUNE, quantity = 10, slots = 24)
            obj(Items.WATER_RUNE, quantity = 10, slots = 24)
            obj(Items.EARTH_RUNE, quantity = 10, slots = 24)
            obj(Items.FIRE_RUNE, quantity = 10, slots = 24)
            obj(Items.AIR_RUNE, quantity = 18, slots = 16)
            obj(Items.WATER_RUNE, quantity = 18, slots = 16)
            obj(Items.EARTH_RUNE, quantity = 18, slots = 16)
            obj(Items.FIRE_RUNE, quantity = 18, slots = 16)
            obj(Items.NATURE_RUNE, quantity = 4, slots = 56)
            obj(Items.CHAOS_RUNE, quantity = 4, slots = 48)
            obj(Items.MIND_RUNE, quantity = 10, slots = 24)
            obj(Items.BODY_RUNE, quantity = 10, slots = 24)
            obj(Items.MIND_RUNE, quantity = 18, slots = 16)
            obj(Items.BODY_RUNE, quantity = 18, slots = 16)
            obj(Items.BLOOD_RUNE, quantity = 2, slots = 16)
            obj(Items.COSMIC_RUNE, quantity = 2, slots = 8)
            obj(Items.LAW_RUNE, quantity = 3, slots = 8)
            obj(Items.WATER_TALISMAN, slots = 16)
            obj(Items.FIRE_TALISMAN, slots = 16)
            obj(Items.COINS_995, quantity = 1, slots = 136)
            obj(Items.COINS_995, quantity = 4, slots = 72)
            obj(Items.COINS_995, quantity = 30, slots = 8)
            obj(Items.ENERGY_POTION_3, slots = 128)
            obj(Items.ENERGY_POTION_4, slots = 24)
            nothing(slots = 112)
        }
    }

table.register(wizard, *ids)

on_npc_pre_death(*ids) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.HUMAN_DEATH)
}

on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 50
            spell = 19
        }
        stats {
            hitpoints = 240
            attack = 17
            strength = 17
            defence = 14
            magic = 22
            ranged = 1
        }
        bonuses {
            attackStab = 0
            attackCrush = 0
            defenceStab = 0
            defenceSlash = 0
            defenceCrush = 0
            defenceMagic = 3
            defenceRanged = 0
        }
        anims {
            attack = Anims.ATTACK_PUNCH
            death = Anims.HUMAN_DEATH
            block = Anims.BLOCK_ONE_HAND
        }
        aggro {
            radius = 7
        }
    }
}
