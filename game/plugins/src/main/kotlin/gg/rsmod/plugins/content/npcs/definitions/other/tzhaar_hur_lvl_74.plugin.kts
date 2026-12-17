package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.plugins.content.drops.DropTableFactory

val ids =
    intArrayOf(
        Npcs.TZHAARHUR, Npcs.TZHAARHUR_2601, Npcs.TZHAARHUR_2602, Npcs.TZHAARHUR_2603,
        Npcs.TZHAARHUR_7767, Npcs.TZHAARHUR_7768, Npcs.TZHAARHUR_7769,
    )

val table = DropTableFactory
val tzhaarHur =
    table.build {
        main {
            // DROPS-OSRS-DIFF-REST2 (17-12-2026): OSRS Wiki TzHaar-Hur main table (2048 = tokkul 64/128, 5 tools 8/128 each,
            // uncut gems x/2048, nothing 355/2048); was a 667 table with ores, bars, crafting materials, potions and the rare table
            total(2048)

            obj(Items.TOKKUL, quantityRange = 1..16, slots = 1024)

            obj(Items.CHISEL, slots = 128)
            obj(Items.HAMMER, slots = 128)
            obj(Items.JUG, slots = 128)
            obj(Items.KNIFE, slots = 128)
            obj(Items.EMPTY_POT, slots = 128)

            obj(Items.UNCUT_SAPPHIRE, slots = 16)
            obj(Items.UNCUT_EMERALD, slots = 8)
            obj(Items.UNCUT_RUBY, slots = 4)
            obj(Items.UNCUT_DIAMOND, slots = 1)

            nothing(slots = 355)
        }
        table("Charms") {
            total(1000)
            obj(Items.OBSIDIAN_CHARM, quantity = 1, slots = 360)
            obj(Items.OBSIDIAN_CHARM, quantity = 2, slots = 360)
            nothing(slots = 280)
        }
    }

table.register(tzhaarHur, *ids)

on_npc_pre_death(Npcs.TZHAARHUR, Npcs.TZHAARHUR_2601, Npcs.TZHAARHUR_2602, Npcs.TZHAARHUR_2603) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.TZHAAR_HUR_DEATH)
}

on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 5
            respawnDelay = 50
        }
        stats {
            hitpoints = 800
            attack = 60
            strength = 60
            defence = 60
            magic = 80
        }
        anims {
            attack = Anims.TZHAAR_HUR_ATTACK
            death = Anims.TZHAAR_HUR_DEATH
            block = Anims.TZHAAR_HUR_BLOCK
        }
    }
}
