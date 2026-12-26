package gg.rsmod.plugins.content.skills.smithing

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.BAR_TYPE
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort as W
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces
import gg.rsmod.plugins.content.skills.crafting.jewellery.GoldJewelleryUi
import gg.rsmod.plugins.content.skills.smithing.data.BarProducts
import gg.rsmod.plugins.content.skills.smithing.data.BarType
import gg.rsmod.plugins.content.skills.smithing.data.SmithingType

/**
 * INTERFACES-OSRS-GROOTTE/27 (09-12): the OSRS smithing window (smithing 312, 500x320) instead of the 667 one (300, 508x305).
 * Ported by OsrsInterfacePortTool 'osrsui' (component N = OSRS component N; the quantity column and the per-slot item/name/bars are
 * OsrsUiWindowsPort's SMITH_* parts). Behaviour = the OSRS clientscripts, run here because the 667 client cannot run them
 * (Joshua-F/osrs-dumps):
 *  - [proc,smithing_setup] 430: per bar a fixed slot per product kind (dagger 9 .. other_6 38); a slot without a product is hidden.
 *  - [proc,smithing_item] 431: object (with its made amount) + name (white, black when the Smithing level is too low) + "n bar(s)"
 *    (orange, green with enough bars); op 1 "Smith" ("Smith set" when it makes more than one) with the item name.
 *  - [proc,skillmain_setup] 2928 over the bars of this type: the quantity buttons, shared %makexcrafting (GoldJewelleryUi.QUANTITY).
 * OSRS has no pickaxes on the anvil: our 667 pickaxe products get no slot. Keel parts and chain are not in
 * our product list. Claws are shown without the Death Plateau check (keuze agent, kopje F).
 * Without the port (no table row) the old 667 window is used (Player.buildSmithingInterface).
 */
object SmithingUi {
    val iface: Int? get() = OsrsUiInterfaces.of(W.SMITH_GROUP)
    private val setOpsScript: Int? get() = OsrsUiInterfaces.script(W.SETOPS_SOURCE)
    val ported: Boolean get() = iface != null && setOpsScript != null

    /** OSRS slot -> the product kinds that may sit there (other_2 = lamp frames, other_1 = wire / spit / studs / grapple tip). */
    val SLOT_TYPES: Map<Int, List<SmithingType>> = linkedMapOf(
        9 to listOf(SmithingType.TYPE_DAGGER), 10 to listOf(SmithingType.TYPE_SWORD), 11 to listOf(SmithingType.TYPE_SCIMITAR),
        12 to listOf(SmithingType.TYPE_LONGSWORD), 13 to listOf(SmithingType.TYPE_TWO_HAND_SWORD), 14 to listOf(SmithingType.TYPE_HATCHET),
        15 to listOf(SmithingType.TYPE_MACE), 16 to listOf(SmithingType.TYPE_WARHAMMER), 17 to listOf(SmithingType.TYPE_BATTLE_AXE),
        18 to listOf(SmithingType.TYPE_CLAWS), 19 to listOf(SmithingType.TYPE_CHAINBODY), 20 to listOf(SmithingType.TYPE_PLATELEGS),
        21 to listOf(SmithingType.TYPE_PLATE_SKIRT), 22 to listOf(SmithingType.TYPE_PLATEBODY), 23 to listOf(SmithingType.TYPE_NAILS),
        24 to listOf(SmithingType.TYPE_MEDIUM_HELM), 25 to listOf(SmithingType.TYPE_FULL_HELM), 26 to listOf(SmithingType.TYPE_SQUARE_SHIELD),
        27 to listOf(SmithingType.TYPE_KITE_SHIELD), 28 to listOf(SmithingType.TYPE_OIL_LANTERN, SmithingType.TYPE_BULLSEYE),
        29 to listOf(SmithingType.TYPE_DART_TIPS), 30 to listOf(SmithingType.TYPE_ARROW_TIPS), 31 to listOf(SmithingType.TYPE_THROWING_KNIFE),
        32 to listOf(SmithingType.TYPE_WIRE, SmithingType.TYPE_IRON_SPIT, SmithingType.TYPE_STUDS, SmithingType.TYPE_GRAPPLE_TIP),
        34 to listOf(SmithingType.TYPE_CROSSBOW_BOLTS), 35 to listOf(SmithingType.TYPE_CROSSBOW_LIMBS),
    )

