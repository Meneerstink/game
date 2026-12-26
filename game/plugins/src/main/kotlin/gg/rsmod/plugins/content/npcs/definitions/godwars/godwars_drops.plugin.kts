package gg.rsmod.plugins.content.npcs.definitions.godwars

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.drops.DropTableFactory

/**
 * The loot of the four God Wars generals ([GodWarsGeneralDrops], OSRS Wiki), for the player who did the most damage. This is the only
 * `on_npc_death` binding for these ids (the engine keeps one handler per npc).
 *
 * AUDIT-2612 (owner 26-12 "drops van osrs over nemen"): the twelve bodyguards drop their OSRS row of data/cfg/npcs/drop-tables.json, rolled by
 * bulk_npc_drop_tables. Frozen key pieces come from godwars_frozen_key.
 */
GodWarsGeneralDrops.TABLES.forEach { (id, table) ->
    DropTableFactory.register(table, id)
    on_npc_death(id) {
        val killer = npc.damageMap.getMostDamage() as? Player ?: return@on_npc_death
        DropTableFactory.getDrop(world, killer, npc.id, npc.tile)
    }
}
