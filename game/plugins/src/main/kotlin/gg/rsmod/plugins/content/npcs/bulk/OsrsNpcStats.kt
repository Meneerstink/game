package gg.rsmod.plugins.content.npcs.bulk

import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.api.ext.NPC_ATTACK_BONUS_INDEX
import gg.rsmod.plugins.api.ext.NPC_STRENGTH_BONUS_INDEX
import java.io.File

/**
 * Audit 30-12: every monster in the world as the server really runs it, next to its OSRS Wiki infobox. 1,377 compared, these rows
 * differed (monks of Zamorak with 40 hitpoints instead of 10, the Corporeal Beast without any defence bonus, giant spiders of level 27
 * with level 1 stats). One table on top of the hand-written and the bulk definitions, so neither has to be edited per monster.
 */
object OsrsNpcStats {
    const val PATH = "./data/cfg/npcs/osrs-stats.tsv"

    data class Row(val id: Int, val name: String, val level: Int, val values: Map<String, Int>)

    private val STATS = listOf("attack", "strength", "defence", "magic", "ranged")
    private val BONUSES =
        mapOf(
            "stab" to BonusSlot.DEFENCE_STAB.id, "slash" to BonusSlot.DEFENCE_SLASH.id, "crush" to BonusSlot.DEFENCE_CRUSH.id,
            "magicDefence" to BonusSlot.DEFENCE_MAGIC.id, "rangedDefence" to BonusSlot.DEFENCE_RANGED.id,
            "attackBonus" to NPC_ATTACK_BONUS_INDEX, "strengthBonus" to NPC_STRENGTH_BONUS_INDEX,
        )
    val KEYS: Set<String> = STATS.toSet() + BONUSES.keys + setOf("hitpoints", "speed", "respawn", "style", "aggro", "slayerLevel", "slayerXp")

    fun load(file: File = File(PATH)): List<Row> =
        file.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
            val (id, name, level, values) = line.split("\t")
            Row(id.toInt(), name, level.toInt(), values.split(" ").associate { it.substringBefore("=") to it.substringAfter("=").toInt() })
        }

    fun apply(
        def: NpcCombatDef,
        values: Map<String, Int>,
    ): NpcCombatDef {
        val stats = def.stats.toMutableList()
        STATS.forEachIndexed { i, key -> values[key]?.let { stats[i] = it } }
        val bonuses = def.bonuses.toMutableList()
        BONUSES.forEach { (key, i) ->
            values[key]?.let {
                while (bonuses.size <= i) bonuses += 0
                bonuses[i] = it
            }
        }
        return def.copy(
            lifepoints = values["hitpoints"]?.times(10) ?: def.lifepoints,
            stats = stats,
            bonuses = bonuses,
            attackSpeed = values["speed"] ?: def.attackSpeed,
            respawnDelay = values["respawn"] ?: def.respawnDelay,
            // 0 stab, 1 slash, 2 crush: which of the player's defence bonuses the blow is rolled against
            attackStyleType = values["style"]?.let { style -> StyleType.values().first { it.id == style } } ?: def.attackStyleType,
            aggressiveRadius = values["aggro"] ?: def.aggressiveRadius,
            slayerReq = values["slayerLevel"] ?: def.slayerReq,
            slayerXp = values["slayerXp"]?.toDouble() ?: def.slayerXp,
        )
    }
}
