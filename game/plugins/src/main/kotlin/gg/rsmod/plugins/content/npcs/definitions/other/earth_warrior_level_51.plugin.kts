package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.plugins.content.drops.DropTableFactory

val NPC_ID = Npcs.EARTH_WARRIOR

// Loot: data/cfg/npcs/drop-tables.json (OSRS Wiki, AUDIT-2612), rolled by bulk_npc_drop_tables (on_npc_killed); the extras are added to it.
val extras =
    DropTableFactory.build {
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 90)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 50)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 110)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 7)
            nothing(slots = 743)
        }
    }

DropTableFactory.registerExtras(extras, NPC_ID)

set_combat_def(npc = NPC_ID) {
    // SPELER-20261217-3: aggressive in OSRS (osrsbox monsters-complete / OSRS Wiki infobox "Aggressive: Yes").
    aggro {
        radius = 4
    }
    configs {
        attackSpeed = 4
        respawnDelay = 30
    }
    stats {
        hitpoints = 540
        attack = 42
        strength = 42
        defence = 42
    }
    bonuses {
        defenceStab = 30
        defenceSlash = 40
        defenceCrush = 20
        defenceMagic = 10
        defenceRanged = 30
    }
    anims {
        attack = Anims.ATTACK_CRUSH
        block = Anims.BLOCK_MACE
        death = Anims.HUMAN_DEATH
    }
}
