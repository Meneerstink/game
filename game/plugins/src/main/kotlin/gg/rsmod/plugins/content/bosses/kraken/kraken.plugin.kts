package gg.rsmod.plugins.content.bosses.kraken

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.osrs
import gg.rsmod.plugins.content.bosses.tertiary
import gg.rsmod.plugins.content.bosses.kraken.KrakenRules.Kind
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Herbs
import gg.rsmod.plugins.content.drops.global.Seeds
import gg.rsmod.plugins.content.mechanics.hud.BossHpHud

/**
 * Kraken, his tentacles and the cave krakens (DONOR-2312-BAZEN-KLEIN). Fight: [KrakenFight]; cave and private pool: [KrakenCove];
 * tridents: [LieveMcCracken]. Stats and drops: OSRS Wiki (hitpoints here are real HP x10, the DSL rule); sounds: TSPS-241.
 * Pet: Pet kraken 1/3,000 (data/cfg/pets/pet_tiers.tsv).
 */

// ------------------------------------------------------------------ stats

BossIds.npc(Kind.KRAKEN.surfaced)?.let { kraken ->
    set_combat_def(npc = kraken) {
        configs {
            attackSpeed = Kind.KRAKEN.attackTicks
            attackStyle = StyleType.MAGIC
            respawnDelay = 0
        }
        aggro { neverAggro() }
        stats {
            hitpoints = 2550
            attack = 1
            strength = 1
            defence = 1
            magic = 1
            ranged = 1
        }
        bonuses {
            magicDamageBonus = 50
            defenceMagic = 130
            defenceRanged = 300
        }
        anims { death = BossIds.seq(Kind.KRAKEN.death) ?: -1 }
        slayer {
            level = 87
            experience = 255.0
        }
    }
    NpcCombatAudio.register(NpcCombatAudio.Row(id = kraken, name = "Kraken", attack = emptyList(), defend = 859, death = 858))
    BossHpHud.providers += { viewer ->
        (BossFights.of(viewer) ?: BossFights.roomOf(viewer.tile)?.fight).let { it as? KrakenFight }?.kraken
            ?.let { BossHpHud.Bar(it, it.getCurrentLifepoints(), it.getMaximumLifepoints()) }
    }
}

BossIds.npc(Kind.TENTACLE.surfaced)?.let { tentacle ->
    set_combat_def(npc = tentacle) {
        configs {
            attackSpeed = Kind.TENTACLE.attackTicks
            attackStyle = StyleType.MAGIC
            respawnDelay = 0
        }
        aggro { neverAggro() }
        stats {
            hitpoints = 1200
            attack = 1
            strength = 1
            defence = 1
            magic = 1
            ranged = 150
        }
        bonuses {
            magicDamageBonus = 40
            defenceMagic = -15
            defenceRanged = 270
        }
        anims {
            block = BossIds.seq(3619) ?: -1
            death = BossIds.seq(Kind.TENTACLE.death) ?: -1
        }
    }
    NpcCombatAudio.register(NpcCombatAudio.Row(id = tentacle, name = "Enormous Tentacle", attack = emptyList(), defend = 859, death = 982))
}

BossIds.npc(Kind.CAVE_KRAKEN.surfaced)?.let { kraken ->
    set_combat_def(npc = kraken) {
        configs {
            attackSpeed = Kind.CAVE_KRAKEN.attackTicks
            attackStyle = StyleType.MAGIC
            respawnDelay = 0
        }
        aggro { neverAggro() }
        stats {
            hitpoints = 1250
            attack = 1
            strength = 1
            defence = 150
            magic = 120
            ranged = 1
        }
        bonuses {
            defenceMagic = -63
            defenceRanged = 100
        }
        anims {
            block = BossIds.seq(3990) ?: -1
            death = BossIds.seq(Kind.CAVE_KRAKEN.death) ?: -1
        }
        slayer {
            level = 87
            experience = 125.0
        }
    }
    NpcCombatAudio.register(NpcCombatAudio.Row(id = kraken, name = "Cave kraken", attack = emptyList(), defend = 859, death = 858))
}

for (kind in Kind.values()) {
    BossIds.npc(kind.surfaced)?.let { surfaced ->
        on_npc_combat(npc = surfaced) { }
        on_npc_pre_death(surfaced) { BossFights.npcDeath(npc) }
        on_npc_death(surfaced) {
            val fight = BossFights.of(npc) as? KrakenFight ?: return@on_npc_death
            if (kind != Kind.TENTACLE) (npc.damageMap.getMostDamage() as? Player)?.let { DropTableFactory.getDrop(world, it, npc.id, fight.lootTile(npc, it)) }
            fight.gone(npc)
        }
    }
    BossIds.npc(kind.whirlpool)?.let { whirlpool ->
        // The distance also counts for an explosive thrown at it.
        on_npc_option(npc = whirlpool, option = "disturb", lineOfSightDistance = KrakenRules.REACH) {
            val npc = player.getInteractingNpc()
            (BossFights.of(npc) as? KrakenFight)?.disturb(player, npc)
        }
        KrakenFight.EXPLOSIVES.forEach { explosive ->
            on_item_on_npc(item = explosive, npc = whirlpool) {
                val npc = player.getInteractingNpc()
                (BossFights.of(npc) as? KrakenFight)?.throwExplosive(player, npc, explosive)
            }
        }
    }
}