    /**
     * Every slot a player may click: SLOT_TYPES and 33 (other_3), the javelin tips of bronze to mithril ([productAt]).
     * AUDIT-2612: 33 was drawn, but no button was bound to it, so those tips could not be made.
     */
    val CLICK_SLOTS: Set<Int> = SLOT_TYPES.keys + 33

    /** The OSRS slot labels ([proc,smithing_setup] 430). */
    val LABELS: Map<SmithingType, String> = mapOf(
        SmithingType.TYPE_DAGGER to "Dagger", SmithingType.TYPE_SWORD to "Sword", SmithingType.TYPE_SCIMITAR to "Scimitar",
        SmithingType.TYPE_LONGSWORD to "Longsword", SmithingType.TYPE_TWO_HAND_SWORD to "2h sword", SmithingType.TYPE_HATCHET to "Axe",
        SmithingType.TYPE_MACE to "Mace", SmithingType.TYPE_WARHAMMER to "Warhammer", SmithingType.TYPE_BATTLE_AXE to "Battleaxe",
        SmithingType.TYPE_CLAWS to "Claws", SmithingType.TYPE_CHAINBODY to "Chainbody", SmithingType.TYPE_PLATELEGS to "Platelegs",
        SmithingType.TYPE_PLATE_SKIRT to "Plateskirt", SmithingType.TYPE_PLATEBODY to "Platebody", SmithingType.TYPE_NAILS to "Nails",
        SmithingType.TYPE_MEDIUM_HELM to "Med helm", SmithingType.TYPE_FULL_HELM to "Full helm", SmithingType.TYPE_SQUARE_SHIELD to "Sq shield",
        SmithingType.TYPE_KITE_SHIELD to "Kiteshield", SmithingType.TYPE_OIL_LANTERN to "Lamp frame", SmithingType.TYPE_BULLSEYE to "Lamp frame",
        SmithingType.TYPE_JAVELIN_TIPS to "Javelin tips", SmithingType.TYPE_DART_TIPS to "Dart tips", SmithingType.TYPE_ARROW_TIPS to "Arrowtips", SmithingType.TYPE_THROWING_KNIFE to "Knives",
        SmithingType.TYPE_WIRE to "Wire", SmithingType.TYPE_IRON_SPIT to "Iron spit", SmithingType.TYPE_STUDS to "Studs",
        SmithingType.TYPE_GRAPPLE_TIP to "Grapple tip", SmithingType.TYPE_CROSSBOW_BOLTS to "Bolts", SmithingType.TYPE_CROSSBOW_LIMBS to "Limbs",
    )

    /** Make button -> quantity it chooses (X = 0, All = 28); make_some (8) keeps the chosen amount. */
    val BUTTON_QUANTITY = mapOf(3 to 1, 4 to 5, 5 to 10, 6 to 0, 7 to 28)
    const val MAKE_SOME = 8

    /** What [bar] makes in OSRS slot [slot], or null (slot hidden). */
    fun productAt(bar: BarType, slot: Int): BarProducts? {
        val kinds = SLOT_TYPES[slot].orEmpty()
        // The source smithing_setup puts adamant and rune tips in other_1, and the rest in other_3.
        val javelinSlot = if (bar == BarType.ADAMANT || bar == BarType.RUNITE) 32 else 33
        return BarProducts.getBars(bar).filterNotNull().firstOrNull { product ->
            product.smithingType in kinds ||
                (slot == javelinSlot && product.smithingType == SmithingType.TYPE_JAVELIN_TIPS)
        }
    }

    fun barsText(need: Int, have: Int): String {
        val text = if (need == 1) "1 bar" else "$need bars"
        return if (have >= need) "<col=00ff00>$text</col>" else text
    }

    fun nameText(label: String, level: Int, required: Int): String = if (level < required) "<col=000000>$label</col>" else label

    fun opText(p: BarProducts, name: String): String =
        (if (p.smithingType.producedAmount > 1) "Smith set" else "Smith") + " <col=ff9040>$name</col>"

