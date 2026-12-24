package gg.rsmod.game.tools.importer

import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File
import kotlin.test.*

/**
 * INTERFACES-OSRS-GROOTTE 04: the ported Tool Leprechaun window (OSRS 125/126, decode docs/INTERFACES-OSRS-GROOTTE/osrsui-interfaces.json
 * = tools/cache667/osrs_if3json.py on openrs2 2686) keeps the component numbers FarmingToolStore uses: close 34, tool frame + name/count/
 * item from 35 (12 per tool), quantity buttons from 181 (21 each, on layer +10), side tools from 13.
 */
class OsrsUiWindowsPortTests {
    private val fixture = generateSequence(File(".").canonicalFile) { it.parentFile }
        .map { it.resolve("docs/INTERFACES-OSRS-GROOTTE/osrsui-interfaces.json") }
        .first { it.isFile }
    private val root = ObjectMapper().readTree(fixture)
    private val fonts = mapOf(494 to 1, 495 to 2, 496 to 3, 497 to 4)
    private fun port(group: Int) = OsrsInterfacePortTool.port(group, root[group.toString()], fonts, osrsUi = true)

    @Test fun `main window keeps the OSRS size and the numbering of the server`() {
        val p = port(125)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(492, c.getValue(0).w)
        assertEquals(listOf("Close"), c.getValue(34).ops)
        for (k in 0 until 12) {
            val layer = c.getValue(8 + k)
            assertEquals(108 to 60, layer.w to layer.h)
            assertEquals("Examine", layer.ops[9])
            assertEquals(if (k >= 6) "Remove-1" else "Remove", layer.ops[0])
            val name = c.getValue(35 + 12 * k + 9); val count = c.getValue(35 + 12 * k + 10); val item = c.getValue(35 + 12 * k + 11)
            assertEquals(listOf(4, 4, 5), listOf(name.type, count.type, item.type))
            assertTrue(listOf(name, count, item).all { it.parent == 8 + k })
            assertEquals(36 to 32, item.w to item.h)
            assertEquals(1, item.outline); assertEquals(0x333333, item.graphicShadow)
        }
        assertEquals(listOf(3, 3), listOf(c.getValue(179).parent, c.getValue(180).parent))
        for ((k, label) in listOf("1", "5", "X", "All").withIndex()) {
            val first = 181 + 21 * k
            val on = c.getValue(first + 10)
            assertEquals(0, on.type); assertTrue(on.hidden); assertEquals(4 + k, on.parent)
            assertEquals(label, c.getValue(first + 20).text)
            assertEquals(listOf("Default quantity: <col=ff9040>$label</col>"), c.getValue(4 + k).ops)
        }
        assertEquals(181 + 4 * 21, p.components.size)
    }

    @Test fun `side panel tools from 13`() {
        val p = port(126)
        val c = p.components.associateBy { it.id }
        for (k in 0 until 12) {
            assertEquals(if (k >= 6) "Store-1" else "Store", c.getValue(1 + k).ops[0])
            assertEquals(5, c.getValue(13 + 12 * k + 11).type)
            assertEquals(1 + k, c.getValue(13 + 12 * k + 11).parent)
        }
        assertEquals(13 + 12 * 12, p.components.size)
    }

    @Test fun `pet house keeps the OSRS 300x250 and the numbering of PohMenagerie`() {
        val p = port(211)
        val c = p.components.associateBy { it.id }
        assertEquals(300 to 250, c.getValue(0).w to c.getValue(0).h)
        assertEquals(listOf("Close"), c.getValue(21).ops)
        for (i in 0 until 72) {
            val pet = c.getValue(22 + i)
            assertEquals(7, pet.parent); assertTrue(pet.hidden)
            assertEquals(44 * (i % 6) to 40 * (i / 6), pet.x to pet.y)
            assertEquals("Take", pet.ops[0]); assertEquals("Examine", pet.ops[9])
        }
        assertEquals(listOf(9, 9, 9), (94..96).map { c.getValue(it).parent })
        assertTrue(c.getValue(95).hidden)
        assertEquals("Allow pets to roam", c.getValue(96).text)
        assertEquals(7, c.getValue(8).scrollbarFor)
        assertEquals(97, p.components.size)
    }

    @Test fun `report window keeps the numbering of ReportAbuseOsrs`() {
        val p = port(875)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(listOf("Close"), c.getValue(23).ops)
        assertEquals(listOf("Next"), c.getValue(5).ops)
        assertEquals(listOf("Check Name"), c.getValue(14).ops)
        assertEquals(listOf("Change"), c.getValue(11).ops)
        // toggles from 64: mute 64..67, ignore 68..71 (rect, on, off, text)
        assertEquals(11, c.getValue(69).parent); assertFalse(c.getValue(69).hidden)
        assertEquals(11, c.getValue(70).parent); assertTrue(c.getValue(70).hidden)
        assertEquals(10, c.getValue(65).parent)
        for ((r, rule) in OsrsUiWindowsPort.RULES.withIndex()) {
            val rect = c.getValue(72 + 3 * r)
            assertEquals(listOf("Report for"), rect.ops); assertEquals(19, rect.parent)
            assertEquals(rule, c.getValue(72 + 3 * r + 2).text)
        }
        assertEquals("A", c.getValue(72 + 3 * 9 + 1).text)
        assertEquals(19, c.getValue(20).scrollbarFor)
        assertEquals(72 + 3 * 18, p.components.size)
    }

