package gg.rsmod.plugins.content.items.store

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.skills.summoning.Pets
import java.util.Locale

/**
 * VENSTERS-667-STIJL-0101 (owner 1-1-2027: "de 3 chest belongsvensters zijn akkoord"): what came out of the Deadman Chest, Deadman's Fortune Chest
 * or Dead Cold Chest in a window. The client draws it (RspsChestWindow) from one message; [INTERFACE] is a test window of Jagex that nothing uses.
 */
object StoreChestWindow {
    const val INTERFACE = 424
    const val CLOSE = 2

    /** Box -> the chest the client draws. The two crates have no window. */
    val CHESTS: Map<Int, String> =
        mapOf(StoreItems.DEADMAN_KEY to "deadman", StoreItems.DEADMANS_FORTUNE_KEY to "fortune", StoreItems.DEAD_COLD_CHEST to "cold")

    /** One prize as he got it; [names] belong to [items], the [pet] is the item of a pet and its name. */
    class Found(
        val jackpot: Boolean,
        val items: List<Item>,
        val names: List<String>,
        val banked: Boolean,
        val pet: Pair<Int, String>? = null,
        val award: Pets.Award? = null,
    )

    fun show(
        player: Player,
        box: Int,
        found: Found,
    ) {
        val chest = CHESTS[box] ?: return
        ClientHud.send(player, payload(chest, found))
        player.openInterface(INTERFACE, InterfaceDestination.MAIN_SCREEN)
        player.setInterfaceEvents(INTERFACE, CLOSE, -1..-1, 2)
    }

    internal fun payload(
        chest: String,
        found: Found,
    ): String {
        val rows = ArrayList<Triple<Int, Int, String>>()
        found.pet?.let { rows += Triple(it.first, 1, if (found.items.isEmpty()) "" else "Combat pet") }
        val set = found.pet == null && found.items.size > 1
        val start = if (set) together(found.names) else ""
        found.items.forEachIndexed { i, item ->
            val label =
                when {
                    found.pet != null -> "Burden trinket"
                    set -> found.names[i].removePrefix(start).trim().replaceFirstChar { it.uppercase() }
                    else -> ""
                }
            rows += Triple(item.id, item.amount, label)
        }
        return "chest78|$chest|${if (found.jackpot) 1 else 0}|${clean(title(found, start))}|${where(found)}|" +
            rows.joinToString(";") { "${it.first},${it.second},${clean(it.third)}" }
    }

    private fun title(
        found: Found,
        start: String,
    ): String {
        found.pet?.let { return if (found.items.isEmpty()) it.second else "Upgraded ${it.second}" }
        if (found.items.size > 1) return if (start.isEmpty()) found.names.joinToString(", ") else "$start set"
        val amount = found.items.single().amount
        return if (amount > 1) "${String.format(Locale.US, "%,d", amount)} ${found.names.single().lowercase()}" else found.names.single()
    }

    /** The words all [names] begin with: "Ancestral" of the hat, robe top and robe bottom. */
    private fun together(names: List<String>): String =
        names.map { it.split(' ') }.reduce { a, b -> a.zip(b).takeWhile { (x, y) -> x == y }.map { it.first } }.joinToString(" ")

    private fun where(found: Found): String {
        val items = if (found.banked) "bank" else "backpack"
        return when (found.award) {
            Pets.Award.FOLLOWER -> if (found.items.isEmpty()) "Now at your side" else "Pet follows, trinket in $items"
            Pets.Award.BANK -> "Sent to your bank"
            Pets.Award.LOST -> "Kept safe by Perdu"
            else -> "Sent to your $items"
        }
    }

    /** The signs that part the message. */
    private fun clean(text: String): String = text.replace('|', ' ').replace(';', ' ')
}
