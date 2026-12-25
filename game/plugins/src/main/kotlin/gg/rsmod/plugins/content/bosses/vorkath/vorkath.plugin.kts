package gg.rsmod.plugins.content.bosses.vorkath

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRetrieval
import gg.rsmod.plugins.content.bosses.osrs
import gg.rsmod.plugins.content.bosses.rolls
import gg.rsmod.plugins.content.bosses.tertiary
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.PlayerAttackRules
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType
import gg.rsmod.plugins.content.drops.global.Rare
import gg.rsmod.plugins.content.drops.global.Seeds
import gg.rsmod.plugins.content.mechanics.hud.BossHpHud

/**
 * Vorkath (DONOR-2312-BAZEN-KLEIN), the version after Dragon Slayer II. Fight: [VorkathFight]; crossing and crater: [Ungael]. Stats,
 * drops and rules: OSRS Wiki "Vorkath" (hitpoints here are real HP x10, the DSL rule); sounds: TSPS-241. Pet: Vorki 1/3,000.
 */
BossRetrieval.register(VorkathFight.TORFINN)

// ------------------------------------------------------------------ stats

BossIds.npc(VorkathFight.NPC_AWAKE)?.let { vorkath ->
    set_combat_def(npc = vorkath) {
        configs {
            attackSpeed = VorkathRules.ATTACK_TICKS
            attackStyle = StyleType.SLASH
            respawnDelay = 0
            poisonImmune = true
            venomImmune = true
        }
        aggro { neverAggro() }
        stats {
            hitpoints = 7500
            attack = 560
            strength = 308
            defence = 214
            magic = 150
            ranged = 308
        }
        bonuses {
            attackSlash = 16
            attackMagic = 150
            magicDamageBonus = 56
            attackRanged = 78
            defenceStab = 26
            defenceSlash = 108
            defenceCrush = 108
            defenceMagic = 240
            defenceRanged = 26
        }
        anims { death = BossIds.seq(VorkathFight.ANIM_DEATH) ?: -1 }
        slayer { experience = 750.0 }
    }
    NpcCombatAudio.register(NpcCombatAudio.Row(id = vorkath, name = "Vorkath", attack = emptyList(), defend = 410, death = 1523))
    on_npc_combat(npc = vorkath) { }
    on_npc_pre_death(vorkath) { BossFights.npcDeath(npc) }
    on_npc_death(vorkath) {
        val fight = BossFights.of(npc) as? VorkathFight ?: return@on_npc_death
        val head = Items.VORKATHS_HEAD
        val loot = DropTableFactory.getDrop(fight.player, npc.id, DropTableType.KILL, DropTableFactory.killRate(fight.player, DropTableType.KILL, npc.id))
        if (loot == null) println("PROBLEM BOSS vorkath: no drop table") else {
            // OSRS: the fiftieth kill always gives the head, never two of them.
            if (fight.killNumber == VorkathRules.HEAD_KILL && loot.none { it.id == head }) loot += Item(head)
            DropTableFactory.giveDrop(world, fight.player, npc.id, fight.lootTile(), loot)
        }
        fight.lieDown()
    }
    BossHpHud.providers += { viewer ->
        VorkathFight.of(viewer)?.takeIf { it.stage == VorkathFight.Stage.FIGHT }?.vorkath
            ?.let { BossHpHud.Bar(it, it.getCurrentLifepoints(), it.getMaximumLifepoints()) }
    }
}

