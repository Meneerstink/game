package gg.rsmod.plugins.content.npcs.definitions.godwars

import gg.rsmod.game.model.combat.StyleType

/** K'ril Tsutsaroth, leader of the Zamorak faction. Drops: godwars_drops.plugin.kts ([GodWarsGeneralDrops], RCV-011). */
val KRIL = Npcs.KRIL_TSUTSAROTH

set_combat_def(npc = KRIL) {
    configs {
        attackSpeed = 6 // OSRS Wiki: 6 ticks
        attackStyle = StyleType.SLASH
        // Owner decision 2026-09-13: Void zamorak.npcs.toml respawn_delay 150 (Novite 60 not used).
        respawnDelay = 150
    }
    stats {
                // OSRS Wiki / 2007-era values (unchanged through 2011): 255 hp, att 340, str 300, def 270, mag 200, rng 1
        hitpoints = 2550
        attack = 340
        strength = 300
        defence = 270
        magic = 200
        ranged = 1
    }
    bonuses {
                // OSRS Wiki / 2007-era values (unchanged through 2011): stab/slash/crush 80, magic 130, ranged 80; attack 160
        defenceStab = 80
        defenceSlash = 80
        defenceCrush = 80
        defenceMagic = 130
        defenceRanged = 80
        attackBonus = 160
    }
    anims {
        // melee 14962, special 14963, block 14965. Death 14961 = his 667 death (Matrix-4 CustomNPCs.java:84-93 maps 14961 -> OSRS 6949 GODWARS_ZAMORAK_DEATH, 14965 -> 6947 DEFEND, 14963 -> 6948 ATTACK, 14384 -> 6950 MAGIC); same skeleton 2973 as his attacks. 14964 (718 defs) is absent from the 667 cache, 6949 itself is on the old skeleton 1590. Matrix 718 NPCCombatDefinitions / combat script ids; each id verified present in the 667 cache AnimDefs.
        attack = 14962
        block = 14965
        death = 14961
    }
    aggro {
        radius = 15
    }
}
