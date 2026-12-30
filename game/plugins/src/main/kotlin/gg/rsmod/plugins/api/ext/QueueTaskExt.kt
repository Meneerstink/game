package gg.rsmod.plugins.api.ext

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.message.impl.KeyTypedMessage
import gg.rsmod.game.message.impl.ResumePauseButtonMessage
import gg.rsmod.game.model.Appearance
import gg.rsmod.game.model.attr.INTERACTING_NPC_ATTR
import gg.rsmod.game.model.attr.LAST_KNOWN_ITEMBOX_ITEM
import gg.rsmod.game.model.attr.LAST_KNOWN_SPACE_ACTION
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.cfg.SkillDialogueOption
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.util.Misc

/**
 * The id for the appearance interface.
 */
const val APPEARANCE_INTERFACE_ID = 269

/**
 * The default action that will occur when interrupting or finishing a dialog.
 */
private val closeDialog: QueueTask.() -> Unit = {
    if (player.interfaces.isOccupied(752, 12)) {
        player.closeComponent(parent = 752, child = 12)
    }
    if (player.interfaces.isOccupied(752, 13)) {
        player.closeComponent(parent = 752, child = 13)
    }

    player.interfaces.optionsOpen = false
}

/**
 * Invoked when input dialog queues are interrupted.
 */
private val closeInput: QueueTask.() -> Unit = {
    player.closeInputDialog()
}

/**
 * Invoked when the appearance input is interrupted.
 */
private val closeAppearance: QueueTask.() -> Unit = {
    player.closeInterface(APPEARANCE_INTERFACE_ID)
}

/**
 * Gets the [QueueTask.ctx] as a [Pawn].
 *
 * If [QueueTask.ctx] is not a [Pawn], a cast exception will be thrown.
 */
inline val QueueTask.pawn: Pawn get() = ctx as Pawn

/**
 * Gets the [QueueTask.ctx] as a [Player].
 *
 * If [QueueTask.ctx] is not a [Pawn], a cast exception will be thrown.
 */
inline val QueueTask.player: Player get() = ctx as Player

/**
 * Gets the [QueueTask.ctx] as an [Npc].
 *
 * If [QueueTask.ctx] is not a [Pawn], a cast exception will be thrown.
 */
inline val QueueTask.npc: Npc get() = ctx as Npc

/**
 * Prompts the player with options.
 *
 * @return
 * @return
 * The id of the option chosen. The id can range from [1] inclusive to [options] inclusive.
 */
/**
 * Owner 2026-09-20 ("when talking to oneiromancer and if u select one of the option the client crashes"). The chatbox
 * dialogue interfaces have a fixed number of text components; writing to one they do not define makes the client throw
 * and drop the connection. These are the real capacities in the revision-667 cache:
 *  - NPC chat   241..244 -> 1..4 lines (245 is not a 5-line layout, it only has components 0..4)
 *  - Player chat 64..67  -> 1..4 lines (68 likewise)
 *  - Options    228..240 -> 2..8 entries (226, the "1 option" slot, only has components 0..1)
 * Everything that builds a chatbox dialogue goes through the helpers below, so clamping here covers every caller.
 */
const val MAX_DIALOG_LINES = 4
const val MAX_DIALOG_OPTIONS = 8

/** N605: the largest chatbox menu that this client draws completely (interface 234); longer menus are paged. */
const val MAX_PAGE_OPTIONS = 5

/** N605: OSRS's entry for the next page of a long chatbox menu. */
const val MORE_OPTIONS = "More..."

/**
 * CRASH-DIARY-TASKMASTER (29-11): the chosen option's TEXT, or null when the menu was closed/interrupted ([options] returns -1 then;
 * `list[options(...) - 1]` threw IndexOutOfBounds -2 on live). Use this instead of indexing a list with options() yourself.
 */
suspend fun QueueTask.optionText(
    options: List<String>,
    title: String = "Select an Option",
): String? = options.getOrNull(options(*options.toTypedArray(), title = title) - 1)

