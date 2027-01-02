package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.AttunedSigilsInterfaceImportTool
import gg.rsmod.game.tools.importer.AttunedSigilsInterfaceImportTool.AS
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentSprite
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.quests.tab.N108Ui

/**
 * SIGIL-1OP1-OSRS (owner 18-12 'ja 1 op 1 overnemen', his picture = the OSRS newspost of 16-08-2023, SigilInterface.png): the
 * "Attuned Sigils" window exactly as OSRS draws it - the OSRS source, interface 719 deadman_sigils and its scripts
 * [proc,deadman_sigils_draw|buildoffer|buildslot|applysize] (import-source/donors/github-2811/Joshua-F_osrs-dumps, rev 243).
 *
 * Top, only while the free sigil can be claimed ([Sigils.mayClaimStart]): "First, choose a free sigil:" with the three
 * [Sigils.START_CHOICES], each with a stone "Select" button. Owner 1-1-2027 "kunnen we de scroll eruit halen in elke modus": nothing scrolls, where OSRS does; while a choice is open the slots only show their names. Bottom: "Slot 1/2/3" - the sigil's
 * skull with its icon, its name and "Type / Tier / effect", or the red cross, "Empty slot" and the grey line of an empty slot. Like
 * OSRS the window itself never attunes or unattunes: that is the sigil item's own option (in a bank). Layout ids and pixels:
 * [AttunedSigilsInterfaceImportTool.AS]; the server places and sizes what OSRS creates with cc_create.
 */
object AttunedSigilsUi {
    const val INTERFACE_ID = AttunedSigilsInterfaceImportTool.INTERFACE_ID

    private const val EVENTS_OP1 = 0x2
    const val P11 = "p11_full"
    const val P12 = "p12_full"
    const val EMPTY_NAME = "<col=9f9f9f>Empty slot</col>"

    /** OSRS, literally (also its "3 of sigils"). */
    const val EMPTY_TEXT = "<col=9f9f9f>You can attune 3 of sigils to give you various advantages.</col>"
    private const val MIN_PICTURE = 24
    private const val SHORT_GAP = 4
    const val TITLE_LINE = "First, choose a free sigil:"

    /** The game frame's height in fixed mode (OSRS applysize: 334 without a parent). */
    const val FIXED_PARENT_H = 334

    /** Paragraph lines of [text] in [font] at [width] (OSRS paraheight). */
    fun interface Lines {
        fun of(
            font: String,
            text: String,
            width: Int,
        ): Int
    }

    data class ChoiceRow(val y: Int, val height: Int, val titleHeight: Int, val textHeight: Int)

    data class Layout(
        /** 0 = no free choice: the top box is hidden. Else the top box height (at most [AS.OFF_MAX]). */
        val offerBox: Int,
        /** The full height of the free-choice list (it scrolls when it is more than [offerBox] - 4). */
        val offerContent: Int,
        val choices: List<ChoiceRow>,
        val windowHeight: Int,
        /** The top of the slot box inside the window. */
        val attunedY: Int,
        val attunedHeight: Int,
        val nameHeight: Int,
        val textHeights: List<Int>,
        /** The slots' content height (OSRS $int27); it scrolls when it is more than [listHeight]. */
        val slotContent: Int,
        /** SPELER-20270101-8: a long effect text gets the short head lines and a smaller skull, so the slots do not scroll. */
        val compact: Boolean = false,
        val picture: Int = AS.PICTURE,
        /** While the free choice is open there is only room for the slots' names. */
        val brief: Boolean = false,
    ) {
        val nameY: Int get() = if (brief) AS.HEAD_Y else AS.PICTURE_Y + picture + 8

        val listHeight: Int get() = attunedHeight - 4
        val slotHeight: Int get() = maxOf(listHeight, slotContent)
    }

    fun isOpen(player: Player) = player.interfaces.isVisible(INTERFACE_ID)

    /** The free choices the window offers (OSRS varbits if1-3): the three start sigils until one is claimed. */
    fun choices(player: Player): List<Sigil> = if (Sigils.mayClaimStart(player)) Sigils.START_CHOICES else emptyList()

    /** The sigil in window slot [slot] (0-2), or null for an empty slot. */
    fun sigilAt(
        player: Player,
        slot: Int,
    ): Sigil? = Sigils.attuned(player).getOrNull(slot)

    /** OSRS enum_4041: 1 Combat, 2 Skilling, the rest Utility. */
    fun kindName(sigil: Sigil): String = sigil.kind.name.lowercase().replaceFirstChar { it.uppercase() }

    /** The choice title, as OSRS writes it: "Combat: <col=ffb83f>Sigil of the Ruthless Ranger</col>". */
    fun title(sigil: Sigil): String = "${kindName(sigil)}: <col=ffb83f>${sigil.label}</col>"

