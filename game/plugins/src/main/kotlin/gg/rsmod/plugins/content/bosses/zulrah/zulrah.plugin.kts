package gg.rsmod.plugins.content.bosses.zulrah

import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRetrieval
import gg.rsmod.plugins.content.bosses.osrs
import gg.rsmod.plugins.content.bosses.rolls
import gg.rsmod.plugins.content.bosses.tertiary
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Rare
import gg.rsmod.plugins.content.inter.bank.openDepositBox
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport

/**
 * Zulrah (DONOR-2312-BAZEN-KLEIN). Fight: [ZulrahFight]; village and boat: [ZulrahShrine]. Stats, drops and rules: OSRS Wiki "Zulrah"
 * (hitpoints here are real HP x10, the DSL rule); sounds: TSPS-241. Pet: Pet snakeling 1/4,000 (data/cfg/pets/pet_tiers.tsv).
 */
BossRetrieval.register(ZulrahFight.PRIESTESS)
on_login { ZulrahResurrection.loggedIn(player) }

// ------------------------------------------------------------------ stats

BossIds.npc(2042)?.let { zulrah ->
    set_combat_def(npc = zulrah) {
        configs {
            attackSpeed = 3
            attackStyle = StyleType.RANGED
            respawnDelay = 0
            poisonImmune = true
            venomImmune = true
        }
        aggro { neverAggro() }
        stats {
            hitpoints = 5000
            attack = 1
            strength = 1
            defence = 300
            magic = 300
            ranged = 300
        }
        bonuses {
            attackMagic = 50
            magicDamageBonus = 20
            attackRanged = 50
            rangedStrengthBonus = 20
            // The magic and ranged defence follow the form, see ZulrahFight.applyForm; it rises green.
            defenceMagic = -45
            defenceRanged = 50
        }
        anims { death = BossIds.seq(5804) ?: -1 }
        slayer { experience = 500.0 }
    }
    NpcCombatAudio.register(NpcCombatAudio.Row(id = zulrah, name = "Zulrah", attack = emptyList(), defend = 796, death = 795))
    on_npc_pre_death(zulrah) { BossFights.npcDeath(npc) }
    on_npc_death(zulrah) {
        val fight = BossFights.of(npc) as? ZulrahFight ?: return@on_npc_death
        // OSRS: the loot lands under the player, not in the swamp.
        DropTableFactory.getDrop(world, fight.player, npc.id, fight.player.tile)
        fight.openExit()
    }
}

listOf(ZulrahFight.NPC_SNAKELING_MELEE, ZulrahFight.NPC_SNAKELING_MAGIC).forEach { osrs ->
    val id = BossIds.npc(osrs) ?: return@forEach
    set_combat_def(npc = id) {
        configs {
            attackSpeed = ZulrahRules.SNAKELING_SPEED
            attackStyle = if (osrs == ZulrahFight.NPC_SNAKELING_MAGIC) StyleType.MAGIC else StyleType.CRUSH
            respawnDelay = 0
            poisonImmune = true
            venomImmune = true
        }
        aggro { neverAggro() }
        // OSRS Wiki "Snakeling" (melee 140/138 with +120 attack, magic 185 with +80 magic; every defence bonus -40).
        val mage = osrs == ZulrahFight.NPC_SNAKELING_MAGIC
        stats {
            hitpoints = 10
            attack = if (mage) 1 else 140
            strength = if (mage) 1 else 138
            defence = 1
            magic = if (mage) 185 else 1
            ranged = 1
        }
        bonuses {
            attackBonus = if (mage) 0 else 120
            attackMagic = if (mage) 80 else 0
            magicDamageBonus = if (mage) -20 else 0
            defenceStab = -40
            defenceSlash = -40
            defenceCrush = -40
            defenceMagic = -40
            defenceRanged = -40
        }
        anims { death = BossIds.seq(2408) ?: -1 }
    }
    NpcCombatAudio.register(NpcCombatAudio.Row(id = id, name = "Snakeling", attack = emptyList(), defend = -1, death = 795))
}

// The fight drives all of them itself; the general attack loop stays out of it.
listOf(2042, ZulrahFight.NPC_SNAKELING_MELEE, ZulrahFight.NPC_SNAKELING_MAGIC).mapNotNull(BossIds::npc).forEach { on_npc_combat(npc = it) { } }