suspend fun QueueTask.options(
    vararg options: String,
    title: String = "Select an Option",
): Int {
    gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.INTERFACE) { "dialogue options for ${player.username}: $title | ${options.joinToString(" | ")}" }
    if (terminated) return -1
    // N605 (15-11): the 6..8-option chatboxes (236/238/240) show only their first line in this client. OSRS pages long menus with a
    // "More..." entry instead: 4 options + "More..." per page, the last page's "More..." returns to the first. The returned index is
    // the same as before (position in the full, non-empty list), so callers do not change.
    val real = options.filterNot { it.isEmpty() }
    if (real.size > MAX_PAGE_OPTIONS) {
        val pages = real.chunked(MAX_PAGE_OPTIONS - 1)
        var page = 0
        while (true) {
            val shown = pages[page] + MORE_OPTIONS
            val pick = options(*shown.toTypedArray(), title = title)
            if (pick < 1) return -1
            if (pick == shown.size) {
                page = (page + 1) % pages.size
                continue
            }
            return page * (MAX_PAGE_OPTIONS - 1) + pick
        }
    }
    // Interfaces 228..240 are the 2..8 option chatboxes. 226 (the "1 option" slot) only defines components 0 and 1,
    // so a single-option call used to write to a component the interface does not have and the client dropped the
    // connection. Pad to the smallest real layout instead, and never ask for more entries than 240 provides.
    val optionsFiltered =
        options
            .filterNot { it.isEmpty() || it == "" }
            .let { if (it.size < 2) it + "Cancel" else it }
            .take(MAX_DIALOG_OPTIONS)
    val interfaceId = 224 + (2 * optionsFiltered.size)

    player.openInterface(interfaceId = interfaceId, parent = 752, child = 13)
    for (i in optionsFiltered.indices) {
        player.setComponentText(interfaceId = interfaceId, component = i + 2, text = optionsFiltered[i])
    }
    player.setComponentText(interfaceId = interfaceId, component = 1, text = title)
    OptionTitleSwords.apply(player, interfaceId, title) // N499: never a title over its swords
    if (TestOptions.enabled) TestOptions.texts[player] = optionsFiltered
    player.interfaces.optionsOpen = true

    terminateAction = closeDialog
    waitReturnValue()
    terminateAction!!(this)

    // check if a key was pressed
    // note that options max out at 5, so
    // keys after 5 (such as 6)
    // will just reset the option back to 1, 2.. etc
    val keyMsg = requestReturnValue as? KeyTypedMessage
    val choice =
        if (keyMsg != null) {
            if (keyMsg.keycode in 16..20) {
                keyMsg.keycode - 15
            } else {
                keyMsg.keycode - 20
            }
        } else {
            (requestReturnValue as? ResumePauseButtonMessage)?.let { it.button - 1 } ?: -1
        }
    // A key or button outside the options that were actually shown is treated like an
    // interrupted dialog (-1) instead of silently selecting an unrelated entry.
    return if (choice in 1..optionsFiltered.size) choice else -1
}

/**
 * Prompts the player with an input dialog where they can only enter an integer.
 *
 * @return
 * The integer input.
 */
suspend fun QueueTask.inputInt(description: String = "Enter amount"): Int {
    if (terminated) return -1
    player.runClientScript(108, description)

    terminateAction = closeInput
    waitReturnValue()
    terminateAction!!(this)

    return requestReturnValue as? Int ?: -1
}

/**
 * Prompts the player with an input dialog where they can enter a string.
 *
 * @param description the title, or description, of the dialog box.
 *
 * @return the string input.
 */
suspend fun QueueTask.inputString(description: String = "Enter text"): String {
    if (terminated) return ""
    player.runClientScript(110, description)

    terminateAction = closeInput
    waitReturnValue()
    terminateAction!!(this)

    return requestReturnValue as? String ?: ""
}

/**
 * Prompts the player with an input dialog where they can only enter a player
 * username.
 *
 * @param description the title, or description, of the dialog box.
 *
 * @return the player with the respective username, null if the player is not
 * online.
 */
