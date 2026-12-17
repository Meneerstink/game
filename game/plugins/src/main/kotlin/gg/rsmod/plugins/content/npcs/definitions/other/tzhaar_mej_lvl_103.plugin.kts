package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.plugins.content.drops.DropTableFactory

val ids =
    intArrayOf(
        Npcs.TZHAARMEJ, Npcs.TZHAARMEJ_2592, Npcs.TZHAARMEJ_2596, Npcs.TZHAARMEJ_2597,
        Npcs.TZHAARMEJ_2594, Npcs.TZHAARMEJ_2595,
    )

val table = DropTableFactory
val tzhaarMej =
    table.build {
        main {
            // DROPS-OSRS-DIFF-REST2 (17-12-2026): OSRS Wiki TzHaar-Mej main table (2048 = runes x/128, gems x/2048, nothing 707/2048);
            // was a 667 table with staves, talisman, law/blood/smoke runes, pure essence and the rare table
            total(2048)

            obj(Items.TOKKUL, quantityRange = 1..21, slots = 992)
            obj(Items.TOKKUL, quantity = 22, slots = 32)

            obj(Items.EARTH_RUNE, quantity = 25, slots = 64)
            obj(Items.FIRE_RUNE, quantity = 25, slots = 64)
            obj(Items.AIR_RUNE, quantity = 25, slots = 64)
            obj(Items.CHAOS_RUNE, quantity = 5, slots = 32)
            obj(Items.NATURE_RUNE, quantity = 2, slots = 32)
            obj(Items.DEATH_RUNE, quantity = 2, slots = 32)

            obj(Items.UNCUT_SAPPHIRE, slots = 16)
            obj(Items.UNCUT_EMERALD, slots = 8)
            obj(Items.UNCUT_RUBY, slots = 4)
            obj(Items.UNCUT_DIAMOND, slots = 1)

            nothing(slots = 707)
        }
        table("Obsidian") {
            total(total = 4096)
            obj(Items.OBSIDIAN_CAPE, slots = 1)
            obj(Items.TOKTZMEJTAL, slots = 1)
            nothing(slots = 4094)
        }
        table("Charms") {
            total(1000)
            obj(Items.OBSIDIAN_CHARM, quantity = 1, slots = 360)
            obj(Items.OBSIDIAN_CHARM, quantity = 2, slots = 360)
            nothing(slots = 280)
        }
    }

table.register(tzhaarMej, *ids)

on_npc_pre_death(Npcs.TZHAARMEJ_2592, Npcs.TZHAARMEJ_2596, Npcs.TZHAARMEJ_2597, Npcs.TZHAARMEJ_2594, Npcs.TZHAARMEJ_2595) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.TZHAAR_MEJ_DEATH)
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
            hitpoints = 1000
            attack = 80
            strength = 80
            defence = 80
            magic = 120
        }
        anims {
            attack = Anims.TZHAAR_MEJ_ATTACK
            death = Anims.TZHAAR_MEJ_DEATH
            block = Anims.TZHAAR_HUR_BLOCK
        }
    }
}
