package gg.rsmod.plugins.content.npcs.definitions.demons

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.drops.DropTableFactory

val ids =
    intArrayOf(
        Npcs.LESSER_DEMON,
        Npcs.LESSER_DEMON_4694,
        Npcs.LESSER_DEMON_4695,
        Npcs.LESSER_DEMON_4696,
        Npcs.LESSER_DEMON_4697,
    )

// Drops: data/cfg/npcs/drop-tables.json (OSRS Wiki), rolled by bulk_npc_drop_tables (on_npc_killed); the charms are added to it
val charms =
    DropTableFactory.build {
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 20)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 8)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 30)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 7)
            nothing(slots = 935)
        }
    }

DropTableFactory.registerExtras(charms, *ids)

on_npc_pre_death(Npcs.LESSER_DEMON_4694, Npcs.LESSER_DEMON_4695, Npcs.LESSER_DEMON_4696, Npcs.LESSER_DEMON_4697) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.DEMON_DEATH)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 30
            attackStyle = StyleType.SLASH
        }
        stats {
            hitpoints = 790
            attack = 68
            strength = 70
            defence = 71
            magic = 1
            ranged = 1
        }
        bonuses {
            attackStab = 0
            attackCrush = 0
            defenceStab = 0
            defenceSlash = 0
            defenceCrush = 0
            defenceMagic = -10
            defenceRanged = 0
        }
        anims {
            attack = Anims.LESSER_DEMON_ATTACK
            death = Anims.GREATER_DEMON_DEATH
            block = Anims.GREATER_DEMON_BLOCK
        }
        aggro {
            radius = 4
        }
        slayer {
            assignment = SlayerAssignment.LESSER_DEMON
            level = 1
            experience = 79.0
        }
    }
}