suspend fun QueueTask.inputPlayer(description: String = "Enter name"): Player? {
    if (terminated) return null
    player.runClientScript(109, description)

    terminateAction = closeInput
    waitReturnValue()
    terminateAction!!(this)

    // Script 109 answers with the typed text (RESUME_P_STRINGDIALOG); the player is looked up here.
    val name = requestReturnValue as? String ?: return null
    return player.world.getPlayerForName(name)
}

/**
 * Prompts the player with a chatbox interface that allows them to search
 * for an item.
 *
 * @return
 * The selected item's id.
 */
suspend fun QueueTask.searchItemInput(message: String): Int {
    if (terminated) return -1
    player.runClientScript(750, message, 1, -1)

    terminateAction = closeInput
    waitReturnValue()

    return requestReturnValue as? Int ?: -1
}

/**
 * Sends a normal message dialog.
 *
 * @message
 * The message to render on the dialog box.
 *
 * @lineSpacing
 * The spacing, in pixels, in between each line that will be rendered on the
 * dialog box.
 */
/**
 * The message box's lines, word-wrapped: a line wider than the box (about [MESSAGE_BOX_LINE_CHARS] characters of its
 * font, colour tags not counted) is split over more lines, at most five (the 210-214 boxes). Owner 2026-09-26: long
 * one-line messages were cut off at both sides.
 */
internal const val MESSAGE_BOX_LINE_CHARS = 62

internal fun wrapMessageBox(message: Array<out String>): List<String> {
    val lines = balanceDialogueLines(message, MESSAGE_BOX_LINE_CHARS)
    if (lines.size <= 5) return lines
    return lines.take(4) + lines.drop(4).joinToString(" ")
}

/** The widest npc/player chat line, in visible characters (the 241-244 / 64-67 boxes; [gg.rsmod.util.TextWrapping]'s 50). */
const val DIALOG_LINE_CHARS = 50

/**
 * The lines of a dialogue box, re-wrapped only when one of them is wider than [width] visible characters (colour tags not
 * counted). DIALOOG-WEES-REST (A9 live 2026-11-23, Cook "... right now, / sorry." and the Quest Tutor "I keep the /
 * records / of every quest"): wrapping each over-long line on its own left a lone word under it, so the whole message is
 * joined and wrapped again with the same number of lines a greedy wrap needs, but as narrow - and so as even - as that
 * number allows. Messages whose lines all fit keep the caller's own line breaks.
 */
fun balanceDialogueLines(
    message: Array<out String>,
    width: Int,
): List<String> {
    fun visible(s: String) = s.replace(Regex("<[^>]+>"), "").length
    // A "<br>" inside a line is a line break of its own (Mining's "... do not have a pickaxe<br><br>which you have ..."),
    // so each piece is measured apart and the break becomes a space when the message is wrapped again.
    val br = Regex("<br>", RegexOption.IGNORE_CASE)
    if (message.all { line -> line.split(br).all { visible(it) <= width } }) return message.toList()
    val words = message.joinToString(" ").replace(br, " ").split(' ').filter { it.isNotEmpty() }
    fun greedy(w: Int): List<String> {
        val lines = mutableListOf<String>()
        var line = ""
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (line.isNotEmpty() && visible(candidate) > w) {
                lines += line
                line = word
            } else {
                line = candidate
            }
        }
        if (line.isNotEmpty()) lines += line
        return lines
    }
    var best = greedy(width)
    var w = width - 1
    while (w > 0) {
        val narrower = greedy(w)
        if (narrower.size != best.size) break
        best = narrower
        w--
    }
    return best
}

suspend fun QueueTask.messageBox(vararg lines: String) {
    gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.INTERFACE) { "dialogue box for ${player.username}: '${lines.joinToString(" / ")}'" }
    val message = wrapMessageBox(lines).toTypedArray()
    when(message.size) {
        1 -> messageBox1(*message)
        2 -> messageBox2(*message)
        3 -> messageBox3(*message)
        4 -> messageBox4(*message)
        5 -> messageBox5(*message)
        else -> messageBox1(*message)
    }
}

