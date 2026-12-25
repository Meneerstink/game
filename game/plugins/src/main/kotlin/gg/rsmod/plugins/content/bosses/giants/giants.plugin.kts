package gg.rsmod.plugins.content.bosses.giants

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.osrs
import gg.rsmod.plugins.content.bosses.tertiary
import gg.rsmod.plugins.content.combat.formula.ElementalWeakness
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Herbs
import gg.rsmod.plugins.content.drops.global.Seeds
import gg.rsmod.plugins.content.mechanics.hud.BossHpHud

/**
 * Obor and Bryophyta (DONOR-2312-BAZEN-KLEIN). Fights: [OborFight], [BryophytaFight]; gates, rocks and chests: [GiantLairs]. Stats and
 * drops: OSRS Wiki "Obor", "Bryophyta", "Growthling", "Chest (Obor's lair)", "Chest (Bryophyta's lair)" (hitpoints here are real HP x10,
 * the DSL rule). The giants drop the common loot on the floor; the chest their death unlocks holds the rest.
 */

val GIANT_KEY = 20754
val MOSSY_KEY = 22374
val HILL_GIANT_CLUB = 20756
val ESSENCE = 22372
val STAFF_UNCHARGED = 22368

// ------------------------------------------------------------------ stats

BossIds.npc(OborFight.NPC)?.let { obor ->
    set_combat_def(npc = obor) {
        configs {
            attackSpeed = GiantRules.ATTACK_TICKS
            attackStyle = StyleType.CRUSH
            respawnDelay = 0
        }
        aggro { neverAggro() }
        stats {
            hitpoints = 1200
            attack = 90
            strength = 100
            defence = 60
            magic = 1
            ranged = 120
        }
        bonuses {
            attackBonus = 100
            strengthBonus = 68
            attackRanged = 100
            rangedStrengthBonus = 65
            defenceStab = 35
            defenceSlash = 40
            defenceCrush = 45
            defenceMagic = 20
            defenceRanged = 20
        }
        anims {
            block = BossIds.seq(OborFight.ANIM_BLOCK) ?: -1
            death = BossIds.seq(OborFight.ANIM_DEATH) ?: -1
        }
        slayer {
            level = 1
            experience = 129.0
        }
    }
    ElementalWeakness.idOverrides[obor] = ElementalWeakness.Weakness(ElementalWeakness.Element.EARTH, 20)
}

BossIds.npc(BryophytaFight.NPC)?.let { bryophyta ->
    set_combat_def(npc = bryophyta) {
        configs {
            attackSpeed = GiantRules.ATTACK_TICKS
            attackStyle = StyleType.CRUSH
            respawnDelay = 0
        }
        aggro { neverAggro() }
        stats {
            hitpoints = 1150
            attack = 130
            strength = 100
            defence = 100
            magic = 90
            ranged = 1
        }
        bonuses {
            attackBonus = 33
            strengthBonus = 31
        }
        anims {
            block = BossIds.seq(BryophytaFight.ANIM_BLOCK) ?: -1
            death = BossIds.seq(BryophytaFight.ANIM_DEATH) ?: -1
        }
        slayer {
            level = 1
            experience = 115.0
        }
    }
    ElementalWeakness.idOverrides[bryophyta] = ElementalWeakness.Weakness(ElementalWeakness.Element.FIRE, 50)
}

BossIds.npc(BryophytaFight.GROWTHLING)?.let { growthling ->
    set_combat_def(npc = growthling) {
        configs {
            attackSpeed = GiantRules.GROWTHLING_ATTACK_TICKS
            attackStyle = StyleType.SLASH
            respawnDelay = 0
        }
        aggro { neverAggro() }
        stats {
            hitpoints = 100
            attack = 40
            strength = 38
            defence = 40
            magic = 1
            ranged = 1
        }
        anims {
            block = BossIds.seq(BryophytaFight.ANIM_GROWTHLING_BLOCK) ?: -1
            death = BossIds.seq(BryophytaFight.ANIM_GROWTHLING_DEATH) ?: -1
        }
    }
    on_npc_combat(npc = growthling) { }
    on_npc_pre_death(growthling) { BossFights.npcDeath(npc) }
    on_npc_death(growthling) { (BossFights.of(npc) as? GiantFight)?.finish(npc) }
    GiantLairs.cutters().forEach { cutter ->
        on_item_on_npc(item = cutter, npc = growthling) { GiantLairs.cut(player, player.getInteractingNpc()) }
    }
}

