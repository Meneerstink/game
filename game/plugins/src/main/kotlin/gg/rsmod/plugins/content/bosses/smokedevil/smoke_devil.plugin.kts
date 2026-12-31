package gg.rsmod.plugins.content.bosses.smokedevil

import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.osrs
import gg.rsmod.plugins.content.bosses.tertiary
import gg.rsmod.plugins.content.combat.attack.NpcAttacks
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Herbs
import gg.rsmod.plugins.content.drops.global.Rare

/**
 * Smoke devils and the Thermonuclear smoke devil (DONOR-2312-BAZEN-KLEIN). Dungeon, doors and the attack rows: [SmokeDevilDungeon].
 * Stats and drops: OSRS Wiki (hitpoints here are real HP x10, the DSL rule); sounds: the dust devil family already in the cache.
 * Pet: Pet smoke devil 1/3,000 (data/cfg/pets/pet_tiers.tsv).
 */

// ------------------------------------------------------------------ stats and attacks

val thermy = BossIds.npc(SmokeDevilDungeon.NPC_THERMY)
val smokeDevil = BossIds.npc(SmokeDevilDungeon.NPC_SMOKE_DEVIL)

thermy?.let { id ->
    set_combat_def(npc = id) {
        configs {
            attackSpeed = 2
            attackStyle = StyleType.RANGED
            respawnDelay = 15
        }
        aggro { neverAggro() }
        stats {
            hitpoints = 2400
            attack = 230
            strength = 220
            defence = 360
            magic = 1
            ranged = 310
        }
        bonuses {
            defenceStab = 11
            defenceSlash = 4
            defenceCrush = 9
            defenceMagic = 800
            defenceRanged = 900
        }
        anims {
            block = BossIds.seq(SmokeDevilDungeon.SEQ_BLOCK) ?: -1
            death = BossIds.seq(SmokeDevilDungeon.SEQ_DEATH) ?: -1
        }
        slayer {
            assignment = SlayerAssignment.SMOKE_DEVILS
            level = 93
            experience = 240.0
        }
    }
    NpcAttacks.register(SmokeDevilDungeon.attackRow(id, "Thermonuclear smoke devil", SmokeDevilDungeon.DEF_THERMY, SmokeDevilDungeon.MAX_THERMY))
    NpcCombatAudio.register(NpcCombatAudio.Row(id = id, name = "Thermonuclear smoke devil", attack = listOf(NpcCombatAudio.Sound(id = 10310)), defend = 10311, death = 10312))
}

smokeDevil?.let { id ->
    set_combat_def(npc = id) {
        configs {
            attackSpeed = 4
            attackStyle = StyleType.RANGED
            respawnDelay = 7
        }
        aggro { neverAggro() }
        stats {
            hitpoints = 1850
            attack = 140
            strength = 130
            defence = 275
            magic = 1
            ranged = 195
        }
        bonuses {
            defenceMagic = 600
            defenceRanged = 44
        }
        anims {
            block = BossIds.seq(SmokeDevilDungeon.SEQ_BLOCK) ?: -1
            death = BossIds.seq(SmokeDevilDungeon.SEQ_DEATH) ?: -1
        }
        slayer {
            assignment = SlayerAssignment.SMOKE_DEVILS
            level = 93
            experience = 185.0
        }
    }
    NpcAttacks.register(SmokeDevilDungeon.attackRow(id, "Smoke devil", SmokeDevilDungeon.DEF_SMOKE_DEVIL, SmokeDevilDungeon.MAX_SMOKE_DEVIL))
    NpcCombatAudio.register(NpcCombatAudio.Row(id = id, name = "Smoke devil", attack = listOf(NpcCombatAudio.Sound(id = 10310)), defend = 10311, death = 10312))
}

/** OSRS Wiki: the boss's smoke has 100% prayer penetration. */
NpcAttacks.onHitRoll(SmokeDevilDungeon.DEF_THERMY) { _, _, roll -> roll.landHit = roll.landsIgnoringPrayer }

// ------------------------------------------------------------------ the dungeon