private suspend fun QueueTask.messageBox1(vararg message: String) {

    player.openInterface(interfaceId = 210, parent = 752, child = 13)
    player.setComponentText(interfaceId = 210, component = 1, text = message[0])
    player.setInterfaceEvents(interfaceId = 210, component = 1, range = -1..-1, setting = 1)
    terminateAction = closeDialog
    waitReturnValue()
    terminateAction!!(this)
}

private suspend fun QueueTask.messageBox2(vararg message: String) {
    player.openInterface(interfaceId = 211, parent = 752, child = 13)
    player.setComponentText(interfaceId = 211, component = 1, text = message[0])
    player.setComponentText(interfaceId = 211, component = 2, text = message[1])
    player.setInterfaceEvents(interfaceId = 211, component = 3, range = -1..-1, setting = 1)
    terminateAction = closeDialog
    waitReturnValue()
    terminateAction!!(this)
}

private suspend fun QueueTask.messageBox3(vararg message: String) {
    player.openInterface(interfaceId = 212, parent = 752, child = 13)
    player.setComponentText(interfaceId = 212, component = 1, text = message[0])
    player.setComponentText(interfaceId = 212, component = 2, text = message[1])
    player.setComponentText(interfaceId = 212, component = 3, text = message[2])
    player.setInterfaceEvents(interfaceId = 212, component = 4, range = -1..-1, setting = 1)
    terminateAction = closeDialog
    waitReturnValue()
    terminateAction!!(this)
}

private suspend fun QueueTask.messageBox4(vararg message: String) {
    player.openInterface(interfaceId = 213, parent = 752, child = 13)
    player.setComponentText(interfaceId = 213, component = 1, text = message[0])
    player.setComponentText(interfaceId = 213, component = 2, text = message[1])
    player.setComponentText(interfaceId = 213, component = 3, text = message[2])
    player.setComponentText(interfaceId = 213, component = 4, text = message[3])
    player.setInterfaceEvents(interfaceId = 213, component = 5, range = -1..-1, setting = 1)
    terminateAction = closeDialog
    waitReturnValue()
    terminateAction!!(this)
}

private suspend fun QueueTask.messageBox5(vararg message: String) {
    player.openInterface(interfaceId = 214, parent = 752, child = 13)
    player.setComponentText(interfaceId = 214, component = 1, text = message[0])
    player.setComponentText(interfaceId = 214, component = 2, text = message[1])
    player.setComponentText(interfaceId = 214, component = 3, text = message[2])
    player.setComponentText(interfaceId = 214, component = 4, text = message[3])
    player.setComponentText(interfaceId = 214, component = 5, text = message[4])
    player.setInterfaceEvents(interfaceId = 214, component = 6, range = -1..-1, setting = 1)
    terminateAction = closeDialog
    waitReturnValue()
    terminateAction!!(this)
}

/**
 * Send a dialog with a npc's head model.
 *
 * @param message
 * The message to render on the dialog box.
 *
 * @npc
 * The npc id which represents the npc that will be drawn on the dialog box.
 * If set to -1, the npc id will be set to the player's interacting npc. If the
 * player is not interacting with an npc, a [RuntimeException] will be thrown.
 *
 * @animation
 * The animation id of the npc's head model.
 *
 * @animationOverride
 * A raw sequence id to animate the head model with instead of [facialExpression]'s. Every named
 * [FacialExpression] is a humanoid facial-expression sequence, which corrupts a non-humanoid
 * model's head bust; a caller that already has a real, sourced animation for the specific npc
 * being drawn (its own idle sequence, for instance) can supply it here rather than being limited
 * to the humanoid set or to [FacialExpression.NONE]'s resting pose.
 *
 * @title
 * The title of the dialog, if left as null, the npc's name will be used.
 *
 * @wrap
 * Whether a line too long for the dialogue box is split across lines instead of being cut off at the edge. On by
 * default since 2026-09-21: the owner's Estate agent screenshot showed "...changes to your hou:" running off the
 * box, and a line that does not fit is never what a caller wanted, on any npc. [gg.rsmod.util.TextWrapping] splits
 * at 50 characters and returns a short line untouched, so this costs a caller with short lines nothing.
 */
