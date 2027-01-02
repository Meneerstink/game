package gg.rsmod.plugins.content.bosses.sire

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.osrs
import gg.rsmod.plugins.content.bosses.tertiary
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Rare
import gg.rsmod.plugins.content.drops.global.Seeds
import gg.rsmod.plugins.content.mechanics.hud.BossHpHud

/**
 * Abyssal Sire (DONOR-2312-BAZEN-KLEIN). Fight: [AbyssalSireFight]; chambers, passage, Font and Overseer: [AbyssalNexus]. Stats and
 * drops: OSRS Wiki "Abyssal Sire" (hitpoints here are real HP x10, the DSL rule). Its uniques come from the Unsired at the Font.
 */

// ------------------------------------------------------------------ stats

BossIds.npc(AbyssalSireFight.NPC_SLEEPING)?.let { sire ->
    set_combat_def(npc = sire) {
        configs {
            attackSpeed = AbyssalSireRules.ATTACK_TICKS
            attackStyle = StyleType.STAB
            respawnDelay = 0
            poisonImmune = true
            venomImmune = true
        }
        aggro { neverAggro() }
        stats {
            hitpoints = 4250
            attack = 180
            strength = 136
            defence = 250
            magic = 200
            ranged = 1
        }
        bonuses {
            attackStab = 65
            defenceStab = 40
            defenceSlash = 60
            defenceCrush = 50
            defenceMagic = 20
            defenceRanged = 60
        }
        anims { death = BossIds.seq(AbyssalSireFight.ANIM_DEATH) ?: 0 }
        slayer {
            level = AbyssalNexus.SLAYER_LEVEL
            experience = 478.0
        }
    }
    on_npc_combat(npc = sire) { }
    on_npc_pre_death(sire) { BossFights.npcDeath(npc) }
    on_npc_death(sire) {
        (npc.damageMap.getMostDamage() as? Player)?.let { DropTableFactory.getDrop(world, it, npc.id, npc.tile) }
        (BossFights.of(npc) as? AbyssalSireFight)?.finish(npc)
    }
    BossHpHud.providers += { viewer ->
        (BossFights.roomOf(viewer.tile)?.fight as? AbyssalSireFight)?.takeIf { it.phase != AbyssalSireFight.Phase.SLEEPING }?.sire?.takeIf { !it.isDead() }
            ?.let { BossHpHud.Bar(it, it.getCurrentLifepoints(), it.getMaximumLifepoints()) }
    }
}

/** Lungs, spawns and tentacles: the fight drives them, they only need numbers to be hit and to hit with. */
fun part(osrs: Int, hp: Int, attackLevel: Int, defenceLevel: Int, deathAnim: Int?, strengthLevel: Int = attackLevel, rangedLevel: Int = attackLevel) {
    val id = BossIds.npc(osrs) ?: return
    set_combat_def(npc = id) {
        configs {
            attackSpeed = 4
            attackStyle = StyleType.CRUSH
            respawnDelay = 0
            poisonImmune = true
            venomImmune = true
        }
        aggro { neverAggro() }
        stats {
            hitpoints = hp * 10
            attack = attackLevel
            strength = strengthLevel
            defence = defenceLevel
            magic = 1
            ranged = rangedLevel
        }
        // The DSL wants one for every npc; a tentacle never dies by itself (the fight takes it away), so it borrows the lung's.
        anims { death = BossIds.seq(deathAnim ?: AbyssalSireFight.ANIM_LUNG_DEATH) ?: 0 }
    }
    on_npc_combat(npc = id) { }
    on_npc_pre_death(id) { BossFights.npcDeath(npc) }
}
part(AbyssalSireFight.NPC_LUNG, hp = 50, attackLevel = 1, defenceLevel = 80, deathAnim = AbyssalSireFight.ANIM_LUNG_DEATH)
part(AbyssalSireFight.NPC_SPAWN, hp = 15, attackLevel = 120, defenceLevel = 10, deathAnim = AbyssalSireFight.ANIM_SPAWN_DEATH, strengthLevel = 30, rangedLevel = 50)
listOf(AbyssalSireFight.NPC_TENTACLE_NORTH, AbyssalSireFight.NPC_TENTACLE_SOUTH, AbyssalSireFight.NPC_TENTACLE_UP).forEach {
    part(it, hp = 100, attackLevel = 150, defenceLevel = 100, deathAnim = null)
}

