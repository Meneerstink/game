package gg.rsmod.plugins.content.npcs.definitions.undeads

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Herbs
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Seeds

val ids =
    intArrayOf(
        Npcs.ABERRANT_SPECTRE,
        Npcs.ABERRANT_SPECTRE_1605,
        Npcs.ABERRANT_SPECTRE_1607,
        Npcs.ABERRANT_SPECTRE_7801,
        Npcs.ABERRANT_SPECTRE_7802,
        Npcs.ABERRANT_SPECTRE_7803,
        Npcs.ABERRANT_SPECTRE_7804,
    )

val table = DropTableFactory

val aberrantSpectre =
    table.build {
        main {
            // DROPS-OSRS-DIFF-1612: OSRS Wiki 'Aberrant spectre' (dropsline 2026-12-16), x/128 times 4. Was 4x too often on the weapons,
            // coins and robe, herbs 58/128 instead of 78/128 and the full rare table (Dragon spear 1/9224) instead of the gem table (5/128).
            total(512)
            // WEAPONS AND ARMOUR
            obj(Items.STEEL_HATCHET, slots = 12) // 3/128
            obj(Items.MITHRIL_KITESHIELD, slots = 4) // 1/128
            obj(Items.LAVA_BATTLESTAFF, slots = 4) // 1/128
            obj(Items.ADAMANT_PLATELEGS, slots = 4) // 1/128
            obj(Items.RUNE_FULL_HELM, slots = 4) // 1/128
            obj(Items.MYSTIC_ROBE_BOTTOM_4103, slots = 1) // 1/512
            // COINS
            obj(Items.COINS_995, quantity = 460, slots = 4) // 460, 1/128
            // OTHER (effigy + court summons: 667 extras, kept)
            nothing(slots = 4) // was Starved ancient effigy (667, geen OSRS): weg, eigenaar 20-12 SPELER-20261219-9
            obj(Items.CLUE_SCROLL_HARD, slots = 4) // 1/128
            obj(Items.COURT_SUMMONS, slots = 4)
            // SEEDS 19/128
            table(Seeds.uncommonSeedTable, slots = 76)
            // HERBS 78/128, 1-3 unnoted
            table(Herbs.minorMultipleHerbTable, slots = 312)
            // GEM TABLE 5/128 (holds the mega-rare table)
            table(Gems.gemTable, slots = 20)
            // NOTHING
            nothing(slots = 59)
        }
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 120)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 60)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 40)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 50)
            nothing(slots = 730)
        }
    }

table.register(aberrantSpectre, *ids)

on_npc_pre_death(Npcs.ABERRANT_SPECTRE_1605, Npcs.ABERRANT_SPECTRE_1607, Npcs.ABERRANT_SPECTRE_7802, Npcs.ABERRANT_SPECTRE_7803, Npcs.ABERRANT_SPECTRE_7804) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.SPECTRE_DEATH)
}

on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    on_npc_spawn(it) {
        npc.animate(Anims.ABERRANT_SPECTRE_SPAWN)
    }
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 15
        }
        stats {
            hitpoints = 900
            attack = 1
            strength = 1
            defence = 90
            magic = 105
            ranged = 1
        }
        bonuses {
            defenceStab = 20
            defenceSlash = 20
            defenceCrush = 20
            defenceMagic = 0
            defenceRanged = 15
        }
        anims {
            attack = Anims.ABERRANT_SPECTRE_ATTACK
            death = Anims.ABERRANT_SPECTRE_DEATH
            block = Anims.ABERRANT_SPECTRE_BLOCK
        }
        aggro {
            radius = 6
            aggroMinutes = 10
        }
        slayer {
            assignment = SlayerAssignment.ABERRANT_SPECTRE
            level = 60
            experience = 90.0
        }
    }
}
