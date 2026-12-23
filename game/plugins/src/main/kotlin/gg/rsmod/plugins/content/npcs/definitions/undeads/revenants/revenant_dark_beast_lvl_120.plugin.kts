package gg.rsmod.plugins.content.npcs.definitions.undeads.revenants

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants
import gg.rsmod.plugins.content.drops.DropTableFactory

val id = Npcs.REVENANT_DARK_BEAST
val dropCombatLevel = 120
DropTableFactory.register(RevenantCaveRevenants.table(dropCombatLevel), id)

on_npc_pre_death(id) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.GHOST_DEATH)
}

on_npc_death(id) {
    RevenantCaveRevenants.dropLoot(npc, npc.killer() ?: return@on_npc_death, dropCombatLevel)
}

on_npc_spawn(id) {
    npc.animate(Anims.REVENANT_DARK_BEAST_SPAWN)
}

set_combat_def(id) {
    configs {
        attackSpeed = 5
        respawnDelay = 30
    }
    species {
        +NpcSpecies.UNDEAD
    }
    stats {
        hitpoints = 1780
        attack = 228
        strength = 228
        defence = 112
        magic = 228
        ranged = 228
    }
    bonuses {
        defenceStab = 112
        defenceSlash = 112
        defenceCrush = 112
        defenceMagic = 112
        defenceRanged = 112
    }
    anims {
        attack = Anims.REVENANT_DARK_BEAST_MELEE_ATTACK
        block = Anims.REVENANT_DARK_BEAST_BLOCK
        death = Anims.REVENANT_DARK_BEAST_DEATH
    }
    aggro {
        radius = 5
    }
    slayer {
        level = 1
        experience = 140.0
        assignment = SlayerAssignment.GHOST
    }
}
