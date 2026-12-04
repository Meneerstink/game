package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.pvp.BankZones
import gg.rsmod.plugins.content.objs.bank_locs.BankObjects
import gg.rsmod.plugins.content.objs.bank_locs.NotedFoodOnBank

/**
 * SPELER-20261204-9 (owner 04-12: "sigil kan niet geattuned worden in de grand exchange ... je kunt nu alleen attunen als je eerst een
 * bank opent"): OSRS says "You can only attune to Sigils while you are safely in a bank." The old check wanted a bank booth within 2
 * tiles, so it only worked after walking to the booth (= opening the bank). "In a bank" here (agent choice, kopje F DMM-SIGILS):
 *  - anywhere in the Grand Exchange hall (home; the same enclosure as QuestHelperPanel.inHall, any floor), or
 *  - on a bank-room tile ([BankZones]), or
 *  - within [RADIUS] tiles of a bank booth/chest/counter (any object type) or a banker npc, on the same floor.
 */
object SigilBank {
    const val RADIUS = 8

    private const val GE_MIN_X = 3138
    private const val GE_MAX_X = 3190
    private const val GE_MIN_Z = 3462
    private const val GE_MAX_Z = 3518

    fun inGrandExchange(tile: Tile): Boolean = tile.x in GE_MIN_X..GE_MAX_X && tile.z in GE_MIN_Z..GE_MAX_Z

    fun atBank(player: Player): Boolean {
        val here = player.tile
        if (inGrandExchange(here) || BankZones.isSafe(here)) return true
        val world = player.world
        for (dx in -RADIUS..RADIUS) {
            for (dz in -RADIUS..RADIUS) {
                val tile = here.transform(dx, dz)
                for (type in ObjectType.values) {
                    val obj = world.getObject(tile, type) ?: continue
                    if (obj.id in BankObjects.ALL) return true
                    val def = world.definitions.getNullable(ObjectDef::class.java, obj.id) ?: continue
                    if (NotedFoodOnBank.isBank(def)) return true
                }
                val chunk = world.chunks.get(tile, createIfNeeded = false) ?: continue
                if (chunk.getEntities<Npc>(tile, EntityType.NPC).any { isBanker(player, it.id) }) return true
            }
        }
        return false
    }

    private fun isBanker(
        player: Player,
        npcId: Int,
    ): Boolean {
        val def = player.world.definitions.getNullable(NpcDef::class.java, npcId) ?: return false
        return def.name.lowercase().contains("banker") || def.options.any { it?.lowercase() == "bank" }
    }
}
