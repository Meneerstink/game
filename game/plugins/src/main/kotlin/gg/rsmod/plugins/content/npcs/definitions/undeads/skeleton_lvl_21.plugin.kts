package gg.rsmod.plugins.content.npcs.definitions.undeads

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory

// Loot: data/cfg/npcs/drop-tables.json (OSRS Wiki, AUDIT-2612), rolled by bulk_npc_drop_tables (on_npc_killed); the extras are added to it.
val extras =
    DropTableFactory.build {
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 50)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 12)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 30)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 14)
            nothing(slots = 894)
        }
    }

DropTableFactory.registerExtras(extras, Npcs.SKELETON_91)

on_npc_pre_death(Npcs.SKELETON_91) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.SKELETON_DEATH)
}

set_combat_def(npc = Npcs.SKELETON_91) {
    configs {
        attackSpeed = 4
        respawnDelay = 35
    }
    stats {
        hitpoints = 240
        attack = 17
        strength = 17
        defence = 17
    }
    bonuses {
        defenceStab = 5
        defenceSlash = 5
        defenceCrush = -5
        defenceRanged = 5
    }
    anims {
        attack = Anims.SKELETON_ATTACK
        block = Anims.SKELETON_BLOCK
        death = Anims.SKELETON_DEATH
    }
    aggro {
        radius = 4
    }
    slayer {
        assignment = SlayerAssignment.SKELETON
        level = 1
        experience = 24.0
    }
}
