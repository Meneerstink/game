package gg.rsmod.plugins.content.inter.hiscores

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort as W
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces
import gg.rsmod.util.Misc
import java.text.NumberFormat
import java.util.Locale

/**
 * DMM-OSRS-GELIJK 03 (10-12): the OSRS in-game Hiscores (hiscores 894 in the desktop popout 728), ported by OsrsInterfacePortTool
 * 'osrsui' (OsrsUiWindowsPort POPOUT_* / HISC_*). What the OSRS clientscripts do in the client is done here (Joshua-F/osrs-dumps):
 *  - [clientscript,hiscores_init] 7469 / [proc,hiscores_dropdown_setup]: hiscores type = this world's type 3 "Deadman" (static).
 *  - [proc,hiscores_skills_display] 7473: per skill the level from the xp, the tooltip "Skill: X / Rank: n / Experience: n /
 *    Remaining XP: n" (here: op 1 of the entry = the mouse-over text, and a click prints the full tooltip), Combat and Overall.
 *  - The name input field (667 has no if3 input field): "Look up" asks the name; empty / unknown = 'Lookup failed!' (894:15).
 *  - [proc,hiscores_lookup_toggle_update] 7544: "In-world lookup: Enabled/Disabled" (%popout_hiscores_globalclick_enabled), op 1
 *    Enable/Disable; enabled = the player option "Lookup" ([gclientclickplayer,hiscores_player_op_lookup]).
 * Opened with ::hiscores (own name) and the "Lookup" player option. Without the port (no table row) nothing opens.
 */
object HiscoresUi {
    val popout: Int? get() = OsrsUiInterfaces.of(W.POPOUT_GROUP)
    val iface: Int? get() = OsrsUiInterfaces.of(W.HISC_GROUP)
    private val setOpsScript: Int? get() = OsrsUiInterfaces.script(W.SETOPS_SOURCE)
    val ported: Boolean get() = popout != null && iface != null && setOpsScript != null

    /** %popout_hiscores_globalclick_enabled (OSRS varp, saved). */
    val LOOKUP_ENABLED = AttributeKey<Boolean>("hiscores_inworld_lookup")
    /** The profile shown now (its name), for the tooltip click. */
    val SHOWN = AttributeKey<String>()

    const val LOOKUP_OPTION = "Lookup"
    /** Player option slot (1 Challenge, 2 Attack, 3 Follow, 4 Trade with, 8 test photo bot). */
    const val LOOKUP_SLOT = 6

    /** OSRS enum_5624 order -> our skill. Slot 23 (OSRS Sailing) carries Summoning, as the xpreward lamp window. */
    val ORDER: List<Int> = listOf(
        Skills.ATTACK, Skills.CONSTITUTION, Skills.MINING, Skills.STRENGTH, Skills.AGILITY, Skills.SMITHING,
        Skills.DEFENCE, Skills.HERBLORE, Skills.FISHING, Skills.RANGED, Skills.THIEVING, Skills.COOKING,
        Skills.PRAYER, Skills.CRAFTING, Skills.FIREMAKING, Skills.MAGIC, Skills.FLETCHING, Skills.WOODCUTTING,
        Skills.RUNECRAFTING, Skills.SLAYER, Skills.FARMING, Skills.CONSTRUCTION, Skills.HUNTER, Skills.SUMMONING)

    /** Skill names as the OSRS hiscores (db hiscores_skill_info:skillname); Constitution = Hitpoints there. */
    val NAMES: List<String> = W.HISC_SKILLS_ORDER.map { it.first }

    const val LOOKUP_FAILED_LAYER = 15

    /** DeathsOfficeInterfaceImportTool.SCROLL_SCRIPT (layer, scrollbar, height). */
    const val SCROLL_SCRIPT = gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.SCROLL_SCRIPT
    /** The port's container scroll height: skills + activities + bosses (OsrsUiWindowsPort 894). */
    val CONTENT_HEIGHT: Int = W.HISC_SKILLS_Y + W.HISC_SKILLS_H + W.HISC_ACTIVITIES_H + W.HISC_BOSSES_H

    private val numbers: NumberFormat = NumberFormat.getIntegerInstance(Locale.US)
    fun n(v: Long): String = numbers.format(v)

    fun toggleText(enabled: Boolean) = if (enabled) "<col=ff981f>In-world lookup: </col><col=00ff00>Enabled</col>"
        else "<col=ff981f>In-world lookup: </col><col=ff0000>Disabled</col>"

    fun toggleOp(enabled: Boolean) = if (enabled) "Disable in-world lookup" else "Enable in-world lookup"

    /** [proc,hiscores_xp_progress]: xp still needed for the next level (0 at 99). */
    fun remaining(xp: Int): Int {
        val level = HiscoresData.levelForXp(xp)
        if (level >= 99) return 0
        return gg.rsmod.game.model.skill.SkillSet.getXpForLevel(level + 1).toInt() - xp
    }

