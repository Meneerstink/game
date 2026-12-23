package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.CATABLEPON_4399)
// Drops: data/cfg/npcs/drop-tables.json (OSRS Wiki), rolled by bulk_npc_drop_tables (on_npc_killed); the charms are added to it
val charms =
    DropTableFactory.build {
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 200)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 20)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 30)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 5)
            nothing(slots = 745)
        }
    }

DropTableFactory.registerExtras(charms, *ids)

on_npc_pre_death(*ids) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.CATABLEPON_DEATH)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            deathDelay = 2
            respawnDelay = 20
            attackStyle = StyleType.STAB
            /**
             * Todo: Add weaken spell once it is implemented. Cast Anim 4272
             */
        }
        stats {
            hitpoints = 500
            attack = 65
            strength = 60
            defence = 60
            magic = 60
        }
        bonuses {
            defenceStab = 50
            defenceSlash = 40
            defenceCrush = 30
            defenceMagic = 30
            defenceRanged = 50
        }
        anims {
            attack = Anims.CATABLEPON_ATTACK
            block = Anims.CATABLEPON_BLOCK
            death = Anims.CATABLEPON_DEATH
        }
        aggro {
            radius = 4
        }
        slayer {
            assignment = SlayerAssignment.CATABLEPON
            level = 1
            experience = 70.0
        }
    }
}
