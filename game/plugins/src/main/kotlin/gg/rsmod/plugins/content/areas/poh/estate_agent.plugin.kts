package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.plugins.api.cfg.FacialExpression

/**
 * The Estate agent (owner 2026-09-21: "the estate agent have no chat dialoge just 1 tekst also the animation
 * incorrect ... the chatdialoges need to be good for every talkablke and tradeable npcs").
 *
 * Before this he had no dialogue at all: he fell through to `npcs/talk_to_fallback.plugin.kts`, which binds one
 * random greeting line to every npc in the cache that advertises Talk-to with nothing bound, drawn with the default
 * [FacialExpression.HAPPY_TALKING] head animation. That is what "just 1 tekst" and the wrong animation were.
 *
 * The conversation itself is OSRS's, word for word ([EstateAgent]).
 *
 * What he does here is what he does in RuneScape: he is the man who redecorates your house. Every player already owns
 * a fully furnished whitewashed-stone house ([PlayerHouse.DEFAULT_STYLE]); the agent is how a player changes it to
 * one of the other five styles, paying that style's price and meeting its Construction level
 * ([PlayerHouse.Style.level]/[PlayerHouse.Style.cost], 2009scape `HousingStyle`).
 *
 * The fallback only binds npcs nobody has written dialogue for - it runs in `on_world_init`, after every script body
 * has registered - so binding Talk-to here is what takes the agent off it.
 */

// 15614 = the imported Hosidius agent (1781,3628): Relocate and Redecorate answered nothing (audit 25-12).
private val ESTATE_AGENTS = listOf(Npcs.ESTATE_AGENT, Npcs.ESTATE_AGENT_6715, 15614).filter { world.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, it) != null }

ESTATE_AGENTS.forEach { npcId ->
    if (if_npc_has_option(npc = npcId, option = "talk-to")) {
        on_npc_option(npc = npcId, option = "talk-to") { player.queue { EstateAgent.estateAgentChat(this) } }
    }
    // SPELER-20261225-7: OSRS npc ops 3 and 4, added to both agents with NpcOptionsTool.
    if (if_npc_has_option(npc = npcId, option = "relocate")) {
        on_npc_option(npc = npcId, option = "relocate") { player.queue { EstateAgent.moveHouse(this) } }
    }
    if (if_npc_has_option(npc = npcId, option = "redecorate")) {
        on_npc_option(npc = npcId, option = "redecorate") { player.queue { EstateAgent.redecorate(this) } }
    }
}
