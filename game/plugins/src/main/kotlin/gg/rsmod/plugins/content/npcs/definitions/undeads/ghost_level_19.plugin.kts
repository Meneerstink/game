package gg.rsmod.plugins.content.npcs.definitions.undeads

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType

val ghosts =
    intArrayOf(
        Npcs.GHOST, Npcs.GHOST_104, Npcs.GHOST_5349, Npcs.GHOST_5350, Npcs.GHOST_5351, Npcs.GHOST_5352,
        Npcs.GHOST_5345, Npcs.GHOST_6094, Npcs.GHOST_6095, Npcs.GHOST_6096, Npcs.GHOST_6097, Npcs.GHOST_6098,
    )

on_npc_pre_death(Npcs.GHOST_5349, Npcs.GHOST_5350, Npcs.GHOST_5351, Npcs.GHOST_5352, Npcs.GHOST_5345) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.GHOST_DEATH)
}

ghosts.forEach {
    set_combat_def(it) {
        // SPELER-20261217-3: aggressive in OSRS (osrsbox monsters-complete / OSRS Wiki infobox "Aggressive: Yes").
        // The Talk-to ghosts (6094-6098) are not hunting ghosts.
        if (it !in intArrayOf(Npcs.GHOST_6094, Npcs.GHOST_6095, Npcs.GHOST_6096, Npcs.GHOST_6097, Npcs.GHOST_6098)) {
            aggro {
                radius = 4
            }
        }
        configs {
            attackSpeed = 4
            respawnDelay = 40
            attackStyle = StyleType.CRUSH
        }
        stats {
            hitpoints = 250
            attack = 13
            strength = 13
            defence = 18
        }
        bonuses {
            defenceStab = 5
            defenceSlash = 5
            defenceCrush = 5
            defenceMagic = -5
            defenceRanged = 5
        }
        anims {
            if (it == Npcs.GHOST) {
                attack = Anims.GHOST_ATTACK_2
                death = Anims.GHOST_DEATH_2
                block = Anims.GHOST_BLOCK_2
            } else {
                attack = Anims.GHOST_ATTACK
                death = Anims.GHOST_DEATH
                block = Anims.GHOST_BLOCK
            }
        }
        slayer {
            assignment = SlayerAssignment.GHOST
            level = 1
            experience = 25.0
        }
    }
}
