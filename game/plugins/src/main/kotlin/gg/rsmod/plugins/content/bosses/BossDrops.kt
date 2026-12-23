package gg.rsmod.plugins.content.bosses

import gg.rsmod.plugins.content.drops.DropTableBuilder
import gg.rsmod.plugins.content.drops.TableBuilder

/** An imported OSRS item as a drop line; an item that is not there yet leaves its slots empty instead of moving every other chance. */
fun TableBuilder.osrs(item: Int, slots: Int, quantity: Int = 1) {
    val id = BossIds.item(item)
    if (id == null) nothing(slots) else obj(id, quantity = quantity, slots = slots)
}

/** OSRS bosses that roll their table [rolls] times: one table per roll, the Drop Viewer adds up equal lines. */
fun DropTableBuilder.rolls(name: String, rolls: Int, table: TableBuilder.() -> Unit) {
    for (roll in 1..rolls) table(if (roll == 1) name else "$name $roll", table)
}

/** A line of its own beside the main loot: 1 in [oneIn]. */
fun DropTableBuilder.tertiary(name: String, oneIn: Int, line: TableBuilder.() -> Unit) = table(name) {
    total(oneIn)
    line()
    nothing(oneIn - 1)
}
