package gg.rsmod.plugins.content.drops

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestWorld
import kotlin.random.Random

object DeadmanGlobalLoot {
    private val forceNextKill = AttributeKey<Boolean>()

    fun forceRollOnNextKill(player: Player) {
        player.attr[forceNextKill] = true
    }

    fun onNpcCompleted(killer: Player, npc: Npc, nextInt: (Int) -> Int = Random.Default::nextInt) {
        val forced = killer.attr[forceNextKill] == true
        if (forced) killer.attr.remove(forceNextKill)
        val world = npc.world
        val tile = npc.tile
        if (world.instanceAllocator.getMap(tile) != null || DeadmanChestWorld.isGuardian(npc)) return

        val loot = roll(npc.def.combatLevel, nextInt = if (forced) { _ -> 0 } else nextInt)
        loot.forEach { entry ->
            val def = world.definitions.get(ItemDef::class.java, entry.itemId)
            if (def.stackable) {
                world.spawn(GroundItem(entry.itemId, entry.amount, tile, killer))
            } else {
                repeat(entry.amount) { world.spawn(GroundItem(entry.itemId, 1, tile, killer)) }
            }
        }
    }

    internal fun roll(
        combatLevel: Int,
        tables: List<DeadmanGlobalLootTable.Table> = DeadmanGlobalLootTable.tables,
        nextInt: (Int) -> Int,
    ): List<DeadmanGlobalLootTable.Entry> =
        tables.mapNotNull { table ->
            if (combatLevel < table.minimumCombatLevel || table.entries.isEmpty()) return@mapNotNull null
            var slot = nextInt(table.slots)
            table.entries.firstOrNull { entry ->
                slot -= entry.slots
                slot < 0
            }
        }
}
