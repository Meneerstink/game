package gg.rsmod.plugins.content.npcs.definitions.critters

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.npc
import gg.rsmod.plugins.content.drops.DropTableFactory

/**
 * @author Alycia <https://github.com/alycii>
 */

val ids = intArrayOf(Npcs.COCKATRICE, Npcs.COCKATRICE_4227)

// Loot: data/cfg/npcs/drop-tables.json (OSRS Wiki, AUDIT-2612), rolled by bulk_npc_drop_tables (on_npc_killed); the extras are added to it.
val extras =
    DropTableFactory.build {
        table("Cockatrice egg") {
            total(1000)
            obj(Items.COCKATRICE_EGG, slots = 256)
            nothing(slots = 744)
        }
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 90)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 20)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 10)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 5)
            nothing(slots = 875)
        }
    }

DropTableFactory.registerExtras(extras, *ids)

on_npc_pre_death(Npcs.COCKATRICE_4227) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.COCKATRICE_DEATH)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 15
            attackStyle = StyleType.STAB
        }
        stats {
            hitpoints = 370
            attack = 22
            strength = 37
            defence = 37
        }
        bonuses {
            defenceStab = 10
            defenceSlash = 10
            defenceMagic = 10
        }
        anims {
            attack = Anims.COCKATRICE_ATTACK
            block = Anims.COCKATRICE_BLOCK
            death = Anims.COCKATRICE_DEATH
        }
        slayer {
            assignment = SlayerAssignment.COCKATRICE
            experience = 37.0
            level = 25
        }
    }
}