suspend fun QueueTask.chatNpc(
    vararg message: String,
    npc: Int = -1,
    facialExpression: FacialExpression = FacialExpression.HAPPY_TALKING,
    title: String? = null,
    wrap: Boolean = true,
    animationOverride: Int? = null,
) {
    gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.INTERFACE) { "dialogue npc ${if (npc != -1) npc else player.attr[INTERACTING_NPC_ATTR]?.get()?.id} -> ${player.username}: '${message.joinToString(" / ")}' face=$facialExpression" }
    var npcId =
        if (npc != -1) {
            npc
        } else {
            // -1 = this npc is not there for this player (its varbit hides it): the client can not click it, a command can.
            player.attr[INTERACTING_NPC_ATTR]?.get()?.let { target -> target.getTransform(player).takeIf { it >= 0 } ?: target.id }
                ?: throw RuntimeException("Npc id must be manually set as the player is not interacting with an npc.")
        }
    // A name given by a world edit (devnpcname) - to the npc being talked to, or to every npc of this type - wins.
    val renamed =
        player.attr[INTERACTING_NPC_ATTR]?.get()
            ?.takeIf { it.id == npcId || it.getTransform(player) == npcId }
            ?.let { it.nameOverride ?: Npc.typeNames[it.id] }
            ?: Npc.typeNames[npcId]
    val dialogTitle =
        title ?: renamed ?: player.world.definitions
            .get(NpcDef::class.java, npcId)
            .name

    // Live log 27-12 (6x): the npc clicked last can be gone while another one (a pet) still talks; then there is nothing to take over.
    // A battle pet with a prayer over his head or another shape talks with the head it was measured for, its own.
    player.attr[INTERACTING_NPC_ATTR]?.get()?.takeIf { !gg.rsmod.plugins.content.skills.summoning.BarrowsPets.canFight(it.id) }?.getTransmogId()?.takeIf { it != -1 }?.let { npcId = it }

    val wrappedMessages =
        if (wrap) {
            balanceDialogueLines(message, DIALOG_LINE_CHARS)
        } else {
            message.toList()
        }

    // Interfaces 241..244 hold 1..4 lines; anything longer is shown as consecutive pages rather than addressing
    // components the interface does not define (see [MAX_DIALOG_LINES]).
    val pages = if (wrappedMessages.isEmpty()) listOf(listOf("")) else wrappedMessages.chunked(MAX_DIALOG_LINES)
    for (page in pages) {
        val interfaceId = 240 + page.size
        player.openInterface(interfaceId = interfaceId, parent = 752, child = 13)
        player.setComponentNpcHead(interfaceId = interfaceId, component = 2, npc = npcId)
        val headAnim = animationOverride ?: facialExpression.chatheadAnimation(player.world, npcId)
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.INTERFACE) { "dialogue head npc $npcId anim $headAnim on $interfaceId:2" }
        player.setComponentAnim(
            interfaceId = interfaceId,
            component = 2,
            anim = headAnim,
        )
        player.setComponentText(interfaceId = interfaceId, component = 3, text = dialogTitle)
        for (i in page.indices) {
            player.setComponentText(interfaceId = interfaceId, component = i + 4, text = page[i])
        }

        terminateAction = closeDialog
        waitReturnValue()
        terminateAction!!(this)
    }
}

/**
 * PRAATFILM-2712: one box of a conversation in a film of the Photo Studio: the same box as [chatNpc] and [chatPlayer], but nobody clicks. It
 * stays until the next one takes its place, so the chatbox is never empty in between; [closeFilmChat] after the last. [npc] = -1: the player.
 */
