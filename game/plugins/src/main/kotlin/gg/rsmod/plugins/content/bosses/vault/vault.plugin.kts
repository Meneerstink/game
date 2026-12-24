package gg.rsmod.plugins.content.bosses.vault

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.NpcSpecies
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.osrs
import gg.rsmod.plugins.content.bosses.tertiary
import gg.rsmod.plugins.content.combat.formula.ElementalWeakness
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Herbs
import gg.rsmod.plugins.content.drops.global.Rare

/**
 * Rune and adamant dragons in the Lithkren Vault (DONOR-2312-BAZEN-KLEIN). Fight: [VaultDragons]; the vault itself: [LithkrenVault].
 * Stats and drops: OSRS Wiki "Rune dragon", "Adamant dragon" 24-12-2026 (hitpoints here are real HP x10, the DSL rule; the javelin
 * tips have the chances of after Monkey Madness II; no brimstone key, Konar is not here). No Deadman points: they are no bosses.
 */

val WRATH_TALISMAN = 22118
val DRAGON_METAL_SLICE = 22100
val DRAGON_METAL_LUMP = 22103

// ------------------------------------------------------------------ stats

BossIds.npc(VaultDragons.RUNE)?.let { rune ->
    set_combat_def(npc = rune) {
        configs {
            attackSpeed = VaultDragonRules.ATTACK_TICKS
            attackStyle = StyleType.SLASH
            respawnDelay = 30
            poisonImmune = true
            venomImmune = true
        }
        species { +NpcSpecies.DRAGON }
        aggro { radius = 6 }
        stats {
            hitpoints = 3300
            attack = 284
            strength = 284
            defence = 276
            magic = 196
            ranged = 246
        }
        bonuses {
            magicDamageBonus = 16
            rangedStrengthBonus = 14
            defenceStab = 20
            defenceSlash = 115
            defenceCrush = 90
            defenceMagic = 30
            defenceRanged = 95
        }
        anims {
            attack = BossIds.seq(VaultDragons.ANIM_BITE) ?: -1
            block = BossIds.seq(VaultDragons.ANIM_BLOCK) ?: -1
            death = BossIds.seq(VaultDragons.ANIM_DEATH) ?: -1
        }
        slayer {
            assignment = SlayerAssignment.METAL_DRAGONS
            level = 1
            experience = 363.0
        }
    }
    ElementalWeakness.idOverrides[rune] = ElementalWeakness.Weakness(ElementalWeakness.Element.EARTH, 50)
}

BossIds.npc(VaultDragons.ADAMANT)?.let { adamant ->
    set_combat_def(npc = adamant) {
        configs {
            attackSpeed = VaultDragonRules.ATTACK_TICKS
            attackStyle = StyleType.SLASH
            respawnDelay = 22
            poisonImmune = true
            venomImmune = true
        }
        species { +NpcSpecies.DRAGON }
        aggro { radius = 6 }
        stats {
            hitpoints = 2950
            attack = 280
            strength = 280
            defence = 272
            magic = 186
            ranged = 186
        }
        bonuses {
            defenceStab = 20
            defenceSlash = 110
            defenceCrush = 85
            defenceMagic = 30
            defenceRanged = 95
        }
        anims {
            attack = BossIds.seq(VaultDragons.ANIM_BITE) ?: -1
            block = BossIds.seq(VaultDragons.ANIM_BLOCK) ?: -1
            death = BossIds.seq(VaultDragons.ANIM_DEATH) ?: -1
        }
        slayer {
            assignment = SlayerAssignment.METAL_DRAGONS
            level = 1
            experience = 317.0
        }
    }
    ElementalWeakness.idOverrides[adamant] = ElementalWeakness.Weakness(ElementalWeakness.Element.EARTH, 50)
}

val dragons = listOf(VaultDragons.RUNE, VaultDragons.ADAMANT).mapNotNull(BossIds::npc).toIntArray()

if (dragons.isNotEmpty()) {
    on_npc_combat(*dragons) { npc.queue { VaultDragons.handleSpecialCombat(this) } }
    on_npc_death(*dragons) { DropTableFactory.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile) }
}

// ------------------------------------------------------------------ the vault

if (VaultDragons.ready()) {
    BossIds.npc(VaultDragons.ADAMANT)?.let { id ->
        LithkrenVault.ADAMANT_SPAWNS.forEach { (x, z) -> LithkrenVault.at(x, z).let { spawn_npc(npc = id, x = it.x, z = it.z, walkRadius = 4) } }
    }
    BossIds.npc(VaultDragons.RUNE)?.let { id ->
        LithkrenVault.RUNE_SPAWNS.forEach { (x, z) -> LithkrenVault.at(x, z).let { spawn_npc(npc = id, x = it.x, z = it.z, walkRadius = 4) } }
    }
    BossIds.loc(LithkrenVault.LOC_MACHINERY)?.let { loc ->
        val (xz, type, rot) = LithkrenVault.MACHINERY
        LithkrenVault.at(xz.first, xz.second).let { spawn_obj(obj = loc, x = it.x, z = it.z, type = type, rot = rot) }
    }
    BossIds.loc(LithkrenVault.LOC_BRAZIER)?.let { loc ->
        LithkrenVault.BRAZIERS.forEach { (xz, type, rot) ->
            LithkrenVault.at(xz.first, xz.second).let { spawn_obj(obj = loc, x = it.x, z = it.z, type = type, rot = rot) }
        }
    }
}