// ------------------------------------------------------------------ the cove

if (KrakenFight.ready()) {
    KrakenCove.open()
    set_multi_combat_region(KrakenCove.REGION)
    KrakenCove.WATERFIENDS.forEach { (x, z) -> spawn_npc(npc = Npcs.WATERFIEND, x = x, z = z, walkRadius = 4) }
    BossIds.npc(LieveMcCracken.NPC)?.let { spawn_npc(npc = it, x = LieveMcCracken.TILE.x, z = LieveMcCracken.TILE.z) }
    // The mouth of the cove on the surface (OSRS square 9016: loc 30177 at 2277,3611); our rev 667 coast has bare ground there.
    BossIds.loc(KrakenCove.LOC_CAVE_IN)?.let { spawn_obj(obj = it, x = KrakenCove.MOUTH.x, z = KrakenCove.MOUTH.z) }
}

BossIds.npc(LieveMcCracken.NPC)?.let { lieve ->
    on_npc_option(npc = lieve, option = "talk-to") { player.queue { LieveMcCracken.talk(this) } }
    on_any_item_on_npc(lieve) {
        val slot = player.getInteractingItemSlot()
        player.queue { LieveMcCracken.give(this, slot) }
    }
}

BossIds.loc(KrakenCove.LOC_CAVE_IN)?.let { on_obj_option(obj = it, option = "enter") { KrakenCove.crawl(player, inside = true) } }
BossIds.loc(KrakenCove.LOC_CAVE_OUT)?.let { on_obj_option(obj = it, option = "leave") { KrakenCove.crawl(player, inside = false) } }
BossIds.loc(KrakenCove.LOC_CREVICE_IN)?.let {
    on_obj_option(obj = it, option = "enter") { KrakenCove.enter(player) }
    on_obj_option(obj = it, option = "private") { KrakenCove.enterPrivate(player) }
    on_obj_option(obj = it, option = "peek") { KrakenCove.peek(player) }
}
BossIds.loc(KrakenCove.LOC_CREVICE_OUT)?.let { on_obj_option(obj = it, option = "use") { KrakenCove.leave(player) } }

/** The waterfiends of the cove belong to Lieve as well. */
world.plugins.bindCanAttack { attacker, target ->
    if (target !is Npc || target.id != Npcs.WATERFIEND || attacker !is Player || !KrakenCove.inCave(target.tile) || KrakenCove.onWaterfiendTask(attacker)) {
        true
    } else {
        if (world.plugins.notifyAttackRefusal) KrakenCove.refuse(attacker, KrakenCove.LEAVE_WATERFIEND)
        false
    }
}

// ------------------------------------------------------------------ drops

/** OSRS Wiki "Kraken": out of 128 with a line of 1.75, so every slot counts four times here. */
val krakenDrops =
    DropTableFactory.build {
        main {
            total(512)
            // weapons and armour
            obj(Items.MYSTIC_WATER_STAFF, slots = 12)
            obj(Items.RUNE_WARHAMMER, slots = 8)
            obj(Items.RUNE_LONGSWORD, slots = 8)
            obj(Items.MYSTIC_ROBE_TOP, slots = 4)
            obj(Items.MYSTIC_ROBE_BOTTOM, slots = 4)
            // runes
            obj(Items.WATER_RUNE, quantity = 400, slots = 40)
            obj(Items.MIST_RUNE, quantity = 100, slots = 16)
            obj(Items.CHAOS_RUNE, quantity = 200, slots = 40)
            obj(Items.DEATH_RUNE, quantity = 150, slots = 40)
            obj(Items.BLOOD_RUNE, quantity = 60, slots = 40)
            obj(Items.SOUL_RUNE, quantity = 50, slots = 28)
            // seeds
            obj(Items.WATERMELON_SEED, quantity = 24, slots = 12)
            obj(Items.TORSTOL_SEED, quantity = 2, slots = 4)
            obj(Items.MAGIC_SEED, slots = 4)
            // materials
            obj(Items.SEAWEED_NOTED, quantity = 125, slots = 12)
            obj(Items.BATTLESTAFF_NOTED, quantity = 10, slots = 16)
            obj(Items.UNPOWERED_ORB_NOTED, quantity = 50, slots = 8)
            obj(Items.DIAMOND_NOTED, quantity = 8, slots = 4)
            obj(Items.OAK_PLANK_NOTED, quantity = 60, slots = 12)
            obj(Items.RUNE_BAR, quantity = 2, slots = 4)
            obj(Items.RAW_SHARK_NOTED, quantity = 50, slots = 8)
            obj(Items.RAW_MONKFISH_NOTED, quantity = 100, slots = 8)
            obj(Items.GRIMY_SNAPDRAGON_NOTED, quantity = 6, slots = 8)
            // other
            obj(Items.COINS_995, quantityRange = 10_000..19_999, slots = 60)
            obj(Items.SHARK, quantity = 5, slots = 28)
            obj(Items.PIRATE_BOOTS, slots = 16)
            obj(Items.SANFEW_SERUM_4, quantity = 2, slots = 16)
            obj(Items.EDIBLE_SEAWEED, quantity = 5, slots = 12)
            obj(Items.HARPOON, slots = 4)
            obj(Items.BUCKET, slots = 4)
            obj(Items.CRYSTAL_KEY, slots = 4)
            obj(Items.RUSTY_SWORD, slots = 7)
            obj(Items.ANTIPOISON_4_NOTED_5953, quantity = 2, slots = 8)
            obj(Items.DRAGONSTONE_RING, slots = 4)
            table(Gems.gemTable, slots = 8)
            nothing(1)
        }
        tertiary("trident", 512) { obj(Items.TRIDENT_OF_THE_SEAS_FULL, slots = 1) }
        tertiary("tentacle", 400) { obj(Items.KRAKEN_TENTACLE, slots = 1) }
        tertiary("elite_clue", 500) { obj(Items.CLUE_SCROLL_ELITE, slots = 1) }
        tertiary("jar", 1000) { osrs(12007, slots = 1) }
    }

