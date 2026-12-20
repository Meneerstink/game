package gg.rsmod.plugins.content.items

import gg.rsmod.game.fs.def.ItemDef

/*
 * Slayer helmet assembly and Disassemble (owner live report 2026-09-17c: "slayer helm disasemble and asemble doesnt work unhandled
 * item"; nothing was bound for either). Rules: OSRS Wiki "Slayer helmet" (raw wikitext 2026-09-17c) - made "by combining a nose peg,
 * facemask, earmuffs, spiny helmet, enchanted gem, and a black mask", "level 55 Crafting (boosts work)", "The helmet is assembled by
 * using any component on another while all components are present in the player's inventory. The helmet can be disassembled with a
 * right-click option, turning it back into its component items", "if a black mask with charges is used to make a Slayer helmet, the
 * mask will lose all of its charges".
 *
 * SLAYER-99: Malevolent masquerade (400 points) is checked again when committing the assembly.
 * The 667-only Full slayer helmet (Slayer helmet + hexcrest + focus
 * sight) follows the same two rules: any component on another, Disassemble returns the component items.
 */
val BLACK_MASKS =
    listOf(
        Items.BLACK_MASK, Items.BLACK_MASK_1, Items.BLACK_MASK_2, Items.BLACK_MASK_3, Items.BLACK_MASK_4, Items.BLACK_MASK_5,
        Items.BLACK_MASK_6, Items.BLACK_MASK_7, Items.BLACK_MASK_8, Items.BLACK_MASK_9, Items.BLACK_MASK_10,
    )
val HELMET_PARTS = listOf(Items.NOSE_PEG, Items.FACE_MASK, Items.EARMUFFS, Items.SPINY_HELMET, Items.ENCHANTED_GEM)
val FULL_HELMET_PARTS = listOf(Items.SLAYER_HELMET, Items.HEXCREST, Items.FOCUS_SIGHT)
val CRAFTING_LEVEL = 55

fun assembleHelmet(player: Player) {
    if (player.attr[gg.rsmod.game.model.attr.SLAYER_HELM_CREATION] != true) {
        player.message("You need to unlock Malevolent Masquerade from a Slayer Master first.")
        return
    }
    val mask = BLACK_MASKS.firstOrNull { player.inventory.contains(it) }
    if (mask == null || HELMET_PARTS.any { !player.inventory.contains(it) }) {
        player.message("You need a nose peg, facemask, earmuffs, spiny helmet, enchanted gem and a black mask to make a Slayer helmet.")
        return
    }
    if (player.skills.getCurrentLevel(Skills.CRAFTING) < CRAFTING_LEVEL) {
        player.message("You need a Crafting level of $CRAFTING_LEVEL to make a Slayer helmet.")
        return
    }
    (HELMET_PARTS + mask).forEach { player.inventory.remove(it, 1) }
    player.inventory.add(Items.SLAYER_HELMET, 1)
    gg.rsmod.plugins.content.items.combine.ItemAttachSounds.attached(player, *(HELMET_PARTS + mask).toIntArray())
    player.message("You combine the items into a Slayer helmet.")
}

fun assembleFullHelmet(player: Player) {
    if (player.attr[gg.rsmod.game.model.attr.SLAYER_HELM_CREATION] != true) {
        player.message("You need to unlock Malevolent Masquerade from a Slayer Master first.")
        return
    }
    if (FULL_HELMET_PARTS.any { !player.inventory.contains(it) }) {
        player.message("You need a Slayer helmet, a hexcrest and a focus sight to make a full Slayer helmet.")
        return
    }
    if (player.skills.getCurrentLevel(Skills.CRAFTING) < CRAFTING_LEVEL) {
        player.message("You need a Crafting level of $CRAFTING_LEVEL to make a full Slayer helmet.")
        return
    }
    FULL_HELMET_PARTS.forEach { player.inventory.remove(it, 1) }
    player.inventory.add(Items.FULL_SLAYER_HELMET, 1)
    gg.rsmod.plugins.content.items.combine.ItemAttachSounds.attached(player, *FULL_HELMET_PARTS.toIntArray())
    player.message("You combine the items into a full Slayer helmet.")
}

fun disassemble(
    player: Player,
    helmet: Int,
    parts: List<Int>,
) {
    val slot = player.getInteractingItemSlot()
    if (player.inventory[slot]?.id != helmet) return
    // OSRS-ONTBREKEND-2012/09: a recoloured helmet gives its head back too (KBD heads, KQ head, Abyssal head, Vorkath's head).
    val head = gg.rsmod.plugins.content.items.osrs.SlayerHelmColours.returnedHead(helmet)
    val returnedParts = (if (gg.rsmod.plugins.content.items.osrs.SlayerHelmColours.isImbued(helmet)) {
        val mask = world.definitions.getAll(ItemDef::class.java).values.filterIsInstance<ItemDef>()
            .singleOrNull { it.name.equals("Black mask (i)", true) }
        if (mask == null) {
            // Do not silently destroy the imbue when its return item has not been imported.
            player.message("That imbued helmet cannot currently be disassembled.")
            return
        }
        HELMET_PARTS + mask.id
    } else parts) + listOfNotNull(head)
    // The helmet's own slot is freed by the removal.
    if (player.inventory.freeSlotCount + 1 < returnedParts.size) {
        player.message("You don't have enough inventory space to do that.")
        return
    }
    player.inventory[slot] = null
    returnedParts.forEach { player.inventory.add(it, 1) }
    player.message("You disassemble your Slayer helmet.")
}