BossIds.loc(LithkrenVault.LOC_BARRIER)?.let {
    on_obj_option(obj = it, option = "pass") { LithkrenVault.pass(player, player.getInteractingGameObj().tile) }
}
BossIds.loc(LithkrenVault.LOC_DOORS)?.let { on_obj_option(obj = it, option = "enter") { LithkrenVault.leave(player) } }
BossIds.loc(LithkrenVault.LOC_MURAL)?.let { on_obj_option(obj = it, option = "read") { LithkrenVault.readMural(player) } }

// ------------------------------------------------------------------ rune dragon: 127 slots

val runeDragonDrops =
    DropTableFactory.build {
        guaranteed {
            obj(Items.DRAGON_BONES)
            obj(Items.RUNE_BAR)
        }
        main {
            total(127)
            obj(Items.RUNE_PLATEBODY, slots = 9)
            obj(Items.RUNE_LONGSWORD, slots = 8)
            obj(Items.RUNE_MACE, slots = 7)
            obj(Items.RUNE_SCIMITAR, slots = 7)
            obj(Items.RUNE_WARHAMMER, slots = 7)
            obj(Items.RUNE_PLATELEGS, slots = 6)
            obj(Items.DRAGON_PLATELEGS, slots = 1)
            obj(Items.DRAGON_PLATESKIRT, slots = 1)
            obj(Items.DRAGON_MED_HELM, slots = 1)
            obj(Items.RUNE_ARROW, quantityRange = 30..40, slots = 8)
            obj(Items.WRATH_RUNE, quantityRange = 30..50, slots = 8)
            obj(Items.CHAOS_RUNE, quantityRange = 75..150, slots = 7)
            obj(Items.DEATH_RUNE, quantityRange = 50..100, slots = 7)
            table(Herbs.usefulHerbTable, slots = 8)
            obj(Items.RUNITE_BOLTS_UNF, quantityRange = 20..30, slots = 11)
            obj(Items.RUNE_JAVELIN_TIPS, quantityRange = 20..30, slots = 10)
            obj(Items.DRAGONSTONE_NOTED, slots = 7)
            obj(Items.RUNITE_ORE_NOTED, quantityRange = 2..5, slots = 6)
            obj(Items.DRAGON_JAVELIN_TIPS, quantityRange = 30..40, slots = 5)
            obj(Items.OSRS_DRAGON_BOLTS_UNF, quantityRange = 20..40, slots = 1)
            osrs(WRATH_TALISMAN, slots = 1)
            table(Rare.rareTable, slots = 1)
        }
        tertiary("elite_clue", 300) { obj(Items.CLUE_SCROLL_ELITE, slots = 1) }
        tertiary("dragon_limbs", 800) { obj(Items.DRAGON_LIMBS, slots = 1) }
        tertiary("dragon_metal_lump", 5000) { osrs(DRAGON_METAL_LUMP, slots = 1) }
        tertiary("draconic_visage", 8000) { obj(Items.DRACONIC_VISAGE, slots = 1) }
    }

// ------------------------------------------------------------------ adamant dragon: 110 slots

val adamantDragonDrops =
    DropTableFactory.build {
        guaranteed {
            obj(Items.DRAGON_BONES)
            obj(Items.ADAMANT_BAR, quantity = 2)
        }
        main {
            total(110)
            obj(Items.ADAMANT_PLATEBODY, slots = 9)
            obj(Items.RUNE_MACE, slots = 7)
            obj(Items.RUNE_SCIMITAR, slots = 7)
            obj(Items.DRAGON_MED_HELM, slots = 1)
            obj(Items.DRAGON_PLATELEGS, slots = 1)
            obj(Items.DRAGON_PLATESKIRT, slots = 1)
            obj(Items.ADAMANT_ARROW, quantityRange = 30..40, slots = 8)
            obj(Items.WRATH_RUNE, quantityRange = 10..30, slots = 8)
            obj(Items.CHAOS_RUNE, quantityRange = 60..120, slots = 7)
            obj(Items.DEATH_RUNE, quantityRange = 30..60, slots = 7)
            table(Herbs.usefulHerbTable, slots = 8)
            obj(Items.ADAMANT_JAVELIN_TIPS, quantityRange = 40..50, slots = 8)
            obj(Items.ADAMANT_BOLTS_UNF, quantityRange = 20..40, slots = 11)
            obj(Items.DIAMOND_NOTED, quantityRange = 1..3, slots = 7)
            obj(Items.DRAGON_JAVELIN_TIPS, quantityRange = 20..30, slots = 7)
            obj(Items.ADAMANTITE_ORE_NOTED, quantityRange = 8..20, slots = 6)
            obj(Items.ADAMANT_BAR_NOTED, quantityRange = 5..35, slots = 4)
            obj(Items.OSRS_DRAGON_BOLTS_UNF, quantityRange = 15..20, slots = 1)
            osrs(WRATH_TALISMAN, slots = 1)
            table(Rare.rareTable, slots = 1)
        }
        tertiary("elite_clue", 320) { obj(Items.CLUE_SCROLL_ELITE, slots = 1) }
        tertiary("dragon_limbs", 1000) { obj(Items.DRAGON_LIMBS, slots = 1) }
        tertiary("dragon_metal_slice", 5000) { osrs(DRAGON_METAL_SLICE, slots = 1) }
        tertiary("draconic_visage", 9000) { obj(Items.DRACONIC_VISAGE, slots = 1) }
    }

BossIds.npc(VaultDragons.RUNE)?.let { DropTableFactory.register(runeDragonDrops, it) }
BossIds.npc(VaultDragons.ADAMANT)?.let { DropTableFactory.register(adamantDragonDrops, it) }