// ------------------------------------------------------------------ Zul-Andra

if (BossIds.region(8751) != null) {
    data class Villager(val osrs: Int, val x: Int, val z: Int, val radius: Int, val direction: Direction = Direction.SOUTH)
    // Spawns: TSPS-241 npc-spawns.json (recorded in OSRS); Broken Handz stands beside his telescope.
    listOf(
        Villager(1616, 2192, 3055, 0, Direction.EAST), Villager(2038, 2189, 3069, 0), Villager(2039, 2194, 3059, 1), Villager(2040, 2197, 3061, 1),
        Villager(2034, 2199, 3055, 1), Villager(2036, 2201, 3048, 1), Villager(2035, 2204, 3050, 0), Villager(2037, 2210, 3056, 1),
        Villager(ZulrahFight.NPC_PRIESTESS, 2212, 3057, 0),
    ).forEach { v -> BossIds.npc(v.osrs)?.let { spawn_npc(npc = it, x = v.x, z = v.z, walkRadius = v.radius, direction = v.direction) } }
}

fun talk(osrs: Int, conversation: suspend (QueueTask) -> Unit) {
    BossIds.npc(osrs)?.let { id -> on_npc_option(npc = id, option = "talk-to") { player.queue { conversation(this) } } }
}
talk(1616, ZulrahShrine::highPriestess)
talk(ZulrahFight.NPC_PRIESTESS, ZulrahShrine::priestess)
talk(2034, ZulAndraVillagers::urgish)
talk(2035, ZulAndraVillagers::cheray)
talk(2036, ZulAndraVillagers::gutusolly)
talk(2037, ZulAndraVillagers::sacrifice)
talk(2038, ZulAndraVillagers::onan)
talk(2039, ZulAndraVillagers::soldier)
talk(2040, ZulAndraVillagers::soldier)
talk(2041, ZulAndraVillagers::handz)
BossIds.npc(ZulrahFight.NPC_PRIESTESS)?.let { id -> on_npc_option(npc = id, option = "collect") { player.queue { ZulrahShrine.collect(this) } } }

BossIds.loc(ZulrahFight.LOC_BOAT)?.let { boat ->
    if (BossIds.region(8751) != null) spawn_obj(obj = boat, x = 2214, z = 3056, type = 11, rot = 1)
    on_obj_option(obj = boat, option = "board") { ZulrahShrine.board(player, quick = false) }
    on_obj_option(obj = boat, option = "quick-board") { ZulrahShrine.board(player, quick = true) }
}

// ------------------------------------------------------------------ ways out

BossIds.loc(ZulrahFight.LOC_EXIT)?.let { scroll ->
    on_obj_option(obj = scroll, option = "read") {
        val reader = player
        reader.queue {
            if (options("Yes.", "No.", title = "Leave Zulrah's shrine?") == 1) {
                reader.canTeleport(TeleportType.SCROLL) { reader.teleport(Landing.resolve(world.collision, ZulrahFight.ZUL_ANDRA), TeleportType.SCROLL) }
            }
        }
    }
}

BossIds.item(12938)?.let { scroll ->
    on_item_option(item = scroll, option = "teleport") {
        val reader = player
        val slot = reader.getInteractingItemSlot()
        if (BossIds.region(8751) == null) return@on_item_option
        reader.canTeleport(TeleportType.SCROLL) {
            if (reader.inventory.remove(item = scroll, amount = 1, beginSlot = slot).hasSucceeded())
                reader.teleport(Landing.resolve(reader.world.collision, ZulrahFight.ZUL_ANDRA), TeleportType.SCROLL)
        }
    }
}

// ------------------------------------------------------------------ drops (OSRS Wiki drop table: two rolls a kill, 249 slots)