fun Player.filmChat(
    text: String,
    npc: Int,
    face: FacialExpression,
) {
    val page = balanceDialogueLines(arrayOf(text), DIALOG_LINE_CHARS).take(MAX_DIALOG_LINES).ifEmpty { listOf("") }
    val box = (if (npc >= 0) 240 else 63) + page.size
    openInterface(interfaceId = box, parent = 752, child = 13)
    if (npc >= 0) setComponentNpcHead(interfaceId = box, component = 2, npc = npc) else setComponentPlayerHead(interfaceId = box, component = 2)
    setComponentAnim(interfaceId = box, component = 2, anim = if (npc >= 0) face.chatheadAnimation(world, npc) else face.animationId)
    setComponentText(interfaceId = box, component = 3, text = if (npc >= 0) Npc.typeNames[npc] ?: world.definitions.get(NpcDef::class.java, npc).name else Misc.formatForDisplay(username))
    page.forEachIndexed { i, line -> setComponentText(interfaceId = box, component = i + 4, text = line) }
    // "Click here to continue" is no part of a film.
    setComponentText(interfaceId = box, component = page.size + 4, text = "")
}

fun Player.closeFilmChat() {
    if (interfaces.isOccupied(752, 13)) closeComponent(parent = 752, child = 13)
}

/**
 * Send a dialog with your player's head model.
 *
 * @param message
 * The message to render on the dialog box.
 */
suspend fun QueueTask.chatPlayer(
    vararg message: String,
    facialExpression: FacialExpression = FacialExpression.HAPPY_TALKING,
    title: String? = null,
    wrap: Boolean = true,
) {
    gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.INTERFACE) { "dialogue player ${player.username}: '${message.joinToString(" / ")}'" }
    val dialogTitle = title ?: Misc.formatForDisplay(player.username)

    val wrappedMessages =
        if (wrap) {
            balanceDialogueLines(message, DIALOG_LINE_CHARS)
        } else {
            message.toList()
        }

    // Interfaces 64..67 hold 1..4 lines; see [MAX_DIALOG_LINES].
    val pages = if (wrappedMessages.isEmpty()) listOf(listOf("")) else wrappedMessages.chunked(MAX_DIALOG_LINES)
    for (page in pages) {
        val interfaceId = 63 + page.size
        player.openInterface(interfaceId = interfaceId, parent = 752, child = 13)
        player.setComponentPlayerHead(interfaceId = interfaceId, component = 2)
        player.setComponentAnim(interfaceId = interfaceId, component = 2, anim = facialExpression.animationId)
        player.setComponentText(interfaceId = interfaceId, component = 3, text = dialogTitle)
        for (i in page.indices) {
            player.setComponentText(interfaceId = interfaceId, component = i + 4, text = page[i])
        }

        terminateAction = closeDialog
        waitReturnValue()
        terminateAction!!(this)
    }
}

/**
 * Sends a single item dialog.
 *
 * @param message
 * The message to render on the dialog box.
 *
 * @param item
 * The id of the item to show on the dialog.
 *
 * @param amountOrZoom
 * The amount or zoom of the item to show on the dialog.
 */
/**
 * The OSRS chatbox warning shared by every destructive item action (dismantle, revert, high-value alchemy): a two-option
 * "Yes / No" chatbox under [title]. Returns true only for an explicit "Yes"; closing or "No" cancels.
 */
suspend fun QueueTask.confirmWarning(title: String): Boolean = options("Yes.", "No.", title = title) == 1

suspend fun QueueTask.itemMessageBox(
    message: String,
    item: Int,
    amountOrZoom: Int = 1,
) {
    player.setComponentItem(interfaceId = 519, component = 0, item = item, amountOrZoom = amountOrZoom)
    player.setComponentText(interfaceId = 519, component = 1, text = message)
    player.openInterface(interfaceId = 519, parent = 752, child = 12)
    terminateAction = closeDialog
    waitReturnValue()
    terminateAction!!(this)
}

