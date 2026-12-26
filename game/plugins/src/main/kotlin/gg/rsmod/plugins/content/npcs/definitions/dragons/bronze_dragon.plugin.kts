package gg.rsmod.plugins.content.npcs.definitions.dragons

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Rare

/** Bronze dragon - already spawned (see areas/spawns/spawns_12630) but had no combat def. */
val BRONZE_DRAGON = Npcs.BRONZE_DRAGON
val table = DropTableFactory

val drops =
    table.build {
        guaranteed {
            obj(Items.DRAGON_BONES)
            obj(Items.BRONZE_BAR, quantity = 5)
        }

        main {
            // OSRS Wiki Bronze_dragon#Standard (dropsline 2026-12-16): 123/128 own rolls + gem table 4/128 + rare drop table 1/128
            // (runite bar 1/3,276.8 = 1/128 x 40/1024; uncut sapphire 1/123.19 = gem 4/128 + via rare table).
            total(128)
            // Weapons and armour
            obj(Items.ADAMANT_DART_P, quantity = 16, slots = 7)
            obj(Items.MITHRIL_2H_SWORD, slots = 4)
            obj(Items.MITHRIL_HATCHET, slots = 3)
            obj(Items.MITHRIL_BATTLEAXE, slots = 3)
            obj(Items.RUNE_KNIFE, quantity = 2, slots = 3)
            obj(Items.MITHRIL_KITESHIELD, slots = 1)
            obj(Items.ADAMANT_PLATEBODY, slots = 1)
            obj(Items.RUNE_LONGSWORD, slots = 1)
            // Runes and ammunition
            obj(Items.ADAMANT_JAVELIN, quantity = 30, slots = 20)
            obj(Items.FIRE_RUNE, quantity = 50, slots = 8)
            obj(Items.MITHRIL_BOLTS, quantityRange = 2..12, slots = 6)
            obj(Items.LAW_RUNE, quantity = 10, slots = 5)
            obj(Items.BLOOD_RUNE, quantity = 15, slots = 3)
            obj(Items.DEATH_RUNE, quantity = 25, slots = 1)
            // Other
            obj(Items.COINS_995, quantity = 196, slots = 40)
            obj(Items.COINS_995, quantity = 330, slots = 10)
            obj(Items.COINS_995, quantity = 690, slots = 1)
            obj(Items.ADAMANT_BAR, slots = 3)
            obj(Items.SWORDFISH, quantity = 2, slots = 2)
            obj(Items.SWORDFISH, slots = 1)

            table(Gems.gemTable, slots = 4)
            table(Rare.rareTable, slots = 1)
        }

        table("Tertiary") {
            // OSRS: Dragon platelegs + Dragon plateskirt 1/2,048 each (metal dragons). Clue scroll (hard) 1/128 = ClueNpcSources
            // (data/cfg/clue/npc-sources.json). Brimstone key = only on a Konar task (no Konar here).
            total(2048)
            obj(Items.DRAGON_PLATELEGS, slots = 1)
            obj(Items.DRAGON_PLATESKIRT, slots = 1)
            nothing(2046)
        }
    }

table.register(drops, BRONZE_DRAGON)

on_npc_death(BRONZE_DRAGON) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

set_combat_def(npc = BRONZE_DRAGON) {
    configs {
        attackSpeed = 4
        attackStyle = StyleType.STAB
        respawnDelay = 30
    }
    stats {
        hitpoints = 1220 // AUDIT-2612: OSRS Wiki "Bronze dragon": it had 6 hitpoints and level 25 stats
        attack = 112
        strength = 112
        defence = 112
        magic = 100
        ranged = 1
    }
    bonuses {
        defenceStab = 0
        defenceSlash = 70
        defenceCrush = 70
        defenceMagic = 30
        defenceRanged = 90
    }
    anims {
        // metal dragon melee 13158. Matrix 718 NPCCombatDefinitions / combat script ids; each id verified present in the 667 cache AnimDefs.
        attack = 13158
        block = 13163
        death = 13159
    }
    aggro {
        radius = 3
    }
}