    /** INTERFACES-OSRS-GROOTTE/06: OSRS Collection Box 402 keeps the numbering of GrandExchangeCollectBox (slots from 26, 23 each). */
    @Test fun `collection box keeps the OSRS size and the numbering of GrandExchangeCollectBox`() {
        val p = port(402)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(460 to 247, c.getValue(1).w to c.getValue(1).h)
        assertEquals(listOf("Close"), c.getValue(25).ops)
        assertEquals(23, OsrsUiWindowsPort.COLLECT_PER_SLOT)
        for (s in 0 until 8) {
            val layer = 5 + s
            val base = 26 + 23 * s
            assertEquals(100 to 74, c.getValue(layer).w to c.getValue(layer).h)
            assertTrue((base until base + 23).all { c.getValue(it).parent == layer }, "slot $s parent")
            for (item in listOf(c.getValue(base + 3), c.getValue(base + 4))) {
                assertEquals(5, item.type); assertTrue(item.hidden); assertEquals(36 to 32, item.w to item.h)
                assertEquals("Examine", item.ops[9]); assertEquals(1, item.outline)
            }
            assertEquals(10 to 32, c.getValue(base + 3).x to c.getValue(base + 3).y)
            assertEquals(54 to 32, c.getValue(base + 4).x to c.getValue(base + 4).y)
            val bar = c.getValue(base + 15)
            assertEquals(3, bar.type); assertTrue(bar.hidden); assertEquals(9 to 9, bar.x to bar.y); assertEquals(16, bar.h)
            assertEquals(OsrsUiWindowsPort.GE_SMALLICONS_BUY, c.getValue(base + 19).sprite)
            assertEquals(OsrsUiWindowsPort.GE_SMALLICONS_SELL, c.getValue(base + 20).sprite)
            assertEquals(6, c.getValue(base + 22).type)
        }
        assertEquals(listOf("Collect to inventory"), c.getValue(3).ops)
        assertEquals(listOf("Collect to bank"), c.getValue(4).ops)
        assertEquals("Inventory", c.getValue(26 + 8 * 23 + 1).text)
        assertEquals("Bank", c.getValue(26 + 8 * 23 + 3).text)
        assertEquals(26 + 8 * 23 + 4, p.components.size)
    }

    /** INTERFACES-OSRS-GROOTTE/07: item sets 451 keeps the numbering of GeItemSetsOsrs (sets from 21, filter text 150). */
    @Test fun `item sets keep the OSRS size and the numbering of GeItemSetsOsrs`() {
        val p = port(451)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(400 to 294, c.getValue(0).w to c.getValue(0).h)
        for (i in 0 until OsrsUiWindowsPort.ITEMSET_SLOTS) {
            val set = c.getValue(21 + i)
            assertEquals(5, set.type); assertEquals(2, set.parent); assertTrue(set.hidden)
            assertEquals(46 * (i % 8) to 48 * (i / 8), set.x to set.y)
            assertEquals("Examine", set.ops[9])
        }
        assertEquals(listOf("Filter"), c.getValue(7).ops)
        assertEquals("Show <col=ffffff>craftable <col=ff981f>sets", c.getValue(21 + OsrsUiWindowsPort.ITEMSET_SLOTS + 9).text)
        assertEquals(2, c.getValue(3).scrollbarFor)
        assertEquals(21 + OsrsUiWindowsPort.ITEMSET_SLOTS + 10, p.components.size)
    }

    /**
     * INTERFACES-OSRS-GROOTTE/36 (besluit eigenaar 09-12 'OSRS-venster + LootShare/CoinShare'): chatchannel_setup 94 keeps OSRS 480x305
     * and the numbering friends_chat.plugin uses: value texts 10/13/16/19 (white, OSRS ops), close [OsrsUiWindowsPort.FC_CLOSE], the two
     * extra rows LootShare [FC_LOOT] (1108's 8 ops) and CoinShare [FC_COIN] in the place of the hidden instructions 94:8, and the 667
     * friend list as the onLoad of 94:28 (first copied script, this component, scrollbar 29).
     */
    @Test fun `chat-channel setup keeps OSRS 480x305 and the numbering of friends_chat`() {
        val p = port(94)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(480 to 305, c.getValue(2).w to c.getValue(2).h)
        assertEquals(listOf("Set prefix", "Disable"), c.getValue(10).ops)
        assertEquals("Anyone", c.getValue(13).ops.first()); assertEquals("Only me", c.getValue(16).ops[8])
        for (t in listOf(10, 13, 16, 19)) assertEquals(0xffffff, c.getValue(t).colour, "value text $t white")
        assertEquals(listOf("Close"), c.getValue(OsrsUiWindowsPort.FC_CLOSE).ops)
        assertEquals("Chat-channel Setup", c.getValue(OsrsUiWindowsPort.FC_CLOSE - 12).text)
        assertEquals(OsrsUiWindowsPort.FC_LOOT_OPS, c.getValue(OsrsUiWindowsPort.FC_LOOT).ops)
        assertEquals(listOf("Toggle CoinShare"), c.getValue(OsrsUiWindowsPort.FC_COIN).ops)
        assertEquals(OsrsUiWindowsPort.FC_WAR_OPS, c.getValue(OsrsUiWindowsPort.FC_WAR).ops)
        assertEquals("Only me", OsrsUiWindowsPort.FC_WAR_OPS[7], "op8 = rank 7 = owner (FriendsChat.setClanWarsRank(op - 1))")
        assertEquals(7, c.getValue(OsrsUiWindowsPort.FC_LOOT).parent); assertEquals(199, c.getValue(OsrsUiWindowsPort.FC_LOOT).y)
        assertEquals(218, c.getValue(OsrsUiWindowsPort.FC_COIN).y); assertEquals(237, c.getValue(OsrsUiWindowsPort.FC_WAR).y)
        // CLAN-OF-FC-WEG/06: three rows of 19 end inside panel 7 (256 high).
        assertTrue(c.getValue(OsrsUiWindowsPort.FC_WAR).y + c.getValue(OsrsUiWindowsPort.FC_WAR).h <= 256, "clan wars row inside the panel")
        assertTrue(c.getValue(8).hidden, "instructions make room for the three rows")
        assertEquals(listOf(OsrsUiWindowsPort.FRIENDLIST_SOURCES.keys.first(), DeathsOfficeInterfaceImportTool.EVENT_COM,
            OsrsInterfacePortTool.LOCAL_COMPONENT - 29), c.getValue(28).onLoad)
        assertEquals(480 to 305, c.getValue(30).w to c.getValue(30).h, "tooltip layer as 1108:34")
        assertEquals(listOf("Name", "Rank"), p.components.filter { it.parent == 25 || it.parent == 26 }.map { it.text })
        // the onLoad argument resolves to this interface's scrollbar
        val bytes = OsrsInterfacePortTool.encode(c.getValue(28), 1283)
        assertTrue(bytes.toList().windowed(4).any { it == listOf(0x05, 0x03, 0x00, 0x1d).map(Int::toByte) }, "packed 1283:29 in the hook")
    }

