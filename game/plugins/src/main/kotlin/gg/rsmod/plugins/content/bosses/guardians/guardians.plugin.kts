package gg.rsmod.plugins.content.bosses.guardians

import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.osrs
import gg.rsmod.plugins.content.bosses.rolls
import gg.rsmod.plugins.content.bosses.tertiary
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType
import gg.rsmod.plugins.content.mechanics.hud.BossHpHud

/**
 * The Grotesque Guardians (DONOR-2312-BAZEN-KLEIN) on the roof of the Slayer Tower. Fight: [GuardiansFight]. Stats and drops: OSRS Wiki
 * "Grotesque Guardians" (hitpoints here are real HP x10, the DSL rule). The kill, its loot and its Slayer experience are Dusk's.
 */

// ------------------------------------------------------------------ stats

fun guardian(osrs: Int, attackLevel: Int, magicLevel: Int, magicDefence: Int, deathAnim: Int, slayerXp: Double) = BossIds.npc(osrs)?.also { id ->
    set_combat_def(npc = id) {
        configs {
            attackSpeed = GuardiansFight.ATTACK_TICKS
            attackStyle = StyleType.CRUSH
            respawnDelay = 0
            poisonImmune = true
            venomImmune = true
        }
        aggro { neverAggro() }
        stats {
            hitpoints = GuardiansFight.HITPOINTS * 10
            attack = attackLevel
            strength = 140
            defence = 100
            magic = magicLevel
            ranged = 140
        }
        bonuses { defenceMagic = magicDefence }
        anims { death = BossIds.seq(deathAnim) ?: -1 }
        slayer {
            assignment = SlayerAssignment.GARGOYLE
            level = 75
            experience = slayerXp
        }
    }
    on_npc_combat(npc = id) { }
    on_npc_pre_death(id) { BossFights.npcDeath(npc) }
}

val duskId = guardian(GuardiansFight.NPC_DUSK, attackLevel = 200, magicLevel = 140, magicDefence = 0, deathAnim = GuardiansFight.ANIM_DEATH_DUSK, slayerXp = 1350.0)
val dawnId = guardian(GuardiansFight.NPC_DAWN, attackLevel = 140, magicLevel = 100, magicDefence = 80, deathAnim = GuardiansFight.ANIM_DEATH_DAWN, slayerXp = 0.0)

dawnId?.let { on_npc_death(it) { } }

duskId?.let { dusk ->
    on_npc_death(dusk) {
        val fight = BossFights.of(npc) as? GuardiansFight
        // The fight no longer owns a dying Dusk: find it through whoever killed him.
            ?: npc.killer()?.let(GuardiansFight::of) ?: return@on_npc_death
        val loot = DropTableFactory.getDrop(fight.player, npc.id, DropTableType.KILL, DropTableFactory.killRate(fight.player, DropTableType.KILL, npc.id))
        if (loot == null) println("PROBLEM BOSS guardians: no drop table") else {
            // OSRS Wiki: the magic potion comes with a ranging potion and a super combat potion.
            if (loot.any { it.id == Items.MAGIC_POTION_2 }) {
                loot += Item(Items.RANGING_POTION_2)
                loot += Item(Items.SUPER_COMBAT_POTION_2)
            }
            DropTableFactory.giveDrop(world, fight.player, npc.id, fight.lootTile(npc), loot)
        }
        fight.rest()
    }
    BossHpHud.providers += { viewer ->
        GuardiansFight.of(viewer)?.bar()?.let { BossHpHud.Bar(it, it.getCurrentLifepoints(), it.getMaximumLifepoints()) }
    }
}

// ------------------------------------------------------------------ the roof

// OSRS has the entrance (multiloc 31681, a 4x4 staircase) on the top floor of the Slayer Tower; the rev 667 tower has a table and a
// chair in that corner, which make way for it.
BossIds.loc(GuardiansFight.LOC_ENTRANCE)?.let { stairs ->
    on_world_init {
        GuardiansFight.ENTRANCE_FOOTPRINT.forEach { tile ->
            listOf(ObjectType.INTERACTABLE, ObjectType.DIAGONAL_INTERACTABLE).forEach { type ->
                world.getObject(tile, type)?.takeIf { it.id != stairs }?.let { world.remove(it) }
            }
        }
    }
    spawn_obj(obj = stairs, x = GuardiansFight.ENTRANCE.x, z = GuardiansFight.ENTRANCE.z, height = GuardiansFight.ENTRANCE.height,
        rot = GuardiansFight.ENTRANCE_ROT)
}