if (SmokeDevilDungeon.ready()) {
    SmokeDevilDungeon.REGIONS.forEach { set_multi_combat_region(it) }
    thermy?.let { spawn_npc(npc = it, x = SmokeDevilDungeon.THERMY.x, z = SmokeDevilDungeon.THERMY.z, walkRadius = 6) }
    smokeDevil?.let { id -> SmokeDevilDungeon.SMOKE_DEVILS.forEach { (x, z) -> spawn_npc(npc = id, x = x, z = z, walkRadius = 4) } }
    BossIds.npc(SmokeDevilDungeon.NPC_BREIVE)?.let { spawn_npc(npc = it, x = SmokeDevilDungeon.BREIVE.x, z = SmokeDevilDungeon.BREIVE.z) }
    // The smoky cave on the surface (OSRS square 9517: loc 30176 at 2411,3061); our rev 667 coast south of Castle Wars has no cave there.
    BossIds.loc(SmokeDevilDungeon.LOC_SMOKY_CAVE)?.let { spawn_obj(obj = it, x = SmokeDevilDungeon.MOUTH.x, z = SmokeDevilDungeon.MOUTH.z) }
    // The rev 667 jungle plants (2x2) that grow through the cave, on Breive's tile and across the way in.
    on_world_init {
        SmokeDevilDungeon.PLANTS.forEach { tile ->
            world.getObject(tile, ObjectType.INTERACTABLE)?.takeIf { it.id == SmokeDevilDungeon.LOC_PLANT }?.let { world.remove(it) }
        }
    }
}

BossIds.npc(SmokeDevilDungeon.NPC_BREIVE)?.let { breive ->
    on_npc_option(npc = breive, option = "talk-to") {
        player.queue {
            chatNpc("Don't go *cough* in there without a facemask. The devils only *wheeze* come out for those I've sent after them.", npc = breive)
        }
    }
}

BossIds.loc(SmokeDevilDungeon.LOC_SMOKY_CAVE)?.let { on_obj_option(obj = it, option = "enter") { SmokeDevilDungeon.enter(player) } }
BossIds.loc(SmokeDevilDungeon.LOC_EXIT)?.let { on_obj_option(obj = it, option = "use") { SmokeDevilDungeon.leave(player) } }
BossIds.loc(SmokeDevilDungeon.LOC_LAIR_IN)?.let {
    on_obj_option(obj = it, option = "use") { SmokeDevilDungeon.enterLair(player) }
    on_obj_option(obj = it, option = "peek") { SmokeDevilDungeon.peek(player) }
}
BossIds.loc(SmokeDevilDungeon.LOC_LAIR_OUT)?.let { on_obj_option(obj = it, option = "use") { SmokeDevilDungeon.leaveLair(player) } }

/** The smoke: without a facemask or Slayer helmet the dungeon itself hurts (Kronos-184). */
val SMOKE_TIMER = TimerKey()

on_login { if (SmokeDevilDungeon.inDungeon(player.tile)) player.timers[SMOKE_TIMER] = SmokeDevilDungeon.SMOKE_TICKS }

SmokeDevilDungeon.REGIONS.forEach { region ->
    on_enter_region(region) { if (!player.timers.has(SMOKE_TIMER)) player.timers[SMOKE_TIMER] = SmokeDevilDungeon.SMOKE_TICKS }
    on_exit_region(region) { if (!SmokeDevilDungeon.inDungeon(player.tile)) player.timers.remove(SMOKE_TIMER) }
}

on_timer(SMOKE_TIMER) {
    if (!SmokeDevilDungeon.inDungeon(player.tile)) return@on_timer
    if (!SmokeDevilDungeon.masked(player) && !player.isDead()) {
        player.message("The smoke is choking you! You need a facemask in here.")
        player.hit(damage = SmokeDevilDungeon.SMOKE_DAMAGE)
    }
    player.timers[SMOKE_TIMER] = SmokeDevilDungeon.SMOKE_TICKS
}

