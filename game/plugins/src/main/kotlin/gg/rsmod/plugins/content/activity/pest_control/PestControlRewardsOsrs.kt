package gg.rsmod.plugins.content.activity.pest_control

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort.PestKind
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort.PestSlot
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.runClientScript
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentItem
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.activity.pest_control.PestControlRewards.Reward
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces
import gg.rsmod.plugins.content.quests.tab.N108Ui

/**
 * INTERFACES-OSRS-GROOTTE/09: the OSRS Void Knights' reward window (pest_rewardshop 243, 490x320, OsrsUiWindowsPort 243) in place of
 * the 667 window 267 when the cache has the port. What OSRS draws client-side ([proc,pest_rewards_draw] 2776 and its statdraw /
 * statbuttondraw / itemdraw / confirmdraw, osrs-dumps) the server draws here: per row the name in red (requirement or points
 * missing), green, or white (chosen), the cost buttons orange / grey (refused) / white (chosen), the Confirm button and the points.
 * A click OSRS refuses plays pillory_wrong with OSRS's message and clears the choice ([clientscript,pest_rewards_refuse] 2783); a
 * choice plays interface_select1 ([clientscript,pest_rewards_select] 2782). Confirm hands the reward over through
 * [PestControlRewards.grant] (the same checks and payout as 267) and keeps the window open with nothing chosen
 * ([clientscript,pest_rewards_confirmop] 2774).
 */
object PestControlRewardsOsrs {
    val iface: Int? get() = OsrsUiInterfaces.of(243)
    val ported: Boolean get() = iface != null

    /** The steelborder close button (steelborder of 243:1 = 9..20, close last; thinbox 21..22). */
    const val CLOSE = OsrsUiWindowsPort.PEST_FIRST - 3

    private const val RED = 0xff0000
    private const val GREEN = 0x00df00
    private const val WHITE = 0xffffff
    private const val ORANGE = 0xff981f
    private const val GREY = 0x9f9f9f

    /** The chosen reward: (slot key, option 1..3). */
    private val CHOSEN = AttributeKey<Pair<String, Int>>()

    /** OSRS's icons ([proc,pest_rewards_draw]): rogues_purse 1534; cert_highwayman_mask / banana_seed_5 (OSRS 980 / 5235) are not
     *  the same objects in this cache -> the noted highwayman mask and a banana tree seed (keuze agent, kaart F). Ours: the item. */
    private val ICON = mapOf(
        "HERB_PACK" to Items.CLEAN_ROGUES_PURSE, "MINERAL_PACK" to Items.HIGHWAYMAN_MASK_NOTED, "SEED_PACK" to Items.BANANA_TREE_SEED,
    )

    private val PACK_SKILL = mapOf(Skills.HERBLORE to "Herblore", Skills.MINING to "Mining", Skills.FARMING to "Farming")

    fun reward(slot: PestSlot): Reward = Reward.valueOf(slot.key)

    fun base(slot: PestSlot): Int = OsrsUiWindowsPort.PEST_BASE.getValue(slot.key)

    /** Click component -> (slot, option 1..3): the 3 cost buttons of a skill/charm row (base + 2..4), the rect of an item row (base). */
    val clicks: Map<Int, Pair<PestSlot, Int>> by lazy {
        OsrsUiWindowsPort.PEST_SLOTS.flatMap { s ->
            when (s.kind) {
                PestKind.ITEM -> listOf(base(s) to (s to 1))
                else -> (1..3).map { k -> base(s) + 1 + k to (s to k) }
            }
        }.toMap()
    }

    fun isOpen(player: Player): Boolean = iface?.let { player.interfaces.isVisible(it) } == true

