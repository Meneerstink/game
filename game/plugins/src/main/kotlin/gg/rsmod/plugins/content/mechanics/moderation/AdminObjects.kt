package gg.rsmod.plugins.content.mechanics.moderation

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.service.log.LoggerService
import gg.rsmod.plugins.content.mechanics.worldedit.WorldEdits

/**
 * ITEMTOOL-2712 (owner 27-12 "ook objecten", 'ja' to a list to click on): the Objects tab of the Item Tool. The client knows every object and
 * its picture from its own cache; here one click puts it in the world through the command `::place`, with its rank check and its undo.
 */
object AdminObjects {
    /** Shapes of an object in the map: 0-3 wall, 4-8 wall decoration, 9-21 on the tile, 22 on the ground. */
    private const val LAST_SHAPE = 22

    /** `hud admin object <id> <quarter turns 0-3> <shape>`: on the tile where he stands. */
    fun place(player: Player, args: List<Int>) {
        val world = player.world
        val id = args.getOrNull(0) ?: return
        val turn = (args.getOrNull(1) ?: 0) and 3
        val shape = args.getOrNull(2) ?: 10
        val def = world.definitions.getNullable(ObjectDef::class.java, id)
        if (def == null || shape !in 0..LAST_SHAPE) {
            AdminItems.tell(player, "That object does not exist.")
            return
        }
        val name = def.name.ifBlank { "Object $id" }
        if (player.tile.x >= WorldEdits.INSTANCE_MIN_X) {
            AdminItems.tell(player, "You can't place objects in your house or another private area.")
            return
        }
        // One object per layer per tile: a second one would silently take the place of the first.
        WorldEdits.occupant(world, player.tile, shape)?.let { there ->
            val what = world.definitions.getNullable(ObjectDef::class.java, there.id)?.name?.ifBlank { null } ?: "another object"
            AdminItems.tell(player, "Here already stands $what: go to another tile or remove it first.")
            return
        }
        val command = arrayOf("$id", "$turn", "$shape")
        if (!player.world.plugins.executeCommand(player, "place", command)) {
            AdminItems.tell(player, "You can't place objects.")
            return
        }
        world.getService(LoggerService::class.java, searchSubclasses = true)?.logCommand(player, "place", *command)
        AdminItems.tell(player, "$name placed where you stand. It stays there for everybody; Undo last change takes it away.")
    }
}
