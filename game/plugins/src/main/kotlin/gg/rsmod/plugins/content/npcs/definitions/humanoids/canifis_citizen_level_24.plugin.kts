package gg.rsmod.plugins.content.npcs.definitions.humanoids

import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Herbs

val ids =
    intArrayOf(
        Npcs.EDUARD,
        Npcs.LEV,
        Npcs.YURI,
        Npcs.BORIS,
        Npcs.GEORGY,
        Npcs.JOSEPH,
        Npcs.NIKOLAI,
        Npcs.IMRE,
        Npcs.VERA,
        Npcs.MILLA,
        Npcs.SOFIYA,
        Npcs.IRINA,
        Npcs.SVETLANA,
        Npcs.ZOJA,
        Npcs.YADVIGA,
        Npcs.NIKITA,
        Npcs.LILIYA,
        Npcs.ALEXIS,
        Npcs.KSENIA,
        Npcs.GALINA,
    )

val table = DropTableFactory
val citizen =
    table.build {
        guaranteed {
            obj(Items.WOLF_BONES)
        }

        main {
            // DROPS-OSRS-DIFF-REST2 (17-12-2026): OSRS Wiki Werewolf / Canifis citizen (level 24) main table, 512 slots.
            // Was a 667 table (jug of wine, steel/mithril scimitar, steel full helm, mithril sq shield, rune med helm, raw meat x5).
            // Herb table 2/512 (guam 1/1024) and gem table 1/512 (uncut sapphire 1/2048) = Wiki; 1 slot over = nothing.
            total(512)
            // Weapons
            obj(Items.STEEL_HATCHET, slots = 10)
            obj(Items.STEEL_ARROW, quantity = 50, slots = 10)
            obj(Items.STEEL_ARROW_P, quantity = 5, slots = 10)
            // Herbs
            table(Herbs.minorHerbTable, slots = 2)
            obj(Items.EYE_OF_NEWT, slots = 2)
            obj(Items.SNAPE_GRASS, slots = 2)
            obj(Items.JANGERBERRIES, slots = 2)
            obj(Items.WHITE_BERRIES, slots = 2)
            obj(Items.LIMPWURT_ROOT, slots = 2)
            obj(Items.WINE_OF_ZAMORAK, slots = 2)
            // Ores and bars
            obj(Items.IRON_ORE, quantity = 5, slots = 10)
            obj(Items.COAL, quantity = 2, slots = 10)
            obj(Items.STEEL_BAR, quantity = 2, slots = 10)
            // Food
            obj(Items.RAW_CHICKEN, quantity = 2, slots = 10)
            obj(Items.RAW_BEEF, quantity = 2, slots = 10)
            obj(Items.RAW_BEAR_MEAT, quantity = 2, slots = 10)
            obj(Items.VIAL_OF_WATER, quantity = 2, slots = 50)
            // Coins
            obj(Items.COINS_995, quantity = 6, slots = 20)
            obj(Items.COINS_995, quantity = 15, slots = 5)
            obj(Items.COINS_995, quantity = 16, slots = 5)
            obj(Items.COINS_995, quantity = 20, slots = 10)
            obj(Items.COINS_995, quantity = 38, slots = 5)
            obj(Items.COINS_995, quantity = 50, slots = 5)
            obj(Items.COINS_995, quantity = 96, slots = 5)
            obj(Items.COINS_995, quantity = 120, slots = 5)
            // Other
            obj(Items.BUCKET, quantity = 2, slots = 25)
            obj(Items.TINDERBOX_590, quantity = 2, slots = 20)
            obj(Items.VIAL, quantity = 2, slots = 50)
            obj(Items.FUR, slots = 100)
            obj(Items.GREY_WOLF_FUR, slots = 100)
            obj(Items.BLAMISH_OIL, slots = 1)
            table(Gems.gemTable, slots = 1)
            nothing(1)
        }
        table("Tertiary") {
            total(128)
            obj(Items.CLUE_SCROLL_EASY, slots = 1)
            nothing(127)
        }
    }

table.register(citizen, *ids)

on_npc_pre_death(*ids) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.HUMAN_DEATH)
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
            hitpoints = 600
            attack = 10
            strength = 10
            defence = 10
            magic = 1
            ranged = 1
        }
        bonuses {

            defenceStab = -21
            defenceSlash = -21
            defenceCrush = -21
            defenceMagic = -21
            defenceRanged = -21
        }
        anims {
            attack = Anims.ATTACK_PUNCH
            death = Anims.HUMAN_DEATH
            block = Anims.BLOCK_UNARMED
        }
    }
}