    /** The text under a filled slot's name (OSRS buildslot). */
    fun slotText(
        sigil: Sigil?,
        compact: Boolean = false,
    ): String =
        if (sigil == null) {
            EMPTY_TEXT
        } else if (compact) {
            "Type: <col=ffb83f>${kindName(sigil)}</col>  Tier: <col=ffb83f>${sigil.tier}</col><br>${SigilTexts.of(sigil)}"
        } else {
            "Type: <col=ffb83f>${kindName(sigil)}</col><br>Tier: <col=ffb83f>${sigil.tier}</col><br><br>${SigilTexts.of(sigil)}"
        }

    fun slotName(sigil: Sigil?): String = sigil?.label ?: EMPTY_NAME

    /**
     * OSRS paraheight: every `<br>` starts a new line (an empty one counts too) and each part wraps on its own.
     * N108Ui.lines drops `<br>` with the other tags, so "Type ...<br>Tier ...<br><br>effect" was measured as one wrapped
     * run: the slot text box came out too low and the centred text slid up over the sigil's name (photo 6, slot 2).
     */
    fun paraheight(
        text: String,
        wrapped: (String) -> Int,
    ): Int = text.split("<br>").sumOf { if (it.isEmpty()) 1 else wrapped(it) }

    /**
     * The height of the box the window opens in (OSRS applysize: the parent's height, the window may be that minus 8).
     * SIGILS-VENSTER-AFGESNEDEN-2412 (owner 24-12, photo: the title cut off at the top and the slot texts behind the chatbox in the
     * resizable client): our main screen box is 512 x 334 in BOTH game frames (548:9 and 746:12 centred), it does not grow with
     * the client window like OSRS toplevel_osrs_stretch, so the client's height is not the parent's height. A window taller than
     * the box was clipped at both ends; now it stays 326 high and the two lists scroll (OSRS in the fixed frame).
     */
    @Suppress("UNUSED_PARAMETER")
    fun parentHeight(player: Player): Int = FIXED_PARENT_H

    /** The OSRS sizes: deadman_sigils_draw + buildoffer + buildslot + applysize. */
    fun layout(
        choices: List<Sigil>,
        slots: List<Sigil?>,
        parentHeight: Int,
        lines: Lines,
    ): Layout {
        var y = 0
        var offerBox = 0
        var offerContent = 0
        val rows = mutableListOf<ChoiceRow>()
        if (choices.isNotEmpty()) {
            y = 3 + 25
            val names = 4 + 12 * slots.maxOf { lines.of(P12, slotName(it), AS.SLOT_TEXT_W) }
            val slotBox = AS.HEAD_Y + names + 3 + 4
            val titles = choices.map { 9 + 12 * lines.of(P12, title(it), AS.TEXT_W) }
            val texts = choices.map { 10 * lines.of(P11, SigilTexts.of(it), AS.TEXT_W) }
            val limit = minOf(AS.WIN_H_MAX, parentHeight - 8)
            val spare = limit - (50 + y + titles.sum() + texts.sum() + 2 + 4 + 3 + slotBox)
            val gap = (spare / choices.size).coerceIn(2, 12)
            for ((i, sigil) in choices.withIndex()) {
                val titleH = titles[i]
                var textH = gap + texts[i]
                var h = titleH + textH
                if (h < AS.CHOICE_H_MIN) {
                    textH += AS.CHOICE_H_MIN - h
                    h = AS.CHOICE_H_MIN
                }
                rows += ChoiceRow(y, h, titleH, textH)
                y += h
            }
            y += 2
            offerContent = y
            offerBox = y + 4
            y = offerBox + 3
            val height = maxOf(AS.WIN_H, 50 + y + slotBox)
            return Layout(offerBox, offerContent, rows, height, AS.BOX_Y + y, height - 50 - y, names, slots.map { 0 }, slotBox - 4, true, 0, true)
        }
        val nameH = 4 + 12 * slots.maxOf { lines.of(P12, slotName(it), AS.SLOT_TEXT_W) }
        val textH = slots.map { 4 + 12 * lines.of(P12, slotText(it), AS.SLOT_TEXT_W) }
        val content = textH.maxOf { AS.NAME_Y + nameH + 12 + it + 5 }
        val wanted = maxOf(AS.WIN_H, content + 50 + y + 4)
        val height = minOf(minOf(AS.WIN_H_MAX, parentHeight - 8), wanted).coerceAtLeast(AS.WIN_H)
        val room = height - 50 - y - 4
        if (content > room) {
            val short = slots.map { 4 + 12 * lines.of(P12, slotText(it, compact = true), AS.SLOT_TEXT_W) }
            val needed = short.maxOf { AS.NAME_Y + nameH + SHORT_GAP + it + 5 }
            val picture = (AS.PICTURE - maxOf(0, needed - room)).coerceAtLeast(MIN_PICTURE)
            return Layout(offerBox, offerContent, rows, height, AS.BOX_Y + y, height - 50 - y, nameH, short, needed - (AS.PICTURE - picture), true, picture)
        }
        return Layout(offerBox, offerContent, rows, height, AS.BOX_Y + y, height - 50 - y, nameH, textH, content)
    }