    /** INTERFACES-OSRS-GROOTTE/08: the wilderness warning 475 keeps the numbering of DangerWarning (close 27, yes text 29, toggle 33/34). */
    @Test fun `wilderness warning keeps the OSRS size and the numbering of DangerWarning`() {
        val p = port(475)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(375 to 245, c.getValue(1).w to c.getValue(1).h)
        assertEquals(listOf("Close"), c.getValue(27).ops)
        assertEquals("Enter Wilderness", c.getValue(29).text); assertEquals(11, c.getValue(29).parent)
        assertEquals("Don't go", c.getValue(31).text); assertEquals(12, c.getValue(31).parent)
        assertEquals(13, c.getValue(33).parent); assertFalse(c.getValue(33).hidden)
        assertEquals(13, c.getValue(34).parent); assertTrue(c.getValue(34).hidden)
        assertEquals("Don't ask me this again", c.getValue(35).text)
        assertEquals(36, p.components.size)
    }

    @Test fun `item set script sets trans and op 1`() {
        val b = OsrsUiWindowsPort.itemSetScript()
        val count = ((b[b.size - 19].toInt() and 0xFF) shl 24) or ((b[b.size - 18].toInt() and 0xFF) shl 16) or
            ((b[b.size - 17].toInt() and 0xFF) shl 8) or (b[b.size - 16].toInt() and 0xFF)
        assertEquals(8, count)
    }

    @Test fun `nonum script draws one object without its count`() {
        val b = OsrsUiWindowsPort.noNumScript()
        val count = ((b[b.size - 19].toInt() and 0xFF) shl 24) or ((b[b.size - 18].toInt() and 0xFF) shl 16) or
            ((b[b.size - 17].toInt() and 0xFF) shl 8) or (b[b.size - 16].toInt() and 0xFF)
        assertEquals(5, count)
        // IF_SETOBJECT_NONUM 2205 (0x089D) right after obj / 1 / component, then RETURN.
        assertEquals(listOf(0x08, 0x9D), listOf(b[1 + 6 * 3].toInt() and 0xFF, b[2 + 6 * 3].toInt() and 0xFF))
    }

    @Test fun `bar script sizes and colours one component`() {
        val b = OsrsUiWindowsPort.barScript()
        val count = ((b[b.size - 19].toInt() and 0xFF) shl 24) or ((b[b.size - 18].toInt() and 0xFF) shl 16) or
            ((b[b.size - 17].toInt() and 0xFF) shl 8) or (b[b.size - 16].toInt() and 0xFF)
        assertEquals(10, count)
    }

    @Test fun `setops script sets op 1 to 4 from the four strings`() {
        val b = OsrsUiWindowsPort.setOpsScript()
        // name byte, 16 instructions (4 x string, constant, component, IF_SETOP) + RETURN, then the trailer.
        val count = ((b[b.size - 19].toInt() and 0xFF) shl 24) or ((b[b.size - 18].toInt() and 0xFF) shl 16) or
            ((b[b.size - 17].toInt() and 0xFF) shl 8) or (b[b.size - 16].toInt() and 0xFF)
        assertEquals(17, count)
    }

