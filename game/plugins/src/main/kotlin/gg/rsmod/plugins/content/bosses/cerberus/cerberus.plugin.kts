package gg.rsmod.plugins.content.bosses.cerberus

import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.osrs
import gg.rsmod.plugins.content.bosses.tertiary
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Rare
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.mechanics.hud.BossHpHud

/**
 * Cerberus (DONOR-2312-BAZEN-KLEIN). Fight: [CerberusFight]; caves, fire wall and Key Master: [CerberusLair]. Stats and drops: OSRS Wiki
 * "Cerberus" (hitpoints here are real HP x10, the DSL rule). Pet: Hellpuppy 1/3,000.
 */

// ------------------------------------------------------------------ stats

BossIds.npc(CerberusFight.NPC_STANDING)?.let { cerberus ->
    set_combat_def(npc = cerberus) {
        configs {
            attackSpeed = CerberusRules.ATTACK_TICKS
            attackStyle = StyleType.STAB
            respawnDelay = 0
            poisonImmune = true
            venomImmune = true
        }
        aggro { neverAggro() }
        stats {
            hitpoints = 6000
            attack = 220
            strength = 220
            defence = 100
            magic = 220
            ranged = 220
        }
        bonuses {
            attackStab = 50
            attackMagic = 50
            attackRanged = 50
            defenceStab = 50
            defenceSlash = 100
            defenceCrush = 25
            defenceMagic = 65
            defenceRanged = 100
        }
        anims { death = BossIds.seq(CerberusFight.ANIM_DEATH) ?: -1 }
        slayer {
            level = CerberusLair.SLAYER_LEVEL
            experience = 690.0
        }
    }
    on_npc_combat(npc = cerberus) { }
    on_npc_pre_death(cerberus) { BossFights.npcDeath(npc) }
    on_npc_death(cerberus) {
        (npc.damageMap.getMostDamage() as? Player)?.let { DropTableFactory.getDrop(world, it, npc.id, npc.tile) }
        (BossFights.of(npc) as? CerberusFight)?.finish(npc)
    }
    BossHpHud.providers += { viewer ->
        (BossFights.roomOf(viewer.tile)?.fight as? CerberusFight)?.cerberus?.takeIf { !it.isDead() }
            ?.let { BossHpHud.Bar(it, it.getCurrentLifepoints(), it.getMaximumLifepoints()) }
    }
}

// ------------------------------------------------------------------ the lair

if (CerberusFight.ready()) {
    CerberusLair.open()
    BossIds.npc(CerberusLair.NPC_KEY_MASTER)?.let { spawn_npc(npc = it, x = CerberusLair.KEY_MASTER_TILE.x, z = CerberusLair.KEY_MASTER_TILE.z) }
    CerberusLair.LOCS_TAVERLEY.forEach { (osrs, at) -> BossIds.loc(osrs)?.let { spawn_obj(obj = it, x = at.x, z = at.z) } }
    // OSRS has no wall on the three cave tiles; the rev 667 wall pieces there blocked the way in ("I can't reach that!").
    on_world_init {
        CerberusLair.LOCS_TAVERLEY.values.forEach { at -> world.getObject(at, ObjectType.LENGTHWISE_WALL)?.let { world.remove(it) } }
    }
}

BossIds.npc(CerberusLair.NPC_KEY_MASTER)?.let {
    on_npc_option(npc = it, option = "talk-to") { player.queue { CerberusLair.talk(this) } }
    on_npc_option(npc = it, option = "listen") { player.queue { CerberusLair.listen(this) } }
}
BossIds.item(CerberusLair.ITEM_TELEPORT)?.let { scroll ->
    on_item_option(item = scroll, option = "teleport") {
        val reader = player
        val slot = reader.getInteractingItemSlot()
        if (!CerberusFight.ready()) return@on_item_option
        reader.canTeleport(TeleportType.SCROLL) {
            if (reader.inventory.remove(item = scroll, amount = 1, beginSlot = slot).hasSucceeded())
                reader.teleport(Landing.resolve(reader.world.collision, CerberusLair.TELEPORT_TILE), TeleportType.SCROLL)
        }
    }
}
CerberusLair.LOCS_HALL.mapNotNull(BossIds::loc).forEach { on_obj_option(obj = it, option = "crawl") { CerberusLair.crawl(player, toHall = false) } }
CerberusLair.LOCS_TAVERLEY.keys.mapNotNull(BossIds::loc).forEach { on_obj_option(obj = it, option = "crawl") { CerberusLair.crawl(player, toHall = true) } }
BossIds.loc(CerberusLair.LOC_WINCH)?.let {
    on_obj_option(obj = it, option = "turn") { CerberusLair.turnWinch(player, player.getInteractingGameObj().tile) }
    on_obj_option(obj = it, option = "peek") { CerberusLair.peek(player, player.getInteractingGameObj().tile) }
}
BossIds.loc(CerberusLair.LOC_PORTCULLIS)?.let { on_obj_option(obj = it, option = "exit") { CerberusLair.leave(player) } }
BossIds.loc(CerberusFight.LOC_FLAMES)?.let {
    on_obj_option(obj = it, option = "pass") { CerberusLair.pass(player, player.getInteractingGameObj().tile) }
    on_obj_option(obj = it, option = "quick pass") { CerberusLair.pass(player, player.getInteractingGameObj().tile) }
}

