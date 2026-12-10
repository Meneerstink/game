package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.FREEZE_IMMUNITY_TIMER
import gg.rsmod.game.model.timer.FROZEN_TIMER
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.setSpellbook
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.magic.MagicSpells

/**
 * FREEZE-BEWEGING-GEREEDSCHAP (Claude 10-12): the freeze proof per boss ('conform bossfreeze [naam]'). A bot (C1, 99 Magic,
 * Ancients, infinite runes) casts a real Ice Barrage at each boss spawned 6 tiles away, up to six casts (a splash is a missed
 * accuracy roll), and the suite measures: frozen or not, the ticks it stays frozen, and that it does not move while frozen.
 *
 * OSRS gives every monster a freeze resistance (Wiki infobox 'Freeze: n% resistance'; 100 = immune, 33 = frozen for 2/3 of the
 * duration). Only the values with a source are compared ([SOURCED]); the rest are reported UNSOURCED with what was measured, so a
 * later source can be checked against the report without a new run. 'Does not move while frozen' is the rule itself (PASS/FAIL).
 * The player freezes (7 spells, immunity, 10-tile range, seeds) are 'conform combat' - freezes; the breach monsters' 100 % are in
 * BreachConformance. Safespots per boss: no boss in the list has a safespot with tiles in a source yet (Giant Mole/Strategies: 'can
 * be safespotted using the various rocks and cavern walls', no tile) - [SAFESPOTS] takes them when one is found.
 */
object BossFreezeSuite : Conformance.Suite {
    /** Ice Barrage: 20 s (OSRS Wiki "Ice Barrage" / "Freeze"). */
    private const val BARRAGE_MS = 20_000L

    /** Tekton (CoX, OSRS 7540; data/cfg/cox/ids.tsv 'classic Tekton'). */
    private const val TEKTON = 15252

    /** The bosses in the world (ids as spawned here) with their name for the report. */
    val BOSSES: List<Pair<Int, String>> =
        listOf(
            Npcs.KING_BLACK_DRAGON to "King Black Dragon",
            Npcs.KALPHITE_QUEEN to "Kalphite Queen",
            Npcs.DAGANNOTH_SUPREME to "Dagannoth Supreme",
            Npcs.DAGANNOTH_PRIME to "Dagannoth Prime",
            Npcs.DAGANNOTH_REX to "Dagannoth Rex",
            Npcs.GIANT_MOLE to "Giant Mole",
            Npcs.KRIL_TSUTSAROTH to "K'ril Tsutsaroth",
            Npcs.KREEARRA to "Kree'arra",
            Npcs.COMMANDER_ZILYANA to "Commander Zilyana",
            Npcs.GENERAL_GRAARDOR to "General Graardor",
            Npcs.CORPOREAL_BEAST to "Corporeal Beast",
            Npcs.CHAOS_FANATIC to "Chaos Fanatic",
            Npcs.CRAZY_ARCHAEOLOGIST to "Crazy archaeologist",
            Npcs.SCORPIA to "Scorpia",
            Npcs.CHAOS_ELEMENTAL to "Chaos Elemental",
            Npcs.ARTIO to "Artio",
            Npcs.CALVARION to "Calvar'ion",
            Npcs.VENENATIS_OSRS to "Venenatis",
            Npcs.SPINDEL_OSRS to "Spindel",
            Npcs.CALLISTO_OLD to "Callisto (pre-2023)",
            Npcs.VETION_OLD to "Vet'ion (pre-2023)",
            TEKTON to "Tekton (CoX)",
        )

