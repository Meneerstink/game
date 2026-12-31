package gg.rsmod.plugins.content.npcs.definitions.critters

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.GIANT_SPIDER, Npcs.GIANT_SPIDER_60, Npcs.GIANT_SPIDER_12352)

val table = DropTableFactory
val spider =
    table.build {
        // OSRS Wiki "Giant spider": no loot of its own (the runes, bronze gear and longbow were the ones of another monster). The charms are 667.
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 90)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 11)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 30)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 9)
            nothing(slots = 860)
        }
    }

table.register(spider, *ids)


on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 30
        }
        stats {
            hitpoints = if (it == Npcs.GIANT_SPIDER_60) 320 else 50 // AUDIT-2612: OSRS Wiki, level 27 has 32
            attack = 1
            strength = 1
            defence = 1
            magic = 1
            ranged = 1
        }
        bonuses {
            attackStab = -10
            attackCrush = -10
            defenceStab = -10
            defenceSlash = -10
            defenceCrush = -10
            defenceMagic = -10
            defenceRanged = -10
        }
        anims {
            attack = Anims.BIG_SPIDER_ATTACK
            block = Anims.BIG_SPIDER_BLOCK
            death = Anims.BIG_SPIDER_DEATH
        }
        aggro {
            radius = 4
        }
        slayer {
            assignment = SlayerAssignment.SPIDER
            level = 1
            experience = if (it == Npcs.GIANT_SPIDER_60) 33.0 else 5.0
        }
    }
}
