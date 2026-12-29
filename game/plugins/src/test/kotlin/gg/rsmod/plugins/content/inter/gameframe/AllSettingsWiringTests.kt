package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.tools.importer.AllSettingsData
import com.displee.cache.CacheLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Paths

/**
 * SETTINGS-OSRS-ALLSETTINGS/20: a row in [AllSettingsData.WORKING] is drawn unlocked, so a click must do something. Every working
 * toggle needs a branch in AllSettings.toggleOn AND AllSettings.toggle, every working input a branch in render and in clickRow
 * (read from the source, so a row added later without wiring turns this red).
 */
class AllSettingsWiringTests {
    private val src = File("src/main/kotlin/gg/rsmod/plugins/content/inter/gameframe/AllSettings.kt").readText()

    private fun body(fn: String): String {
        val start = src.indexOf("fun $fn(")
        assertTrue("fun $fn in AllSettings.kt", start >= 0)
        val next = src.indexOf("\n    fun ", start + 1).let { a -> listOf(a, src.indexOf("\n    private fun ", start + 1)).filter { it > 0 }.minOrNull() ?: src.length }
        return src.substring(start, next)
    }

    /** A when-arm for this row: '61 ->' or a list such as '61, 62, 63, 64 ->'. */
    private fun arm(id: Int) = Regex("(?m)^\\s*(\\d+, )*${if (id == AllSettingsData.PET_RESET) "D\\.PET_RESET" else id.toString()}(, \\d+)* ->")

    @Test
    fun `every working button does something`() {
        val press = body("button")
        val missing = rows(AllSettingsData.BUTTON).filterNot { arm(it).containsMatchIn(press) }
        assertEquals("working buttons without an action", emptyList<Int>(), missing)
    }

    /** CHATKLEUREN-2912: no colour may open another window again, and the default of the row is the default of the setting. */
    @Test
    fun `every colour is of the quest list or of the chat`() {
        assertEquals(rows(AllSettingsData.COLOUR), AllSettings.QUEST_COLOURS.keys + AllSettings.CHAT_COLOURS.keys)
        AllSettings.CHAT_COLOURS.forEach { (osrs, key) ->
            val setting = gg.rsmod.plugins.content.mechanics.hud.ClientHudConfig.setting(key)
            assertEquals(key, "%06x".format(AllSettingsData.row(osrs).extra), setting?.default)
        }
        assertEquals("<col=a55aff>", gg.rsmod.plugins.content.skills.summoning.PetMessages.OURS.substringBefore("<shad"))
    }

    @Test
    fun `the tablet rows switch the same attribute as the tablet's Configure option`() {
        val tabs = File("src/main/kotlin/gg/rsmod/plugins/content/items/teletabs/teleport_tab.plugin.kts").readText()
        assertTrue(tabs.contains("persistenceKey = \"teletab_wild_warn_off_\$tab\""))
        assertTrue(src.contains("persistenceKey = \"teletab_wild_warn_off_\$item\""))
        assertEquals(setOf(67, 68, 69, 70, 71, 72, 73), AllSettings.TABLET_WARN_ITEM.keys)
    }

    private fun rows(type: Int) = AllSettingsData.ROWS.filter { it.type == type && it.osrs in AllSettingsData.WORKING }.map { it.osrs }.toSet()

    @Test
    fun `every working toggle has a value and a click`() {
        val on = body("toggleOn")
        val click = body("toggle")
        // 13 = scroll-wheel zoom (wheelBox) and 241 = full screen (windowMode) are the client's own setting, no on/off value here
        val missing = rows(AllSettingsData.TOGGLE).filter { it != 13 && it != 241 }.filterNot { arm(it).containsMatchIn(on) && arm(it).containsMatchIn(click) }
        assertEquals("working toggles without wiring", emptyList<Int>(), missing)
    }

    @Test
    fun `every working input shows its value and asks for one`() {
        val render = body("render")
        val click = body("clickRow")
        val missing = rows(AllSettingsData.INPUT).filterNot { Regex("\\b$it ->").containsMatchIn(render) && click.contains("row.osrs == $it") }
        assertEquals("working inputs without wiring", emptyList<Int>(), missing)
    }