    /**
     * Sourced freeze resistance (percent) per boss id -> source. Read 10-12 (WebSearch on oldschool.runescape.wiki):
     * K'ril Tsutsaroth infobox "Freeze: 0% resistance"; Scorpia/Strategies "She can be frozen with Ice Barrage (Ice Burst, Ice
     * Blitz, or Entangle will also work)" = freezable, the percentage not given (null); Tekton "He is also immune to binding
     * effects" (bind/snare/entangle and the ice spells' freeze) = 100.
     */
    val SOURCED: Map<Int, Pair<Int?, String>> =
        mapOf(
            Npcs.KRIL_TSUTSAROTH to (0 to "osrs wiki K'ril Tsutsaroth infobox Freeze 0%"),
            Npcs.SCORPIA to (null to "osrs wiki Scorpia/Strategies 'can be frozen with Ice Barrage'"),
            TEKTON to (100 to "osrs wiki Tekton 'immune to binding effects'"),
            Npcs.GENERAL_GRAARDOR to (null to "osrs wiki General Graardor/Strategies 'cast Ice Barrage to freeze Graardor'"),
            Npcs.COMMANDER_ZILYANA to (null to "osrs wiki Commander Zilyana changelog 2013 'more vulnerable to the freezing effects of ice spells'"),
            Npcs.DAGANNOTH_REX to (null to "osrs wiki Dagannoth Kings/Strategies 'Ice Barrage can be used to freeze Dagannoth Rex'"),
            Npcs.ARTIO to (null to "osrs wiki Artio/Strategies 'frozen by Ice spells'"),
        )

    /** Boss id -> (boss tile, safe tile, source): a bot on the safe tile must not be hit. None with tiles in a source yet. */
    val SAFESPOTS: List<Triple<Int, Pair<Tile, Tile>, String>> = emptyList()

    override suspend fun QueueTask.run(
        run: Conformance.Run,
        args: List<String>,
    ) {
        val arena = SummoningSuite.arenaFor(run, run.origin.transform(3, 0))
        run.note("arena ${arena.x},${arena.z},${arena.height}")
        val a = run.bot(arena, "C1")
        wait(2)
        val only = args.joinToString(" ").lowercase()
        val spell = CombatSpell.values.firstOrNull { it.name == "ICE_BARRAGE" }
        if (spell == null) {
            run.add(Conformance.Result("bossfreeze", "Ice Barrage exists", Conformance.Verdict.FAIL, "a combat spell", "missing"))
            return
        }
        for ((id, name) in BOSSES) {
            if (Conformance.stopRequested || (only.isNotEmpty() && !name.lowercase().contains(only))) continue
            val from = run.world.currentCycle
            run.progress("bossfreeze: $name")
            try {
                boss(run, a, arena, id, name, spell)
            } catch (e: Throwable) {
                run.add(Conformance.Result("bossfreeze $name", "scenario", Conformance.Verdict.FAIL, "runs to the end", "threw $e"))
            }
            run.window("bossfreeze $name", from)
        }
        if (SAFESPOTS.isEmpty()) run.note("safespots: no boss safespot with tiles in a source yet (SAFESPOTS empty) - not tested")
    }

