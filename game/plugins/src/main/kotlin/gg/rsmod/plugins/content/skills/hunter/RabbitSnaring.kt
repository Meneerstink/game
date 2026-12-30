package gg.rsmod.plugins.content.skills.hunter

import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.ext.*

/**
 * Rabbit snaring at Piscatoris (OSRS Wiki "Rabbit snare" / "White rabbit"): snares stand on the paths between the rabbit holes, "Flush" on
 * a hole with a ferret in the pack drives a rabbit out of it, which runs to another hole; a snare on its way holds it. Level 27, 144
 * experience; bones, raw rabbit and a rabbit foot. The ferret stays with a chance of 81% at level 27 up to 100% at 99.
 */
object RabbitSnaring {
    const val LEVEL = 27
    const val SNARE_SET = Objs.RABBIT_SNARE_19333
    const val SNARE_FULL = Objs.RABBIT_SNARE_19335
    const val RABBIT_NPC = 1530 // "Bright eyes.", no options

    /** Holes further away than this belong to another field. */
    const val FIELD = 24

    val RABBIT = HunterCreature(
        "White rabbit", emptySet(), Items.RABBIT_SNARE, SNARE_FULL, LEVEL, 144.0, 256, 256,
        listOf(Items.BONES to 1..1, Items.RAW_RABBIT to 1..1, Items.RABBIT_FOOT to 1..1),
    )

    /** Chance out of 1 that the ferret comes back. */
    fun ferretStays(level: Int): Double = (0.81 + (level - LEVEL) * (0.19 / (99 - LEVEL))).coerceIn(0.0, 1.0)

    private val busy = HashSet<gg.rsmod.game.model.Tile>()

    private fun holes(world: World, around: GameObject): List<GameObject> {
        val found = ArrayList<GameObject>()
        for (dx in -FIELD..FIELD) for (dz in -FIELD..FIELD) {
            if (dx == 0 && dz == 0) continue
            val tile = around.tile.transform(dx, dz)
            world.getObject(tile, gg.rsmod.game.model.collision.ObjectType.INTERACTABLE)?.takeIf { it.id == Objs.RABBIT_HOLE }?.let { found += it }
        }
        return found
    }

    fun flush(player: Player, hole: GameObject) {
        val world = player.world
        val level = player.skills.getCurrentLevel(Skills.HUNTER)
        if (level < LEVEL) {
            player.filterableMessage("You need a Hunter level of at least $LEVEL to flush out the rabbits.")
            return
        }
        if (!player.inventory.contains(Items.FERRET)) {
            player.filterableMessage("You need a ferret to flush out the rabbits.")
            return
        }
        val from = hole.tile
        if (!busy.add(from)) {
            player.filterableMessage("There is already something moving in this hole.")
            return
        }
        player.animate(5208)
        player.filterableMessage("You send the ferret into the hole.")
        val ferret = player.inventory.remove(Items.FERRET, 1).hasSucceeded()
        world.queue {
            try {
                wait(3)
                if (ferret) {
                    if (world.randomDouble() >= ferretStays(level)) {
                        if (player.isOnline) player.filterableMessage("Your ferret runs off.")
                    } else if (player.isOnline && !player.isDead()) {
                        if (player.inventory.add(Items.FERRET, 1).hasFailed()) world.spawn(gg.rsmod.game.model.entity.GroundItem(Items.FERRET, 1, from, player))
                    }
                }
                val to = holes(world, hole).randomOrNull() ?: return@queue
                val start = from.transform(0, 1).takeIf { world.collision.isClipped(it).not() } ?: player.tile
                val rabbit = Npc(RABBIT_NPC, start, world)
                rabbit.respawns = false
                rabbit.walkRadius = 0
                world.spawn(rabbit)
                rabbit.walkTo(to.tile)
                var ticks = 0
                while (ticks++ < 40 && rabbit.isSpawned()) {
                    if (Hunter.snareRabbit(world, rabbit.tile)) break
                    if (ticks > 2 && (rabbit.tile.isWithinRadius(to.tile, 1) || !rabbit.hasMoveDestination())) break
                    wait(1)
                }
                if (rabbit.isSpawned()) world.remove(rabbit)
            } finally { busy.remove(from) }
        }
    }
}