    /** ALLSETTINGS-BUGS-2212/02 + 04: a STANDARD queue waits until the window is closed, and -1 (Escape) must keep the old value. */
    @Test
    fun `a number prompt runs while the window is open and Escape keeps the old value`() {
        val ask = body("ask")
        assertTrue("WEAK queue", ask.contains("player.queue(TaskPriority.WEAK)"))
        val guard = ask.indexOf("if (value >= 0) store(value)")
        assertTrue("only a real answer is stored", guard >= 0 && ask.indexOf("store(value)") > guard && ask.indexOf("store(value)") == ask.lastIndexOf("store(value)"))
        assertTrue("no input outside ask()", !src.replace(ask, "").contains("inputInt("))
    }

    @Test
    fun `every working dropdown has its options and a choice`() {
        val missing = rows(AllSettingsData.DROPDOWN).filterNot { Regex("\\b$it to (Dropdown|attackDropdown|questDropdown|questStateDropdown)\\(").containsMatchIn(src) }
        assertEquals("working dropdowns without a Dropdown", emptyList<Int>(), missing)
    }

    @Test
    fun `the new rows of 11-12 are working`() {
        listOf(85, 41, 66, 389, 205, 315, 61, 62, 63, 64, 253, 67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 77).forEach { assertTrue("row $it in WORKING", it in AllSettingsData.WORKING) }
    }

    @Test
    fun `row 296 sends the diary lever straight to Edgeville, only after the easy Wilderness Diary`() {
        assertTrue(296 in AllSettingsData.WORKING)
        val lever = File("src/main/kotlin/gg/rsmod/plugins/content/objs/levers/levers.plugin.kts").readText()
        val diary = lever.indexOf("Diaries.Tier.EASY")
        val setting = lever.indexOf("AllSettings.deepLeverEdgeville(player)")
        val choice = lever.indexOf("options(\"East Ardougne\", \"Edgeville\"")
        assertTrue("setting checked inside the diary branch, before the choice", diary in 0 until setting && setting < choice)
        assertTrue(lever.substring(setting, choice).contains("pullLever(player, obj, 3090, 3473)"))
    }

