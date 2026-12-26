package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.HOBGOBLIN, Npcs.HOBGOBLIN_2686, Npcs.HOBGOBLIN_2687, Npcs.HOBGOBLIN_13100)

// Loot: data/cfg/npcs/drop-tables.json (OSRS Wiki, AUDIT-2612), rolled by bulk_npc_drop_tables (on_npc_killed); the extras are added to it.
val extras =
    DropTableFactory.build {
        table("Charms") {
            total(1024)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 160)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 6)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 11)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 2)
            nothing(slots = 821)
        }
    }

DropTableFactory.registerExtras(extras, *ids)

on_npc_pre_death(*ids) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.GOBLIN_DEATH)
}

ids.forEach {
    set_combat_def(it) {
        // SPELER-20261217-3: aggressive in OSRS (osrsbox monsters-complete / OSRS Wiki infobox "Aggressive: Yes").
        aggro {
            radius = 4
        }
        configs {
            attackSpeed = 4
            respawnDelay = 50
        }
        stats {
            hitpoints = 290
            attack = 22
            strength = 24
            defence = 24
        }
        anims {
            attack = Anims.HOBGOBLIN_ATTACK
            death = Anims.HOBGOBLIN_DEATH
            block = Anims.HOBGOBLIN_BLOCK_SPEAR
        }
    }
}