listOf(OborFight.NPC, BryophytaFight.NPC).mapNotNull(BossIds::npc).forEach { giant ->
    on_npc_combat(npc = giant) { }
    on_npc_pre_death(giant) { BossFights.npcDeath(npc) }
    on_npc_death(giant) {
        (npc.damageMap.getMostDamage() as? Player)?.let { DropTableFactory.getDrop(world, it, npc.id, npc.tile) }
        (BossFights.of(npc) as? GiantFight)?.finish(npc)
    }
}
BossHpHud.providers += { viewer ->
    (BossFights.of(viewer) as? GiantFight)?.boss?.takeIf { !it.isDead() }
        ?.let { BossHpHud.Bar(it, it.getCurrentLifepoints(), it.getMaximumLifepoints()) }
}

// ------------------------------------------------------------------ the lairs

if (OborFight.ready()) {
    GiantLairs.LOCS_OBOR_GATE.forEach { (osrs, at) -> BossIds.loc(osrs)?.let { spawn_obj(obj = it, x = at.x, z = at.z, type = 0, rot = 0) } }
}
if (BryophytaFight.ready()) {
    BossIds.loc(GiantLairs.LOC_BRYOPHYTA_GATE)?.let {
        spawn_obj(obj = it, x = GiantLairs.BRYOPHYTA_GATE.x, z = GiantLairs.BRYOPHYTA_GATE.z, type = 0, rot = 3)
    }
}

GiantLairs.LOCS_OBOR_GATE.mapNotNull { BossIds.loc(it.first) }.forEach {
    on_obj_option(obj = it, option = "open") { GiantLairs.enter(player, GiantLairs.OBOR, OborFight.ready()) }
}
GiantLairs.LOCS_OBOR_EXIT.mapNotNull(BossIds::loc).forEach {
    on_obj_option(obj = it, option = "open") { GiantLairs.leave(player, ask = true) }
    on_obj_option(obj = it, option = "quick-exit") { GiantLairs.leave(player, ask = false) }
}
BossIds.loc(GiantLairs.LOC_OBOR_ROCKS)?.let {
    on_obj_option(obj = it, option = "climb") { GiantLairs.climbRocks(player, player.getInteractingGameObj().tile) }
}
listOf(GiantLairs.LOC_OBOR_CHEST, GiantLairs.LOC_BRYOPHYTA_CHEST).mapNotNull(BossIds::loc).forEach {
    on_obj_option(obj = it, option = "open") { GiantLairs.openChest(player) }
}
BossIds.loc(GiantLairs.LOC_BRYOPHYTA_GATE)?.let {
    on_obj_option(obj = it, option = "open") { GiantLairs.enter(player, GiantLairs.BRYOPHYTA, BryophytaFight.ready()) }
}
BossIds.loc(GiantLairs.LOC_BRYOPHYTA_EXIT)?.let {
    on_obj_option(obj = it, option = "clamber") { GiantLairs.leave(player, ask = false) }
    on_obj_option(obj = it, option = "quick-exit") { GiantLairs.leave(player, ask = false) }
}
BossIds.loc(GiantLairs.LOC_BRYOPHYTA_LOGS)?.let { on_obj_option(obj = it, option = "take-axe") { GiantLairs.takeAxe(player) } }

// Bryophyta's essence on a battlestaff (OSRS: 62 Crafting) makes her staff, uncharged.
BossIds.item(ESSENCE)?.let { essence ->
    BossIds.item(STAFF_UNCHARGED)?.let { staff ->
        on_item_on_item(item1 = essence, item2 = Items.BATTLESTAFF) {
            if (player.skills.getCurrentLevel(Skills.CRAFTING) < 62) {
                player.message("You need a Crafting level of 62 to attach the essence to the battlestaff.")
                return@on_item_on_item
            }
            if (!player.inventory.contains(essence) || !player.inventory.contains(Items.BATTLESTAFF)) return@on_item_on_item
            player.inventory.remove(essence, 1)
            player.inventory.remove(Items.BATTLESTAFF, 1)
            player.inventory.add(staff, 1)
            player.message("You attach Bryophyta's essence to the battlestaff.")
        }
    }
}

// ------------------------------------------------------------------ Obor: floor (135 slots) and chest (118 slots)