    @Test
    fun `rows 312 and 255 switch the trade option and the Ferox barrier warning (n3 18-12, donor TSPS)`() {
        assertTrue(312 in AllSettingsData.WORKING && 255 in AllSettingsData.WORKING)
        val player = io.mockk.mockk<gg.rsmod.game.model.entity.Player>(relaxed = true)
        io.mockk.every { player.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        assertTrue("Trade with shown by default (OSRS tradeoption_disabled 0)", AllSettings.tradeOptionShown(player))
        player.attr[AllSettings.TRADE_OPTION_HIDDEN] = true
        assertTrue(!AllSettings.tradeOptionShown(player))
        val login = File("src/main/kotlin/gg/rsmod/plugins/content/runetek5.plugin.kts").readText()
        assertTrue("login sends Trade with only when shown", login.contains("AllSettings.tradeOptionShown(player)"))
        val click = body("toggle")
        assertTrue(click.contains("312 -> setTradeOption(player, !tradeOptionShown(player))"))
        assertTrue(src.contains("player.removeOption(TRADE_OPTION_SLOT)") && src.contains("player.sendOption(TRADE_OPTION, TRADE_OPTION_SLOT)"))
        // The barrier's "Yes, and don't ask again." and the row share FeroxExitWarning.NO_WARNING.
        val ferox = gg.rsmod.plugins.content.areas.home.FeroxExitWarning
        assertTrue(ferox.answer(player, 2) && player.attr[ferox.NO_WARNING] == true)
        assertTrue(body("toggleOn").contains("255 -> player.attr[gg.rsmod.plugins.content.areas.home.FeroxExitWarning.NO_WARNING] != true"))
    }

    @Test
    fun `the accept trade delay holds the accept click for 3 seconds after a change`() {
        val t = gg.rsmod.plugins.content.mechanics.trading.ACCEPT_TRADE_DELAY_CYCLES
        assertEquals(5, t) // 3 s / 0.6 s
        assertTrue(gg.rsmod.plugins.content.mechanics.trading.acceptHeldBack(true, 100, 104))
        assertTrue(!gg.rsmod.plugins.content.mechanics.trading.acceptHeldBack(true, 100, 105))
        assertTrue(!gg.rsmod.plugins.content.mechanics.trading.acceptHeldBack(false, 100, 101)) // setting off
        assertTrue(!gg.rsmod.plugins.content.mechanics.trading.acceptHeldBack(true, null, 101)) // nothing changed yet
    }

    @Test
    fun `running re-enables only after it ran out, at the threshold, never at 0`() {
        val r = gg.rsmod.plugins.content.mechanics.run.RunEnergy
        assertTrue(r.shouldReenable(depleted = true, threshold = 30, energy = 30.0, runState = 0))
        assertTrue(!r.shouldReenable(depleted = true, threshold = 30, energy = 29.9, runState = 0))
        assertTrue(!r.shouldReenable(depleted = false, threshold = 30, energy = 80.0, runState = 0)) // switched off by the player
        assertTrue(!r.shouldReenable(depleted = true, threshold = 0, energy = 100.0, runState = 0)) // "Do not enable"
        assertTrue(!r.shouldReenable(depleted = true, threshold = 30, energy = 50.0, runState = 3)) // resting
    }

    @Test
    fun `the plugin rows switch the client plugin keys (bouwer1 18-12)`() {
        val ids = listOf(115, 279, 5, 6, 128, 82, 124, 125, 129, 133, 134, 135, 136, 141, 144, 145, 385, 50, 8, 4, 3, 116, 2, 11)
        ids.forEach { assertTrue("row $it in WORKING", it in AllSettingsData.WORKING) }
        assertEquals(ids.toSet(), AllSettings.HUD_TOGGLES.keys)
        assertTrue(236 in AllSettingsData.WORKING)
        // every key is a real ClientHudConfig setting (a typo would make set() a silent no-op)
        AllSettings.HUD_TOGGLES.values.forEach { assertTrue("known key $it", gg.rsmod.plugins.content.mechanics.hud.ClientHudConfig.SETTINGS.any { s -> s.key == it }) }
        val player = io.mockk.mockk<gg.rsmod.game.model.entity.Player>(relaxed = true)
        io.mockk.every { player.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        // defaults: timers on, Anti Drag off (RuneLite enabledByDefault = false)
        assertTrue(AllSettings.hudToggleOn(player, 134))
        assertTrue(!AllSettings.hudToggleOn(player, 115))
        AllSettings.setHudToggle(player, 134, false)
        assertTrue(!AllSettings.hudToggleOn(player, 134))
        assertEquals("false", gg.rsmod.plugins.content.mechanics.hud.ClientHudConfig.get(player, "timers.showVengeance"))
        // OSRS Anti Drag works without shift: switching it on clears "On shift only"
        AllSettings.setHudToggle(player, 115, true)
        assertTrue(AllSettings.hudToggleOn(player, 115))
        assertEquals("false", gg.rsmod.plugins.content.mechanics.hud.ClientHudConfig.get(player, "antidrag.onShiftOnly"))
        // the delay: ms in the row, 20 ms client ticks in the plugin, max 5000 ms
        assertEquals(600, AllSettings.antiDragDelayMs(player))
        assertEquals(25, AllSettings.antiDragTicks(500))
        assertEquals(1, AllSettings.antiDragTicks(15))
        assertEquals(250, AllSettings.antiDragTicks(99_999))
        assertEquals(0, AllSettings.antiDragTicks(-5))
    }

    @Test
    fun `ALLSETTINGS-BUGS-2212 07 - the search shows matching rows with their headers, nothing for an empty or unknown word`() {
        val d = AllSettingsData
        fun shown(term: String): List<Int> {
            val hidden = AllSettings.hiddenRows(false, term)
            return d.SLOTS.filter { it.holder !in hidden && it.row.type != d.HEADER && it.row.type != d.TEXT }.map { it.row.osrs }
        }
        assertTrue(shown("quest list").containsAll((214..228).toList() + 239))
        assertTrue(shown("Anti Drag").containsAll(listOf(115, 236)))
        assertTrue(12 !in shown("anti drag"))
        assertEquals(emptyList<Int>(), shown(""))
        val hidden = AllSettings.hiddenRows(false, "zzzz")
        assertTrue("headers go with their rows", d.SLOTS.all { it.holder in hidden })
        assertEquals(emptySet<Int>(), AllSettings.hiddenRows(false, null))
    }

    @Test
    fun `ALLSETTINGS-BUGS-2212 08 - a typed colour field changes only its own part`() {
        assertEquals(0x12FF56, AllSettings.typedColour(0x123456, 2, "255"))
        assertEquals(0xFF3456, AllSettings.typedColour(0x123456, 1, "255"))
        assertEquals(0x123400, AllSettings.typedColour(0x123456, 3, "0"))
        assertEquals(0x0DC10D, AllSettings.typedColour(0, 0, "#0dc10d"))
        assertEquals(null, AllSettings.typedColour(0, 0, "red"))
        assertEquals(null, AllSettings.typedColour(0, 0, "-12345"))
        assertEquals(null, AllSettings.typedColour(0, 1, "256"))
    }

    @Test
    fun `ALLSETTINGS-BUGS-2212 06 - quests in progress can stay first and completed quests last`() {
        val q = gg.rsmod.plugins.content.quests.tab.QuestListSettings
        val done = gg.rsmod.plugins.content.quests.QuestStatus.State.COMPLETED
        val busy = gg.rsmod.plugins.content.quests.QuestStatus.State.IN_PROGRESS
        val open = gg.rsmod.plugins.content.quests.QuestStatus.State.NOT_STARTED
        val v = q.defaults()
        val items = listOf(done, open, busy)
        assertEquals(items, q.pin(v, items) { it })
        v[q.HIDE_IN_PROGRESS] = q.PINNED
        v[q.HIDE_COMPLETED] = q.PINNED
        assertEquals(listOf(busy, open, done), q.pin(v, items) { it })
        assertTrue(!q.hidden(v, "Biohazard", done, lacking = false))
        v[q.HIDE_COMPLETED] = q.HIDE
        assertTrue(q.hidden(v, "Biohazard", done, lacking = false))
    }

    @Test
    fun `the rows are hidden by a clientscript, before the layout script measures them`() {
        assertTrue("a queued IF_SETHIDE leaves gaps after Hide locked", src.contains("hideNow(player, D.categoryLayer(it), it !in shown)") && src.contains("hideNow(player, it, true)"))
        val library = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
        val script = library.data(12, AllSettings.HIDE_SCRIPT)!!
        // iload 1 (hidden), iload 0 (component), if_sethide 2003, return
        val code = byteArrayOf(0, 0, 33, 0, 0, 0, 1, 0, 33, 0, 0, 0, 0, 0x07, 0xD3.toByte(), 0, 0, 21, 0)
        assertEquals(code.toList(), script.take(code.size))
    }

    @Test
    fun `run-2412 - report, precise combat level, collection log popup and logout notifier work, 65 and 143 are gone`() {
        listOf(372, 311, 171, 185).forEach { assertTrue("row $it is working", it in AllSettingsData.WORKING) }
        listOf(65, 143).forEach { id -> assertTrue("row $id is removed", AllSettingsData.ROWS.none { it.osrs == id }) }
        val afk = gg.rsmod.plugins.content.mechanics.afk.AfkLogout
        // 5 minutes = 500 cycles: the notifier fires on exactly one of the checks, 30 seconds (50 cycles) before the logout.
        val fired = (0..500 step afk.CHECK_EVERY).filter { afk.notifyNow(it + 3, 5) }
        assertEquals(listOf(450), fired)
        assertTrue(!afk.idleTooLong(453, 5) && afk.idleTooLong(500, 5))
    }

    @Test
    fun `run-2512 - the client-side rows work and only OSRS's attack style row is left locked`() {
        listOf(50, 8, 4, 3, 116, 280).forEach { assertTrue("row $it is working", it in AllSettingsData.WORKING) }
        assertEquals(listOf(123), AllSettingsData.ROWS.filter { AllSettingsData.locked(it) }.map { it.osrs })
        val config = gg.rsmod.plugins.content.mechanics.hud.ClientHudConfig
        val player = io.mockk.mockk<gg.rsmod.game.model.entity.Player>(relaxed = true)
        io.mockk.every { player.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        // The defaults change nothing for a player who never opens the window.
        assertEquals(listOf(false, true, true, true, false), listOf(50, 8, 4, 3, 116).map { AllSettings.hudToggleOn(player, it) })
        assertEquals("2", config.get(player, "opponent.maxHitThreshold"))
        assertTrue(!config.set(player, "opponent.maxHitThreshold", "1") && config.set(player, "opponent.maxHitThreshold", "500") && !config.set(player, "opponent.maxHitThreshold", "501"))
    }

    @Test
    fun `run-2512 - the regeneration ring counts whole restore steps`() {
        val rates = gg.rsmod.plugins.content.mechanics.restoration.RestorationRates
        // progress 0 at the normal rate: the next step + 9 more = 100 ticks; Rapid Heal 50; one step before the restore: none more.
        assertEquals(listOf(9, 4, 0, 0, 3), listOf(rates.stepsLeft(0, 1), rates.stepsLeft(0, 2), rates.stepsLeft(90, 1), rates.stepsLeft(0, 15), rates.stepsLeft(0, 3)))
    }
}