    fun open(player: Player) {
        // SIGILS-VOLLEDIG/10 (05-12): an attuned sigil whose item is gone (death, staff) frees its slot when the window opens.
        Sigils.reconcile(player).forEach { player.message(Sigils.fadedMessage(it)) }
        gg.rsmod.plugins.content.quests.tab.DeadmanInfoUi.forget(player)
        player.openInterface(INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)
        N108Ui.reset(player, INTERFACE_ID)
        val hits = listOf(AS.CLOSE) + (0 until AS.CHOICES).map { AS.choice(it) + AS.C_BUTTON }
        hits.forEach { player.setInterfaceEvents(INTERFACE_ID, it, -1..-1, EVENTS_OP1) }
        draw(player)
    }

    fun close(player: Player) {
        if (isOpen(player)) player.closeInterface(INTERFACE_ID)
    }

    /** Redraws the open window (every attune/unattune through the item options - SPELER-20261204-10 - and a claimed free sigil). */
    fun refresh(player: Player) {
        if (!isOpen(player)) return
        N108Ui.reset(player, INTERFACE_ID)
        draw(player)
    }

    fun draw(player: Player) {
        val world = player.world
        val choices = choices(player)
        val slots = (0 until AS.SLOTS).map { sigilAt(player, it) }
        val l = layout(choices, slots, parentHeight(player)) { font, text, width -> paraheight(text) { N108Ui.lines(world, font, it, width) } }
        drawFrame(player, l.windowHeight)
        drawChoices(player, choices, l)
        drawSlots(player, slots, l)
    }

    private fun drawFrame(
        player: Player,
        h: Int,
    ) {
        val p = INTERFACE_ID
        val w = AS.WIN_W
        N108Ui.size(player, p, AS.WINDOW, w, h)
        N108Ui.size(player, p, AS.FRAME_BG, w - 2, h - 2)
        N108Ui.pos(player, p, AS.CORNER_BL, 0, h - 30)
        N108Ui.pos(player, p, AS.CORNER_BR, w - 25, h - 30)
        N108Ui.size(player, p, AS.EDGE_LEFT, 36, h - 60)
        N108Ui.size(player, p, AS.EDGE_RIGHT, 36, h - 60)
        N108Ui.pos(player, p, AS.EDGE_BOTTOM, 25, h - 21)
    }

    private fun drawChoices(
        player: Player,
        choices: List<Sigil>,
        l: Layout,
    ) {
        val p = INTERFACE_ID
        N108Ui.hidden(player, p, AS.OFF_BOX, choices.isEmpty())
        if (choices.isEmpty()) return
        val box = l.offerBox
        N108Ui.size(player, p, AS.OFF_BOX, AS.BOX_W, box)
        N108Ui.size(player, p, AS.OFF_OUTER, AS.BOX_W, box)
        N108Ui.size(player, p, AS.OFF_INNER, AS.BOX_W - 2, box - 2)
        N108Ui.size(player, p, AS.OFF_LIST, AS.OFF_LIST_W, box - 4)
        N108Ui.size(player, p, AS.OFF_BAR, AS.BAR_W, box - 4)
        for (i in 0 until AS.CHOICES) {
            val c = AS.choice(i)
            val sigil = choices.getOrNull(i)
            val row = l.choices.getOrNull(i)
            N108Ui.hidden(player, p, c + AS.C_LAYER, sigil == null)
            if (sigil == null || row == null) continue
            N108Ui.pos(player, p, c + AS.C_LAYER, 0, row.y)
            N108Ui.size(player, p, c + AS.C_LAYER, AS.OFF_LIST_W, row.height)
            N108Ui.size(player, p, c + AS.C_FILL, AS.OFF_LIST_W, row.height)
            N108Ui.item(player, p, c + AS.C_ICON, sigil.unattunedId)
            N108Ui.pos(player, p, c + AS.C_ICON, AS.ICON_X, (row.height - 32) / 2)
            N108Ui.size(player, p, c + AS.C_TITLE, AS.TEXT_W, row.titleHeight)
            N108Ui.text(player, p, c + AS.C_TITLE, title(sigil))
            N108Ui.pos(player, p, c + AS.C_TEXT, AS.TEXT_X, row.titleHeight)
            N108Ui.size(player, p, c + AS.C_TEXT, AS.TEXT_W, row.textHeight)
            N108Ui.text(player, p, c + AS.C_TEXT, SigilTexts.of(sigil))
            N108Ui.pos(player, p, c + AS.C_BUTTON, AS.BTN_X, (row.height - AS.BTN_H) / 2)
        }
        N108Ui.hidden(player, p, AS.OFF_BAR, l.offerContent <= box - 4)
        N108Ui.scroll(player, p, AS.OFF_LIST, AS.OFF_BAR, maxOf(box - 4, l.offerContent))
    }