BossIds.npc(VorkathFight.NPC_SPAWN)?.let { spawn ->
    set_combat_def(npc = spawn) {
        configs {
            attackSpeed = 4
            attackStyle = StyleType.CRUSH
            respawnDelay = 0
            poisonImmune = true
            venomImmune = true
        }
        aggro { neverAggro() }
        stats {
            hitpoints = 380
            attack = 82
            strength = 82
            defence = 6
            magic = 1
            ranged = 1
        }
        bonuses {
            defenceStab = 3
            defenceSlash = 3
            defenceCrush = 3
            defenceRanged = 3
            defenceMagic = -100
        }
        anims { death = BossIds.seq(7891) ?: -1 }
    }
    NpcCombatAudio.register(NpcCombatAudio.Row(id = spawn, name = "Zombified Spawn", attack = emptyList(), defend = 231, death = -1))
    on_npc_combat(npc = spawn) { }
    on_npc_pre_death(spawn) { BossFights.npcDeath(npc) }
    // OSRS Wiki: Crumble Undead always hits it (and then kills it, see VorkathFight) unless the magic attack bonus is -64 or lower.
    PlayerAttackRules.register { player, npc, _ ->
        if (npc.id == spawn && player.attr[Combat.CASTING_SPELL] == CombatSpell.CRUMBLE_UNDEAD && player.getBonus(BonusSlot.ATTACK_MAGIC) > VorkathRules.CRUMBLE_MIN_BONUS)
            PlayerAttackRules.Rule.ACCURATE else null
    }
}

BossIds.npc(VorkathFight.NPC_ASLEEP)?.let { sleeper ->
    on_npc_option(npc = sleeper, option = "poke") { VorkathFight.of(player)?.poke() }
}

// ------------------------------------------------------------------ Rellekka and Ungael

if (VorkathFight.ready()) {
    BossIds.npc(Ungael.NPC_TORFINN_RELLEKKA)?.let { spawn_npc(npc = it, x = 2641, z = 3697, walkRadius = 2) }
    BossIds.npc(Ungael.NPC_TORFINN_UNGAEL)?.let { spawn_npc(npc = it, x = 2278, z = 4034) }
    // From outside you see her turn in her sleep; the fight itself is always private.
    BossIds.npc(VorkathFight.NPC_WAKING)?.let { spawn_npc(npc = it, x = VorkathFight.HOME_X, z = VorkathFight.HOME_Z) }
}

listOf(Ungael.NPC_TORFINN_RELLEKKA, Ungael.NPC_TORFINN_UNGAEL).forEach { osrs ->
    val id = BossIds.npc(osrs) ?: return@forEach
    val home = osrs == Ungael.NPC_TORFINN_RELLEKKA
    on_npc_option(npc = id, option = "talk-to") { player.queue { Ungael.talk(this, osrs) } }
    on_npc_option(npc = id, option = if (home) "ungael" else "rellekka") { Ungael.sail(player, toUngael = home) }
    on_npc_option(npc = id, option = "collect") { player.queue { Ungael.collect(this, osrs) } }
}
BossIds.loc(Ungael.LOC_BOAT)?.let { on_obj_option(obj = it, option = "travel") { Ungael.sail(player, toUngael = false) } }
BossIds.loc(VorkathFight.LOC_ICE)?.let { on_obj_option(obj = it, option = "climb-over") { Ungael.climb(player) } }

// ------------------------------------------------------------------ drops (OSRS Wiki drop table after the quest: two rolls a kill, 150 slots)

