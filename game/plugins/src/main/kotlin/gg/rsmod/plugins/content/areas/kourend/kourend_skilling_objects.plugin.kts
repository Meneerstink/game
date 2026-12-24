package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.plugins.content.skills.mining.Mining
import gg.rsmod.plugins.content.skills.mining.RockType
import gg.rsmod.plugins.content.skills.woodcutting.TreeType
import gg.rsmod.plugins.content.skills.woodcutting.Woodcutting

/*
 * Great Kourend (OSRS map import): its trees and ore rocks have new local ids that [TreeType.objectIds] / [RockType.objectIds]
 * (rev-667 ids) do not know, so "Chop down" and "Mine" answered nothing (owner 24-12 'fix alles van de lijst').
 * Same route as skills/mining/osrs_imported_rocks.plugin.kts: give each loc its depleted form (Woodcutting.kt / Mining.kt read
 * ObjectDef.depleted) and run the normal skill with the matching type, so levels, xp, logs/ore and respawn are the existing ones.
 * Stumps are the rev-667 stumps the same tree kinds already use in objs.yml; the empty rocks are the imported OSRS ROCKS1/ROCKS2
 * (data/cfg/toa/ids.tsv loc 11390/11391), which osrs_imported_rocks.plugin.kts already answers with "no ore available".
 */
val TREE_STUMP = 1343
val DEAD_TREE_STUMP = 1347
val OAK_STUMP = 1356
val WILLOW_STUMP = 5554
val MAPLE_STUMP = 7400
val YEW_STUMP = 7402

/** Local tree id -> (tree kind, stump). */
val kourendTrees: Map<Int, Pair<TreeType, Int>> =
    listOf(67289, 67290, 67291).associateWith { TreeType.TREE to TREE_STUMP } +
        listOf(66338, 66339, 67292, 67293, 67294, 67296, 67297, 67332, 67333).associateWith { TreeType.TREE to DEAD_TREE_STUMP } +
        listOf(68113, 70952).associateWith { TreeType.OAK to OAK_STUMP } +
        listOf(68112, 68116, 68117, 68119).associateWith { TreeType.WILLOW to WILLOW_STUMP } +
        listOf(68118).associateWith { TreeType.MAPLE to MAPLE_STUMP } +
        listOf(68114).associateWith { TreeType.YEW to YEW_STUMP }

val OSRS_ROCKS1 = 66311
val OSRS_ROCKS2 = 66312

/** Local rock id -> (rock kind, empty rock). */
val kourendRocks: Map<Int, Pair<RockType, Int>> =
    mapOf(
        68144 to (RockType.IRON to OSRS_ROCKS2),
        68145 to (RockType.COAL to OSRS_ROCKS1),
        68146 to (RockType.COAL to OSRS_ROCKS2),
    )

kourendTrees.forEach { (tree, kind) ->
    val def = world.definitions.getNullable(ObjectDef::class.java, tree) ?: return@forEach
    if (tree in TreeType.objects || 1 in world.plugins.boundObjectOptions(tree)) return@forEach
    if (world.definitions.getNullable(ObjectDef::class.java, kind.second) != null) def.depleted = kind.second
    on_obj_option(obj = tree, option = 1) {
        val obj = player.getInteractingGameObj()
        player.queue { Woodcutting.chopDownTree(this, obj, kind.first) }
    }
}

kourendRocks.forEach { (rock, kind) ->
    val def = world.definitions.getNullable(ObjectDef::class.java, rock) ?: return@forEach
    if (rock in RockType.objects || 1 in world.plugins.boundObjectOptions(rock)) return@forEach
    if (world.definitions.getNullable(ObjectDef::class.java, kind.second) != null) def.depleted = kind.second
    on_obj_option(obj = rock, option = 1) {
        val obj = player.getInteractingGameObj()
        player.queue { Mining.mineRock(this, obj, kind.first) }
    }
}