// ------------------------------------------------------------------ the Nexus

if (AbyssalSireFight.ready()) {
    AbyssalNexus.open()
    BossIds.loc(AbyssalNexus.LOC_PASSAGE)?.let {
        spawn_obj(obj = it, x = AbyssalNexus.PASSAGE_ABYSS.x, z = AbyssalNexus.PASSAGE_ABYSS.z, type = 0, rot = 1)
        spawn_obj(obj = it, x = AbyssalNexus.PASSAGE_NEXUS.x, z = AbyssalNexus.PASSAGE_NEXUS.z, type = 0, rot = 1)
    }
    BossIds.loc(AbyssalNexus.LOC_OVERSEER)?.let { spawn_obj(obj = it, x = AbyssalNexus.OVERSEER_TILE.x, z = AbyssalNexus.OVERSEER_TILE.z) }
    AbyssalNexus.EYES.forEach { (osrs, tile, _) -> BossIds.npc(osrs)?.let { spawn_npc(npc = it, x = tile.x, z = tile.z) } }
}
AbyssalNexus.EYES.map { it.first }.distinct().mapNotNull { BossIds.npc(it) }.forEach { eye ->
    on_npc_option(npc = eye, option = "peek") { AbyssalNexus.peek(player, player.getInteractingNpc().tile) }
}
BossIds.loc(AbyssalNexus.LOC_PASSAGE)?.let {
    on_obj_option(obj = it, option = "enter") { AbyssalNexus.pass(player, toNexus = player.getInteractingGameObj().tile.z >= 4800) }
}
BossIds.loc(AbyssalNexus.LOC_OVERSEER)?.let { on_obj_option(obj = it, option = "talk-to") { AbyssalNexus.overseer(player) } }
BossIds.loc(AbyssalNexus.LOC_FONT)?.let { font ->
    BossIds.item(AbyssalNexus.ITEM_UNSIRED)?.let { unsired -> on_item_on_obj(obj = font, item = unsired) { AbyssalNexus.consume(player) } }
}

// ------------------------------------------------------------------ drops (OSRS Wiki, 139 slots; x16 here so the herbs split 5:4:4:3)

val S = 16

/** OSRS talisman drop table, out of 70 (Wiki "Abyssal Sire": air ... water 1/324.3, cosmic 1/810.8, chaos and nature 1/1,081.1). */
val talismans =
    DropTableFactory.build {
        main {
            total(70)
            listOf(Items.AIR_TALISMAN, Items.BODY_TALISMAN, Items.EARTH_TALISMAN, Items.FIRE_TALISMAN, Items.MIND_TALISMAN, Items.WATER_TALISMAN)
                .forEach { obj(it, slots = 10) }
            obj(Items.COSMIC_TALISMAN, slots = 4)
            obj(Items.CHAOS_TALISMAN, slots = 3)
            obj(Items.NATURE_TALISMAN, slots = 3)
        }
    }
