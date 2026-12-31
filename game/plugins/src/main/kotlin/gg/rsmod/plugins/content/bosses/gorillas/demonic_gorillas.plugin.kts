package gg.rsmod.plugins.content.bosses.gorillas

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.tertiary
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Rare
import gg.rsmod.plugins.content.drops.global.Seeds

/**
 * Demonic and tortured gorillas in the Crash Site Cavern (DONOR-2312-BAZEN-KLEIN). Fight and prayer: [DemonicGorillas]. Stats and drops:
 * OSRS Wiki "Demonic gorilla" / "Tortured gorilla" (hitpoints here are real HP x10, the DSL rule). OSRS asks for Monkey Madness II;
 * that quest is not here, so the cavern is open to everyone.
 */

// ------------------------------------------------------------------ stats

DemonicGorillas.demonicIds.forEach { id ->
    set_combat_def(npc = id) {
        species { +NpcSpecies.DEMON }
        configs {
            attackSpeed = 5
            attackStyle = StyleType.CRUSH
            respawnDelay = 100
        }
        aggro { radius = 4 }
        stats {
            hitpoints = 3800
            attack = 205
            strength = 195
            defence = 200
            magic = 195
            ranged = 195
        }
        bonuses {
            attackBonus = 43
            strengthBonus = 29
            attackMagic = 40
            magicDamageBonus = 29
            attackRanged = 43
            rangedStrengthBonus = 29
            defenceMagic = 20
        }
        anims {
            block = BossIds.seq(DemonicGorillas.SEQ_BLOCK) ?: -1
            death = BossIds.seq(DemonicGorillas.SEQ_DEATH) ?: -1
        }
        slayer {
            assignment = SlayerAssignment.BLACK_DEMON
            level = 1
            experience = 408.5
        }
    }
}

DemonicGorillas.torturedIds.forEach { id ->
    set_combat_def(npc = id) {
        configs {
            attackSpeed = 5
            attackStyle = StyleType.CRUSH
            respawnDelay = 100
        }
        aggro { radius = 4 }
        stats {
            hitpoints = 2100
            attack = 105
            strength = 95
            defence = 95
            magic = 95
            ranged = 95
        }
        bonuses {
            attackBonus = 22
            strengthBonus = 16
            attackMagic = 20
            magicDamageBonus = 16
            attackRanged = 22
            rangedStrengthBonus = 16
            defenceMagic = 25
        }
        anims {
            block = BossIds.seq(DemonicGorillas.SEQ_BLOCK) ?: -1
            death = BossIds.seq(DemonicGorillas.SEQ_DEATH) ?: -1
        }
        slayer {
            assignment = SlayerAssignment.MONKEY
            level = 1
            experience = 210.0
        }
    }
}

val gorillaIds = (DemonicGorillas.demonicIds + DemonicGorillas.torturedIds).toIntArray()

gorillaIds.forEach { id -> on_npc_spawn(npc = id) { DemonicGorillas.onSpawn(npc) } }

if (gorillaIds.isNotEmpty()) {
    on_npc_combat(*gorillaIds) {
        npc.queue {
            DemonicGorillas.combat(this)
        }
    }
}

// ------------------------------------------------------------------ the cavern

/** OpenRune-242 crash_site_cavern_monkey_madness_2.toml, moved with the map (OSRS x - 896, z + 768). */
val SPAWNS: Map<Int, List<Pair<Int, Int>>> = mapOf(
    7144 to listOf(1176 to 6419, 1216 to 6419, 1256 to 6436),
    7145 to listOf(1176 to 6449, 1206 to 6447, 1246 to 6446, 1261 to 6426, 1223 to 6428),
    7146 to listOf(1177 to 6413, 1186 to 6444, 1199 to 6426, 1200 to 6413, 1209 to 6427, 1227 to 6444, 1234 to 6439),
    7147 to listOf(1176 to 6441, 1183 to 6412, 1184 to 6419, 1198 to 6419, 1206 to 6440, 1256 to 6446),
    7148 to listOf(1199 to 6441, 1206 to 6419, 1235 to 6448, 1256 to 6426),
    7149 to listOf(1204 to 6409, 1211 to 6414, 1215 to 6429),
    7150 to listOf(1235 to 6412, 1241 to 6428, 1249 to 6411, 1255 to 6417),
    7151 to listOf(1236 to 6428, 1240 to 6414, 1245 to 6429, 1250 to 6418),
)