    /** The OSRS tooltip of [proc,hiscores_skills_display] for skill slot [k]. */
    fun tooltip(snap: HiscoresData.Snapshot, p: HiscoresData.Profile, k: Int): String {
        val skill = ORDER[k]
        val xp = p.xp[skill]
        val rank = snap.rank(p, skill)
        val rest = remaining(xp)
        return "Skill: ${NAMES[k]}<br>Rank: ${if (rank < 0) "--" else n(rank.toLong())}<br>Experience: ${n(xp.toLong())}" +
            (if (rest > 0) "<br>Remaining XP: ${n(rest.toLong())}" else "")
    }

    /** One line for op 1 (the 667 mouse-over text). */
    fun opLine(tooltip: String): String = tooltip.replace("<br>", " | ").replace("Skill: ", "").replace("Boss: ", "")

    val ACTIVITY_NAMES: List<String> = W.HISC_ACTIVITIES_ORDER.map { it.first }
    val BOSS_NAMES: List<String> = W.HISC_BOSSES_ORDER.map { it.first }

    /** [proc,hiscores_tostring]: 10K / 1M / 1B. */
    fun short(v: Int): String = when {
        v >= Int.MAX_VALUE -> "*"
        v >= 1_000_000_000 -> "${v / 1_000_000_000}B"
        v >= 1_000_000 -> "${v / 1_000_000}M"
        v >= 10_000 -> "${v / 1000}K"
        else -> v.toString()
    }

    /** [proc,hiscores_activities_display]: the Clues row lists every tier, the others rank + score; 0 = 'Rank: Unranked'. */
    fun activityTooltip(snap: HiscoresData.Snapshot, p: HiscoresData.Profile, k: Int): String {
        val name = ACTIVITY_NAMES[k]
        val rank = snap.rankBy(p) { it.activities[k] }
        if (rank < 0) return "$name<br>Rank: Unranked"
        if (k == HiscoresScores.CLUES) {
            val sb = StringBuilder("$name<br>All: ${n(p.activities[k].toLong())} Rank: ${n(rank.toLong())}<br>Beginner: 0 Rank: 0")
            for ((tier, key) in gg.rsmod.plugins.content.scrolls.ClueScrollTier.values().zip(HiscoresData.CLUE_KEYS)) {
                val c = p.counter(key)
                val r = snap.rankBy(p) { it.counter(key) }.coerceAtLeast(0)
                sb.append("<br>${tier.name.lowercase().replaceFirstChar { it.uppercase() }}: ${n(c.toLong())} Rank: ${n(r.toLong())}")
            }
            return sb.toString()
        }
        return "$name<br>Rank: ${n(rank.toLong())}<br>Score: ${n(p.activities[k].toLong())}"
    }

    /** [proc,hiscores_bosses_display]. */
    fun bossTooltip(snap: HiscoresData.Snapshot, p: HiscoresData.Profile, k: Int): String {
        val rank = snap.rankBy(p) { it.bosses[k] }
        return if (rank < 0) "Boss: ${BOSS_NAMES[k]}<br>Rank: Unranked"
            else "Boss: ${BOSS_NAMES[k]}<br>Rank: ${n(rank.toLong())}<br>Score: ${n(p.bosses[k].toLong())}"
    }

    /** Every hit layer the player can click (skills, combat, overall, activities, bosses). */
    val HITS: List<Int> = (0 until 26).map { W.hiscHit(it) } + ACTIVITY_NAMES.indices.map { W.hiscActHit(it) } +
        BOSS_NAMES.indices.map { W.hiscBossHit(it) }

    fun overallTooltip(snap: HiscoresData.Snapshot, p: HiscoresData.Profile): String =
        "Overall<br>Rank: ${n(snap.overallRank(p).toLong())}<br>Total level: ${n(p.totalLevel.toLong())}<br>Experience: ${n(p.totalXp)}"

    fun open(player: Player, name: String = player.username) {
        val pop = popout ?: return player.message("The hiscores are not available.")
        val i = iface ?: return
        player.openInterface(pop, InterfaceDestination.MAIN_SCREEN)
        player.openInterface(parent = pop, child = W.POPOUT_CONTAINER, interfaceId = i, type = 1)
        // The 667 client keeps a layer's scroll position when the interface opens again (rb 10-12: reopened at the bosses, the
        // lookup button scrolled away); OSRS opens at the top. Scroll script 5377 clamps the position to (height - view): once
        // with height 0 = position 0, then the real height + the scrollbar.
        val content = (i shl 16) or W.HISC_CONTAINER
        val bar = (i shl 16) or W.HISC_SCROLLBAR
        player.runClientScript(SCROLL_SCRIPT, content, bar, 0)
        player.runClientScript(SCROLL_SCRIPT, content, bar, CONTENT_HEIGHT)
        for (c in listOf(W.HISC_INPUT, W.HISC_TOGGLE) + HITS) player.setInterfaceEvents(i, c, -1..-1, 0x2)
        refreshToggle(player)
        show(player, name)
    }

