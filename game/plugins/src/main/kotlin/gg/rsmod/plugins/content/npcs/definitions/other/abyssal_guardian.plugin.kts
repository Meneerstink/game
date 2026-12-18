package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.plugins.content.drops.AbyssalPouchDrop.pouchRoll
import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.ABYSSAL_GUARDIAN)

val table = DropTableFactory
val guard =
    table.build {
        guaranteed {
            obj(Items.ASHES)
        }

        main {
            // DROPS-OSRS-DIFF-REST2/53 (18-12): OSRS Wiki Abyssal guardian drop table (256); the pouches are their own roll below.
            total(256)
            // Talismans
            obj(Items.AIR_TALISMAN, slots = 5)
            obj(Items.WATER_TALISMAN, slots = 5)
            obj(Items.EARTH_TALISMAN, slots = 5)
            obj(Items.FIRE_TALISMAN, slots = 5)
            obj(Items.MIND_TALISMAN, slots = 5)
            obj(Items.BODY_TALISMAN, slots = 5)
            obj(Items.COSMIC_TALISMAN, slots = 2)
            obj(Items.CHAOS_TALISMAN, slots = 2)
            obj(Items.NATURE_TALISMAN, slots = 2)
            obj(Items.ELEMENTAL_TALISMAN, slots = 1)
            // Runecrafting Items
            obj(Items.PURE_ESSENCE_NOTED, quantity = 1, slots = 36)
            obj(Items.PURE_ESSENCE, slots = 34)
            obj(Items.PURE_ESSENCE_NOTED, quantity = 5, slots = 4)
            obj(Items.PURE_ESSENCE_NOTED, quantity = 10, slots = 4)
            obj(Items.PURE_ESSENCE_NOTED, quantity = 15, slots = 4)
            obj(Items.BINDING_NECKLACE, quantity = 1, slots = 3)
            // Others
            obj(Items.CLUE_SCROLL_MEDIUM, quantity = 1, slots = 1)
            nothing(133)
        }

        // Wiki: Small/Medium/Large/Giant pouch 1/8 = one roll giving the smallest pouch the player does not own yet.
        pouchRoll(8)

        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 50)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 180)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 30)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 1)
            obj(Items.ABYSSAL_CHARM, quantity = 2, slots = 64)
            nothing(slots = 675) // N614 (15-11): 1000 - 325; 880 (template value) made the table fill 1205 of 1000
        }
    }

table.register(guard, *ids)

on_npc_pre_death(*ids) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.ABYSSAL_DEATH)
}

on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 25
        }
        stats {
            hitpoints = 550
            attack = 30
            strength = 90
            defence = 30
        }
        bonuses {
            attackBonus = 15
            strengthBonus = 5
            defenceStab = 70
            defenceSlash = 70
            defenceCrush = 70
            defenceMagic = 150
            defenceRanged = 70
        }
        anims {
            attack = Anims.ABYSSAL_GUARDIAN_ATTACK
            block = Anims.ABYSSAL_GUARDIAN_BLOCK
            death = Anims.ABYSSAL_GUARDIAN_DEATH
        }
        aggro {
            radius = 3
        }
    }
}
