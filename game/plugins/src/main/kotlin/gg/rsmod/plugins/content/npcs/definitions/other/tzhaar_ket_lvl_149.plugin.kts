package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.TZHAARKET_2616, Npcs.TZHAARKET, Npcs.TZHAARKET_2614, Npcs.TZHAARKET_2615)

val table = DropTableFactory
val tzhaarKet =
    table.build {
        main {
            // DROPS-OSRS-DIFF-REST2 (17-12-2026): OSRS Wiki TzHaar-Ket (level 149) main table, 512 slots:
            // 3 obsidian weapons/cape 1/512 each, uncut gems 16/8/4/1, tokkul 1-64 160/512, nothing 320/512 (=1280/2048).
            // Was a 667 table (tokkul 100-2000, potions, lobster, chilli potato, battlestaff, essence, onyx tips) + separate obsidian roll.
            total(512)

            obj(Items.TZHAARKETOM, slots = 1)
            obj(Items.TOKTZKETXIL, slots = 1)
            obj(Items.OBSIDIAN_CAPE, slots = 1)

            obj(Items.UNCUT_SAPPHIRE, slots = 16)
            obj(Items.UNCUT_EMERALD, slots = 8)
            obj(Items.UNCUT_RUBY, slots = 4)
            obj(Items.UNCUT_DIAMOND, slots = 1)

            obj(Items.TOKKUL, quantityRange = 1..64, slots = 160)

            nothing(slots = 320)
        }
        table("Charms") {
            total(1000)
            obj(Items.OBSIDIAN_CHARM, quantity = 2, slots = 720)
            nothing(slots = 280)
        }
    }

table.register(tzhaarKet, *ids)

on_npc_pre_death(Npcs.TZHAARKET_2616, Npcs.TZHAARKET_2614, Npcs.TZHAARKET_2615) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.TZHAAR_KET_DEATH)
}

on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 50
        }
        stats {
            hitpoints = 1400
            attack = 120
            strength = 140
            defence = 120
            magic = 40
            ranged = 1
        }
        anims {
            attack = Anims.TZHAAR_KET_ATTACK
            death = Anims.TZHAAR_HUR_DEATH
            block = Anims.TZHAAR_HUR_BLOCK
        }
    }
}