suspend fun QueueTask.doubleItemMessageBox(
    message: String,
    item1: Int,
    item2: Int,
    amount1: Int = 1,
    amount2: Int = 1,
) {
    player.setComponentItem(interfaceId = 131, component = 0, item = item1, amountOrZoom = amount1)
    player.setComponentItem(interfaceId = 131, component = 2, item = item2, amountOrZoom = amount2)
    player.setComponentText(interfaceId = 131, component = 1, text = message)
    player.openInterface(interfaceId = 131, parent = 752, child = 12)

    terminateAction = closeDialog
    waitReturnValue()
    terminateAction!!(this)
}

suspend fun QueueTask.destroyItem(
    item: Int,
    title: String = "Are you sure you want to destroy this item?",
    note: String = "If you destroy this item, you will have to earn it again.",
) {
    val itemName =
        player.world.definitions
            .get(ItemDef::class.java, item)
            .name
    player.setComponentItem(interfaceId = 94, component = 9, item = item, amountOrZoom = 1)
    player.setComponentText(interfaceId = 94, component = 8, text = itemName)
    player.setComponentText(interfaceId = 94, component = 2, text = title)
    player.setComponentText(
        interfaceId = 94,
        component = 7,
        text = note,
    )
    player.openInterface(interfaceId = 94, parent = 752, child = 12)

    terminateAction = closeDialog
    waitReturnValue()
    terminateAction!!(this)

    val result = (requestReturnValue as? ResumePauseButtonMessage)?.let { it.button - 1 } ?: -1

    if (result == 2) {
        // Void ItemDestroy: destroy_object (2381) plays once the item is gone.
        if (player.inventory.remove(item).hasSucceeded()) player.playSound(gg.rsmod.plugins.api.cfg.Sfx.DESTROY_OBJECT)
    }
}

/**
 * The destroy-item GUI (interface 94: item picture, name, [question], [detail], Yes / No) reused as the shared "Are you sure"
 * item warning (ItemActionGuard). Same button contract as [destroyItem]: true only for Yes.
 */
suspend fun QueueTask.confirmItemAction(
    item: Int,
    question: String,
    detail: String,
): Boolean {
    val itemName = player.world.definitions.get(ItemDef::class.java, item).name
    player.setComponentItem(interfaceId = 94, component = 9, item = item, amountOrZoom = 1)
    player.setComponentText(interfaceId = 94, component = 8, text = itemName)
    player.setComponentText(interfaceId = 94, component = 2, text = question)
    player.setComponentText(interfaceId = 94, component = 7, text = detail)
    player.openInterface(interfaceId = 94, parent = 752, child = 12)

    terminateAction = closeDialog
    waitReturnValue()
    terminateAction!!(this)

    val result = (requestReturnValue as? ResumePauseButtonMessage)?.let { it.button - 1 } ?: -1
    return result == 2
}

suspend fun QueueTask.selectAppearance(): Appearance? {
    player.openInterface(APPEARANCE_INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)

    terminateAction = closeAppearance
    waitReturnValue()
    terminateAction?.invoke(this)

    return requestReturnValue as? Appearance
}

suspend fun QueueTask.levelUpMessageBox(
    skill: Int,
    levelIncrement: Int,
) {
    val skillName = Skills.getSkillName(player.world, skill)
    val levelFormat = if (levelIncrement == 1) Misc.formatForVowel(skillName) else "$levelIncrement"

    player.graphic(Gfx.LEVEL_UP_FIREWORKS, 100)
    player.setComponentText(
        interfaceId = 740,
        component = 0,
        text = "Congratulations! You've just advanced $levelFormat $skillName ${"level".pluralSuffix(levelIncrement)}!",
    )
    player.setComponentText(
        interfaceId = 740,
        component = 1,
        text = "You have now reached level ${player.skills.getMaxLevel(skill)}!",
    )
    player.openInterface(parent = 752, child = 13, interfaceId = 740)
    terminateAction = closeDialog
    waitReturnValue()
    terminateAction!!(this)
}

