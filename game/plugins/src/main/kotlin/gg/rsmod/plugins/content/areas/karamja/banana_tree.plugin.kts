package gg.rsmod.plugins.content.areas.karamja

val bananaTrees = listOf(Objs.BANANA_TREE, Objs.BANANA_TREE_2074, Objs.BANANA_TREE_2075, Objs.BANANA_TREE_2076, Objs
    .BANANA_TREE_2077)

var trees = mutableMapOf<Tile, GameObject>()

val treeUpdateTimer = TimerKey()

/**
   Update each tree every 100 ticks (1 minute)
 */
on_world_init {
    world.timers[treeUpdateTimer] = 100
}

/**
    Each tree that still isn't fully regrown gets one more banana added to it every 100 ticks (1 minute)
 */
on_timer(treeUpdateTimer) {
    val toRemove = mutableListOf<Tile>()
    trees.forEach {
        val oneMoreBanana = DynamicObject(
            id = getOneMore(it.value.id),
            type = it.value.type,
            rot = it.value.rot,
            tile = Tile(x = it.value.tile.x, z = it.value.tile.z),
        )
        world.spawn(oneMoreBanana)
        trees[it.key] = oneMoreBanana

        if (oneMoreBanana.id == Objs.BANANA_TREE || oneMoreBanana.id == Objs.BANANA_TREE_4749) {
            toRemove.add(it.key)
        }
    }

    if (toRemove.isNotEmpty()) {
        toRemove.forEach {
            trees.remove(it)
        }
    }
    world.timers[treeUpdateTimer] = 100
}

// TESTPLAN-3012 (31-12): the trees of Ape Atoll give their five bananas on "Search" (OSRS Wiki "Banana tree (Ape Atoll)", 4749 full - 4754 empty).
val apeAtollTrees = (Objs.BANANA_TREE_4749..Objs.BANANA_TREE_4753).toList()

(bananaTrees.map { it to "Pick" } + apeAtollTrees.map { it to "Search" }).forEach { (treeId, option) ->
    on_obj_option(obj = treeId, option = option) {
        player.lockingQueue(lockState = LockState.FULL) {
            val interactingTree = player.getInteractingGameObj()
            val added = player.inventory.add(Items.BANANA, 1)
            if (added.hasSucceeded()) {
                var tree = trees[interactingTree.tile]
                if (tree == null) {
                    tree = interactingTree
                    trees[interactingTree.tile] = tree
                }

                val oneLessBanana = DynamicObject(
                    id = getOneLess(tree.id),
                    type = tree.type,
                    rot = tree.rot,
                    tile = Tile(x = tree.tile.x, z = tree.tile.z),
                )

                if (getOneLess(tree.id) != tree.id) {
                    world.spawn(oneLessBanana)
                    trees[interactingTree.tile] = oneLessBanana
                }
            }
            else {
                player.message("You don't have enough room in your inventory")
            }
        }
    }
}

listOf(Objs.BANANA_TREE_2078, Objs.BANANA_TREE_4754).forEach { empty ->
    on_obj_option(obj = empty, option = "Search") {
        player.message("There are no bananas left on the tree.")
    }
}

fun getOneLess(id: Int): Int {
    return when(id) {
        Objs.BANANA_TREE -> Objs.BANANA_TREE_2074
        Objs.BANANA_TREE_2074 -> Objs.BANANA_TREE_2075
        Objs.BANANA_TREE_2075 -> Objs.BANANA_TREE_2076
        Objs.BANANA_TREE_2076 -> Objs.BANANA_TREE_2077
        Objs.BANANA_TREE_2077 -> Objs.BANANA_TREE_2078
        in Objs.BANANA_TREE_4749..Objs.BANANA_TREE_4754 -> minOf(id + 1, Objs.BANANA_TREE_4754)
        else -> Objs.BANANA_TREE_2078
    }
}

fun getOneMore(id: Int): Int {
    return when(id) {
        Objs.BANANA_TREE_2074 -> Objs.BANANA_TREE
        Objs.BANANA_TREE_2075 -> Objs.BANANA_TREE_2074
        Objs.BANANA_TREE_2076 -> Objs.BANANA_TREE_2075
        Objs.BANANA_TREE_2077 -> Objs.BANANA_TREE_2076
        Objs.BANANA_TREE_2078 -> Objs.BANANA_TREE_2077
        in Objs.BANANA_TREE_4749..Objs.BANANA_TREE_4754 -> maxOf(id - 1, Objs.BANANA_TREE_4749)
        else -> Objs.BANANA_TREE
    }
}
