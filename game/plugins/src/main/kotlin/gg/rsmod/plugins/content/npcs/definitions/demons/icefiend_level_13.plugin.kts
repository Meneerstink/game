package gg.rsmod.plugins.content.npcs.definitions.demons

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems

val ids = intArrayOf(Npcs.ICEFIEND_7715)

val table = DropTableFactory
val icefiendDrops =
    table.build {
        main {
            // DROPS-OSRS-DIFF-REST2: OSRS Wiki 'Icefiend' (?action=raw, 17-12-2026), 128 slots, sum = 128; the same table the
            // bulk data already gives Icefiend 3406/7714. Was the RS3 table (runescape.wiki oldid 4567016): guaranteed Impious
            // ashes, water talisman, bronze/iron tools and armour, silver ore/bar, food, staves, chaos/death runes. OSRS has no
            // always-drop for icefiends. Tertiary (looting bag in the Wilderness, ecumenical key, easy clue) are separate systems.
            total(128)
            // Runes 5/128
            obj(Items.AIR_RUNE, quantityRange = 1..5, slots = 1)
            obj(Items.WATER_RUNE, quantityRange = 1..5, slots = 4)
            // Other 8/128
            obj(Items.COINS_995, quantityRange = 1..30, slots = 4)
            obj(Items.COINS_995, quantityRange = 1..20, slots = 4)
            // Gem drop table 3/128 (holds the chaos/nature talisman and the mega-rare table)
            table(Gems.gemTable, slots = 3)
            nothing(112)
        }
    }

table.register(icefiendDrops, *ids)

on_npc_pre_death(*ids) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.ICEFIEND_DEATH)
}

on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 15
            attackStyle = StyleType.MAGIC_MELEE
        }
        stats {
            hitpoints = 150
            attack = 10
            strength = 10
            defence = 12
        }
        bonuses {
            defenceStab = 0
            defenceSlash = 0
            defenceCrush = 0
            defenceMagic = 0
            defenceRanged = 0
        }
        anims {
            attack = Anims.FIEND_ATTACK
            block = Anims.ICEFIEND_BLOCK
            death = Anims.ICEFIEND_DEATH
        }
        slayer {
            assignment = SlayerAssignment.ICEFIEND
            level = 1
            experience = 7.0
        }
    }
}