val oborDrops =
    DropTableFactory.build {
        guaranteed { obj(Items.BIG_BONES) }
        main {
            total(135)
            obj(Items.IRON_FULL_HELM, slots = 5)
            obj(Items.IRON_DAGGER, slots = 4)
            obj(Items.IRON_KITESHIELD, slots = 3)
            obj(Items.STEEL_LONGSWORD, slots = 2)
            obj(Items.IRON_ARROW, quantity = 3, slots = 6)
            obj(Items.FIRE_RUNE, quantity = 15, slots = 3)
            obj(Items.WATER_RUNE, quantity = 7, slots = 3)
            obj(Items.LAW_RUNE, quantity = 2, slots = 3)
            obj(Items.STEEL_ARROW, quantity = 10, slots = 2)
            obj(Items.MIND_RUNE, quantity = 3, slots = 2)
            obj(Items.COSMIC_RUNE, quantity = 2, slots = 2)
            obj(Items.NATURE_RUNE, quantity = 6, slots = 2)
            obj(Items.CHAOS_RUNE, quantity = 2, slots = 1)
            obj(Items.DEATH_RUNE, quantity = 2, slots = 1)
            table(Herbs.minorHerbTable, slots = 7)
            table(Seeds.generalSeedTableObor, slots = 18)
            obj(Items.COINS_995, quantity = 38, slots = 14)
            obj(Items.COINS_995, quantity = 52, slots = 10)
            obj(Items.COINS_995, quantity = 15, slots = 8)
            obj(Items.COINS_995, quantity = 8, slots = 6)
            obj(Items.COINS_995, quantity = 88, slots = 2)
            obj(Items.LIMPWURT_ROOT, slots = 11)
            obj(Items.BEER, slots = 6)
            obj(Items.BODY_TALISMAN, slots = 2)
            table(Gems.gemTable, slots = 3)
            nothing(9)
        }
        tertiary("giant_key", 16) { osrs(GIANT_KEY, slots = 1) }
        tertiary("long_bone", 400) { obj(Items.LONG_BONE, slots = 1) }
        tertiary("curved_bone", 5013) { obj(Items.CURVED_BONE, slots = 1) }
    }

val oborChest =
    DropTableFactory.build {
        main {
            total(118)
            osrs(HILL_GIANT_CLUB, slots = 1)
            obj(Items.RUNE_KITESHIELD, slots = 3)
            obj(Items.RUNE_FULL_HELM, slots = 5)
            obj(Items.RUNE_MED_HELM, slots = 6)
            obj(Items.RUNE_CHAINBODY, slots = 3)
            obj(Items.RUNE_PLATELEGS, slots = 3)
            obj(Items.RUNE_PLATESKIRT, slots = 3)
            obj(Items.RUNE_BATTLEAXE, slots = 4)
            obj(Items.RUNE_LONGSWORD, slots = 5)
            obj(Items.RUNE_2H_SWORD, slots = 3)
            obj(Items.LAW_RUNE, quantityRange = 50..99, slots = 12)
            obj(Items.COSMIC_RUNE, quantityRange = 60..119, slots = 12)
            obj(Items.CHAOS_RUNE, quantityRange = 100..199, slots = 10)
            obj(Items.DEATH_RUNE, quantityRange = 40..79, slots = 10)
            obj(Items.NATURE_RUNE, quantityRange = 40..79, slots = 7)
            obj(Items.COINS_995, quantityRange = 10_000..15_000, slots = 6)
            obj(Items.COINS_995, quantityRange = 12_000..20_000, slots = 4)
            obj(Items.LIMPWURT_ROOT_NOTED, quantity = 20, slots = 8)
            obj(Items.BIG_BONES_NOTED, quantity = 50, slots = 8)
            objs(Item(Items.UNCUT_RUBY_NOTED, 5), Item(Items.UNCUT_DIAMOND_NOTED, 5), slots = 5)
        }
        tertiary("giant_key", 16) { osrs(GIANT_KEY, slots = 1) }
    }

BossIds.npc(OborFight.NPC)?.let { DropTableFactory.register(oborDrops, it) }
BossIds.item(GIANT_KEY)?.let { DropTableFactory.register(oborChest, it, type = DropTableType.CHEST) }

// ------------------------------------------------------------------ Bryophyta: floor (128 slots) and chest (118 slots)

