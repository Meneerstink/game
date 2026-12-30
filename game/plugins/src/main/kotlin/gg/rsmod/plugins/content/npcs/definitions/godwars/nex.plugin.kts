package gg.rsmod.plugins.content.npcs.definitions.godwars

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter
import gg.rsmod.plugins.content.drops.DropTableFactory

/**
 * Nex, behind the Ancient Prison's Frozen Door. The fight itself (phases, minions, arena entry)
 * lives in areas/godwars/nex; this file holds her definition, drops and the minion definitions.
 * Nex's hitpoints follow OSRS. The combat DSL divides its input by ten.
 */
val NEX = Npcs.NEX
val NexMinionIds = intArrayOf(Npcs.FUMUS, Npcs.UMBRA, Npcs.CRUOR, Npcs.GLACIES)
val table = DropTableFactory

// AUDIT-2612 (owner 26-12 "ja drops van osrs overnemen, wat ik voor de import zei geldt niet meer"): the OSRS table instead of the 2011 one.
// OSRS Wiki "Nex": a unique 1/43 - Ancient hilt 1/516, Nihil horn 1/258, each Torva piece 1/258, Zaryte vambraces 1/172. Supplies (only
// "Common"/"Uncommon" on the wiki) = Zenyte near-reality NexDropTable.kt: two common lines plus one roll in which a common line weighs twice an
// uncommon one, in its amounts for one player. Owner decisions from after the import stay: the Zaryte crossbow drops whole in the
// horn's place (N269), Virtus drops here at the Torva rate (OSRS-ONTBREKEND-2012/14a), and Torva drops ready to wear.
// The clue scroll (elite) 1/48 and Nexling 1/500 are rolled elsewhere.
fun gg.rsmod.plugins.content.drops.TableBuilder.commonLines(weight: Int) {
    obj(Items.BLOOD_RUNE, quantityRange = 84..325, slots = weight)
    obj(Items.DEATH_RUNE, quantityRange = 85..170, slots = weight)
    obj(Items.SOUL_RUNE, quantityRange = 86..227, slots = weight)
    obj(DRAGON_BOLTS_UNF, quantityRange = 12..90, slots = weight)
    obj(Items.CANNONBALL, quantityRange = 42..298, slots = weight)
    obj(Items.AIR_ORB_NOTED, quantityRange = 6..20, slots = weight)
    obj(Items.UNCUT_RUBY_NOTED, quantityRange = 3..26, slots = weight)
    obj(Items.UNCUT_DIAMOND_NOTED, quantityRange = 3..17, slots = weight)
    obj(Items.WINE_OF_ZAMORAK_NOTED, quantityRange = 4..14, slots = weight)
    obj(Items.SHARK, quantity = 3, slots = weight)
    obj(Items.PRAYER_POTION_4, quantity = 1, slots = weight)
    obj(Items.SUPER_RESTORE_4, quantity = 1, slots = weight)
    obj(gg.rsmod.plugins.content.areas.godwars.EcumenicalKey.SHARD, quantityRange = 6..39, slots = weight)
    obj(Items.NIHIL_SHARD, quantityRange = 1..20, slots = weight)
}

val DRAGON_BOLTS_UNF = 22435 // OSRS 21930
val BLOOD_ESSENCE = 24738 // OSRS 26390

val drops =
    table.build {
        guaranteed {
            obj(Items.BIG_BONES)
        }

        table("Uniques") {
            total(516)
            obj(Items.ANCIENT_HILT, slots = 1)
            obj(Items.ZARYTE_CROSSBOW, slots = 2)
            obj(Items.TORVA_FULL_HELM, slots = 2)
            obj(Items.TORVA_PLATEBODY, slots = 2)
            obj(Items.TORVA_PLATELEGS, slots = 2)
            obj(Items.ZARYTE_VAMBRACES, slots = 3)
            obj(gg.rsmod.plugins.content.items.osrs.VirtusRobes.MASK, slots = 2)
            obj(gg.rsmod.plugins.content.items.osrs.VirtusRobes.ROBE_TOP, slots = 2)
            obj(gg.rsmod.plugins.content.items.osrs.VirtusRobes.ROBE_BOTTOM, slots = 2)
            nothing(498)
        }

        main {
            total(36)
            commonLines(weight = 2)
            obj(Items.AIR_RUNE, quantityRange = 123..1365, slots = 1)
            obj(Items.FIRE_RUNE, quantityRange = 210..1655, slots = 1)
            obj(Items.WATER_RUNE, quantityRange = 193..1599, slots = 1)
            obj(Items.ONYX_BOLTS_E, quantityRange = 11..29, slots = 1)
            obj(Items.COAL_NOTED, quantityRange = 23..95, slots = 1)
            obj(Items.RUNITE_ORE_NOTED, quantityRange = 2..28, slots = 1)
            obj(BLOOD_ESSENCE, quantityRange = 1..2, slots = 1)
            obj(Items.COINS_995, quantityRange = 8539..26738, slots = 1)
        }

        table("Supplies") {
            total(14)
            commonLines(weight = 1)
        }

        table("Supplies 2") {
            total(14)
            commonLines(weight = 1)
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
 * Fumus, Umbra, Cruor and Glacies. Lifepoints, levels and defences: OSRS Wiki "Fumus" / "Umbra" / "Cruor" / "Glacies" (each weak to one
 * style). `attack` is their magic level, because they only cast;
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
            hitpoints = 5000
            attack = 200
            strength = 1
            defence = 200
            magic = 200
            ranged = 1
        }
        bonuses {
            defenceStab = if (id == Npcs.FUMUS) 25 else 100
            defenceSlash = if (id == Npcs.CRUOR) 25 else 100
            defenceCrush = if (id == Npcs.GLACIES) 25 else 100
            defenceMagic = 150
            defenceRanged = if (id == Npcs.UMBRA) 25 else 50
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