    @Test fun `deposit box keeps the OSRS 425x311 and the numbering of DepositBoxOsrs`() {
        val p = port(192)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(OsrsUiWindowsPort.DEPOSIT_END, p.components.size)
        assertEquals(425 to 311, c.getValue(0).w to c.getValue(0).h)
        assertEquals(listOf("Close"), c.getValue(OsrsUiWindowsPort.DEPOSIT_CLOSE).ops)
        assertEquals("The Bank of Gielinor - Item Deposits", c.getValue(44).text)
        // worn slots: background, item (hidden until the server sets it), the empty-slot icon (helmet = wornicons,0 = 156).
        assertEquals(10, c.getValue(OsrsUiWindowsPort.depositWornItem(0)).parent)
        assertTrue(c.getValue(OsrsUiWindowsPort.depositWornItem(0)).hidden)
        assertEquals(156, c.getValue(OsrsUiWindowsPort.depositWornIcon(0)).sprite)
        assertEquals(20, c.getValue(OsrsUiWindowsPort.depositWornItem(10)).parent)
        val grid = c.getValue(OsrsUiWindowsPort.DEPOSIT_GRID)
        assertEquals(listOf(24, 16, 8, 162, 248), listOf(grid.parent, grid.x, grid.y, grid.w, grid.h))
        assertEquals(listOf("Deposit inventory"), c.getValue(OsrsUiWindowsPort.DEPOSIT_INV_BUTTON).ops)
        assertEquals(listOf("Deposit worn items"), c.getValue(OsrsUiWindowsPort.DEPOSIT_WORN_BUTTON).ops)
        assertEquals("Set custom quantity", c.getValue(38).ops[1])
        for (b in 35..39) {
            val on = c.getValue(OsrsUiWindowsPort.depositQuantityOn(b))
            assertEquals(b to true, on.parent to on.hidden)
            assertEquals(4, c.getValue(OsrsUiWindowsPort.depositQuantityOn(b) + 10).type)
        }
        assertTrue(c.getValue(OsrsUiWindowsPort.DEPOSIT_MENU_BUTTON).hidden && c.getValue(OsrsUiWindowsPort.DEPOSIT_LOCK_MENU).hidden)
    }

    @Test fun `itemsets side keeps the OSRS 190x261 grid of 825`() {
        val c = port(430).components.associateBy { it.id }
        assertEquals(190 to 261, c.getValue(0).w to c.getValue(0).h)
        val first = c.getValue(OsrsUiWindowsPort.SIDE_SETS_FIRST)
        val last = c.getValue(OsrsUiWindowsPort.SIDE_SETS_FIRST + 27)
        assertEquals(listOf(16, 8, 36, 32), listOf(first.x, first.y, first.w, first.h))
        assertEquals(16 + 3 * 42 to 8 + 6 * 36, last.x to last.y)
        assertEquals("Unpack", first.ops.first())
        assertEquals("Examine", first.ops[9])
        assertTrue(first.hidden)
    }

    @Test fun `grave monument keeps the OSRS 488x300 with item 8 and inscription 7`() {
        // The monument models 3485 / 2348 come in through MODELS_IMPORT (cache tx-20261208-235806: 71179 / 71180, interfaces.tsv).
        OsrsInterfacePortTool.uiModels = mapOf(3485 to 71179, 2348 to 71180)
        try {
            val c = port(272).components.associateBy { it.id }
            // root: width = parent - 24 (488 in the 512 game screen), height 300, 20 down.
            assertEquals(listOf(24, 1, 300, 20), c.getValue(0).let { listOf(it.w, it.wMode, it.h, it.y) })
            assertEquals("Grave Monument", c.getValue(10).text)
            assertEquals(6 to 2, c.getValue(8).type to c.getValue(8).parent)
            assertEquals(4 to 2, c.getValue(7).type to c.getValue(7).parent)
            assertEquals(listOf(71179, 71179, 71180), listOf(4, 6, 8).map { c.getValue(it).model })
            // the close of the steelborder (temple_of_saradomin MONUMENT_CLOSE): sprite 535 with op 1 Close.
            assertEquals(listOf("Close"), c.getValue(20).ops)
        } finally {
            OsrsInterfacePortTool.uiModels = emptyMap()
        }
    }

    /** INTERFACES-OSRS-GROOTTE/30: crafting_gold 446 keeps the OSRS 492x300 and the numbering of GoldJewelleryUi. */
    @Test fun `gold jewellery keeps the OSRS 492x300 and the numbering of GoldJewelleryUi`() {
        val p = port(446)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(492 to 300, c.getValue(0).w to c.getValue(0).h)
        // every product / mould slot is a model component without a model (the server sets the object), no static op
        for (slot in listOf(4, 8, 16, 19, 23, 30, 33, 37, 44, 47, 50, 52, 58)) {
            assertEquals(6 to -1, c.getValue(slot).type to c.getValue(slot).model, "slot $slot")
            assertTrue(c.getValue(slot).ops.isEmpty(), "slot $slot ops")
        }
        assertEquals(464, c.getValue(8).zoom)
        assertEquals("Rings", c.getValue(2).text)
        assertEquals("You need a ring mould to craft rings.", c.getValue(5).text)
        assertTrue(c.getValue(3).hidden); assertTrue(c.getValue(6).hidden)
        assertEquals(6, c.getValue(8).parent); assertEquals(51, c.getValue(52).parent)
        assertEquals(listOf("Close"), c.getValue(OsrsUiWindowsPort.GOLD_CLOSE).ops)
        assertEquals("What would you like to make?", c.getValue(OsrsUiWindowsPort.GOLD_CLOSE - 10).text)
        for ((k, b) in OsrsUiWindowsPort.GOLD_MAKE.keys.withIndex()) {
            assertEquals(listOf("Quantity:"), c.getValue(b).ops, "button $b")
            assertEquals(b, c.getValue(OsrsUiWindowsPort.goldOut(k)).parent)
            assertFalse(c.getValue(OsrsUiWindowsPort.goldOut(k)).hidden)
            assertTrue(c.getValue(OsrsUiWindowsPort.goldIn(k)).hidden)
            assertEquals(921, c.getValue(OsrsUiWindowsPort.goldIn(k) + 2).sprite)
            assertEquals(4 to b, c.getValue(OsrsUiWindowsPort.goldText(k)).let { it.type to it.parent })
        }
        assertEquals("<col=ff9040>10</col>", c.getValue(62).opBase)
        assertEquals("10", c.getValue(OsrsUiWindowsPort.goldText(2)).text)
        assertEquals(OsrsUiWindowsPort.goldText(5) + 1, p.components.size)
    }

