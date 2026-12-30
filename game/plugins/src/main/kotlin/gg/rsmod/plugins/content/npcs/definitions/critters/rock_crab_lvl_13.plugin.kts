package gg.rsmod.plugins.content.npcs.definitions.critters

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.ROCK_CRAB, Npcs.ROCK_CRAB_1267)

// Drops: data/cfg/npcs/drop-tables.json (OSRS Wiki), rolled by bulk_npc_drop_tables (on_npc_killed); the charms are added to it
val charms =
    DropTableFactory.build {
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 100)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 5)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 10)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 3)
            nothing(slots = 882)
        }
    }
DropTableFactory.registerExtras(charms, *ids)

on_npc_pre_death(Npcs.ROCK_CRAB_1267) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.ROCK_CRAB_DEATH)
}

on_npc_death(*ids) {

    val spawn = npc.spawnTile
    val id = if (npc.id == Npcs.ROCK_CRAB) Npcs.ROCKS else Npcs.ROCKS_1268
    var npc = Npc(id, spawn, world)
    npc.walkRadius = 0
    npc.static = true
    world.queue {
        wait(50) // OSRS Wiki "Rock Crab": respawn time 50
        world.spawn(npc)
    }
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 6
            respawnDelay = 0
            attackStyle = StyleType.STAB
        }
        stats {
            hitpoints = 510
            attack = 15
            strength = 15
            defence = 10
        }
        anims {
            attack = Anims.ROCK_CRAB_ATTACK
            block = Anims.ROCK_CRAB_BLOCK
            death = Anims.ROCK_CRAB_DEATH
        }
        aggro {
            radius = 6
            alwaysAggro()
        }
    }
}
