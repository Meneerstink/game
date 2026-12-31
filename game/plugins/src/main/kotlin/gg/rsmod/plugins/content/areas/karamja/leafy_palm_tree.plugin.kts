package gg.rsmod.plugins.content.areas.karamja

/**
 * TESTPLAN-3012 (night run 2026-12-30): the leafy palm trees of the Kharazi Jungle did nothing. OSRS Wiki "Leafy Palm Tree" / "Palm leaf":
 * Shake always drops one palm leaf beside the tree, with these lines (the "bamboo" is OSRS' own slip), and the same tree gives the next
 * one after about 35 seconds; until then it stands there as the shaken tree (OSRS object 2976, the same number in the 667 cache).
 */
val REGROW_TICKS = 58

on_obj_option(obj = Objs.LEAFY_PALM_TREE, option = "shake") {
    val tree = player.getInteractingGameObj()
    val ground = player.tile
    player.message("You give the bamboo tree a good shake.")
    if (!world.isSpawned(tree)) return@on_obj_option
    player.message("A palm leaf falls to the ground.")
    world.spawn(GroundItem(Items.PALM_LEAF, 1, ground, player))
    val shaken = DynamicObject(tree, Objs.LEAFY_PALM_TREE_2976)
    world.spawn(shaken)
    world.queue {
        wait(REGROW_TICKS)
        if (world.isSpawned(shaken)) world.spawn(DynamicObject(shaken, Objs.LEAFY_PALM_TREE))
    }
}