// ------------------------------------------------------------------ drops (OSRS Wiki drop table, 130 slots; the four uniques are rolled beside it)

val cerberusDrops =
    DropTableFactory.build {
        guaranteed { obj(Items.INFERNAL_ASHES) }
        main {
            total(130)
            // weapons and armour
            obj(Items.RUNE_PLATEBODY, slots = 5)
            obj(Items.RUNE_CHAINBODY, slots = 4)
            obj(Items.RUNE_2H_SWORD, slots = 4)
            obj(Items.BLACK_DHIDE_BODY, slots = 3)
            obj(Items.RUNE_HATCHET, slots = 3)
            obj(Items.RUNE_PICKAXE, slots = 3)
            obj(Items.BATTLESTAFF_NOTED, quantity = 6, slots = 3)
            obj(Items.RUNE_FULL_HELM, slots = 3)
            obj(Items.LAVA_BATTLESTAFF, slots = 2)
            obj(Items.RUNE_HALBERD, slots = 2)
            // runes and ammunition
            obj(Items.FIRE_RUNE, quantity = 300, slots = 6)
            obj(Items.SOUL_RUNE, quantity = 100, slots = 6)
            obj(Items.PURE_ESSENCE_NOTED, quantity = 300, slots = 5)
            obj(Items.BLOOD_RUNE, quantity = 60, slots = 4)
            obj(Items.CANNONBALL, quantity = 50, slots = 4)
            obj(Items.RUNITE_BOLTS_UNF, quantity = 40, slots = 4)
            obj(Items.DEATH_RUNE, quantity = 100, slots = 3)
            // other
            obj(Items.COAL_NOTED, quantity = 120, slots = 6)
            obj(Items.SUPER_RESTORE_4, quantity = 2, slots = 6)
            obj(Items.SUMMER_PIE, quantity = 3, slots = 6)
            obj(Items.COINS_995, quantityRange = 10_000..20_000, slots = 5)
            obj(Items.DRAGON_BONES_NOTED, quantity = 20, slots = 5)
            obj(Items.UNHOLY_SYMBOL, slots = 5)
            obj(Items.WINE_OF_ZAMORAK_NOTED, quantity = 15, slots = 5)
            obj(Items.ASHES_NOTED, quantity = 50, slots = 4)
            obj(Items.FIRE_ORB_NOTED, quantity = 20, slots = 4)
            obj(Items.GRIMY_TORSTOL_NOTED, quantity = 6, slots = 4)
            obj(Items.RUNITE_ORE_NOTED, quantity = 5, slots = 3)
            obj(Items.UNCUT_DIAMOND_NOTED, quantity = 5, slots = 3)
            obj(Items.TORSTOL_SEED, quantity = 3, slots = 2)
            obj(Items.RANARR_SEED, quantity = 2, slots = 2)
            osrs(13249, quantity = 7, slots = 2)
            table(Rare.rareTable, slots = 3)
            nothing(1)
        }
        tertiary("primordial", 520) { obj(Items.PRIMORDIAL_CRYSTAL, slots = 1) }
        tertiary("pegasian", 520) { obj(Items.PEGASIAN_CRYSTAL, slots = 1) }
        tertiary("eternal", 520) { obj(Items.ETERNAL_CRYSTAL, slots = 1) }
        tertiary("smouldering", 520) { osrs(13233, slots = 1) }
        tertiary("elite_clue", 100) { obj(Items.CLUE_SCROLL_ELITE, slots = 1) }
        tertiary("jar", 2000) { osrs(13245, slots = 1) }
    }

BossIds.npc(CerberusFight.NPC_STANDING)?.let { DropTableFactory.register(cerberusDrops, it) }