val bryophytaDrops =
    DropTableFactory.build {
        guaranteed {
            obj(Items.BIG_BONES)
            obj(Items.MOSS_GIANT_BONE)
        }
        main {
            total(128)
            obj(Items.BLACK_SQ_SHIELD, slots = 5)
            obj(Items.MAGIC_STAFF, slots = 2)
            obj(Items.STEEL_MED_HELM, slots = 2)
            obj(Items.MITHRIL_SWORD, slots = 2)
            obj(Items.MITHRIL_SPEAR, slots = 2)
            obj(Items.STEEL_KITESHIELD, slots = 1)
            obj(Items.LAW_RUNE, quantity = 3, slots = 4)
            obj(Items.AIR_RUNE, quantity = 18, slots = 3)
            obj(Items.EARTH_RUNE, quantity = 27, slots = 3)
            obj(Items.CHAOS_RUNE, quantity = 7, slots = 3)
            obj(Items.NATURE_RUNE, quantity = 6, slots = 3)
            obj(Items.COSMIC_RUNE, quantity = 3, slots = 2)
            obj(Items.IRON_ARROW, quantity = 15, slots = 2)
            obj(Items.STEEL_ARROW, quantity = 30, slots = 1)
            obj(Items.DEATH_RUNE, quantity = 3, slots = 1)
            obj(Items.BLOOD_RUNE, quantity = 1, slots = 1)
            table(Herbs.minorHerbTable, slots = 5)
            table(Seeds.uncommonSeedTable, slots = 35)
            obj(Items.COINS_995, quantity = 37, slots = 19)
            obj(Items.COINS_995, quantity = 2, slots = 8)
            obj(Items.COINS_995, quantity = 119, slots = 10)
            obj(Items.COINS_995, quantity = 300, slots = 2)
            obj(Items.STEEL_BAR, slots = 6)
            obj(Items.COAL, slots = 1)
            obj(Items.SPINACH_ROLL, slots = 1)
            table(Gems.gemTable, slots = 4)
        }
        tertiary("mossy_key", 16) { osrs(MOSSY_KEY, slots = 1) }
        tertiary("long_bone", 400) { obj(Items.LONG_BONE, slots = 1) }
        tertiary("curved_bone", 5013) { obj(Items.CURVED_BONE, slots = 1) }
    }

val bryophytaChest =
    DropTableFactory.build {
        main {
            total(118)
            osrs(ESSENCE, slots = 1)
            obj(Items.RUNE_LONGSWORD, slots = 6)
            obj(Items.RUNE_MED_HELM, quantity = 2, slots = 6)
            obj(Items.RUNE_CHAINBODY, slots = 6)
            obj(Items.RUNE_PLATESKIRT, slots = 6)
            obj(Items.RUNE_PLATELEGS, slots = 6)
            obj(Items.RUNE_SQ_SHIELD, slots = 6)
            obj(Items.RUNE_SWORD, quantity = 2, slots = 5)
            obj(Items.ADAMANT_PLATEBODY_NOTED, quantity = 5, slots = 3)
            obj(Items.BATTLESTAFF_NOTED, quantity = 3, slots = 3)
            obj(Items.ADAMANT_KITESHIELD, quantity = 3, slots = 1)
            obj(Items.NATURE_RUNE, quantity = 100, slots = 8)
            obj(Items.COSMIC_RUNE, quantity = 100, slots = 6)
            obj(Items.LAW_RUNE, quantity = 100, slots = 6)
            obj(Items.DEATH_RUNE, quantity = 100, slots = 5)
            obj(Items.CHAOS_RUNE, quantity = 200, slots = 6)
            obj(Items.CHAOS_RUNE, quantity = 100, slots = 5)
            obj(Items.BLOOD_RUNE, quantity = 100, slots = 1)
            obj(Items.ADAMANT_ARROW, quantity = 100, slots = 1)
            table(Herbs.minorHerbTable, slots = 5)
            table(Seeds.uncommonSeedTable, slots = 6)
            obj(Items.RUNE_BAR, quantity = 2, slots = 6)
            objs(Item(Items.UNCUT_RUBY_NOTED, 5), Item(Items.UNCUT_DIAMOND_NOTED, 5), slots = 4)
            obj(Items.STEEL_BAR_NOTED, quantity = 25, slots = 3)
            obj(Items.COINS_995, quantity = 10_000, slots = 5)
            obj(Items.COINS_995, quantity = 8_000, slots = 2)
        }
        tertiary("mossy_key", 16) { osrs(MOSSY_KEY, slots = 1) }
    }

BossIds.npc(BryophytaFight.NPC)?.let { DropTableFactory.register(bryophytaDrops, it) }
BossIds.item(MOSSY_KEY)?.let { DropTableFactory.register(bryophytaChest, it, type = DropTableType.CHEST) }