if (DemonicGorillas.ready()) {
    DemonicGorillas.regions.forEach { set_multi_combat_region(it) }
    SPAWNS.forEach { (osrs, tiles) ->
        BossIds.npc(osrs)?.let { id -> tiles.forEach { (x, z) -> spawn_npc(npc = id, x = x, z = z, walkRadius = 5) } }
    }
    // The cavern entrance at the crash site (OSRS loc 28686 at 2435,3519); the rev 667 map has no opening there.
    BossIds.loc(DemonicGorillas.LOC_ENTRANCE)?.let { spawn_obj(obj = it, x = DemonicGorillas.MOUTH.x, z = DemonicGorillas.MOUTH.z) }
}

BossIds.loc(DemonicGorillas.LOC_ENTRANCE)?.let { on_obj_option(obj = it, option = "enter") { DemonicGorillas.enter(player) } }
BossIds.loc(DemonicGorillas.LOC_ROPE)?.let { on_obj_option(obj = it, option = "climb-up") { DemonicGorillas.leave(player) } }

// ------------------------------------------------------------------ drops

/** The gorillas' own herb table (OSRS Wiki, out of 128); the demonic gorilla drops 7-13 noted, the tortured gorilla one. */
fun herbs(quantity: IntRange) =
    DropTableFactory.build {
        main {
            total(128)
            obj(Items.GRIMY_KWUARM_NOTED, quantityRange = quantity, slots = 40)
            obj(Items.GRIMY_CADANTINE_NOTED, quantityRange = quantity, slots = 32)
            obj(Items.GRIMY_DWARF_WEED_NOTED, quantityRange = quantity, slots = 32)
            obj(Items.GRIMY_LANTADYME_NOTED, quantityRange = quantity, slots = 24)
        }
    }

/** OSRS Wiki "Demonic gorilla": out of 500; the uniques are one roll of 1/100 split over 1,500. */
val demonicDrops =
    DropTableFactory.build {
        guaranteed { obj(Items.MALICIOUS_ASHES) }
        main {
            total(500)
            // weapons and armour
            obj(Items.RUNE_PLATELEGS, slots = 35)
            obj(Items.RUNE_PLATESKIRT, slots = 35)
            obj(Items.RUNE_CHAINBODY, slots = 20)
            obj(Items.DRAGON_SCIMITAR, slots = 10)
            // runes and ammunition
            obj(Items.LAW_RUNE, quantityRange = 50..75, slots = 35)
            obj(Items.DEATH_RUNE, quantityRange = 50..75, slots = 35)
            obj(Items.RUNITE_BOLTS, quantityRange = 100..150, slots = 25)
            // herbs and seeds
            table(herbs(7..13), slots = 18, label = "Herbs")
            table(Seeds.treeHerbSeedTable, slots = 25, quantity = 2)
            // other
            obj(Items.PRAYER_POTION_3, quantity = 2, slots = 40)
            obj(Items.SHARK, quantityRange = 2..3, slots = 35)
            obj(Items.COINS_995, quantityRange = 5_000..10_000, slots = 25)
            obj(Items.SARADOMIN_BREW_2, slots = 25)
            obj(Items.ADAMANT_BAR_NOTED, quantity = 6, slots = 20)
            obj(Items.JAVELIN_SHAFT, quantityRange = 750..1_250, slots = 25)
            obj(Items.RUNE_JAVELIN_TIPS, quantityRange = 45..55, slots = 25)
            obj(Items.DRAGON_JAVELIN_TIPS, quantityRange = 27..33, slots = 25)
            obj(Items.DIAMOND_NOTED, quantityRange = 4..6, slots = 17)
            obj(Items.RUNE_BAR_NOTED, quantity = 3, slots = 15)
            table(Rare.rareTable, slots = 5)
            nothing(5)
        }
        table("uniques") {
            total(1500)
            obj(Items.ZENYTE_SHARD, slots = 5)
            obj(Items.BALLISTA_LIMBS, slots = 3)
            obj(Items.BALLISTA_SPRING, slots = 3)
            obj(Items.LIGHT_FRAME, slots = 2)
            obj(Items.HEAVY_FRAME, slots = 1)
            obj(Items.MONKEY_TAIL, slots = 1)
            nothing(1485)
        }
        tertiary("hard_clue", 100) { obj(Items.CLUE_SCROLL_HARD, slots = 1) }
        tertiary("elite_clue", 500) { obj(Items.CLUE_SCROLL_ELITE, slots = 1) }
    }

