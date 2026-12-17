package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.plugins.content.drops.DropTableFactory

val ids = intArrayOf(Npcs.TZHAARXIL, Npcs.TZHAARXIL_2609, Npcs.TZHAARXIL_2606, Npcs.TZHAARXIL_2607, Npcs.TZHAARXIL_2608)

val table = DropTableFactory
val tzhaarXil =
    table.build {
        main {
            // DROPS-OSRS-DIFF-REST2 (17-12-2026): OSRS Wiki TzHaar-Xil (level 133) main table, 2048 slots:
            // obsidian Toktz-xil-ul 10-29 4, -ak 3, -ek 3, cape 6 (/2048); uncut gems 16/8/4/1 (/512); nothing 195/512 (Mod Ash);
            // tokkul 1-32 = rest (1136/2048 = 71/128; Wiki says ~72/128, its sum is 16/2048 over).
            // Was a 667 table (tokkul 100-1500, potions, lobster, onyx tips, 15k tokkul roll) + separate obsidian roll.
            total(2048)

            obj(Items.TOKTZXILUL, quantityRange = 10..29, slots = 4)
            obj(Items.TOKTZXILAK, slots = 3)
            obj(Items.TOKTZXILEK, slots = 3)
            obj(Items.OBSIDIAN_CAPE, slots = 6)

            obj(Items.UNCUT_SAPPHIRE, slots = 64)
            obj(Items.UNCUT_EMERALD, slots = 32)
            obj(Items.UNCUT_RUBY, slots = 16)
            obj(Items.UNCUT_DIAMOND, slots = 4)

            obj(Items.TOKKUL, quantityRange = 1..32, slots = 1136)

            nothing(slots = 780)
        }
        table("Charms") {
            total(1000)
            obj(Items.OBSIDIAN_CHARM, quantity = 2, slots = 720)
            nothing(slots = 280)
        }
    }

table.register(tzhaarXil, *ids)

on_npc_pre_death(Npcs.TZHAARXIL, Npcs.TZHAARXIL_2609, Npcs.TZHAARXIL_2607, Npcs.TZHAARXIL_2608) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.TZHAAR_XIL_DEATH)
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
            hitpoints = 1200
            attack = 140
            strength = 100
            defence = 100
            magic = 40
            ranged = 120
        }
        anims {
            attack = Anims.TZHAAR_KET_ATTACK
            death = Anims.TZHAAR_MEJ_DEATH
            block = Anims.TZHAAR_HUR_BLOCK
        }
    }
}
