package gg.rsmod.plugins.content.combat.audio

import gg.rsmod.game.Server.Companion.logger
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Sfx
import java.io.File

/**
 * Loads the shared NPC combat audio table (see [NpcCombatAudio]) and binds the death sound for every
 * npc. Attack and defend sounds are dispatched from the shared hit pipeline (combat PawnExt.dealHit).
 */
val file = File(NpcCombatAudio.DEFAULT_PATH)
if (file.exists()) {
    val count = NpcCombatAudio.load(file)
    logger.info("Npc combat audio: loaded {} npc rows from {}.", count, file.path)
} else {
    logger.warn("Npc combat audio: {} is missing - npcs will have no combat sounds.", file.path)
}

// FIX-LIJST-2412: the imported OSRS bosses and Kourend monsters (captured OSRS sounds).
val importedSounds = File(NpcCombatAudio.IMPORTED_PATH)
if (importedSounds.exists()) logger.info("Npc combat audio: {} imported OSRS npc rows.", NpcCombatAudio.loadImported(importedSounds))

// Night run 26-12: sounds for the live npcs that no table above covers.
val soundGaps = File(NpcCombatAudio.GAPS_PATH)
if (soundGaps.exists()) logger.info("Npc combat audio: {} npcs with an empty sound slot filled.", NpcCombatAudio.loadGaps(soundGaps))

val deathScripts = File("./data/cfg/npcs/death-sound-scripts.json")
if (deathScripts.exists()) NpcCombatAudio.loadDeathByScript(deathScripts)

// OSRS-NPC-VERVANGEN: borrow 667 sounds for the silent combat events. Attacks with
// existing frame or spell sounds keep those cues, including the spiders' attack and death frames.
listOf(Npcs.ROGUE, Npcs.ROGUE_OSRS_135, Npcs.DARK_WARRIOR_OSRS).forEach { id ->
    NpcCombatAudio.register(NpcCombatAudio.Row(id = id, defend = Sfx.HUMAN_HIT, death = Sfx.HUMAN_DEATH))
}
listOf(Npcs.ZOMBIE_PIRATE_OSRS, Npcs.ZOMBIE_PIRATE_OSRS_28_A, Npcs.ZOMBIE_PIRATE_OSRS_28_B,
    Npcs.ZOMBIE_PIRATE_OSRS_34_A, Npcs.ZOMBIE_PIRATE_OSRS_34_B).forEach { id ->
    NpcCombatAudio.alias(id, Npcs.ZOMBIE_PIRATE)
}
NpcCombatAudio.alias(Npcs.LAVA_DRAGON_OSRS, Npcs.BLACK_DRAGON)
NpcCombatAudio.alias(Npcs.ENT_OSRS, Npcs.TREE_SPIRIT)
NpcCombatAudio.alias(Npcs.ELDER_CHAOS_DRUID_OSRS, Npcs.CHAOS_DRUID)
NpcCombatAudio.register(NpcCombatAudio.Row(id = Npcs.RUNITE_GOLEM_OSRS,
    attack = listOf(NpcCombatAudio.Sound(id = Sfx.GOLEM_ATTACK)), defend = Sfx.GOLEM_HIT, death = Sfx.GOLEM_DEATH))
listOf(Npcs.VENENATIS_OSRS, Npcs.SPINDEL_OSRS).forEach { id ->
    NpcCombatAudio.register(NpcCombatAudio.Row(id = id, defend = Sfx.BIG_SPIDER_HIT))
}

on_world_init {
    val families = NpcCombatAudio.resolveFamilies(world)
    logger.info("Npc combat audio: {} more npc ids share the row of the same creature (same name and combat animations).", families)
    val pouches = gg.rsmod.plugins.content.skills.summoning.SummoningPouchData.values
    val familiarIds = pouches.map { it.npc }
    val ownAttack = pouches.filter { gg.rsmod.plugins.content.skills.summoning.FamiliarCombat.sendsOwnAttackSound(it) }.map { it.npc }.toSet()
    val adapted = NpcCombatAudio.resolveFamiliars(world, familiarIds) { it in ownAttack }
    logger.info("Npc combat audio: {} familiars borrow missing combat sounds from their creature (ADAPTED): {}", adapted, NpcCombatAudio.familiarDonors.entries.sortedBy { it.key }.joinToString { "${it.key}<-${it.value}" })
    familiarIds.distinct().filter { id -> NpcCombatAudio.rowFor(id).let { it == null || (it.attack.isEmpty() && id !in ownAttack) || it.defend < 0 } }.forEach { id ->
        gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.SUMMON) { "familiar npc $id has no attack or block sound (no row and no creature to borrow from)" }
    }
}

on_npc_killed { killer, npc ->
    NpcCombatAudio.onDeath(killer, npc)
}