/** Breive's devils are for Slayers on a smoke devil task; the boss once more for the Western Provinces diary. */
world.plugins.bindCanAttack { attacker, target ->
    if (target !is Npc || attacker !is Player || (target.id != thermy && target.id != smokeDevil) || !SmokeDevilDungeon.inDungeon(target.tile) ||
        SmokeDevilDungeon.mayAttack(attacker, thermy = target.id == thermy)
    ) {
        true
    } else {
        if (world.plugins.notifyAttackRefusal) attacker.message(SmokeDevilDungeon.STICK_TO_TASK)
        false
    }
}

// ------------------------------------------------------------------ drops

/** OSRS Wiki "Thermonuclear smoke devil": out of 107; raw shark 5/856 and the shark lure 3/856 share one slot, so every slot counts eight times. */
val thermyDrops =
    DropTableFactory.build {
        guaranteed { obj(Items.ASHES) }
        main {
            total(856)
            // weapons and armour
            obj(Items.RUNE_DAGGER, slots = 40)
            obj(Items.RUNE_CHAINBODY, slots = 32)
            obj(Items.RED_DHIDE_BODY, slots = 24)
            obj(Items.RUNE_BATTLEAXE, slots = 24)
            obj(Items.MYSTIC_AIR_STAFF, slots = 24)
            obj(Items.MYSTIC_FIRE_STAFF, slots = 24)
            obj(Items.RUNE_SCIMITAR, slots = 16)
            obj(Items.RUNE_KNIFE_P_5667, quantity = 50, slots = 8)
            obj(Items.DRAGON_SCIMITAR, slots = 8)
            obj(Items.ANCIENT_STAFF, slots = 8)
            // runes and ammunition
            obj(Items.SMOKE_RUNE, quantity = 100, slots = 80)
            obj(Items.AIR_RUNE, quantity = 300, slots = 64)
            obj(Items.SOUL_RUNE, quantity = 100, slots = 64)
            obj(Items.RUNE_ARROW, quantity = 100, slots = 16)
            // consumables
            obj(Items.UGTHANKI_KEBAB, quantity = 3, slots = 8)
            obj(Items.TUNA_POTATO, quantity = 3, slots = 24)
            obj(Items.SANFEW_SERUM_4, quantity = 2, slots = 24)
            obj(Items.PRAYER_POTION_4, quantity = 2, slots = 8)
            // resources
            obj(Items.PURE_ESSENCE_NOTED, quantity = 300, slots = 16)
            obj(Items.MOLTEN_GLASS_NOTED, quantity = 100, slots = 16)
            obj(Items.MITHRIL_BAR_NOTED, quantity = 20, slots = 16)
            obj(Items.MAGIC_LOGS_NOTED, quantity = 20, slots = 16)
            obj(Items.GOLD_ORE_NOTED, quantity = 200, slots = 16)
            obj(Items.DIAMOND_NOTED, quantity = 10, slots = 8)
            obj(Items.RAW_SHARK_NOTED, quantity = 30, slots = 5)
            osrs(30900, slots = 3, quantity = 60) // Shark lure
            // other
            obj(Items.COINS_995, quantityRange = 10_000..19_999, slots = 120)
            obj(Items.TINDERBOX_590, slots = 8)
            obj(Items.FIRE_TALISMAN, slots = 8)
            obj(Items.DESERT_GOAT_HORN_NOTED, quantity = 50, slots = 16)
            obj(Items.GRIMY_TOADFLAX_NOTED, quantity = 15, slots = 16)
            obj(Items.ONYX_BOLT_TIPS, quantity = 12, slots = 16)
            obj(Items.SNAPDRAGON_SEED, quantity = 2, slots = 16)
            obj(Items.RANARR_SEED, quantity = 2, slots = 16)
            obj(Items.GRAPES_NOTED, quantity = 100, slots = 8)
            obj(Items.MAGIC_SEED, slots = 8)
            obj(Items.DRAGONSTONE_RING, slots = 8)
            obj(Items.CRYSTAL_KEY, slots = 8)
            table(Gems.gemTable, slots = 16)
        }
        tertiary("occult", 350) { obj(Items.OCCULT_NECKLACE, slots = 1) }
        tertiary("smoke_battlestaff", 512) { obj(Items.SMOKE_BATTLESTAFF, slots = 1) }
        tertiary("dragon_chainbody", 2000) { obj(Items.DRAGON_CHAINBODY_3140, slots = 1) }
        tertiary("hard_clue", 96) { obj(Items.CLUE_SCROLL_HARD, slots = 1) }
        tertiary("elite_clue", 500) { obj(Items.CLUE_SCROLL_ELITE, slots = 1) }
        tertiary("jar", 2000) { osrs(25524, slots = 1) }
    }