    fun barOf(p: Player): BarType? = BarType.values.firstOrNull { it.item == p.attr[BAR_TYPE] }

    /** Opens the OSRS window for [bar] (or the 667 one when the port is missing). */
    fun open(p: Player, bar: BarType) {
        val i = iface
        if (!ported || i == null) {
            p.buildSmithingInterface(bar)
            return
        }
        p.attr[BAR_TYPE] = bar.item
        p.openInterface(i, InterfaceDestination.MAIN_SCREEN)
        CLICK_SLOTS.forEach { p.setInterfaceEvents(i, it, -1..-1, 0x2) }
        (BUTTON_QUANTITY.keys + MAKE_SOME + W.SMITH_CLOSE).forEach { p.setInterfaceEvents(i, it, -1..-1, 0x2) }
        refresh(p)
    }

    fun refresh(p: Player) {
        val i = iface ?: return
        val ops = setOpsScript ?: return
        val bar = barOf(p) ?: return
        val have = p.inventory.getItemCount(bar.item)
        val level = p.skills.getCurrentLevel(Skills.SMITHING)
        for (slot in W.SMITH_SLOTS) {
            val product = productAt(bar, slot)
            p.setComponentHidden(i, slot, product == null)
            if (product == null) {
                p.runClientScript(ops, (i shl 16) or slot, "", "", "", "")
                continue
            }
            val name = p.world.definitions.get(ItemDef::class.java, product.result).name
            p.setComponentItem(i, W.smithItem(slot), product.result, product.smithingType.producedAmount)
            p.setComponentText(i, W.smithName(slot), nameText(LABELS[product.smithingType] ?: name, level, product.level))
            p.setComponentText(i, W.smithBars(slot), barsText(product.smithingType.barRequirement, have))
            p.runClientScript(ops, (i shl 16) or slot, opText(product, name), "", "", "")
        }
        val shown = GoldJewelleryUi.buttons(have, p.attr[GoldJewelleryUi.QUANTITY] ?: 1)
        for ((k, b) in W.SMITH_MAKE.keys.withIndex()) {
            val gold = GOLD_OF[b] ?: continue
            val at = shown.indexOfFirst { it.first == gold }
            p.setComponentHidden(i, b, at < 0)
            if (at < 0) continue
            val (_, label, selected) = shown[at]
            p.setComponentPosition(i, b, 0, W.SMITH_STEP * at)
            p.setComponentHidden(i, W.smithOut(k), selected)
            p.setComponentHidden(i, W.smithIn(k), !selected)
            p.setComponentText(i, W.smithText(k), if (selected) "<col=ffffff>$label</col>" else label)
            if (b == MAKE_SOME) p.runClientScript(ops, (i shl 16) or b, "Quantity: <col=ff9040>$label</col>", "", "", "")
        }
    }

    /** Our make button -> the same button of GoldJewelleryUi.buttons (60..65), which carries the shared skillmain logic. */
    private val GOLD_OF = mapOf(3 to 60, 4 to 61, 5 to 62, 6 to 63, 7 to 64, 8 to GoldJewelleryUi.MAKE_SOME)

    fun button(p: Player, component: Int, action: SmithingAction) {
        if (component == W.SMITH_CLOSE) {
            iface?.let { p.closeInterface(it) }
            return
        }
        BUTTON_QUANTITY[component]?.let { q ->
            p.attr[GoldJewelleryUi.QUANTITY] = q
            refresh(p)
            return
        }
        if (component == MAKE_SOME) return
        val bar = barOf(p) ?: return
        val product = productAt(bar, component) ?: return
        val q = p.attr[GoldJewelleryUi.QUANTITY] ?: 1
        iface?.let { p.closeInterface(it) }
        if (q == 0) {
            p.queue(TaskPriority.WEAK) {
                val amount = inputInt("Enter amount:")
                if (amount <= 0) return@queue
                player.attr[GoldJewelleryUi.QUANTITY] = amount
                player.queue(TaskPriority.STRONG) { action.smith(this, product, amount) }
            }
        } else {
            p.queue(TaskPriority.STRONG) { action.smith(this, product, q) }
        }
    }
}
