package gg.rsmod.game.tools.importer

import gg.rsmod.game.tools.importer.OsrsInterfacePortTool.C

/** Static counterparts of the OSRS ge_offers_init (803) script's runtime widgets. */
object OsrsGeOffersPort {
    const val MAIN_GROUP = 465
    const val SIDE_GROUP = 467
    const val SIDE_ITEMS = 0
    const val TITLE = 35
    const val CLOSE = 45
    const val HISTORY = 3
    const val BACK = 4
    const val INDEX = 5
    const val COLLECT_ALL = 6
    const val DETAILS = 15
    const val DETAIL_DESC = 16
    const val DETAIL_GUIDE = 17
    const val SETUP = 26
    const val SETUP_DESC = 27
    const val SETUP_GUIDE = 28
    const val CONFIRM = 30

    private const val SLOT_FIRST = 46
    private const val SLOT_SIZE = 12
    const val SLOTS = 8
    const val SLOT_BAR_WIDTH = 106
    fun slotBuy(slot: Int) = SLOT_FIRST + slot * SLOT_SIZE + 1
    fun slotSell(slot: Int) = slotBuy(slot) + 1
    fun slotEmpty(slot: Int) = slotBuy(slot) + 2
    fun slotView(slot: Int) = slotBuy(slot) + 3
    fun slotType(slot: Int) = slotBuy(slot) + 4
    fun slotItem(slot: Int) = slotBuy(slot) + 6
    fun slotName(slot: Int) = slotBuy(slot) + 7
    fun slotBar(slot: Int) = slotBuy(slot) + 9
    fun slotPrice(slot: Int) = slotBuy(slot) + 10

    const val SETUP_CHOOSE = SLOT_FIRST + SLOTS * SLOT_SIZE
    const val SETUP_ITEM = SETUP_CHOOSE + 1
    const val SETUP_NAME = SETUP_ITEM + 1
    const val QUANTITY = SETUP_NAME + 3
    const val PRICE = QUANTITY + 1
    const val QUANTITY_MINUS = PRICE + 1
    const val QUANTITY_PLUS = QUANTITY_MINUS + 1
    const val QUANTITY_1 = QUANTITY_PLUS + 1
    const val QUANTITY_10 = QUANTITY_1 + 1
    const val QUANTITY_100 = QUANTITY_10 + 1
    const val QUANTITY_LAST = QUANTITY_100 + 1
    const val QUANTITY_X = QUANTITY_LAST + 1
    const val PRICE_MINUS = QUANTITY_X + 1
    const val PRICE_PLUS = PRICE_MINUS + 1
    const val PRICE_MINUS_5 = PRICE_PLUS + 1
    const val PRICE_GUIDE = PRICE_MINUS_5 + 1
    const val PRICE_X = PRICE_GUIDE + 1
    const val PRICE_PLUS_5 = PRICE_X + 1
    const val QUANTITY_LAST_LABEL = PRICE_PLUS_5 + 4
    const val TOTAL = PRICE_PLUS_5 + 10
    const val DETAIL_ITEM = TOTAL + 5
    const val DETAIL_NAME = DETAIL_ITEM + 1
    const val DETAIL_STATUS = DETAIL_NAME + 1
    const val ABORT = DETAIL_STATUS + 1
    const val DETAIL_BAR = ABORT + 3
    const val DETAIL_BAR_WIDTH = 290
    const val DETAIL_COLLECT_FIRST = DETAIL_BAR + 3
    const val COMPONENT_COUNT = DETAIL_COLLECT_FIRST + 4