/** OSRS Wiki "Smoke devil": out of 128. The Brimstone key belongs to Konar, who is not here. */
val smokeDevilDrops =
    DropTableFactory.build {
        guaranteed { obj(Items.ASHES) }
        main {
            total(128)
            // weapons and armour
            obj(Items.ADAMANT_BATTLEAXE, slots = 3)
            obj(Items.RUNE_DAGGER, slots = 3)
            obj(Items.AIR_BATTLESTAFF, slots = 3)
            obj(Items.BLACK_DHIDE_VAMBRACES, slots = 3)
            obj(Items.FIRE_BATTLESTAFF, slots = 3)
            obj(Items.MITHRIL_PLATESKIRT, slots = 2)
            obj(Items.RUNE_FULL_HELM, slots = 2)
            obj(Items.RUNE_CHAINBODY, slots = 2)
            obj(Items.RED_DHIDE_BODY, slots = 1)
            // runes and ammunition
            obj(Items.SMOKE_RUNE, quantity = 15, slots = 11)
            obj(Items.SMOKE_RUNE, quantity = 40, slots = 5)
            obj(Items.RUNITE_BOLTS, quantity = 15, slots = 5)
            obj(Items.FIRE_RUNE, quantity = 37, slots = 4)
            obj(Items.AIR_RUNE, quantity = 37, slots = 4)
            obj(Items.SOUL_RUNE, quantity = 10, slots = 4)
            obj(Items.FIRE_RUNE, quantity = 150, slots = 2)
            obj(Items.RUNE_ARROW, quantity = 24, slots = 2)
            // herbs: 18/128, two times out of three one herb, else two
            table(Herbs.minorHerbTable, slots = 12)
            table(Herbs.minorHerbTable, slots = 6, rolls = 2)
            // coins
            obj(Items.COINS_995, quantity = 750, slots = 12)
            obj(Items.COINS_995, quantity = 80, slots = 7)
            obj(Items.COINS_995, quantity = 300, slots = 3)
            // other
            obj(Items.SHARK, slots = 6)
            obj(Items.STEEL_BAR, quantity = 2, slots = 3)
            obj(Items.MAGIC_LOGS_NOTED, quantity = 5, slots = 3)
            obj(Items.COAL_NOTED, quantity = 15, slots = 3)
            obj(Items.ADAMANT_BAR, slots = 2)
            obj(Items.CROSSBOW_STRING, slots = 2)
            obj(Items.UGTHANKI_KEBAB, quantity = 3, slots = 2)
            table(Rare.rareTable, slots = 4)
            table(Gems.gemTable, slots = 4)
        }
        tertiary("occult", 512) { obj(Items.OCCULT_NECKLACE, slots = 1) }
        tertiary("dragon_chainbody", 32768) { obj(Items.DRAGON_CHAINBODY_3140, slots = 1) }
        tertiary("hard_clue", 128) { obj(Items.CLUE_SCROLL_HARD, slots = 1) }
        tertiary("elite_clue", 750) { obj(Items.CLUE_SCROLL_ELITE, slots = 1) }
    }

thermy?.let { id ->
    DropTableFactory.register(thermyDrops, id)
    on_npc_death(id) { DropTableFactory.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile) }
}
smokeDevil?.let { id ->
    DropTableFactory.register(smokeDevilDrops, id)
    on_npc_death(id) { DropTableFactory.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile) }
}