// "using any component on another": every pair of distinct components.
val helmetComponents = HELMET_PARTS + BLACK_MASKS
helmetComponents.forEachIndexed { i, first ->
    helmetComponents.drop(i + 1).forEach { second ->
        if (first in BLACK_MASKS && second in BLACK_MASKS) return@forEach
        // N444: asked first (Disassemble takes it apart again), only once every part and the level are there.
        gg.rsmod.plugins.content.items.combine.AttachConfirm.route(first, second, Items.SLAYER_HELMET) { p ->
            p.attr[gg.rsmod.game.model.attr.SLAYER_HELM_CREATION] == true && BLACK_MASKS.any { p.inventory.contains(it) } && HELMET_PARTS.all { p.inventory.contains(it) } && p.skills.getCurrentLevel(Skills.CRAFTING) >= CRAFTING_LEVEL
        }
        on_item_on_item(item1 = first, item2 = second) { assembleHelmet(player) }
    }
}
FULL_HELMET_PARTS.forEachIndexed { i, first ->
    FULL_HELMET_PARTS.drop(i + 1).forEach { second ->
        gg.rsmod.plugins.content.items.combine.AttachConfirm.route(first, second, Items.FULL_SLAYER_HELMET) { p ->
            p.attr[gg.rsmod.game.model.attr.SLAYER_HELM_CREATION] == true && FULL_HELMET_PARTS.all { p.inventory.contains(it) } && p.skills.getCurrentLevel(Skills.CRAFTING) >= CRAFTING_LEVEL
        }
        on_item_on_item(item1 = first, item2 = second) { assembleFullHelmet(player) }
    }
}

/*
 * Owner 2026-09-19: "Slayer helm has a commune option this should not be the case ... the correct is Wear, Check, Disassemble, Drop"
 * (OSRS 2686 Slayer helmet 11864 / (i) 11865: inventory "Wear, Check, Disassemble", worn "Check"). Every 667 slayer helmet variant
 * carries exactly that menu now (cache menu edit 2026-09-19), including the Summoning-enchanted (e) / (charged) forms that used to
 * offer Commune / Uncharge. Check = the Slayer task line of the enchanted gem. Disassemble returns the components; a (charged)
 * helmet first returns its stored scrolls (the old Uncharge), and the (e) enchantment is lost with the helmet (ADAPTED: no source).
 */
val SLAYER_HELMET_PARTS = HELMET_PARTS + Items.BLACK_MASK
val FULL_SLAYER_HELMET_PARTS = SLAYER_HELMET_PARTS + Items.HEXCREST + Items.FOCUS_SIGHT
val SLAYER_HELMET_VARIANTS =
    mapOf(
        Items.SLAYER_HELMET to SLAYER_HELMET_PARTS,
        Items.SLAYER_HELMET_E to SLAYER_HELMET_PARTS,
        Items.SLAYER_HELMET_CHARGED to SLAYER_HELMET_PARTS,
        // PROJECT48 DMM-ITEMS: preserve the imbue; refuse safely if the matching black mask is unavailable.
        25484 to SLAYER_HELMET_PARTS,
        Items.FULL_SLAYER_HELMET to FULL_SLAYER_HELMET_PARTS,
        Items.FULL_SLAYER_HELMET_E to FULL_SLAYER_HELMET_PARTS,
        Items.FULL_SLAYER_HELMET_CHARGED to FULL_SLAYER_HELMET_PARTS,
    ) + gg.rsmod.plugins.content.items.osrs.SlayerHelmColours.ALL.associateWith { SLAYER_HELMET_PARTS }

fun hasMenu(
    id: Int,
    option: String,
    worn: Boolean,
): Boolean {
    val def = world.definitions.get(ItemDef::class.java, id)
    return (if (worn) def.equipmentMenu else def.inventoryMenu).any { it.equals(option, ignoreCase = true) }
}