BossIds.loc(GuardiansFight.LOC_ENTRANCE)?.let { door ->
    on_obj_option(obj = door, option = "go-through") { GuardiansFight.enter(player) }
    BossIds.item(GuardiansFight.ITEM_KEY)?.let { key -> on_item_on_obj(obj = door, item = key) { GuardiansFight.enter(player) } }
}
BossIds.loc(GuardiansFight.LOC_EXIT)?.let {
    on_obj_option(obj = it, option = "escape") { GuardiansFight.escape(player) }
    on_obj_option(obj = it, option = "quick-escape") { GuardiansFight.escape(player) }
}
BossIds.loc(GuardiansFight.LOC_BELL)?.let {
    on_obj_option(obj = it, option = "ring") { GuardiansFight.of(player)?.ring(player.getInteractingGameObj()) }
}

// ------------------------------------------------------------------ drops (OSRS Wiki: two rolls a kill, 284 slots)

val graniteDust = BossIds.item(21726)

val guardiansDrops =
    DropTableFactory.build {
        guaranteed {
            if (graniteDust != null) obj(graniteDust, quantityRange = 50..100)
        }
        rolls("main", 2) {
            total(284)
            // weapons and armour
            obj(Items.RUNE_PICKAXE, slots = 12)
            obj(Items.RUNE_FULL_HELM, slots = 10)
            obj(Items.RUNE_PLATELEGS, slots = 10)
            obj(Items.RUNE_2H_SWORD, slots = 8)
            obj(Items.RUNE_BATTLEAXE, slots = 6)
            obj(Items.DRAGON_LONGSWORD, slots = 2)
            obj(Items.ADAMANT_BOOTS, slots = 2)
            obj(Items.DRAGON_MED_HELM, slots = 2)
            // food and potions
            obj(Items.MUSHROOM_POTATO, quantityRange = 4..6, slots = 20)
            obj(Items.SARADOMIN_BREW_4, quantity = 2, slots = 16)
            obj(Items.PRAYER_POTION_4, quantityRange = 1..2, slots = 8)
            obj(Items.MAGIC_POTION_2, slots = 12)
            // ores and bars
            obj(Items.GOLD_ORE_NOTED, quantityRange = 40..50, slots = 14)
            obj(Items.ADAMANT_BAR_NOTED, quantityRange = 25..40, slots = 12)
            obj(Items.GOLD_BAR_NOTED, quantityRange = 35..50, slots = 12)
            obj(Items.MITHRIL_BAR_NOTED, quantityRange = 35..45, slots = 12)
            obj(Items.COAL_NOTED, quantityRange = 180..250, slots = 10)
            obj(Items.RUNITE_ORE_NOTED, quantityRange = 3..6, slots = 8)
            obj(Items.RUNE_BAR_NOTED, quantityRange = 3..5, slots = 6)
            // other
            obj(Items.COINS_995, quantityRange = 10_000..20_000, slots = 20)
            obj(Items.CHAOS_RUNE, quantityRange = 100..150, slots = 16)
            obj(Items.COINS_995, quantity = 25_000, slots = 10)
            obj(Items.CRYSTAL_KEY, slots = 10)
            obj(Items.DEATH_RUNE, quantityRange = 90..130, slots = 10)
            obj(Items.DRAGON_DART_TIP, quantityRange = 15..25, slots = 10)
            obj(Items.DIAMOND_BOLT_TIPS, quantityRange = 100..150, slots = 6)
            obj(Items.DRAGON_BOLT_TIPS, quantityRange = 20..40, slots = 4)
            obj(Items.ONYX_BOLT_TIPS, quantityRange = 10..15, slots = 4)
            obj(Items.DRAGON_ARROWTIPS, quantityRange = 50..150, slots = 2)
            obj(Items.SOUL_RUNE, quantityRange = 20..40, slots = 2)
            obj(Items.RAW_SHARK_NOTED, quantity = 20, slots = 3)
            osrs(30900, quantity = 40, slots = 3)
            obj(Items.RAW_SEA_TURTLE_NOTED, quantity = 20, slots = 2)
        }
        // OSRS rolls each of these on both rolls of a kill: here once a kill at twice the chance.
        tertiary("granite_maul", 125) { obj(Items.GRANITE_MAUL, slots = 1) }
        tertiary("granite_gloves", 250) { osrs(21736, slots = 1) }
        tertiary("granite_ring", 250) { osrs(21739, slots = 1) }
        tertiary("granite_hammer", 375) { obj(GuardiansFight.ITEM_GRANITE_HAMMER, slots = 1) }
        tertiary("tourmaline_core", 500) { osrs(21730, slots = 1) }
        tertiary("elite_clue", 230) { obj(Items.CLUE_SCROLL_ELITE, slots = 1) }
        // FIX-LIJST-2412: Noon is rolled by the pet table (data/cfg/pets/pet_tiers.tsv, 1/3,000 on Dusk), like every other boss pet.
        tertiary("jar", 5000) { osrs(21745, slots = 1) }
    }

duskId?.let { DropTableFactory.register(guardiansDrops, it) }