    fun append(list: MutableList<C>, sprites: MutableSet<Int>, extras: MutableList<String>, title: Int, font: (Int) -> Int) {
        check(title == TITLE && list.size == SLOT_FIRST)
        fun add(c: C) { check(c.id == list.size); list.add(c) }
        fun graphic(p: Int, x: Int, y: Int, w: Int, h: Int, sprite: Int, vararg ops: String, hidden: Boolean = false) {
            if (sprite >= 0) sprites += sprite
            add(C(list.size, 5, x, y, w, h, p, 0, 0, 0, 0, hidden, sprite = sprite, ops = ops.toList(),
                outline = if (sprite == -1) 1 else 0, graphicShadow = if (sprite == -1) 0x333333 else 0))
        }
        fun label(p: Int, x: Int, y: Int, w: Int, h: Int, text: String = "", left: Boolean = false) {
            add(C(list.size, 4, x, y, w, h, p, 0, 0, 0, 0, false, font = font(494), text = text,
                alignX = if (left) 0 else 1, alignY = 1, shadow = true, colour = 0xff981f))
        }
        fun rect(p: Int, x: Int, y: Int, w: Int, h: Int, opacity: Int, filled: Boolean = true) {
            add(C(list.size, 3, x, y, w, h, p, 0, 0, 0, 0, false, opacity = opacity, filled = filled))
        }
        fun ops(id: Int, vararg names: String) {
            val c = list[id]
            list[id] = C(c.id, c.type, c.x, c.y, c.w, c.h, c.parent, c.wMode, c.hMode, c.xMode, c.yMode, c.hidden,
                sprite = c.sprite, ops = names.toList())
        }

        ops(HISTORY, "History")
        ops(COLLECT_ALL, "Collect to inventory", "Collect to bank")
        for (slot in 0 until SLOTS) {
            val parent = 7 + slot
            rect(parent, 0, 0, 115, 110, 195)
            graphic(parent, 13, 48, 35, 35, 1108, "Buy offer")
            graphic(parent, 69, 48, 35, 35, 1106, "Sell offer")
            label(parent, 0, 0, 115, 25, "Empty")
            val view = list.size
            add(C(view, 0, 0, 0, 115, 110, parent, 0, 0, 0, 0, true, ops = listOf("View offer", "Abort offer")))
            label(view, 0, 0, 115, 25)
            graphic(view, 4, 32, 40, 36, 1120)
            graphic(view, 6, 34, 36, 32, -1)
            label(view, 50, 34, 61, 32)
            rect(view, 4, 71, 108, 15, 170)
            rect(view, 5, 72, 0, 13, 0)
            label(view, 3, 88, 109, 20)
        }
        check(list.size == SETUP_CHOOSE)
        graphic(SETUP, 58, 31, 40, 36, 1121, "Choose item")
        graphic(SETUP, 60, 33, 36, 32, -1, hidden = true)
        label(SETUP, 105, 0, 330, 25, left = true)
        label(SETUP, 3, 94, 212, 25, "Quantity")
        label(SETUP, 215, 94, 254, 25, "Price per item")
        label(SETUP, 28, 119, 162, 18)
        label(SETUP, 241, 119, 203, 18)
        graphic(SETUP, 8, 119, 20, 18, 1116, "-1")
        graphic(SETUP, 190, 119, 20, 18, 1117, "+1")
        val quantities = listOf("+1", "+10", "+100", "+1K", "Enter quantity")
        quantities.forEachIndexed { i, op ->
            if (i == 3) graphic(SETUP, 10 + i * 41, 136, 35, 35, 1110, "+1K")
            else graphic(SETUP, 10 + i * 41, 136, 35, 35, 1110, op)
        }
        graphic(SETUP, 220, 119, 20, 18, 1116, "-1")
        graphic(SETUP, 444, 119, 20, 18, 1117, "+1")
        val prices = listOf("-5%", "Guide price", "Enter price", "+5%")
        prices.forEachIndexed { i, op -> graphic(SETUP, 263 + i * 41, 136, 35, 35, 1110, op) }
        listOf("+1", "+10", "+100", "+1K", "X").forEachIndexed { i, text ->
            label(SETUP, 10 + i * 41, 136, 35, 35, text)
        }
        listOf("-5%", "Guide", "X", "+5%").forEachIndexed { i, text ->
            label(SETUP, 263 + i * 41, 136, 35, 35, text)
        }
        label(SETUP, 0, 178, 472, 32)
        graphic(CONFIRM, 0, 0, 152, 40, 812)
        label(CONFIRM, 0, 0, 152, 40, "Confirm")
        graphic(HISTORY, 0, 0, 80, 20, 812)
        label(HISTORY, 0, 0, 80, 20, "History")
        check(list.size == DETAIL_ITEM)
        graphic(DETAILS, 60, 33, 36, 32, -1)
        label(DETAILS, 105, 0, 330, 25, left = true)
        label(23, 0, 0, 268, 35, left = true)
        graphic(23, 272, 8, 20, 20, 1112, "Abort offer")
        rect(23, 0, 38, 292, 15, 0, filled = false)
        rect(23, 1, 39, DETAIL_BAR_WIDTH, 13, 200)
        rect(23, 1, 39, 0, 13, 0)
        graphic(24, 11, 12, 40, 36, 1120)
        graphic(24, 62, 12, 40, 36, 1120)
        repeat(2) { index ->
            graphic(24, 13 + 51 * index, 14, 36, 32, -1,
                "Collect", "", "Bank", "", "", "", "", "", "", "Examine", hidden = true)
        }
        graphic(COLLECT_ALL, 384, 0, 85, 22, 812)
        label(COLLECT_ALL, 384, 0, 85, 22, "Collect")
        check(list.size == COMPONENT_COUNT)
        extras += "GE offers: 8 overview panels, offer setup and status; 467:0 uses 667 inventory script 149"
    }
}
