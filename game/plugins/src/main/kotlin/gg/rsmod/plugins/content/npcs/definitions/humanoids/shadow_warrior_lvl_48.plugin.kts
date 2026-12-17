package gg.rsmod.plugins.content.npcs.definitions.humanoids

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Herbs
import gg.rsmod.plugins.content.drops.global.Gems

val table = DropTableFactory
val warrior = table.build {
    main {
        // DROPS-OSRS-DIFF-REST2 (17-12-2026): OSRS Wiki Shadow warrior main table 128 slots; was a 256-slot table with rare table, no coins/air/mithril bar
        total(128)
        obj(Items.ADAMANT_SPEAR, slots = 1)
        obj(Items.BLACK_DAGGER_P, slots = 1)
        obj(Items.BLACK_KNIFE, slots = 1)
        obj(Items.BLACK_LONGSWORD, slots = 1)
        obj(Items.BLACK_ROBE, slots = 1)

        obj(Items.COSMIC_RUNE, quantity = 3, slots = 9)
        obj(Items.BLOOD_RUNE, quantity = 2, slots = 6)
        obj(Items.AIR_RUNE, quantity = 45, slots = 4)
        obj(Items.DEATH_RUNE, quantity = 2, slots = 4)

        table(Herbs.minorHerbTable, slots = 18)

        obj(Items.COINS_995, quantity = 8, slots = 47)
        obj(Items.MITHRIL_BAR, slots = 4)
        obj(Items.WEAPON_POISON, slots = 1)

        table(Gems.gemTable, slots = 8)
        nothing(22)
    }
}

table.register(warrior, Npcs.SHADOW_WARRIOR)


on_npc_death(Npcs.SHADOW_WARRIOR) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

set_combat_def(Npcs.SHADOW_WARRIOR) {
    configs {
        attackSpeed = 4
        respawnDelay = 25
    }
    stats {
        hitpoints = 670
        attack = 60
        strength = 55
        defence = 47
    }
    anims {
        attack = Anims.ATTACK_HACK
        block = Anims.BLOCK_UNARMED
        death = Anims.HUMAN_DEATH
    }
    aggro {
        radius = 5
    }
    slayer {
        assignment = SlayerAssignment.GHOST
        level = 1
        experience = 67.0
    }
}