val zulrahDrops =
    DropTableFactory.build {
        guaranteed { obj(Items.ZULRAHS_SCALES, quantityRange = 100..299) }
        rolls("unique", 2) {
            total(1024)
            obj(Items.TANZANITE_FANG, slots = 1)
            obj(Items.MAGIC_FANG, slots = 1)
            obj(Items.SERPENTINE_VISAGE, slots = 1)
            obj(Items.UNCUT_ONYX, slots = 1)
            nothing(1020)
        }
        rolls("main", 2) {
            total(249)
            // weapons and armour
            obj(Items.BATTLESTAFF_NOTED, quantity = 10, slots = 10)
            obj(Items.DRAGON_MED_HELM, slots = 2)
            obj(Items.DRAGON_HALBERD, slots = 2)
            // runes
            obj(Items.DEATH_RUNE, quantity = 250, slots = 12)
            obj(Items.LAW_RUNE, quantity = 200, slots = 12)
            obj(Items.CHAOS_RUNE, quantity = 400, slots = 12)
            // herbs and seeds
            obj(Items.CLEAN_SNAPDRAGON_NOTED, quantity = 10, slots = 2)
            obj(Items.CLEAN_DWARF_WEED_NOTED, quantity = 30, slots = 2)
            obj(Items.CLEAN_TOADFLAX_NOTED, quantity = 25, slots = 2)
            obj(Items.CLEAN_TORSTOL_NOTED, quantity = 10, slots = 2)
            obj(Items.PALM_TREE_SEED, slots = 6)
            obj(Items.PAPAYA_TREE_SEED, quantity = 3, slots = 6)
            obj(Items.CALQUAT_TREE_SEED, quantity = 2, slots = 6)
            obj(Items.MAGIC_SEED, slots = 4)
            obj(Items.TOADFLAX_SEED, quantity = 2, slots = 2)
            obj(Items.SNAPDRAGON_SEED, slots = 2)
            obj(Items.DWARF_WEED_SEED, quantity = 2, slots = 2)
            obj(Items.TORSTOL_SEED, slots = 2)
            obj(Items.SPIRIT_SEED, slots = 1)
            // resources
            obj(Items.SNAKESKIN_NOTED, quantity = 35, slots = 11)
            obj(Items.RUNITE_ORE_NOTED, quantity = 2, slots = 11)
            obj(Items.PURE_ESSENCE_NOTED, quantity = 1500, slots = 10)
            // Wiki: the flax drop is replaced by a mutagen in 20 of 5,264 cases.
            table({
                main {
                    total(5264)
                    osrs(13200, slots = 10)
                    osrs(13201, slots = 10)
                    obj(Items.FLAX_NOTED, quantity = 1000, slots = 5244)
                }
            }, slots = 10, label = "Flax")
            obj(Items.YEW_LOGS_NOTED, quantity = 35, slots = 10)
            obj(Items.ADAMANT_BAR_NOTED, quantity = 20, slots = 8)
            obj(Items.COAL_NOTED, quantity = 200, slots = 8)
            obj(Items.DRAGON_BONES_NOTED, quantity = 12, slots = 8)
            obj(Items.MAHOGANY_LOGS_NOTED, quantity = 50, slots = 8)
            // other
            table({
                main {
                    total(24)
                    obj(Items.RAW_SHARK_NOTED, quantity = 35, slots = 9)
                    osrs(30900, quantity = 70, slots = 9)
                    obj(Items.MANTA_RAY_NOTED, quantity = 35, slots = 6)
                }
            }, slots = 12, label = "Fish")
            osrs(12938, quantity = 4, slots = 15)
            obj(Items.ANTIPOISON_4_NOTED_5953, quantity = 10, slots = 9)
            obj(Items.DRAGON_BOLT_TIPS, quantity = 12, slots = 8)
            obj(Items.GRAPES_NOTED, quantity = 250, slots = 6)
            obj(Items.COCONUT_NOTED, quantity = 20, slots = 6)
            obj(Items.SWAMP_TAR, quantity = 1000, slots = 5)
            obj(Items.ZULRAHS_SCALES, quantity = 500, slots = 5)
            table(Rare.rareTable, slots = 10)
        }
        tertiary("elite_clue", 75) { obj(Items.CLUE_SCROLL_ELITE, slots = 1) }
        tertiary("jar", 3000) { osrs(12936, slots = 1) }
    }

BossIds.npc(2042)?.let { DropTableFactory.register(zulrahDrops, it) }

// The bank deposit chest of Zul-Andra (OSRS Wiki "Chest (Zul-Andra)"), south-east of the high priestess.
BossIds.loc(10661)?.takeIf { if_obj_has_option(it, "deposit") }?.let { chest ->
    on_obj_option(obj = chest, option = "deposit") { player.openDepositBox() }
}
