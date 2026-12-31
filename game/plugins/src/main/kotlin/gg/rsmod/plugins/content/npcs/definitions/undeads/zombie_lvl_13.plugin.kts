package gg.rsmod.plugins.content.npcs.definitions.undeads

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Herbs

val ids = intArrayOf(Npcs.ZOMBIE, Npcs.ZOMBIE_5298, Npcs.ZOMBIE_5300, Npcs.ZOMBIE_5303, Npcs.ZOMBIE_5304)
val table = DropTableFactory
val zombie =
    table.build {

        guaranteed {
            obj(Items.BONES)
        }
        main {
            // DROPS-OSRS-DIFF-REST2 (18-12): OSRS Zombie level 13 members table x/128 = oldschooljs Zombie.ts (id 26). The Wiki
            // 'Zombie#Level 13' Coins 10 36/128 is the F2P line (members 11/128 + herb table 25/128, Void zombie_secondary
            // 352 vs 1152 of 4096). 667 extras (Bronze kiteshield, Cosmic/Fire rune) gone, Fishing bait 5 = 37/128.
            total(total = 128)

            obj(Items.BRONZE_MED_HELM, quantity = 1, slots = 4)
            obj(Items.BRONZE_LONGSWORD, quantity = 1, slots = 1)
            obj(Items.IRON_HATCHET, quantity = 1, slots = 1)

            obj(Items.IRON_ARROW, quantity = 5, slots = 7)
            obj(Items.BODY_RUNE, quantity = 6, slots = 5)
            obj(Items.MIND_RUNE, quantity = 5, slots = 5)
            obj(Items.AIR_RUNE, quantity = 13, slots = 4)
            obj(Items.IRON_ARROW, quantity = 8, slots = 4)
            obj(Items.STEEL_ARROW, quantity = 5, slots = 2)
            obj(Items.NATURE_RUNE, quantity = 6, slots = 1)

            obj(Items.COINS_995, quantity = 10, slots = 11)
            obj(Items.COINS_995, quantity = 4, slots = 4)
            obj(Items.COINS_995, quantity = 18, slots = 3)
            obj(Items.COINS_995, quantity = 13, slots = 2)
            obj(Items.COINS_995, quantity = 28, slots = 2)

            obj(Items.FISHING_BAIT, quantity = 5, slots = 37)
            obj(Items.COPPER_ORE, quantity = 1, slots = 2)

            table(Herbs.minorHerbTable, slots = 25)

            nothing(slots = 8)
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
    Npcs.ZOMBIE_5293,
    Npcs.ZOMBIE_5294,
    Npcs.ZOMBIE_5295,
    Npcs.ZOMBIE_5296,
    Npcs.ZOMBIE_5297,
    Npcs.ZOMBIE_5299,
    Npcs.ZOMBIE_5301,
    Npcs.ZOMBIE_5302,
    Npcs.ZOMBIE_5305,
    Npcs.ZOMBIE_5306,
    Npcs.ZOMBIE_5307,
)

on_npc_pre_death(Npcs.ZOMBIE_5298, Npcs.ZOMBIE_5300, Npcs.ZOMBIE_5303, Npcs.ZOMBIE_5304) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.ZOMBIE_DEATH)
}

on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4 // AUDIT-2612: OSRS Wiki
            respawnDelay = 35
        }
        stats {
            hitpoints = 220
            attack = 8
            strength = 9
            defence = 10
        }
        bonuses {
            attackStab = 5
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
            experience = 22.0
        }
    }
}
