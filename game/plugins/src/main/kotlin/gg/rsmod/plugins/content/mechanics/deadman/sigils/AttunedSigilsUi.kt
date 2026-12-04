package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.AttunedSigilsInterfaceImportTool
import gg.rsmod.game.tools.importer.AttunedSigilsInterfaceImportTool.AS
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentItem
import gg.rsmod.plugins.api.ext.setComponentSprite
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.quests.tab.N108Ui

/**
 * SIGIL-VENSTER-OSRS (owner 04-12: "dit is hoe de sigil gui eruit moet zien", his photo of the OSRS window in video B0aty
 * 1cCnKkMGLPc 2:58, work/claude-scripts/bewijs/dmm-video-0412): the "Attuned Sigils" window as OSRS draws it.
 *
 * Top: a scrolling list, one row per sigil - item icon, orange "Combat: Sigil of X", the effect text ([SigilTexts]) and a stone
 * button. While the player may still claim the free starting sigil the rows are the three [Sigils.START_CHOICES] with a green
 * "Select" (OSRS: "You are eligible to receive a free Sigil. Click the Sigils button on the Worn Items side-panel to open the menu.");
 * after that (agent choice 04-12, no OSRS source for this state - owner to review) the rows are the player's attuned sigils with
 * "Unattune" (the item option's rules: at a bank, not skulled), or one grey line when none is attuned.
 * Bottom: "Slot 1/2/3" with the big red cross of an empty slot, or the sigil's picture and name. Layout: [AttunedSigilsInterfaceImportTool].
 */
object AttunedSigilsUi {
    const val INTERFACE_ID = AttunedSigilsInterfaceImportTool.INTERFACE_ID

    private const val EVENTS_OP1 = 0x2
    private const val P11 = "p11_full"
    private const val P12 = "p12_full"
    const val EMPTY_TEXT = "Look out for sigils as you explore the world. You can attune 3 of them to give you various advantages."
    const val EMPTY_HINT = "Use Attune on a sigil at a bank."

    /** What a list row offers. */
    enum class RowAction { SELECT, UNATTUNE }

    data class Row(val sigil: Sigil, val action: RowAction)

    fun isOpen(player: Player) = player.interfaces.isVisible(INTERFACE_ID)

    fun open(player: Player) {
        player.openInterface(INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)
        N108Ui.reset(player, INTERFACE_ID)
        val hits = mutableListOf(AS.CLOSE)
        for (i in 0 until AS.ROWS) {
            hits += AS.row(i) + AS.R_HIT_SELECT
            hits += AS.row(i) + AS.R_HIT_UNATTUNE
        }
        hits.forEach { player.setInterfaceEvents(INTERFACE_ID, it, -1..-1, EVENTS_OP1) }
        draw(player)
    }

    fun close(player: Player) {
        if (isOpen(player)) player.closeInterface(INTERFACE_ID)
    }

    /** The sigil in window slot [slot] (0-2), or null for an empty slot. */
    fun sigilAt(
        player: Player,
        slot: Int,
    ): Sigil? = Sigils.attuned(player).getOrNull(slot)

    /** The rows of the top list, in order (at most [AS.ROWS]). */
    fun rows(player: Player): List<Row> =
        if (Sigils.mayClaimStart(player)) {
            Sigils.START_CHOICES.map { Row(it, RowAction.SELECT) }
        } else {
            Sigils.attuned(player).map { Row(it, RowAction.UNATTUNE) }
        }.take(AS.ROWS)

    /** The row title, as the OSRS window writes it: "Combat: Sigil of the Feral Fighter". */
    fun title(sigil: Sigil): String = sigil.kind.name.lowercase().replaceFirstChar { it.uppercase() } + ": " + sigil.label

    /**
     * The Unattune button of [sigil]: the same path and rules as the item's Unattune option ([Sigils.unattune]); the attuned sigil has
     * to be in the inventory (it turns into the unattuned item there).
     */
    fun unattune(
        player: Player,
        sigil: Sigil,
        atBank: Boolean,
    ): Sigils.Result {
        val inv = (0 until player.inventory.capacity).firstOrNull { player.inventory[it]?.id == sigil.attunedId }
        if (inv == null) {
            N108Ui.reset(player, INTERFACE_ID)
            if (isOpen(player)) draw(player)
            return Sigils.Result.ITEM_CHANGED
        }
        val result = Sigils.unattune(player, inv, atBank)
        if (isOpen(player)) draw(player)
        return result
    }

    fun draw(player: Player) {
        drawList(player)
        drawSlots(player)
    }