    private suspend fun QueueTask.boss(
        run: Conformance.Run,
        a: Client,
        arena: Tile,
        id: Int,
        name: String,
        spell: CombatSpell,
    ) {
        val e = "bossfreeze $name"
        if (run.world.definitions.getAll<NpcDef>(NpcDef::class.java)[id] == null) {
            run.add(Conformance.Result(e, "npc definition $id", Conformance.Verdict.FAIL, "exists", "missing"))
            return
        }
        reset(a, arena)
        val npc = run.npc(id, arena.transform(6, 0), "B")
        wait(2)
        val sourced = SOURCED[id]
        var frozenAt = -1
        var casts = 0
        val start = run.world.currentCycle
        // Run 10-12 10:42: with 99 Magic and no gear K'ril, Graardor, the Mole and others splashed all six casts (gfx 85 on the boss,
        // never 369), so 'not frozen' said nothing. The suite tests freezing, not accuracy: Magic is boosted to 255 for the casts,
        // up to 15 casts, and only a LANDED cast (Ice Barrage hit gfx 369) that does not freeze counts as resistance.
        fun landed() = run.recording.of("B", "out").count { it.cycle >= start && it.text.startsWith("gfx id=369 ") }
        fun splashed() = run.recording.of("B", "out").count { it.cycle >= start && it.text.startsWith("gfx id=85 ") }
        while (frozenAt < 0 && casts++ < 15 && landed() < 3) {
            a.skills.setBaseLevel(Skills.MAGIC, 99)
            a.skills.setCurrentLevel(Skills.MAGIC, 255)
            gg.rsmod.plugins.content.combat.magic.Autocast.markManualCast(a, spell, npc)
            a.attack(npc)
            var t = 0
            while (t++ < 12) {
                keep(a, npc)
                wait(1)
                if (npc.timers.has(FROZEN_TIMER)) {
                    frozenAt = run.world.currentCycle
                    break
                }
            }
            a.resetInteractions()
            Combat.reset(a)
            if (frozenAt < 0) wait(4)
        }
        val frozen = frozenAt >= 0
        val hit = landed()
        run.note("$name: ${casts.coerceAtMost(15)} casts, $hit landed (gfx 369), ${splashed()} splashed (gfx 85), frozen=$frozen")
        val expectFrozen = sourced?.let { (pct, src) -> src to ((pct ?: 0) < 100) }
        val check = "frozen by a landed Ice Barrage"
        when {
            !frozen && hit == 0 -> run.notTested(e, check, "all ${splashed()} casts splashed (magic 255)")
            expectFrozen != null -> run.check(e, check, frozen, expectFrozen)
            else -> run.check(e, check, frozen)
        }
        if (frozen) {
            // The boss wants to reach C1 (6 tiles away; it was attacked): while FROZEN_TIMER runs its tile must not change.
            val start = npc.tile
            var moved = false
            var ticks = 0
            while (npc.timers.has(FROZEN_TIMER) && ticks < 60) {
                keep(a, npc)
                wait(1)
                ticks++
                if (npc.timers.has(FROZEN_TIMER) && !npc.tile.sameAs(start)) moved = true
            }
            run.expectTrue(e, "does not move while frozen", !moved, "moved=$moved tile=${npc.tile}", "OSRS: a frozen monster cannot move")
            val full = (BARRAGE_MS / run.world.gameContext.cycleTime).toInt()
            val pct = sourced?.first
            if (pct != null) {
                run.check(e, "ticks frozen (Ice Barrage)", ticks, sourced!!.second to full * (100 - pct) / 100,
                    same = { x, y -> x != null && y != null && Math.abs(x.toString().toInt() - y.toString().toInt()) <= 2 })
            } else {
                run.check(e, "ticks frozen (Ice Barrage, full = $full)", ticks)
            }
        }
        a.resetInteractions()
        Combat.reset(a)
        npc.resetInteractions()
        Combat.reset(npc)
        run.remove(npc)
        wait(3)
    }

    private fun keep(
        a: Client,
        npc: Npc,
    ) {
        a.setCurrentLifepoints(a.getMaximumLifepoints())
        npc.setCurrentLifepoints(npc.getMaximumLifepoints())
    }

    private fun reset(
        p: Client,
        tile: Tile,
    ) {
        p.resetInteractions()
        Combat.reset(p)
        p.timers.remove(FROZEN_TIMER)
        p.timers.remove(FREEZE_IMMUNITY_TIMER)
        gg.rsmod.plugins.content.mechanics.freeze.FreezeLeash.stop(p)
        p.equipment.removeAll()
        p.inventory.removeAll()
        p.moveTo(tile)
        p.setSpellbook(gg.rsmod.plugins.api.Spellbook.ANCIENT)
        p.setVarbit(MagicSpells.INF_RUNES_VARBIT, 1)
        p.skills.setBaseLevel(Skills.MAGIC, 99)
        p.skills.setBaseLevel(Skills.CONSTITUTION, 99)
        p.setCurrentLifepoints(p.getMaximumLifepoints())
        p.addBlock(UpdateBlockType.APPEARANCE)
    }
}
