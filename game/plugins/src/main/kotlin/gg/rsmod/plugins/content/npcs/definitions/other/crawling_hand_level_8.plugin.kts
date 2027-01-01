package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.mechanics.store.UsefulItems

val ids =
    intArrayOf(
        Npcs.CRAWLING_HAND,
        Npcs.CRAWLING_HAND_1649,
        Npcs.CRAWLING_HAND_1650,
        Npcs.CRAWLING_HAND_1651,
        Npcs.CRAWLING_HAND_1652,
        Npcs.CRAWLING_HAND_1653,
        Npcs.CRAWLING_HAND_1654,
        Npcs.CRAWLING_HAND_1655,
        Npcs.CRAWLING_HAND_1656,
        Npcs.CRAWLING_HAND_1657,
    )
val table = DropTableFactory
val crawlinghand =
    table.build {

        // DROPS-OSRS-DIFF-REST2: OSRS Wiki 'Crawling Hand' (?action=raw, 17-12-2026), 128 slots, sum = 128. Was the 667 table (total 512):
        // grey gloves, mystic gloves (light), ruby ring, 5/312 coins, ashes, hand bone, starved ancient effigy, the full rare table and
        // the STUFFED crawling hand 7982 instead of the item 7975. Energy potion(4) was missing. Crawling hand (item) 1/500 = tertiary.
        guaranteed {
            obj(Items.BONES)
        }
        main {
            total(total = 128)

            // GLOVES (2912 red, 2922 yellow, 2932 teal, 2942 purple)
            obj(Items.LEATHER_GLOVES, quantity = 1, slots = 21)
            obj(Items.GLOVES_2942, quantity = 1, slots = 2)
            obj(Items.GLOVES_2922, quantity = 1, slots = 2)
            obj(Items.GLOVES_2912, quantity = 1, slots = 2)
            obj(Items.GLOVES_2932, quantity = 1, slots = 2)

            // JEWELLERY
            obj(Items.GOLD_RING, quantity = 1, slots = 3)
            obj(Items.SAPPHIRE_RING, quantity = 1, slots = 2)
            obj(Items.EMERALD_RING, quantity = 1, slots = 2)

            // OTHER
            nothing(slots = 53)
            obj(Items.COINS_995, quantity = 8, slots = 24)
            obj(Items.ENERGY_POTION_4, quantity = 1, slots = 13)

            // Gem drop table 2/128 (talismans + mega-rare table)
            table(Gems.gemTable, slots = 2)
        }
        table("Creeping hand") {
            // HANDIG-0101 (owner 2027-01-01): this monster's own little pet, a proposed 1 in 2,000.
            total(100_000)
            obj(Items.CREEPING_HAND, slots = UsefulItems.SLAYER_PET_SLOTS)
            nothing(slots = 100_000 - UsefulItems.SLAYER_PET_SLOTS)
        }
        table("Crawling hand (item)") {
            total(500)
            obj(Items.CRAWLING_HAND_7975, quantity = 1, slots = 1)
            nothing(slots = 499)
        }
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 96)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 6)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 6)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 2)
            nothing(slots = 890)
        }
    }

table.register(crawlinghand, *ids)

on_npc_pre_death(Npcs.CRAWLING_HAND_1649, Npcs.CRAWLING_HAND_1651, Npcs.CRAWLING_HAND_1652, Npcs.CRAWLING_HAND_1654, Npcs.CRAWLING_HAND_1656, Npcs.CRAWLING_HAND_1657) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.HAND_DEATH)
}

on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 15
            attackStyle = StyleType.CRUSH
        }
        stats {
            // OSRS Wiki "Crawling Hand": level 11 (455) and level 12 (453, 454, 456, 457) are stronger than level 8.
            val extra = if (it == Npcs.CRAWLING_HAND_1655) 2 else if (it >= Npcs.CRAWLING_HAND_1653) 3 else 0
            hitpoints = 160 + extra * 10
            attack = 8 + extra
            strength = 4 + extra
            defence = 4 + extra
            magic = 1
            ranged = 1
        }
        anims {
            attack = Anims.CRAWLING_HAND_ATTACK
            block = Anims.CRAWLING_HAND_DEATH
            death = Anims.CRAWLING_HAND_BLOCK
        }
        slayer {
            assignment = SlayerAssignment.CRAWLING_HAND
            level = 5
            experience = 12.0
        }
    }
}