    /** INTERFACES-OSRS-GROOTTE/27: smithing 312 keeps the OSRS 500x320, the quantity column and per slot item / name / bars. */
    @Test fun `smithing keeps the OSRS 500x320 and the numbering of SmithingUi`() {
        val p = port(312)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(500 to 320, c.getValue(0).w to c.getValue(0).h)
        assertEquals(OsrsUiWindowsPort.SMITH_END, p.components.size)
        assertEquals(listOf("Close"), c.getValue(OsrsUiWindowsPort.SMITH_CLOSE).ops)
        assertEquals("What would you like to make?", c.getValue(OsrsUiWindowsPort.SMITH_CLOSE - 10).text)
        // the 667 client clips children to their layer: the makex column is as high as 5 steps + a button
        assertEquals(37 + 5 * OsrsUiWindowsPort.SMITH_STEP, c.getValue(OsrsUiWindowsPort.SMITH_MAKEX).h)
        for ((k, b) in OsrsUiWindowsPort.SMITH_MAKE.keys.withIndex()) {
            assertEquals(OsrsUiWindowsPort.SMITH_MAKEX, c.getValue(b).parent, "button $b")
            assertEquals(listOf("Quantity:"), c.getValue(b).ops, "button $b")
            assertEquals(b, c.getValue(OsrsUiWindowsPort.smithOut(k)).parent)
            assertTrue(c.getValue(OsrsUiWindowsPort.smithIn(k)).hidden)
            assertEquals(4 to b, c.getValue(OsrsUiWindowsPort.smithText(k)).let { it.type to it.parent })
        }
        assertEquals((6 to 36) to (76 to 55), c.getValue(9).let { (it.x to it.y) to (it.w to it.h) })
        assertEquals(386 to 68, c.getValue(38).let { it.x to it.w })
        for (slot in OsrsUiWindowsPort.SMITH_SLOTS) {
            val item = c.getValue(OsrsUiWindowsPort.smithItem(slot))
            assertEquals(listOf(5, slot, 11, 2, 36, 32), listOf(item.type, item.parent, item.x, item.y, item.w, item.h), "slot $slot item")
            val name = c.getValue(OsrsUiWindowsPort.smithName(slot))
            val bars = c.getValue(OsrsUiWindowsPort.smithBars(slot))
            assertEquals(listOf(4, slot, 7, 31, c.getValue(slot).w - 7), listOf(name.type, name.parent, name.x, name.y, name.w), "slot $slot name")
            assertEquals(listOf(4, slot, 7, 43, 0xff981f), listOf(bars.type, bars.parent, bars.x, bars.y, bars.colour), "slot $slot bars")
        }
    }

    /** INTERFACES-OSRS-GROOTTE/63: aluft_cooking 49 keeps the OSRS 490x320, the 4x2 cocktail grid, five ingredient slots and Create. */
    @Test fun `gnome cocktails keep the OSRS 490x320 and the numbering of CocktailMaking`() {
        val w = OsrsUiWindowsPort
        val p = port(49)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(490 to 320, c.getValue(0).w to c.getValue(0).h)
        assertEquals(w.GNOME_END, p.components.size)
        assertEquals("Gnome Cocktails", c.getValue(w.GNOME_TITLE).text)
        assertEquals(listOf("Close"), c.getValue(w.GNOME_CLOSE).ops)
        assertEquals(listOf("Create"), c.getValue(w.GNOME_CREATE).ops)
        assertEquals(80 to 50, c.getValue(w.GNOME_CREATE).let { it.w to it.h })
        assertFalse(c.getValue(w.GNOME_CREATE_OUT).hidden)
        assertTrue(c.getValue(w.GNOME_CREATE_IN).hidden)
        assertEquals(listOf(4, w.GNOME_CREATE) to "Create", c.getValue(w.GNOME_CREATE_TEXT).let { listOf(it.type, it.parent) to it.text })
        assertEquals(7, w.GNOME_COCKTAILS.size)
        w.GNOME_COCKTAILS.forEachIndexed { k, name ->
            val x = 117 * (k % 4)
            val y = 80 * (k / 4)
            val item = c.getValue(w.gnomeItem(k))
            assertEquals(listOf(5, w.GNOME_CUISINE, x + 40, y + 8, 36, 32), listOf(item.type, item.parent, item.x, item.y, item.w, item.h), name)
            val text = c.getValue(w.gnomeName(k))
            assertEquals(listOf(4, w.GNOME_CUISINE, x, y + 48, 117, 32), listOf(text.type, text.parent, text.x, text.y, text.w, text.h), name)
            assertEquals(name, text.text)
            val click = c.getValue(w.gnomeClick(k))
            assertEquals(listOf(0, w.GNOME_CLICK, x + 3, y + 3, 111, 74), listOf(click.type, click.parent, click.x, click.y, click.w, click.h), name)
            assertEquals(listOf("Select") to "<col=ff9040>$name</col>", click.ops to click.opBase)
        }
        assertEquals(listOf(w.GNOME_INGREDIENTS, 10, 5, 0), c.getValue(w.GNOME_CHOSEN_NAME).let { listOf(it.parent, it.x, it.y, it.xMode) })
        assertEquals(listOf(w.GNOME_INGREDIENTS, 10, 5, 2), c.getValue(w.GNOME_CHOSEN_LEVEL).let { listOf(it.parent, it.x, it.y, it.xMode) })
        for (i in 0 until 5) {
            val slot = c.getValue(w.gnomeSlot(i))
            assertEquals(listOf(0, w.GNOME_INGREDIENTS, 63, 115), listOf(slot.type, slot.parent, slot.w, slot.h), "slot $i")
            assertTrue(slot.hidden, "slot $i is shown by the server")
            assertEquals(listOf(5, slot.id, 13, 26, 36, 32), c.getValue(w.gnomeSlotItem(i)).let { listOf(it.type, it.parent, it.x, it.y, it.w, it.h) })
            assertEquals(listOf(4, slot.id, 0, 63, 63, 16), c.getValue(w.gnomeSlotCount(i)).let { listOf(it.type, it.parent, it.x, it.y, it.w, it.h) })
            assertEquals(listOf(4, slot.id, 0, 79, 63, 32), c.getValue(w.gnomeSlotName(i)).let { listOf(it.type, it.parent, it.x, it.y, it.w, it.h) })
        }
        // [proc,gnome_create_ingredient]: slot x = 63 i + 63 / 2 * (5 - n)
        assertEquals(listOf(0, 63, 252), listOf(w.gnomeSlotX(0, 5), w.gnomeSlotX(1, 5), w.gnomeSlotX(4, 5)))
        assertEquals(listOf(93, 156), listOf(w.gnomeSlotX(0, 2), w.gnomeSlotX(1, 2)))
    }

