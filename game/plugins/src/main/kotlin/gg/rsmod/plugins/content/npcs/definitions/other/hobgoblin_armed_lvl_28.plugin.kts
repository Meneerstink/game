package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.HOBGOBLIN_2688, Npcs.HOBGOBLIN_4898)
// Loot: data/cfg/npcs/drop-tables.json (OSRS Wiki, AUDIT-2612), rolled by bulk_npc_drop_tables (on_npc_killed); the extras are added to it.
val extras =
    DropTableFactory.build {
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 150)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 10)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 10)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 2)
            nothing(slots = 828)
        }
    }

DropTableFactory.registerExtras(extras, *ids)

on_npc_pre_death(*ids) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.GOBLIN_DEATH)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4 // AUDIT-2612: OSRS Wiki
            respawnDelay = 30
        }
        stats {
            hitpoints = 290 // AUDIT-2612: OSRS Wiki
            attack = 33
            strength = 31
            defence = 36
        }
        bonuses {
            attackStab = 8
            attackCrush = 10
            defenceStab = 1
            defenceSlash = 1
        }
        anims {
            attack = Anims.HOBGOBLIN_ATTACK_SPEAR
            death = Anims.HOBGOBLIN_DEATH
            block = Anims.HOBGOBLIN_BLOCK_SPEAR
        }
        aggro {
            radius = 4
        }
    }
}