SLAYER_HELMET_VARIANTS.forEach { (helmet, parts) ->
    if (hasMenu(helmet, "Disassemble", worn = false)) {
        on_item_option(item = helmet, option = "Disassemble") {
            val slot = player.getInteractingItemSlot()
            if (player.inventory[slot]?.id != helmet) return@on_item_option
            val headgear = gg.rsmod.plugins.content.skills.summoning.EnchantedHeadgear.forItem(helmet)
            val scroll = player.attr[gg.rsmod.plugins.content.skills.summoning.EnchantedHeadgear.SCROLL_ATTR]
            val scrolls = player.attr[gg.rsmod.plugins.content.skills.summoning.EnchantedHeadgear.COUNT_ATTR] ?: 0
            if (headgear != null && helmet == headgear.charged && scroll != null && scrolls > 0) {
                val needed = parts.size + (if (player.inventory.contains(scroll)) 0 else 1)
                if (player.inventory.freeSlotCount + 1 < needed) {
                    player.message("You don't have enough inventory space to do that.")
                    return@on_item_option
                }
                player.inventory.add(scroll, scrolls)
                player.attr.remove(gg.rsmod.plugins.content.skills.summoning.EnchantedHeadgear.SCROLL_ATTR)
                player.attr.remove(gg.rsmod.plugins.content.skills.summoning.EnchantedHeadgear.COUNT_ATTR)
            }
            disassemble(player, helmet, parts)
        }
    }
    if (hasMenu(helmet, "Check", worn = false)) {
        on_item_option(item = helmet, option = "Check") { player.getSlayerKillsRemaining() }
    }
    if (hasMenu(helmet, "Check", worn = true)) {
        on_equipment_option(item = helmet, option = "Check") { player.getSlayerKillsRemaining() }
    }
    // N537 stap 3a (census 25-11): the OSRS Slayer helmet (i) lists Partner and Log worn, both dead. This server has no slayer
    // partner and no slayer kill log; ADAPTED: Log shows the current task (as Check), Partner says so.
    if (hasMenu(helmet, "Log", worn = true)) {
        on_equipment_option(item = helmet, option = "Log") { gg.rsmod.plugins.content.skills.slayer.SlayerLog.show(player) }
    }
    if (hasMenu(helmet, "Partner", worn = true)) {
        on_equipment_option(item = helmet, option = "Partner") { gg.rsmod.plugins.content.skills.slayer.SlayerPartners.menu(player) }
    }
}

/*
 * OSRS-ONTBREKEND-2012/09: a boss head on a Slayer helmet or Slayer helmet (i) recolours it (rules and ADAPTED unlock in
 * [gg.rsmod.plugins.content.items.osrs.SlayerHelmColours]). Revert (OSRS League helmets carry it) gives the plain helmet back.
 */
val colours = gg.rsmod.plugins.content.items.osrs.SlayerHelmColours
gg.rsmod.plugins.content.items.osrs.SlayerHelmColours.Colour.values().filter { it.head != null }.forEach { colour ->
    val head = colour.head!!
    colours.BASES.forEach { base ->
        on_item_on_item(item1 = head, item2 = base) {
            val a = player.attr[gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT] ?: return@on_item_on_item
            val b = player.attr[gg.rsmod.game.model.attr.OTHER_ITEM_SLOT_ATTR] ?: return@on_item_on_item
            val helmSlot = if ((player.inventory[a]?.id ?: -1) in colours.BASES) a else b
            player.queue {
                if (!colours.unlocked(player, colour)) {
                    if (options(
                            "Yes, pay ${"%,d".format(java.util.Locale.ENGLISH, colours.UNLOCK_COST)} Slayer points.",
                            "No.",
                            title = "Unlock ${colour.unlock} to recolour Slayer helmets?",
                        ) != 1
                    ) {
                        return@queue
                    }
                    if (colours.unlocked(player, colour)) return@queue
                    if (!player.subtractSlayerPoints(colours.UNLOCK_COST)) {
                        player.message("You need ${"%,d".format(java.util.Locale.ENGLISH, colours.UNLOCK_COST)} Slayer points to unlock ${colour.unlock}.")
                        return@queue
                    }
                    colours.setUnlocked(player, colour)
                    player.message("You have unlocked ${colour.unlock}.")
                }
                when (colours.recolour(player, helmSlot, head)) {
                    gg.rsmod.plugins.content.items.osrs.SlayerHelmColours.Result.OK -> {
                        gg.rsmod.plugins.content.items.combine.ItemAttachSounds.attached(player, head, base)
                        player.message("You attach the ${world.definitions.get(ItemDef::class.java, head).name.lowercase()} to your Slayer helmet.")
                    }
                    else -> Unit
                }
            }
        }
    }
}
colours.ALL.forEach { helmet ->
    if (hasMenu(helmet, "Revert", worn = false)) {
        on_item_option(item = helmet, option = "Revert") {
            val slot = player.getInteractingItemSlot()
            val item = player.inventory[slot]?.takeIf { it.id == helmet } ?: return@on_item_option
            val base = colours.base(helmet) ?: return@on_item_option
            player.inventory[slot] = Item(base, 1).copyAttr(item)
            player.message("You revert your Slayer helmet.")
        }
    }
}