    /** INTERFACES-OSRS-GROOTTE/20: xpreward 240 keeps the OSRS 508x314, 24 stat buttons (grey + hidden red 9-slice, icon) and confirm. */
    @Test fun `genie lamp keeps the OSRS 508x314 and the numbering of LampUi`() {
        val p = port(240)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(508 to 314, c.getValue(0).w to c.getValue(0).h)
        assertEquals(OsrsUiWindowsPort.LAMP_END, p.components.size)
        assertEquals(24, OsrsUiWindowsPort.LAMP_SLOTS.size)
        for ((k, slot) in OsrsUiWindowsPort.LAMP_SLOTS.keys.withIndex()) {
            val (name, icon) = OsrsUiWindowsPort.LAMP_SLOTS.getValue(slot)
            assertEquals(listOf(name), c.getValue(slot).ops, "slot $slot")
            assertEquals(31 to 31, c.getValue(slot).w to c.getValue(slot).h)
            assertFalse(c.getValue(OsrsUiWindowsPort.lampGrey(k)).hidden)
            assertTrue(c.getValue(OsrsUiWindowsPort.lampRed(k)).hidden)
            assertEquals(slot, c.getValue(OsrsUiWindowsPort.lampRed(k)).parent)
            assertEquals(OsrsUiWindowsPort.lampGrey(k), c.getValue(OsrsUiWindowsPort.lampGrey(k) + 1).parent)
            val i = c.getValue(OsrsUiWindowsPort.lampIcon(k))
            assertEquals(listOf(5, slot, 25, 25, icon), listOf(i.type, i.parent, i.w, i.h, i.sprite), "icon $slot")
        }
        assertEquals("Summoning", OsrsUiWindowsPort.LAMP_SLOTS.getValue(7).first)
        assertEquals("Attack" to 197, OsrsUiWindowsPort.LAMP_SLOTS.getValue(2))
        assertEquals(listOf("Confirm"), c.getValue(OsrsUiWindowsPort.LAMP_CONFIRM).ops)
        val t = c.getValue(OsrsUiWindowsPort.LAMP_CONFIRM_TEXT)
        assertEquals(listOf(4, OsrsUiWindowsPort.LAMP_CONFIRM, 0x9f9f9f), listOf(t.type, t.parent, t.colour))
        assertEquals("Confirm", t.text)
        assertEquals(listOf("Close"), c.getValue(OsrsUiWindowsPort.LAMP_CLOSE).ops)
    }

    @Test fun `bank pin settings keep the OSRS 488x322 and the numbering of BankPin`() {
        val p = port(14)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(OsrsUiWindowsPort.PIN_END, p.components.size)
        assertEquals(488 to 322, c.getValue(OsrsUiWindowsPort.PIN_VIEW).w to c.getValue(OsrsUiWindowsPort.PIN_VIEW).h)
        assertTrue(c.getValue(OsrsUiWindowsPort.PIN_VIEW).hidden && c.getValue(OsrsUiWindowsPort.PIN_CONFIRM).hidden)
        assertEquals("Bank PIN Settings", c.getValue(38).text)
        assertEquals(listOf("Close"), c.getValue(OsrsUiWindowsPort.PIN_CLOSE).ops)
        // [proc,steelbox] 249 on 3 / 11 / 16 / 28 / 31 / 34: 8 graphics each from 49, the first a steelborder,0 corner of its box.
        for ((k, box) in listOf(3, 11, 16, 28, 31, 34).withIndex()) {
            val first = c.getValue(49 + 8 * k)
            assertEquals(box to 5, first.parent to first.type)
        }
        for (b in OsrsUiWindowsPort.PIN_BUTTONS) assertEquals(listOf("Select"), c.getValue(b).ops)
        assertEquals("Set a PIN", c.getValue(19).text)
        assertEquals("Cancel the PIN that's pending", c.getValue(27).text)
    }