val vorkathDrops =
    DropTableFactory.build {
        guaranteed {
            osrs(22124, slots = 1, quantity = 2)
            obj(Items.BLUE_DRAGONHIDE, quantity = 2)
        }
        rolls("main", 2) {
            total(150)
            // weapons and armour
            obj(Items.RUNE_LONGSWORD, quantityRange = 2..3, slots = 5)
            obj(Items.RUNE_KITESHIELD, quantityRange = 2..3, slots = 5)
            obj(Items.BATTLESTAFF_NOTED, quantityRange = 5..15, slots = 4)
            obj(Items.DRAGON_BATTLEAXE, slots = 2)
            obj(Items.DRAGON_LONGSWORD, slots = 2)
            obj(Items.DRAGON_PLATELEGS, slots = 2)
            obj(Items.DRAGON_PLATESKIRT, slots = 2)
            // runes
            obj(Items.CHAOS_RUNE, quantityRange = 250..350, slots = 6)
            obj(Items.DEATH_RUNE, quantityRange = 200..300, slots = 6)
            obj(Items.WRATH_RUNE, quantityRange = 30..60, slots = 3)
            // dragonhide
            obj(Items.BLUE_DRAGONHIDE_NOTED, quantityRange = 25..30, slots = 8)
            obj(Items.GREEN_DRAGONHIDE_NOTED, quantityRange = 25..30, slots = 7)
            obj(Items.RED_DRAGONHIDE_NOTED, quantityRange = 20..25, slots = 7)
            obj(Items.BLACK_DRAGONHIDE_NOTED, quantityRange = 15..25, slots = 7)
            // fletching
            obj(Items.OSRS_DRAGON_BOLTS_UNF, quantityRange = 50..100, slots = 8)
            obj(Items.DRAGON_BOLT_TIPS, quantityRange = 11..25, slots = 5)
            obj(Items.ONYX_BOLT_TIPS, quantityRange = 5..10, slots = 4)
            obj(Items.RUNE_DART_TIP, quantityRange = 75..100, slots = 3)
            obj(Items.DRAGON_DART_TIP, quantityRange = 10..50, slots = 6)
            obj(Items.DRAGON_ARROWTIPS, quantityRange = 25..50, slots = 3)
            table({
                main {
                    total(91)
                    obj(Items.DIAMOND_BOLT_TIPS, quantityRange = 25..30, slots = 25)
                    obj(Items.EMERALD_BOLT_TIPS, quantityRange = 25..30, slots = 20)
                    obj(Items.RUBY_BOLT_TIPS, quantityRange = 25..30, slots = 20)
                    obj(Items.DRAGON_BOLT_TIPS, quantityRange = 25..30, slots = 14)
                    obj(Items.ONYX_BOLT_TIPS, quantityRange = 25..30, slots = 7)
                    obj(Items.SAPPHIRE_BOLT_TIPS, quantityRange = 25..30, slots = 5)
                }
            }, slots = 5, label = "Bolt tips")
            table(Seeds.treeHerbSeedTable, slots = 3)
            // Wiki: only even numbers of shark lures.
            table({
                main {
                    total(8)
                    obj(Items.RAW_SHARK_NOTED, quantityRange = 35..55, slots = 3)
                    osrs(30900, quantity = 90, slots = 3)
                    obj(Items.MANTA_RAY_NOTED, quantityRange = 35..55, slots = 2)
                }
            }, slots = 4, label = "Fish")
            // other
            obj(Items.ADAMANTITE_ORE_NOTED, quantityRange = 10..30, slots = 7)
            obj(Items.COINS_995, quantityRange = 20_000..80_000, slots = 5)
            obj(Items.GRAPES_NOTED, quantityRange = 250..300, slots = 5)
            obj(Items.MAGIC_LOGS_NOTED, quantity = 50, slots = 5)
            obj(Items.DRAGON_BONES_NOTED, quantityRange = 15..20, slots = 4)
            obj(Items.DIAMOND_NOTED, quantityRange = 10..20, slots = 4)
            obj(Items.DRAGONSTONE_NOTED, quantityRange = 2..3, slots = 3)
            osrs(22118, slots = 3)
            table(Rare.rareTable, slots = 5)
            // Beside the seed table (Wiki: snapdragon 1/112.3 and torstol 1/118.7 with both together).
            obj(Items.SNAPDRAGON_SEED, slots = 1)
            obj(Items.TORSTOL_SEED, slots = 1)
        }
        tertiary("head", 50) { obj(Items.VORKATHS_HEAD, slots = 1) }
        tertiary("elite_clue", 65) { obj(Items.CLUE_SCROLL_ELITE, slots = 1) }
        tertiary("necklace", 1000) { osrs(22111, slots = 1) }
        tertiary("jar", 3000) { osrs(22106, slots = 1) }
        tertiary("draconic_visage", 5000) { obj(Items.DRACONIC_VISAGE, slots = 1) }
        tertiary("skeletal_visage", 5000) { osrs(22006, slots = 1) }
    }

BossIds.npc(VorkathFight.NPC_AWAKE)?.let { DropTableFactory.register(vorkathDrops, it) }