/** OSRS Wiki "Tortured gorilla": out of 1,000; the uniques are ten times rarer than the demonic gorilla's. */
val torturedDrops =
    DropTableFactory.build {
        guaranteed { obj(Items.BIG_BONES) }
        main {
            total(1000)
            // weapons and armour
            obj(Items.RUNE_MED_HELM, slots = 41)
            obj(Items.RUNE_SCIMITAR, slots = 22)
            // runes and ammunition
            obj(Items.ADAMANT_BOLTS, slots = 86)
            obj(Items.COSMIC_RUNE, quantityRange = 20..30, slots = 76)
            obj(Items.EARTH_RUNE, quantityRange = 400..600, slots = 72)
            obj(Items.DEATH_RUNE, quantityRange = 10..20, slots = 69)
            // herbs and seeds
            table(herbs(1..1), slots = 61, label = "Herbs")
            table(Seeds.treeHerbSeedTable, slots = 31)
            // other
            obj(Items.JAVELIN_SHAFT, quantityRange = 100..300, slots = 86)
            obj(Items.ADAMANT_BAR_NOTED, quantityRange = 1..2, slots = 54)
            obj(Items.RUBY_NOTED, quantityRange = 2..3, slots = 53)
            obj(Items.RUNE_JAVELIN_TIPS, quantity = 10, slots = 46)
            obj(Items.DRAGON_JAVELIN_TIPS, quantity = 5, slots = 46)
            obj(Items.SHARK, slots = 92)
            obj(Items.PRAYER_POTION_1, slots = 61)
            obj(Items.COINS_995, quantityRange = 1_000..2_000, slots = 96)
            table(Rare.rareTable, slots = 7) // Wiki: rune 2h sword 1/6,095
            nothing(1)
        }
        table("uniques") {
            total(15000)
            obj(Items.ZENYTE_SHARD, slots = 5)
            obj(Items.BALLISTA_LIMBS, slots = 3)
            obj(Items.BALLISTA_SPRING, slots = 3)
            obj(Items.LIGHT_FRAME, slots = 2)
            obj(Items.HEAVY_FRAME, slots = 1)
            obj(Items.MONKEY_TAIL, slots = 1)
            nothing(14985)
        }
        tertiary("hard_clue", 300) { obj(Items.CLUE_SCROLL_HARD, slots = 1) }
        tertiary("long_bone", 400) { obj(Items.LONG_BONE, slots = 1) }
        tertiary("elite_clue", 1500) { obj(Items.CLUE_SCROLL_ELITE, slots = 1) }
        tertiary("curved_bone", 5013) { obj(Items.CURVED_BONE, slots = 1) }
    }

DemonicGorillas.demonicIds.forEach { id ->
    DropTableFactory.register(demonicDrops, id)
    on_npc_death(id) { DropTableFactory.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile) }
}
DemonicGorillas.torturedIds.forEach { id ->
    DropTableFactory.register(torturedDrops, id)
    on_npc_death(id) { DropTableFactory.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile) }
}
