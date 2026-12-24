package gg.rsmod.plugins.content.mechanics.aggro

import com.google.gson.Gson
import gg.rsmod.plugins.api.cfg.Npcs
import java.io.File
import java.io.FileReader

/**
 * RCV-012.B14 - per-npc hunt modes (`data/cfg/npcs/hunt-modes.json`, generated from the Void donor's `hunt_modes.toml` and every
 * `*.npcs.toml` hunt_mode / hunt_range).
 *
 * Root cause: `npc_aggro.plugin.kts` gave every aggressive npc one rule - "player combat level <= 2 x npc level" - which is Void's
 * `cowardly` mode. Void's `aggressive` mode (thrower trolls and 54 more live npcs) sets `check_not_too_strong = false`, so a level-138
 * player was never attacked by a level-68 thrower troll. Void `Hunting.canHunt` checks, in order: range, line of sight / walk,
 * `targetTooStrong` (player combat > npc combat * 2) when `check_not_too_strong`, a target under attack outside multi-combat when
 * `check_not_combat`, and a busy target (delay or open menu) when `check_not_busy`.
 *
 * Applied only where both sources agree the npc hunts players (combat-defs.json aggressive and a Void player hunt mode); every other npc
 * keeps the previous rule (C:\RSPS\RCV012_B14_AGGRESSION_SOURCES.txt lists the disagreements for the owner). ADAPTED: Void's "delay" busy
 * state has no mapped equivalent here (only the open-menu part is checked); "hunted" (targeted by another npc within 2 ticks) is not
 * modelled. The existing 10-minute tolerance (DEFAULT_AGGRO_TIMER 1000, Void Tolerance.toleranceTime 10 minutes) is unchanged.
 */
object NpcHuntModes {
    const val DEFAULT_PATH = "./data/cfg/npcs/hunt-modes.json"

    /** Void `Hunting.run`: `npc.def["hunt_range", 5]`. */
    const val DEFAULT_RANGE = 5

    data class Mode(
        val checkVisual: String = "none",
        val checkNotTooStrong: Boolean = true,
        val checkNotCombat: Boolean = true,
        val checkNotCombatSelf: Boolean = true,
        val checkNotBusy: Boolean = true,
        val checkAfk: Boolean = false,
    )

    data class NpcEntry(val id: Int = -1, val mode: String = "", val range: Int = DEFAULT_RANGE)

    /**
     * Owner rules on top of the generated Void table. N364 (owner 2026-10-25, "Hill giants ALTIJD agressief", not OSRS): the
     * level-28 Hill giants hunt every combat level ("aggressive" mode: no level cap, line of sight; the 10-minute tolerance stays).
     */
    val OWNER_MODES: Map<Int, String> =
        listOf(Npcs.HILL_GIANT, Npcs.HILL_GIANT_4689, Npcs.HILL_GIANT_4690, Npcs.HILL_GIANT_4691, Npcs.HILL_GIANT_4692, Npcs.HILL_GIANT_4693)
            .associateWith { "aggressive" }

    /**
     * Hunt ranges with an OSRS source, over the generated Void table (which gives every npc without its own `hunt_range` Void's
     * default of 5). SPELER-20261224-23 (owner "kbd niet aggressive van ver"): OSRS Wiki "King Black Dragon" - "Players should be
     * prepared to fight as soon as they enter the lair, as the King Black Dragon is aggressive and may attack immediately from a
     * distance." The arrival tile of the lever (2271,4680) is 21 tiles from his spawn (2270,4701) and he roams 5; with range 5 he
     * stood still until the player walked up to him. 25 = the radius his combat definition already asked for.
     */
    val SOURCED_RANGES: Map<Int, Int> = mapOf(Npcs.KING_BLACK_DRAGON to 25)

    class Table(val modes: Map<String, Mode> = emptyMap(), val npcs: List<NpcEntry> = emptyList()) {
        private val byId by lazy { npcs.associateBy { it.id } }

        fun modeName(npcId: Int): String? = OWNER_MODES[npcId] ?: byId[npcId]?.mode

        fun mode(npcId: Int): Mode? = modeName(npcId)?.let { modes[it] }

        fun range(npcId: Int): Int? = SOURCED_RANGES[npcId] ?: byId[npcId]?.range
    }

    private class Document(val modes: Map<String, Mode> = emptyMap(), val npcs: List<NpcEntry> = emptyList())

    fun load(file: File = File(DEFAULT_PATH)): Table =
        FileReader(file).use { Gson().fromJson(it, Document::class.java) }.let { Table(it.modes, it.npcs) }

    val table: Table by lazy { load() }

    /**
     * SPELER-20261217-3 (owner: ice warriors in the Wilderness not aggressive): the combat-level cap (player combat > npc level * 2
     * = left alone). OSRS Wiki Aggressiveness: "Most monsters in the Wilderness are aggressive regardless of level." - so an
     * aggressive npc standing in the Wilderness skips the cap (the 10-minute tolerance still applies).
     */
    fun levelAllows(playerCombatLevel: Int, npcCombatLevel: Int, inWilderness: Boolean): Boolean =
        inWilderness || playerCombatLevel <= npcCombatLevel * 2

    /** Void `Hunting.canHunt` for a player target, with the visual check already resolved by the caller. */
    fun allows(
        mode: Mode,
        playerCombatLevel: Int,
        npcCombatLevel: Int,
        playerUnderAttack: Boolean,
        playerInMulti: Boolean,
        playerMenuOpen: Boolean,
        visible: Boolean,
        inWilderness: Boolean = false,
    ): Boolean {
        if (mode.checkVisual != "none" && !visible) return false
        if (mode.checkNotTooStrong && !levelAllows(playerCombatLevel, npcCombatLevel, inWilderness)) return false
        if (mode.checkNotCombat && playerUnderAttack && !playerInMulti) return false
        if (mode.checkNotBusy && playerMenuOpen) return false
        return true
    }
}