    fun open(player: Player) {
        val id = iface ?: return
        player.attr.remove(CHOSEN)
        player.openInterface(id, InterfaceDestination.MAIN_SCREEN)
        // [proc,pest_rewards_itemdraw]: cc_setobject_nonum - no "1" on a stackable (seeds, charms) when the cache has the script.
        val noNum = OsrsUiInterfaces.script(OsrsUiWindowsPort.NONUM_SOURCE)
        for (s in OsrsUiWindowsPort.PEST_SLOTS) {
            val item = ICON[s.key] ?: reward(s).items.firstOrNull() ?: continue
            val c = when (s.kind) {
                PestKind.ITEM -> base(s) + 1
                PestKind.CHARM -> base(s)
                PestKind.STAT -> continue
            }
            if (noNum != null) player.runClientScript(noNum, (id shl 16) or c, item) else player.setComponentItem(id, c, item, 1)
        }
        for (c in clicks.keys) player.setInterfaceEvents(id, c, -1..-1, 0x2)
        player.setInterfaceEvents(id, OsrsUiWindowsPort.PEST_CONFIRM_CLICK, -1..-1, 0x2)
        player.setInterfaceEvents(id, CLOSE, -1..-1, 0x2)
        draw(player)
    }

    private fun col(colour: Int, text: String) = "<col=${"%06x".format(colour)}>$text</col>"

    private fun lacksVoidLevels(player: Player): Boolean =
        intArrayOf(Skills.CONSTITUTION, Skills.ATTACK, Skills.DEFENCE, Skills.STRENGTH, Skills.RANGED, Skills.MAGIC, Skills.PRAYER)
            .any { player.skills.getMaxLevel(it) < if (it == Skills.PRAYER) 22 else 42 }

    /** Why OSRS refuses option [option] of [slot] (the message of [clientscript,pest_rewards_refuse]), or null when it can be chosen. */
    fun refusal(player: Player, slot: PestSlot, option: Int): String? {
        val r = reward(slot)
        val cost = slot.costs[option - 1]
        val pts = PestControlRewards.points(player)
        return when (slot.kind) {
            PestKind.STAT -> when {
                player.skills.getMaxLevel(r.skill) < 25 -> "The Void Knights will not offer training in skills for which you have a level under 25."
                pts < cost -> "You need ${OsrsUiWindowsPort.points(cost)} to claim that reward."
                else -> null
            }
            PestKind.ITEM -> when {
                r.void && lacksVoidLevels(player) ->
                    "You need level 42 in Attack, Strength, Defence, Ranged, Magic and Hitpoints, and level 22 Prayer, to purchase that item."
                r.skillReq != null && player.skills.getCurrentLevel(r.skillReq!!.first) < r.skillReq!!.second ->
                    "You need level ${r.skillReq!!.second} ${PACK_SKILL[r.skillReq!!.first]} to purchase that item."
                pts < cost -> "You need ${OsrsUiWindowsPort.points(cost)} to claim that reward."
                else -> null
            }
            PestKind.CHARM -> if (pts < cost) "You need ${OsrsUiWindowsPort.points(cost)} to claim that reward." else null
        }
    }

    fun click(player: Player, component: Int) {
        val (slot, option) = clicks[component] ?: return
        val why = refusal(player, slot, option)
        if (why != null) {
            PestControlRewards.refused(player)
            player.message(why)
            player.attr.remove(CHOSEN)
        } else {
            PestControlRewards.click(player)
            player.attr[CHOSEN] = slot.key to option
        }
        draw(player)
    }

    fun confirm(player: Player) {
        val (key, option) = player.attr[CHOSEN] ?: return
        val slot = OsrsUiWindowsPort.PEST_SLOTS.first { it.key == key }
        // The choice could have gone stale (points spent elsewhere, a level drained): OSRS's server re-checks too.
        refusal(player, slot, option)?.let { why ->
            PestControlRewards.refused(player)
            player.message(why)
        } ?: PestControlRewards.grant(player, reward(slot), option)
        player.attr.remove(CHOSEN)
        if (isOpen(player)) draw(player)
    }

    /** The name of the chosen option on the Confirm button (enum_2285; charms "<name> x<n>"). */
    fun chosenName(slot: PestSlot, option: Int): String = when (slot.kind) {
        PestKind.STAT -> "${slot.label} XP" + when (option) { 2 -> " (+1%)"; 3 -> " (+10%)"; else -> "" }
        PestKind.CHARM -> "${slot.label} x${OsrsUiWindowsPort.CHARM_AMOUNTS[option - 1]}"
        PestKind.ITEM -> slot.label
    }

    /** The name text's width in a row: the row half (225) minus the 40 px item/icon column ([proc,pest_rewards_itemdraw] $int3 - 40). */
    const val NAME_WIDTH = 225 - 40