/** OSRS Wiki "Cave kraken": out of 200 with a line of 6.5, so every slot counts twice. The Brimstone key belongs to Konar, who is not here. */
val caveKrakenDrops =
    DropTableFactory.build {
        main {
            total(400)
            // weapons and armour
            obj(Items.STAFF_OF_WATER, slots = 8)
            obj(Items.RUNE_MED_HELM, slots = 13)
            obj(Items.ADAMANT_SPEAR, slots = 8)
            obj(Items.RUNE_WARHAMMER, slots = 8)
            obj(Items.BATTLESTAFF, slots = 8)
            obj(Items.WATER_BATTLESTAFF, slots = 8)
            obj(Items.MYSTIC_WATER_STAFF, slots = 4)
            obj(Items.UNCHARGED_TRIDENT, slots = 2)
            // runes
            obj(Items.STEAM_RUNE, quantity = 7, slots = 12)
            obj(Items.WATER_RUNE, quantity = 15, slots = 20)
            obj(Items.WATER_RUNE, quantity = 30, slots = 20)
            obj(Items.WATER_RUNE, quantity = 75, slots = 20)
            obj(Items.FIRE_RUNE, quantity = 30, slots = 20)
            obj(Items.DEATH_RUNE, quantity = 30, slots = 32)
            obj(Items.CHAOS_RUNE, quantity = 50, slots = 32)
            obj(Items.BLOOD_RUNE, quantity = 5, slots = 16)
            // herbs and seeds
            table(Herbs.minorHerbTable, slots = 12)
            table(Seeds.rareSeedTable, slots = 12)
            // other
            obj(Items.OLD_BOOT, slots = 8)
            obj(Items.SWAMP_TAR, quantity = 60, slots = 8)
            obj(Items.SEAWEED_NOTED, quantity = 30, slots = 12)
            obj(Items.COINS_995, quantityRange = 120..300, slots = 20)
            obj(Items.RAW_LOBSTER_NOTED, quantity = 3, slots = 8)
            obj(Items.WATER_ORB_NOTED, quantity = 2, slots = 8)
            obj(Items.OYSTER, slots = 8)
            obj(Items.SWORDFISH, quantity = 2, slots = 12)
            obj(Items.SHARK, slots = 12)
            obj(Items.ANTIPOISON_4_NOTED_5953, slots = 12)
            obj(Items.VIAL_OF_WATER_NOTED, quantity = 50, slots = 8)
            obj(Items.WATER_TALISMAN, slots = 8)
            table(Gems.gemTable, slots = 12)
            nothing(9)
        }
        tertiary("bucket", 240) { obj(Items.BUCKET, slots = 1) }
        tertiary("tentacle", 1200) { obj(Items.KRAKEN_TENTACLE, slots = 1) }
        tertiary("hard_clue", 100) { obj(Items.CLUE_SCROLL_HARD, slots = 1) }
        tertiary("elite_clue", 1200) { obj(Items.CLUE_SCROLL_ELITE, slots = 1) }
    }

BossIds.npc(Kind.KRAKEN.surfaced)?.let { DropTableFactory.register(krakenDrops, it) }
BossIds.npc(Kind.CAVE_KRAKEN.surfaced)?.let { DropTableFactory.register(caveKrakenDrops, it) }
