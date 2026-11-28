package gg.rsmod.plugins.content.skills.cooking

import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.timer.TimerKey

/**
 * WIJN-MAKEN (skills census 28-11: the classic OSRS Cooking route 35-99 did not exist). OSRS Wiki "Jug of wine": grapes on a jug of
 * water -> unfermented wine (35 Cooking, 2 ticks); 20 ticks after the LAST one was made every unfermented wine the player owns (pack
 * and bank) ferments: a jug of wine (+200 Cooking xp, success 48/352 out of 256 = ~60% at 35, 100% at 68) or a jug of bad wine (no
 * xp). The timer is saved and ticks offline, so wine made before a logout still ferments. Each wine is rolled on its own (OSRS rolls
 * batches - same average).
 */
val WINE_FERMENT = TimerKey(persistenceKey = "wine_ferment", tickOffline = true)
val WINE_FERMENT_TICKS = 20

on_item_on_item(item1 = Items.GRAPES, item2 = Items.JUG_OF_WATER) {
    if (player.skills.getCurrentLevel(Skills.COOKING) < 35) {
        player.message("You need a Cooking level of 35 to make wine.")
        return@on_item_on_item
    }
    if (!player.inventory.contains(Items.GRAPES) || !player.inventory.contains(Items.JUG_OF_WATER)) return@on_item_on_item
    if (!player.inventory.remove(Items.GRAPES, 1, assureFullRemoval = true).hasSucceeded()) return@on_item_on_item
    if (!player.inventory.remove(Items.JUG_OF_WATER, 1, assureFullRemoval = true).hasSucceeded()) {
        player.inventory.add(Items.GRAPES, 1)
        return@on_item_on_item
    }
    player.inventory.add(Items.UNFERMENTED_WINE, 1)
    player.filterableMessage("You squeeze the grapes into the jug. The wine begins to ferment.")
    player.timers[WINE_FERMENT] = WINE_FERMENT_TICKS
}

fun ferment(
    player: gg.rsmod.game.model.entity.Player,
    container: ItemContainer,
): Int {
    val count = container.getItemCount(Items.UNFERMENTED_WINE)
    if (count <= 0) return 0
    val level = player.skills.getCurrentLevel(Skills.COOKING)
    var good = 0
    repeat(count) { if (gg.rsmod.plugins.api.ext.interpolate(48, 352, level) > world.random(255)) good++ }
    val bad = count - good
    // The unfermented stack frees at least one slot; both products need a slot unless the player already holds them.
    val newIds = listOf(Items.JUG_OF_WINE to good, Items.JUG_OF_BAD_WINE to bad).count { (id, n) -> n > 0 && !container.contains(id) }
    // Bank: one stack in, up to two stacks out. Pack: every unfermented jug is its own slot and becomes exactly one jug.
    if (container === player.bank && container.freeSlotCount < newIds - 1) return 0
    if (!container.remove(Items.UNFERMENTED_WINE, count, assureFullRemoval = true).hasSucceeded()) return 0
    if (good > 0) container.add(Items.JUG_OF_WINE, good)
    if (bad > 0) container.add(Items.JUG_OF_BAD_WINE, bad)
    if (good > 0) player.addXp(Skills.COOKING, 200.0 * good, checkBrawlingGloves = true)
    return count
}

on_timer(WINE_FERMENT) {
    val made = ferment(player, player.inventory) + ferment(player, player.bank)
    if (made > 0) player.filterableMessage("The wine has fermented.")
}
