package gg.rsmod.plugins.content.skills.woodcutting

TreeType.objects.forEach { tree ->
    // The achey trees 29088 / 29089 carry "Chop" as their third option: bound on the first one they could never be cut (26-12).
    val options = world.definitions.getNullable(ObjectDef::class.java, tree)?.options
    val chop = if (options?.firstOrNull().isNullOrBlank()) options?.indexOfFirst { it?.startsWith("chop", ignoreCase = true) == true } ?: -1 else 0
    on_obj_option(obj = tree, option = maxOf(chop, 0) + 1) {
        val obj = player.getInteractingGameObj()
        val treeType = TreeType.values().find { obj.id in it.objectIds } ?: return@on_obj_option
        player.queue {
            Woodcutting.chopDownTree(this, obj, treeType)
        }
    }
}