    /**
     * VOID-WINKEL-GLOVES-1812 (owner 18-12): OSRS draws the red "<name> - <n> points" / "<name> - requires level 25" on one line, but our
     * longer 78 rows ("Void Knight Deflector - 150 points") wrapped onto the "150 Pts" line under it. A name that would wrap shows only
     * the reward's name, still in the same colour; the cost is right under it anyway.
     */
    fun oneLine(text: String, label: String, fits: (String) -> Boolean): String {
        if (fits(text)) return text
        val colour = Regex("^<col=[0-9a-fA-F]+>").find(text)?.value
        return if (colour != null) "$colour$label</col>" else label
    }

    private fun fitsName(player: Player, text: String): Boolean =
        N108Ui.lines(player.world, "p12_full", text, NAME_WIDTH) <= 1

    fun draw(player: Player) {
        val id = iface ?: return
        val pts = PestControlRewards.points(player)
        val chosen = player.attr[CHOSEN]
        for (s in OsrsUiWindowsPort.PEST_SLOTS) {
            val b = base(s)
            val mine = chosen?.first == s.key
            when (s.kind) {
                PestKind.STAT, PestKind.CHARM -> {
                    val r = reward(s)
                    val name = when {
                        s.kind == PestKind.STAT && player.skills.getMaxLevel(r.skill) < 25 -> col(RED, "${s.label} - requires level 25")
                        pts < s.costs[0] -> col(RED, "${s.label} - ${s.costs[0]}+ points")
                        s.kind == PestKind.STAT -> col(if (mine) WHITE else GREEN, "${s.label} - ${PestControlRewards.experience(player, r.skill, 1)} XP")
                        else -> col(if (mine) WHITE else GREEN, "${s.label} - x1, x14, x28")
                    }
                    player.setComponentText(id, b + 1, oneLine(name, s.label) { fitsName(player, it) })
                    for (k in 1..3) {
                        val colour = when {
                            mine && chosen?.second == k -> WHITE
                            refusal(player, s, k) != null -> GREY
                            else -> ORANGE
                        }
                        player.setComponentText(id, b + 1 + k, col(colour, OsrsUiWindowsPort.pts(s.costs[k - 1])))
                    }
                }
                PestKind.ITEM -> {
                    val r = reward(s)
                    val cost = s.costs[0]
                    val name = when {
                        r.void && lacksVoidLevels(player) -> col(RED, s.label)
                        r.skillReq != null && player.skills.getCurrentLevel(r.skillReq!!.first) < r.skillReq!!.second ->
                            col(RED, "${s.label} - requires level ${r.skillReq!!.second}")
                        pts < cost -> col(RED, "${s.label} - ${OsrsUiWindowsPort.points(cost)}")
                        else -> col(if (mine) WHITE else GREEN, s.label)
                    }
                    player.setComponentText(id, b + 2, oneLine(name, s.label) { fitsName(player, it) })
                    val colour = if (mine) WHITE else if (refusal(player, s, 1) != null) GREY else ORANGE
                    player.setComponentText(id, b + 3, col(colour, OsrsUiWindowsPort.pts(cost)))
                }
            }
        }
        // [proc,pest_rewards_showpoints] 2773: "Points: <col=ffffff>n</col>" with a thousands comma.
        player.setComponentText(id, OsrsUiWindowsPort.PEST_TOTAL, "Points: <col=ffffff>${String.format(java.util.Locale.US, "%,d", pts)}</col>")
        val slot = chosen?.let { (key, _) -> OsrsUiWindowsPort.PEST_SLOTS.first { it.key == key } }
        player.setComponentHidden(id, OsrsUiWindowsPort.PEST_CONFIRM_IN, slot != null)
        player.setComponentHidden(id, OsrsUiWindowsPort.PEST_CONFIRM_OUT, slot == null)
        player.setComponentHidden(id, OsrsUiWindowsPort.PEST_CONFIRM_CLICK, slot == null)
        if (slot != null) player.setComponentText(id, OsrsUiWindowsPort.PEST_CONFIRM_NAME, chosenName(slot, chosen.second))
    }
}