    @Test fun `price checker keeps the OSRS 480x314 and the numbering of PriceChecker`() {
        val p = port(464)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(OsrsUiWindowsPort.PRICE_END, p.components.size)
        assertEquals(480 to 314, c.getValue(0).w to c.getValue(0).h)
        assertEquals("Grand Exchange guide prices", c.getValue(14).text)
        assertEquals(listOf("Close"), c.getValue(OsrsUiWindowsPort.PRICE_CLOSE).ops)
        assertEquals(listOf("Search for item"), c.getValue(OsrsUiWindowsPort.PRICE_SEARCH).ops)
        assertEquals(listOf("Add all"), c.getValue(OsrsUiWindowsPort.PRICE_ADD_ALL).ops)
        // [proc,ge_pricechecker_redraw] 787: 5 per row, 89 apart, rows of 67, item centred 26 in an 88 wide column, text under it.
        val item7 = c.getValue(OsrsUiWindowsPort.priceItem(7))
        assertEquals(listOf(OsrsUiWindowsPort.PRICE_ITEMS, 2 * 89 + 26, 67, 36, 32), listOf(item7.parent, item7.x, item7.y, item7.w, item7.h))
        assertTrue(item7.hidden)
        assertEquals(listOf("Remove", "Remove-5", "Remove-10", "Remove-All", "Remove-X"), item7.ops.take(5))
        assertEquals("Examine", item7.ops[9])
        val text7 = c.getValue(OsrsUiWindowsPort.priceText(7))
        assertEquals(listOf(4, 2 * 89, 67 + 32, 88, 35, 0xffffff), listOf(text7.type, text7.x, text7.y, text7.w, text7.h, text7.colour))
        assertEquals(15, c.getValue(OsrsUiWindowsPort.PRICE_OUTPUT).lineHeight)
        assertEquals(OsrsUiWindowsPort.PRICE_ITEMS, c.getValue(OsrsUiWindowsPort.PRICE_SCROLLBAR).scrollbarFor)
        assertEquals(402, c.getValue(OsrsUiWindowsPort.PRICE_ITEMS).scrollH)
    }

    @Test fun `poh costumes keep the OSRS 500 width and the numbering of PohCostumeOsrs`() {
        val p = port(675)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(OsrsUiWindowsPort.COSTUME_BIG2.end, p.components.size)
        assertEquals(500, c.getValue(1).w)
        assertEquals(listOf("Close"), c.getValue(OsrsUiWindowsPort.COSTUME_CLOSE).ops)
        assertEquals(4, c.getValue(OsrsUiWindowsPort.COSTUME_TITLE).type)
        assertEquals(listOf("Search"), c.getValue(OsrsUiWindowsPort.COSTUME_SEARCH).ops)
        assertEquals(listOf("Deposit inventory"), c.getValue(OsrsUiWindowsPort.COSTUME_DEPOSITALL).ops)
        assertTrue(c.getValue(OsrsUiWindowsPort.COSTUME_TIER).hidden && c.getValue(OsrsUiWindowsPort.COSTUME_MODE).hidden)
        assertEquals(OsrsUiWindowsPort.COSTUME_ITEMS, c.getValue(OsrsUiWindowsPort.COSTUME_SCROLLBAR).scrollbarFor)
        for (kind in OsrsUiWindowsPort.COSTUME_KINDS) {
            val b = kind.block(kind.count - 1)
            assertEquals(OsrsUiWindowsPort.COSTUME_ITEMS, c.getValue(b).parent)
            assertEquals(897, c.getValue(b + 1).sprite)
            assertEquals(1040 to 120, c.getValue(b + 2).sprite to c.getValue(b + 2).opacity)
            assertEquals(2496, c.getValue(b + 3).sprite)
            assertEquals(4, c.getValue(b + 6).type)
            val last = c.getValue(b + kind.size - 1)
            assertEquals(b, last.parent)
            assertEquals(3 + 42 * (kind.cols - 1) to 20 + 37 * (kind.rows - 1), last.x to last.y)
            assertEquals("Examine", last.ops.last())
        }
    }

