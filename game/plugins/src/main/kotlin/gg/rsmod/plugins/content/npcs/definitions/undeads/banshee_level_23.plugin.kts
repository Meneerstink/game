package gg.rsmod.plugins.content.npcs.definitions.undeads

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Herbs

val banshee = Npcs.BANSHEE

val table = DropTableFactory
val bansheeTable =
    table.build {

        // DROPS-OSRS-DIFF-REST2: OSRS Wiki 'Banshee' (?action=raw, 17-12-2026), 128 slots, sum = 128. Was the 667 table (total 1148):
        // guaranteed bones (OSRS: none), adamant kiteshield, mystic gloves (blue), starved ancient effigy, the full rare table and
        // herbs 272/1148. Pre-roll: mystic gloves (dark) 1/512. Easy clue 1/128 = tertiary.
        main {
            total(128)
            // Weapons and armour 5/128
            obj(Items.IRON_MACE, quantity = 1, slots = 2)
            obj(Items.IRON_DAGGER, quantity = 1, slots = 2)
            obj(Items.IRON_KITESHIELD, quantity = 1, slots = 1)
            // Runes 10/128
            obj(Items.AIR_RUNE, quantity = 3, slots = 3)
            obj(Items.COSMIC_RUNE, quantity = 2, slots = 3)
            obj(Items.CHAOS_RUNE, quantity = 3, slots = 2)
            obj(Items.FIRE_RUNE, quantity = 7, slots = 1)
            obj(Items.CHAOS_RUNE, quantity = 7, slots = 1)
            // Herbs 33/128
            table(Herbs.minorHerbTable, slots = 33)
            // Coins 16/128
            obj(Items.COINS_995, quantity = 26, slots = 8)
            obj(Items.COINS_995, quantity = 35, slots = 8)
            // Other 62/128
            obj(Items.PURE_ESSENCE_NOTED, quantity = 13, slots = 21)
            obj(Items.ENERGY_POTION_4_NOTED, quantity = 2, slots = 21)
            obj(Items.ENERGY_POTION_2, quantity = 1, slots = 10)
            obj(Items.FISHING_BAIT, quantity = 7, slots = 5)
            nothing(slots = 3)
            obj(Items.IRON_ORE, quantity = 1, slots = 1)
            obj(Items.EYE_OF_NEWT, quantity = 1, slots = 1)
            // Gem drop table 2/128 (talismans + mega-rare table)
            table(Gems.gemTable, slots = 2)
        }
        table("Mystic gloves (dark)") {
            total(512)
            obj(Items.MYSTIC_GLOVES_4105, quantity = 1, slots = 1)
            nothing(slots = 511)
        }
        table("Easy clue") {
            total(128)
            obj(Items.CLUE_SCROLL_EASY, quantity = 1, slots = 1)
            nothing(slots = 127)
        }
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 3)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 7)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 1)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 1)
            nothing(slots = 898)
        }
    }

table.register(bansheeTable, banshee)


on_npc_death(banshee) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

set_combat_def(banshee) {
    // SPELER-20261217-3: aggressive in OSRS (osrsbox monsters-complete / OSRS Wiki infobox "Aggressive: Yes").
    aggro {
        radius = 4
    }
    configs {
        attackSpeed = 6
        respawnDelay = 15
        attackStyle = StyleType.CRUSH
    }
    stats {
        hitpoints = 220
        attack = 22
        strength = 15
        defence = 22
    }
    bonuses {
        defenceStab = 5
        defenceSlash = 5
        defenceCrush = 5
        defenceMagic = 0
        defenceRanged = 5
    }
    anims {
        attack = Anims.BANSHEE_ATTACK
        death = Anims.BANSHEE_DEATH
        block = Anims.BANSHEE_BLOCK
    }
    slayer {
        assignment = SlayerAssignment.BANSHEE
        level = 15
        experience = 22.0
    }
}
