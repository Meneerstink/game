package gg.rsmod.plugins.content.npcs.definitions.humanoids

import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.BARBARIAN, Npcs.BARBARIAN_3248, Npcs.BARBARIAN_3253)

// Loot: data/cfg/npcs/drop-tables.json (OSRS Wiki, AUDIT-2612), rolled by bulk_npc_drop_tables (on_npc_killed); the extras are added to it.
val extras =
    DropTableFactory.build {
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 50)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 10)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 5)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 5)
            nothing(slots = 930)
        }
    }

DropTableFactory.registerExtras(extras, *ids)

on_npc_pre_death(Npcs.BARBARIAN_3248) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.BARBARIAN_DEATH)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 50
        }
        stats {
            hitpoints = 240
            attack = 15
            strength = 14
            defence = 10
            magic = 1
            ranged = 1
        }
        bonuses {
            attackStab = 9
            attackCrush = 15
            defenceStab = 0
            defenceSlash = 3
            defenceCrush = 2
            defenceMagic = -3
            defenceRanged = 2
        }
        anims {
            attack = Anims.BARBARIAN_GREATAXE_ATTACK
            death = Anims.HUMAN_DEATH
            block = Anims.BARBARIAN_GREATAXE_BLOCK
        }
    }
}
