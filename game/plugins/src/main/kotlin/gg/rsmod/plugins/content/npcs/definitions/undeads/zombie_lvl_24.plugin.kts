package gg.rsmod.plugins.content.npcs.definitions.undeads

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Herbs

val ids = intArrayOf(Npcs.ZOMBIE_75, Npcs.ZOMBIE_5316, Npcs.ZOMBIE_5318)
val table = DropTableFactory
val zombie =
    table.build {

        guaranteed {
            obj(Items.BONES)
        }
        main {
            // DROPS-OSRS-DIFF-REST2 (18-12): OSRS Wiki 'Zombie#Level 24' members table x/128. Coins 10 = 10/128 (the Wiki 40/128 is
            // the F2P line without the herb table; Void zombie_armed_secondary 320 vs 1280 of 4096), herb table 30, gem table 1
            // (Uncut sapphire 1/512); 3 nothing.
            total(total = 128)

            obj(Items.IRON_MACE, quantity = 1, slots = 3)
            obj(Items.IRON_DAGGER, quantity = 1, slots = 2)
            obj(Items.BRONZE_KITESHIELD, quantity = 1, slots = 1)

            obj(Items.MITHRIL_ARROW, quantity = 1, slots = 3)
            obj(Items.BODY_RUNE, quantity = 3, slots = 2)
            obj(Items.AIR_RUNE, quantity = 3, slots = 3)
            obj(Items.CHAOS_RUNE, quantity = 4, slots = 1)
            obj(Items.COSMIC_RUNE, quantity = 2, slots = 1)
            obj(Items.FIRE_RUNE, quantity = 7, slots = 1)

            table(Herbs.minorHerbTable, slots = 30)

            obj(Items.COINS_995, quantity = 10, slots = 10)
            obj(Items.COINS_995, quantity = 18, slots = 21)
            obj(Items.COINS_995, quantity = 26, slots = 8)
            obj(Items.COINS_995, quantity = 35, slots = 6)
            obj(Items.COINS_995, quantity = 1, slots = 2)

            obj(Items.FISHING_BAIT, quantity = 7, slots = 26)
            obj(Items.TINDERBOX_590, quantity = 1, slots = 2)
            obj(Items.EYE_OF_NEWT, quantity = 1, slots = 1)
            obj(Items.TIN_ORE, quantity = 1, slots = 1)

            table(Gems.gemTable, slots = 1)

            nothing(slots = 3)
        }
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 30)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 17)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 14)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 2)
            nothing(slots = 937)
        }
    }

table.register(zombie, *ids)

// SNELPLAN 31-12: the other zombies of this level take their loot from drop-tables.json and missed the charms of the same monster.
table.registerExtras(
    table.build {
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 30)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 17)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 14)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 2)
            nothing(slots = 937)
        }
    },
    Npcs.ZOMBIE_5314,
    Npcs.ZOMBIE_5315,
    Npcs.ZOMBIE_5317,
    Npcs.ZOMBIE_5319,
    Npcs.ZOMBIE_5320,
    Npcs.ZOMBIE_5321,
    Npcs.ZOMBIE_5322,
    Npcs.ZOMBIE_5323,
    Npcs.ZOMBIE_5324,
    Npcs.ZOMBIE_5325,
    Npcs.ZOMBIE_5326,
    Npcs.ZOMBIE_5327,
    Npcs.ZOMBIE_6099,
    Npcs.ZOMBIE_6100,
    Npcs.ZOMBIE_10378,
)


on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 5
            respawnDelay = 35
        }
        stats {
            hitpoints = 300
            attack = 19
            strength = 21
            defence = 16
        }
        bonuses {
            attackStab = 5
            attackCrush = 7
            defenceStab = 9
            defenceSlash = 8
            defenceCrush = 12
            defenceMagic = 10
            defenceRanged = 11
        }
        anims {
            attack = Anims.ZOMBIE_ATTACK
            block = Anims.ZOMBIE_BLOCK
            death = Anims.ZOMBIE_DEATH
        }
        aggro {
            radius = 4
        }
        slayer {
            assignment = SlayerAssignment.ZOMBIE
            level = 1
            experience = 30.0
        }
    }
}