    private fun drawList(player: Player) {
        val p = INTERFACE_ID
        val world = player.world
        val rows = rows(player)
        var y = 0
        for (i in 0 until AS.ROWS) {
            val base = AS.row(i)
            val row = rows.getOrNull(i)
            val info = row == null && i == 0 && rows.isEmpty()
            val shown = row != null || info
            listOf(AS.R_BG, AS.R_TEXT).forEach { N108Ui.hidden(player, p, base + it, !shown) }
            listOf(AS.R_ICON, AS.R_TITLE, AS.R_BUTTON, AS.R_BUTTON_TEXT).forEach { N108Ui.hidden(player, p, base + it, row == null) }
            N108Ui.hidden(player, p, base + AS.R_HIT_SELECT, row?.action != RowAction.SELECT)
            N108Ui.hidden(player, p, base + AS.R_HIT_UNATTUNE, row?.action != RowAction.UNATTUNE)
            if (!shown) continue
            val text = if (row != null) SigilTexts.of(row.sigil) else "<col=9a9083>$EMPTY_TEXT</col><br><col=9a9083>$EMPTY_HINT</col>"
            val textX = if (row != null) AS.TITLE_X else 10
            val textW = if (row != null) AS.TEXT_W else AS.IN_W - 20
            val textY = if (row != null) 20 else 10
            val lines = N108Ui.lines(world, P11, text, textW)
            val h = maxOf(AS.ROW_MIN_H, textY + lines * AS.LINE_P11 + 8)
            N108Ui.pos(player, p, base + AS.R_BG, 0, y)
            N108Ui.size(player, p, base + AS.R_BG, AS.IN_W, h)
            N108Ui.pos(player, p, base + AS.R_TEXT, textX, y + textY)
            N108Ui.size(player, p, base + AS.R_TEXT, textW, lines * AS.LINE_P11 + 2)
            N108Ui.text(player, p, base + AS.R_TEXT, text)
            if (row != null) {
                val mid = y + h / 2
                player.setComponentItem(p, base + AS.R_ICON, row.sigil.unattunedId, 1)
                N108Ui.pos(player, p, base + AS.R_ICON, AS.ICON_X, mid - 16)
                N108Ui.pos(player, p, base + AS.R_TITLE, AS.TITLE_X, y + 4)
                N108Ui.text(player, p, base + AS.R_TITLE, title(row.sigil))
                val by = mid - AS.BTN_H / 2
                N108Ui.pos(player, p, base + AS.R_BUTTON, AS.BTN_X, by)
                N108Ui.pos(player, p, base + AS.R_BUTTON_TEXT, AS.BTN_X, by + 5)
                N108Ui.text(player, p, base + AS.R_BUTTON_TEXT, if (row.action == RowAction.SELECT) "Select" else "Unattune")
                N108Ui.colour(
                    player, p, base + AS.R_BUTTON_TEXT,
                    if (row.action == RowAction.SELECT) AttunedSigilsInterfaceImportTool.GREEN else AttunedSigilsInterfaceImportTool.BUTTON_TEXT,
                )
                val hit = base + if (row.action == RowAction.SELECT) AS.R_HIT_SELECT else AS.R_HIT_UNATTUNE
                N108Ui.pos(player, p, hit, AS.BTN_X, by)
            }
            y += h
        }
        N108Ui.scroll(player, p, AS.LIST, AS.LIST_BAR, maxOf(AS.LIST_H, y))
    }

    private fun drawSlots(player: Player) {
        val p = INTERFACE_ID
        val world = player.world
        var content = AS.SLOTS_H
        for (i in 0 until AS.SLOTS) {
            val base = AS.slot(i)
            val x = AS.colX(i)
            val sigil = sigilAt(player, i)
            listOf(AS.S_TYPE, AS.S_TIER, AS.S_EFFECT, AS.S_BUTTON, AS.S_BUTTON_TEXT, AS.S_BUTTON_HIT, AS.S_HINT).forEach {
                N108Ui.hidden(player, p, base + it, true)
            }
            N108Ui.hidden(player, p, base + AS.S_NAME, sigil == null)
            if (sigil == null) {
                player.setComponentSprite(p, base + AS.S_PICTURE, AttunedSigilsInterfaceImportTool.spriteId("cross"))
                N108Ui.size(player, p, base + AS.S_PICTURE, AS.CROSS, AS.CROSS)
                N108Ui.pos(player, p, base + AS.S_PICTURE, x + (AS.COL_W - AS.CROSS) / 2, AS.CROSS_Y)
            } else {
                player.setComponentSprite(p, base + AS.S_PICTURE, AttunedSigilsInterfaceImportTool.sigil(sigil.number))
                N108Ui.size(player, p, base + AS.S_PICTURE, AS.PICTURE_W, AS.PICTURE_H)
                N108Ui.pos(player, p, base + AS.S_PICTURE, x + (AS.COL_W - AS.PICTURE_W) / 2, AS.PICTURE_Y)
                val nameLines = N108Ui.lines(world, P12, sigil.label, AS.NAME_W).coerceIn(1, 2)
                N108Ui.pos(player, p, base + AS.S_NAME, x + 4, AS.NAME_Y)
                N108Ui.text(player, p, base + AS.S_NAME, sigil.label)
                content = maxOf(content, AS.NAME_Y + nameLines * AS.LINE_P12 + 4)
            }
        }
        N108Ui.scroll(player, p, AS.SLOTS_LAYER, AS.SLOTS_BAR, content)
    }
}