    @Test fun `pest control rewards keep the OSRS 490x320 and the numbering of PestControlRewardsOsrs`() {
        val p = port(243)
        val c = p.components.associateBy { it.id }
        assertEquals(p.components.size, c.size, "unique ids")
        assertEquals(490 to 320, c.getValue(0).w to c.getValue(0).h)
        assertEquals("Void Knights' Reward Options", c.getValue(10).text)
        assertEquals(listOf("Close"), c.getValue(OsrsUiWindowsPort.PEST_FIRST - 3).ops)
        assertEquals(25, OsrsUiWindowsPort.PEST_SLOTS.size)
        // [proc,pest_rewards_draw]: attack (0, 3), strength (225, 3), ..., the void seal (225, 344) = OSRS row 31.
        val seal = OsrsUiWindowsPort.PEST_SLOTS.first { it.key == "VOID_SEAL" }
        assertEquals(225 to 344, seal.x to seal.y)
        assertEquals(listOf(148, 231, 454), OsrsUiWindowsPort.PEST_DIVIDERS)
        val attack = OsrsUiWindowsPort.PEST_BASE.getValue("ATTACK")
        assertEquals(OsrsUiWindowsPort.PEST_FIRST, attack)
        assertEquals(197, c.getValue(attack).sprite)
        assertEquals(listOf("Attack XP: 1 point"), c.getValue(attack + 2).ops)
        assertEquals(listOf("Attack XP: 100 points"), c.getValue(attack + 4).ops)
        val mace = OsrsUiWindowsPort.PEST_BASE.getValue("VOID_MACE")
        assertEquals(3, c.getValue(mace).type)
        assertEquals(listOf("Void Knight Mace"), c.getValue(mace).ops)
        assertEquals(1, c.getValue(mace + 1).outline)
        val spinner = OsrsUiWindowsPort.PEST_BASE.getValue("SPINNER_CHARM")
        assertEquals(listOf("Spinner Charm x28: 56 points"), c.getValue(spinner + 4).ops)
        for (s in OsrsUiWindowsPort.PEST_SLOTS) {
            val b = OsrsUiWindowsPort.PEST_BASE.getValue(s.key)
            assertTrue((b until b + s.kind.size).all { c.getValue(it).parent == OsrsUiWindowsPort.PEST_OPTIONS }, s.key)
        }
        assertEquals(OsrsUiWindowsPort.PEST_OPTIONS, c.getValue(OsrsUiWindowsPort.PEST_SCROLLBAR).scrollbarFor)
        assertEquals(534, c.getValue(OsrsUiWindowsPort.PEST_OPTIONS).scrollH)
        assertFalse(c.getValue(OsrsUiWindowsPort.PEST_CONFIRM_IN).hidden)
        assertTrue(c.getValue(OsrsUiWindowsPort.PEST_CONFIRM_OUT).hidden)
        assertEquals(OsrsUiWindowsPort.PEST_CONFIRM_OUT, c.getValue(OsrsUiWindowsPort.PEST_CONFIRM_NAME).parent)
        val click = c.getValue(OsrsUiWindowsPort.PEST_CONFIRM_CLICK)
        assertEquals(listOf("Confirm"), click.ops); assertTrue(click.hidden); assertEquals(OsrsUiWindowsPort.PEST_CONFIRM, click.parent)
        assertEquals(OsrsUiWindowsPort.PEST_CONFIRM_CLICK + 1, p.components.size)
    }

    /**
     * INTERFACES-OSRS-GROOTTE/12-13/37: the Castle Wars overlays 58/59 keep the OSRS layout (side box 106x172 at 3,80, timer bottom
     * right) and their models - the same meshes under their own id, the barricade 14205 and the 475 skulls through the imported ids
     * (wide ids in archive 37 are written with type flag 0x40).
     */
    @Test fun `castle wars overlays keep the OSRS layout and models`() {
        val imported = mapOf(14205 to 71176, 24206 to 71177, 24207 to 71178)
        OsrsInterfacePortTool.uiModels = OsrsUiWindowsPort.MODELS_SAME.associateWith { it } + imported
        try {
            for (g in listOf(58, 59)) {
                val p = port(g)
                val c = p.components.associateBy { it.id }
                assertEquals(29, p.components.size, "$g: no appended parts")
                assertEquals(listOf(3, 80, 106, 172), c.getValue(3).let { listOf(it.x, it.y, it.w, it.h) }, "$g side box")
                assertEquals(listOf(4855, 4859, 4861, 4861, 4853, 71176), listOf(4, 6, 8, 10, 12, 14).map { c.getValue(it).model }, "$g side models")
                assertTrue(listOf(4, 6, 8, 10, 12, 14).all { c.getValue(it).type == 6 && c.getValue(it).parent == 3 })
                assertEquals(0x40, OsrsInterfacePortTool.encode(c.getValue(14))[1].toInt() and 0x40, "$g barricade is wide")
                assertEquals(0, OsrsInterfacePortTool.encode(c.getValue(4))[1].toInt() and 0x40)
                val timer = if (g == 58) 18 else 28
                assertEquals(listOf(2, 2, 69, 14), c.getValue(timer).let { listOf(it.xMode, it.yMode, it.w, it.h) }, "$g timer")
                val flags = p.components.filter { it.type == 6 && it.model in setOf(4858, 4862) }
                assertEquals(listOf(4858 to 0, 4862 to 126), flags.map { it.model to it.x }, "$g flags")
                // OSRS 2nd camera byte (json rotZ) = 667 yan (yaw), 3rd (json rotY) = zan: the flags turn, they do not roll.
                assertEquals(listOf(listOf(0, 175, 0), listOf(0, 1857, 0)), flags.map { listOf(it.xan, it.yan, it.zan) }, "$g flag camera")
                assertEquals(listOf(85, 171, 0), c.getValue(14).let { listOf(it.xan, it.yan, it.zan) }, "$g barricade camera")
            }
            val skulls = port(475).components.associateBy { it.id }
            assertEquals(listOf(71178, 71177, 71178, 71177), (6..9).map { skulls.getValue(it).model })
            assertTrue((6..9).all { skulls.getValue(it).type == 6 })
        } finally {
            OsrsInterfacePortTool.uiModels = emptyMap()
        }
    }
}