val sireDrops =
    DropTableFactory.build {
        guaranteed { obj(Items.ABYSSAL_ASHES) }
        main {
            // OSRS has 139 slots; the 2 of the aether catalyst are gone with the aether rune (RemovedItems), the other lines keep their weight.
            total(137 * S)
            // weapons and armour
            obj(Items.BATTLESTAFF_NOTED, quantity = 10, slots = 6 * S)
            obj(Items.RUNE_FULL_HELM_NOTED, quantity = 3, slots = 4 * S)
            obj(Items.MYSTIC_LAVA_STAFF_NOTED, quantity = 2, slots = 4 * S)
            obj(Items.RUNE_SWORD_NOTED, quantity = 3, slots = 4 * S)
            obj(Items.RUNE_PLATEBODY_NOTED, quantity = 2, slots = 4 * S)
            obj(Items.RUNE_KITESHIELD_NOTED, quantity = 2, slots = 3 * S)
            obj(Items.MYSTIC_AIR_STAFF_NOTED, quantity = 2, slots = 2 * S)
            obj(Items.AIR_BATTLESTAFF_NOTED, quantity = 6, slots = 2 * S)
            // runes and ammunition
            obj(Items.BLOOD_RUNE, quantityRange = 190..210, slots = 5 * S)
            obj(Items.DEATH_RUNE, quantityRange = 330..370, slots = 5 * S)
            obj(Items.LAW_RUNE, quantity = 250, slots = 5 * S)
            obj(Items.SOUL_RUNE, quantityRange = 225..275, slots = 5 * S)
            obj(Items.COSMIC_RUNE, quantity = 350, slots = 4 * S)
            obj(Items.CANNONBALL, quantity = 300, slots = 4 * S)
            // herbs (5 slots, 5:4:4:3) and seeds
            obj(Items.GRIMY_KWUARM_NOTED, quantity = 25, slots = 25)
            obj(Items.GRIMY_DWARF_WEED_NOTED, quantity = 25, slots = 20)
            obj(Items.GRIMY_CADANTINE_NOTED, quantity = 25, slots = 20)
            obj(Items.GRIMY_LANTADYME_NOTED, quantity = 25, slots = 15)
            // OSRS Wiki: what the seed table and the rare drop table give is doubled, the talisman is not.
            table(Seeds.treeHerbSeedTable, slots = 5 * S, quantity = 2)
            // materials
            obj(Items.EARTH_ORB_NOTED, quantityRange = 47..53, slots = 5 * S)
            obj(Items.PURE_ESSENCE_NOTED, quantity = 600, slots = 5 * S)
            obj(Items.MAGIC_LOGS_NOTED, quantityRange = 50..70, slots = 5 * S)
            obj(Items.UNCUT_DIAMOND_NOTED, quantity = 15, slots = 5 * S)
            obj(Items.COAL_NOTED, quantityRange = 380..420, slots = 4 * S)
            obj(Items.RUNITE_ORE_NOTED, quantity = 6, slots = 4 * S)
            obj(Items.ONYX_BOLT_TIPS, quantity = 10, slots = 3 * S)
            obj(Items.RUNE_BAR_NOTED, quantity = 5, slots = 2 * S)
            // other
            obj(Items.COINS_995, quantityRange = 48_000..52_000, slots = 11 * S)
            obj(Items.CHILLI_POTATO, quantity = 10, slots = 7 * S)
            obj(Items.SUPER_RESTORE_4, quantity = 4, slots = 5 * S)
            obj(Items.BINDING_NECKLACE_NOTED, quantity = 25, slots = 4 * S)
            obj(Items.SARADOMIN_BREW_3, quantity = 6, slots = 2 * S)
            obj(Items.JUG_OF_WATER_NOTED, quantityRange = 250..350, slots = 2 * S)
            // OSRS: the talisman table (3 slots)
            table(talismans, slots = 3 * S)
            table(Rare.rareTable, slots = 3 * S, quantity = 2)
        }
        tertiary("unsired", 100) { osrs(AbyssalNexus.ITEM_UNSIRED, slots = 1) }
        tertiary("elite_clue", 180) { obj(Items.CLUE_SCROLL_ELITE, slots = 1) }
    }

BossIds.npc(AbyssalSireFight.NPC_SLEEPING)?.let { DropTableFactory.register(sireDrops, it) }