    fun refreshToggle(player: Player) {
        val i = iface ?: return
        val on = player.attr[LOOKUP_ENABLED] == true
        player.setComponentText(i, W.HISC_TOGGLE_TEXT, toggleText(on))
        setOps(player, W.HISC_TOGGLE, toggleOp(on))
    }

    /** Fills the window with [name]'s profile, or 'Lookup failed!' (OSRS 894:15) and dashes when there is none. */
    fun show(player: Player, name: String): Boolean {
        val i = iface ?: return false
        val snap = HiscoresData.snapshot(player.world)
        val p = snap.find(name)
        player.setComponentText(i, W.HISC_NAME_TEXT, Misc.formatForDisplay(p?.name ?: name))
        player.setComponentHidden(i, LOOKUP_FAILED_LAYER, p != null)
        if (p == null) {
            player.attr.remove(SHOWN)
            for (k in 0 until 26) player.setComponentText(i, W.hiscLevel(k), "--")
            for (k in ORDER.indices) setOps(player, W.hiscHit(k), NAMES[k])
            for (k in ACTIVITY_NAMES.indices) { player.setComponentText(i, W.hiscActText(k), "--"); setOps(player, W.hiscActHit(k), ACTIVITY_NAMES[k]) }
            for (k in BOSS_NAMES.indices) { player.setComponentText(i, W.hiscBossText(k), "--"); setOps(player, W.hiscBossHit(k), BOSS_NAMES[k]) }
            return false
        }
        player.attr[SHOWN] = p.name
        for (k in ORDER.indices) {
            val skill = ORDER[k]
            player.setComponentText(i, W.hiscLevel(k), p.level(skill).toString())
            setOps(player, W.hiscHit(k), opLine(tooltip(snap, p, k)))
        }
        player.setComponentText(i, W.hiscLevel(W.HISC_COMBAT), p.combat.toString())
        setOps(player, W.hiscHit(W.HISC_COMBAT), "Combat level: ${p.combat}")
        player.setComponentText(i, W.hiscLevel(W.HISC_OVERALL), p.totalLevel.toString())
        setOps(player, W.hiscHit(W.HISC_OVERALL), opLine(overallTooltip(snap, p)))
        for (k in ACTIVITY_NAMES.indices) {
            player.setComponentText(i, W.hiscActText(k), short(p.activities[k]))
            setOps(player, W.hiscActHit(k), opLine(activityTooltip(snap, p, k)).let { if (k == HiscoresScores.CLUES) it.substringBefore(" | Beginner") else it })
        }
        for (k in BOSS_NAMES.indices) {
            player.setComponentText(i, W.hiscBossText(k), short(p.bosses[k]))
            setOps(player, W.hiscBossHit(k), opLine(bossTooltip(snap, p, k)))
        }
        return true
    }

    /** A click on an entry: the full OSRS tooltip in the chat box (the 667 client has no hover tooltip box). */
    fun clickEntry(player: Player, component: Int) {
        val name = player.attr[SHOWN] ?: return
        val snap = HiscoresData.snapshot(player.world)
        val p = snap.find(name) ?: return
        val text = when (component) {
            in W.HISC_ACT_FIRST until W.HISC_ACT_END -> activityTooltip(snap, p, (component - W.HISC_ACT_FIRST) / 3)
            in W.HISC_BOSS_FIRST until W.HISC_BOSS_END -> bossTooltip(snap, p, (component - W.HISC_BOSS_FIRST) / 3)
            else -> when (val k = (component - W.HISC_ENTRY_FIRST) / 3) {
                in ORDER.indices -> tooltip(snap, p, k)
                W.HISC_COMBAT -> "Combat level: ${p.combat}"
                W.HISC_OVERALL -> overallTooltip(snap, p)
                else -> return
            }
        }
        player.message(text.replace("<br>", ", "))
    }

    fun toggleLookup(player: Player) {
        val on = player.attr[LOOKUP_ENABLED] != true
        player.attr[LOOKUP_ENABLED] = on
        applyLookupOption(player)
        refreshToggle(player)
    }

    /** The "Lookup" right-click option on other players, as OSRS with in-world lookup enabled. */
    fun applyLookupOption(player: Player) {
        if (player.attr[LOOKUP_ENABLED] == true) player.sendOption(LOOKUP_OPTION, LOOKUP_SLOT) else player.removeOption(LOOKUP_SLOT)
    }

    private fun setOps(player: Player, component: Int, op1: String) {
        val i = iface ?: return
        setOpsScript?.let { player.runClientScript(it, (i shl 16) or component, op1, "", "", "") }
    }
}
