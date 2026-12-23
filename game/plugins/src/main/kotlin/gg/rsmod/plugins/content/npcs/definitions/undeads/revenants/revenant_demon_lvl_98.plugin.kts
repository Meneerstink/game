package gg.rsmod.plugins.content.npcs.definitions.undeads.revenants

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants
import gg.rsmod.plugins.content.drops.DropTableFactory

val id = Npcs.REVENANT_DEMON
val dropCombatLevel = 98
DropTableFactory.register(RevenantCaveRevenants.table(dropCombatLevel), id)

on_npc_pre_death(id) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.GHOST_DEATH)
}

on_npc_death(id) {
    RevenantCaveRevenants.dropLoot(npc, npc.killer() ?: return@on_npc_death, dropCombatLevel)
}

on_npc_spawn(id) {
    npc.animate(Anims.REVENANT_DEMON_SPAWN)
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
        hitpoints = 800
        attack = 225
        strength = 225
        defence = 103
        magic = 225
        ranged = 225
    }
    bonuses {
        defenceStab = 103
        defenceSlash = 103
        defenceCrush = 103
        defenceMagic = 103
        defenceRanged = 103
    }
    anims {
        attack = Anims.REVENANT_DEMON_MELEE_ATTACK
        block = Anims.REVENANT_DEMON_BLOCK
        death = Anims.REVENANT_DEMON_DEATH
    }
    aggro {
        radius = 5
    }
    slayer {
        level = 1
        experience = 80.0
        assignment = SlayerAssignment.GHOST
    }
}