    private fun drawSlots(
        player: Player,
        slots: List<Sigil?>,
        l: Layout,
    ) {
        val p = INTERFACE_ID
        N108Ui.pos(player, p, AS.ATT_BOX, AS.BOX_X, l.attunedY)
        N108Ui.size(player, p, AS.ATT_BOX, AS.BOX_W, l.attunedHeight)
        N108Ui.size(player, p, AS.ATT_OUTER, AS.BOX_W, l.attunedHeight)
        N108Ui.size(player, p, AS.ATT_INNER, AS.BOX_W - 2, l.attunedHeight - 2)
        N108Ui.size(player, p, AS.ATT_LIST, AS.ATT_LIST_W, l.listHeight)
        N108Ui.size(player, p, AS.ATT_BAR, AS.BAR_W, l.listHeight)
        val h = l.slotHeight
        for (i in 0 until AS.SLOTS) {
            val s = AS.slot(i)
            val sigil = slots[i]
            N108Ui.size(player, p, s + AS.S_LAYER, AS.SLOT_W, h)
            N108Ui.size(player, p, s + AS.S_FILL, AS.SLOT_W - 2, h - 2)
            N108Ui.colour(player, p, s + AS.S_FILL, fill(sigil))
            (0 until 4).forEach { N108Ui.size(player, p, s + AS.S_LINE + it, 1, h) }
            N108Ui.hidden(player, p, s + AS.S_HEAD, l.brief)
            N108Ui.hidden(player, p, s + AS.S_PICTURE, l.brief)
            N108Ui.hidden(player, p, s + AS.S_TEXT, l.brief)
            if (sigil == null) {
                player.setComponentSprite(p, s + AS.S_PICTURE, AttunedSigilsInterfaceImportTool.spriteId("cross"))
                val cross = minOf(AS.CROSS, l.picture)
                N108Ui.size(player, p, s + AS.S_PICTURE, cross, cross)
                N108Ui.pos(player, p, s + AS.S_PICTURE, (AS.SLOT_W - cross) / 2, AS.PICTURE_Y + (l.picture - cross) / 2)
            } else {
                player.setComponentSprite(p, s + AS.S_PICTURE, AttunedSigilsInterfaceImportTool.sigil(sigil.number))
                N108Ui.size(player, p, s + AS.S_PICTURE, l.picture, l.picture)
                N108Ui.pos(player, p, s + AS.S_PICTURE, (AS.SLOT_W - l.picture) / 2, AS.PICTURE_Y)
            }
            N108Ui.size(player, p, s + AS.S_NAME, AS.SLOT_TEXT_W, l.nameHeight)
            N108Ui.text(player, p, s + AS.S_NAME, slotName(sigil))
            N108Ui.pos(player, p, s + AS.S_NAME, 5, l.nameY)
            N108Ui.pos(player, p, s + AS.S_TEXT, 5, l.nameY + l.nameHeight + if (l.compact) SHORT_GAP else 12)
            N108Ui.size(player, p, s + AS.S_TEXT, AS.SLOT_TEXT_W, l.textHeights[i])
            N108Ui.text(player, p, s + AS.S_TEXT, slotText(sigil, l.compact))
        }
        N108Ui.hidden(player, p, AS.ATT_BAR, l.slotContent <= l.listHeight)
        N108Ui.scroll(player, p, AS.ATT_LIST, AS.ATT_BAR, maxOf(l.listHeight, l.slotContent))
    }

    /** OSRS buildslot: red combat, blue skilling, yellow utility, black empty (all transparency 235). */
    fun fill(sigil: Sigil?): Int =
        when (sigil?.kind) {
            null -> AttunedSigilsInterfaceImportTool.FILL_EMPTY
            Sigil.Kind.COMBAT -> AttunedSigilsInterfaceImportTool.FILL_COMBAT
            Sigil.Kind.SKILLING -> AttunedSigilsInterfaceImportTool.FILL_SKILLING
            Sigil.Kind.UTILITY -> AttunedSigilsInterfaceImportTool.FILL_UTILITY
        }
}