suspend fun QueueTask.produceItemBox(
    vararg items: Int,
    option: SkillDialogueOption = SkillDialogueOption.MAKE,
    title: String = "Choose how many you wish to make, then<br>click on the chosen item to begin.",
    maxItems: Int = player.inventory.capacity,
    names: Array<String> = emptyArray(),
    extraNames: Array<String> = emptyArray(),
    logic: Player.(Int, Int) -> Unit,
) {
    val defs = player.world.definitions
    val itemDefs = items.map { defs.get(ItemDef::class.java, it) }

    val baseChild = 14
    val itemArray = IntArray(itemDefs.size)
    val nameArray = Array(itemDefs.size) { "" }

    itemDefs.forEachIndexed { index, def ->
        itemArray[index] = def.id
        nameArray[index] = def.name
    }

    // clears the item container
    for (i in 0..9) {
        if (i >= 6) {
            player.setVarc(id = (i + 1139) - 6, value = -1)
        } else {
            player.setVarc(id = (i + 755), value = -1)
        }
    }

    player.openInterface(interfaceId = 905, parent = 752, child = 13)
    player.openInterface(interfaceId = 916, parent = 905, child = 4)
    player.setComponentText(interfaceId = 916, component = 1, text = title)
    player.setEvents(interfaceId = 916, component = 8, from = -1, to = 0, setting = 2)
    player.setVarc(754, option.id)

    player.setVarbit(Varbits.MAKE_MAX_QUANTITY, maxItems)
    player.setVarbit(Varbits.MAKE_QUANTITY, maxItems)

    // adds items to the container. PATCHY-SEP-PRIJSTEKST 29-11: the label string goes BEFORE the item varc - the client redraws a slot
    // when its item varc changes, so the old order drew the previous box's label (Patchy Separate showed Sew's '500 coins').
    itemArray.forEachIndexed { index, i ->
        val label =
            (if (names.isNotEmpty()) names[index] else nameArray[index]) +
                (if (extraNames.isNotEmpty()) "<br>${extraNames[index]}" else "")
        if (index >= 6) {
            player.setVarcString(id = (index + 280) - 6, text = label)
            player.setVarc(id = (index + 1139) - 6, value = i)
        } else {
            player.setVarcString(id = (index + 132), text = label)
            player.setVarc(id = (index + 755), value = i)
        }
    }

    if (player.attr[LAST_KNOWN_ITEMBOX_ITEM] != itemArray[0]) {
        player.attr[LAST_KNOWN_SPACE_ACTION] = 14
    }

    player.attr[LAST_KNOWN_ITEMBOX_ITEM] = itemArray[0]

    terminateAction = closeDialog
    waitReturnValue()
    terminateAction!!(this)

    val keyMsg = requestReturnValue as? KeyTypedMessage
    val msg = requestReturnValue as? ResumePauseButtonMessage

    var child = -1

    // if the queue was returned with ResumePauseButton
    if (msg != null) {
        child = msg.component
    }

    // if the queue was returned with a KeyTyped
    if (keyMsg != null) {
        // handle number keys
        if (keyMsg.keycode in 16..26) {
            child = keyMsg.keycode - 2
        }

        // handle spacebar
        if (keyMsg.keycode == 83) {
            child = player.attr[LAST_KNOWN_SPACE_ACTION]!!
        }
    }

    if (child < baseChild || child >= baseChild + items.size) {
        if (keyMsg != null) {
            player.message("The action for the key you pressed no longer, or didn't exist.")
            player.message("If using the space bar, it will only recognize your last successful action.")
        }
        return
    }

    // set new spacebar child
    player.attr[LAST_KNOWN_SPACE_ACTION] = child

    val item = items[child - baseChild]
    val qty = player.getMakeQuantity()

    logic(player, item, qty)
}

/** Test server only: the texts of the last options box, so a test bot can answer by text (`dlg <name> pick:<text>`). */
object TestOptions {
    val enabled = System.getProperty("rsps.testServer") == "true"
    val texts = java.util.WeakHashMap<Player, List<String>>()
}
