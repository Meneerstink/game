package gg.rsmod.plugins.content.npcs.definitions.godwars

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Rare

/**
 * Nex, behind the Ancient Prison's Frozen Door. The fight itself (phases, minions, arena entry)
 * lives in areas/godwars/nex; this file holds her definition, drops and the minion definitions.
 * Nex's hitpoints follow OSRS. The combat DSL divides its input by ten.
 */
val NEX = Npcs.NEX
val NexMinionIds = intArrayOf(Npcs.FUMUS, Npcs.UMBRA, Npcs.CRUOR, Npcs.GLACIES)
val table = DropTableFactory

val drops =
    table.build {
        guaranteed {
            obj(Items.COINS_995, quantityRange = 5000..25000)
        }

        main {
            // 2011 Nex drop table (RS wiki, Jan 2011 release): unique Torva/Zaryte at 1/384 per piece
            // (Darkan data/npcs/drops/nex.json: each unique its own 1/384 roll), ancient ceremonial robes,
            // and a supplies table otherwise.
            // Owner 2026-10-06: "remove pernix and virtus completely from our rsps" - their six 10-slot rows
            // are gone. total(3840) stays the roll denominator, so every remaining row keeps its exact rate
            // and the freed 60 slots are part of the declared-but-unfilled "nothing" tail.
            total(3840)
            obj(Items.TORVA_FULL_HELM, slots = 10)
            obj(Items.TORVA_PLATEBODY, slots = 10)
            obj(Items.TORVA_PLATELEGS, slots = 10)
            // OSRS-ONTBREKEND-2012/14a (owner 20-12: OSRS Virtus 'bij nex wordt gedropt'): OSRS has Virtus only from the DT2 bosses,
            // which this server lacks; each piece drops here at the Torva rate (10 / 3,840 = 1/384), taken from the "nothing" tail.
            obj(gg.rsmod.plugins.content.items.osrs.VirtusRobes.MASK, slots = 10)
            obj(gg.rsmod.plugins.content.items.osrs.VirtusRobes.ROBE_TOP, slots = 10)
            obj(gg.rsmod.plugins.content.items.osrs.VirtusRobes.ROBE_BOTTOM, slots = 10)
            // Owner 2026-10-24 (N293): the Zaryte bow is gone from the game - no drop, no Drop Viewer line, no log slot.
            // Its 10 slots joined the unfilled tail, so every other row keeps its rate.
            // Owner 2026-10-24 (N269): the Zaryte crossbow drops whole, at the OSRS Nihil horn's 1/258 (15 / 3,840 = 1/256),
            // taken from the "nothing" tail so every other row keeps its rate.
            obj(Items.ZARYTE_CROSSBOW, slots = 15)
            obj(Items.ANCIENT_CEREMONIAL_MASK, slots = 40)
            obj(Items.ANCIENT_CEREMONIAL_TOP, slots = 40)
            obj(Items.ANCIENT_CEREMONIAL_LEGS, slots = 40)
            obj(Items.ANCIENT_CEREMONIAL_GLOVES, slots = 40)
            obj(Items.ANCIENT_CEREMONIAL_BOOTS, slots = 40)
            obj(Items.ONYX_BOLTS_E, quantityRange = 100..150, slots = 300)
            obj(Items.SOUL_RUNE, quantityRange = 150..200, slots = 300)
            obj(Items.BLOOD_RUNE, quantityRange = 100..200, slots = 300)
            obj(Items.DEATH_RUNE, quantityRange = 150..250, slots = 300)
            obj(Items.MAGIC_LOGS, quantityRange = 50..100, slots = 250)
            obj(Items.RUNITE_ORE, quantityRange = 10..20, slots = 250)
            obj(Items.SHARK, quantityRange = 10..20, slots = 300)
            obj(Items.GRIMY_TORSTOL, quantityRange = 5..10, slots = 250)
            obj(Items.MAGIC_SEED, quantityRange = 1..3, slots = 150)
            obj(Items.CRYSTAL_KEY, quantityRange = 1..2, slots = 150)
            obj(Items.AIR_BATTLESTAFF, quantityRange = 5..10, slots = 100)
            obj(Items.WATER_BATTLESTAFF, quantityRange = 5..10, slots = 100)
            table(Rare.rareTable, slots = 200)
            // AANVUL-GWD-NEX-MA-1512/10: Ecumenical key shards 6..39 (Zenyte NexDropTable.kt:142; OSRS Wiki Nex: 'Common', no exact
            // rate - OpenRune _unknown_drop_rates.txt:281). Weight 300 = this table's other common supply rows, taken from the
            // "nothing" tail so every other row keeps its rate. 50 shards combine into one key (EcumenicalKey).
            obj(gg.rsmod.plugins.content.areas.godwars.EcumenicalKey.SHARD, quantityRange = 6..39, slots = 300)
            nothing(155)
        }
    }

table.register(drops, NEX)

on_npc_death(NEX) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

set_combat_def(npc = NEX) {
    configs {
        // AANVUL-GWD-NEX-MA-1512/11 (eigenaar 18-12 'OSRS-waarden'): OSRS Wiki dps-calc monsters.json Nex 11278 speed 4.
        attackSpeed = 4
        attackStyle = StyleType.MAGIC
        respawnDelay = 200
    }
    // C4: Darkan data/npcs/combatdefs/uncategorized/nex.json combatLevels (ATTACK 315, STRENGTH 260, DEFENSE 260, MAGE 350,
    // RANGE 350).
    stats {
        hitpoints = NexEncounter.MAX_LIFEPOINTS * 10
        attack = 315
        // AANVUL-GWD-NEX-MA-1512/11: OSRS str 200 and magic 230 (dps-calc monsters.json Nex 11278); attack/defence/ranged equal.
        strength = 200
        defence = 260
        magic = 230
        ranged = 350
    }
    // NEX-BONUSSEN-OSRS-1812: OSRS dps-calc monsters.json Nex 11278 (weirdgloop/osrs-dps-calc cdn/json/monsters.json).
    // Ranged defence: OSRS light/standard 190, heavy 150; one ranged slot here, so the standard 190.
    bonuses {
        attackBonus = 200
        strengthBonus = 20
        attackMagic = 100
        magicDamageBonus = 22
        attackRanged = 150
        rangedStrengthBonus = 5
        defenceStab = 40
        defenceSlash = 140
        defenceCrush = 35
        defenceMagic = 300
        defenceRanged = 190
    }
    anims {
        // Matrix 718 NPCCombatDefinitions / combat script ids; each id verified present in the 667 cache AnimDefs.
        attack = 6354
        block = 6983
        death = 6951
    }
    aggro {
        radius = 15
    }
}


/**
 * Fumus, Umbra, Cruor and Glacies. Lifepoints/stats from the Matrix 718 definitions (Novite donor);
 * the minions share Nex's model rig and therefore her animation set.
 */
NexMinionIds.forEach { id ->
    set_combat_def(npc = id) {
        configs {
            attackSpeed = 5
            attackStyle = StyleType.MAGIC
            respawnDelay = 150
        }
        stats {
            hitpoints = 6000
            attack = 147
            strength = 155
            defence = 147
            magic = 147
            ranged = 1
        }
        bonuses {
            defenceStab = 60
            defenceSlash = 60
            defenceCrush = 60
            defenceMagic = 60
            defenceRanged = 60
        }
        anims {
            attack = 6986
            block = 6983
            death = 6951
        }
        aggro {
            radius = 0
        }
    }
}
