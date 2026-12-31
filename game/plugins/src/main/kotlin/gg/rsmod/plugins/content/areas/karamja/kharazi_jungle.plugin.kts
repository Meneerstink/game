package gg.rsmod.plugins.content.areas.karamja

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.plugins.content.skills.agility.Render
import gg.rsmod.plugins.content.skills.agility.obstacle
import gg.rsmod.plugins.content.skills.agility.walkOverTile
import gg.rsmod.plugins.content.skills.woodcutting.AxeType

/*
 * TESTPLAN-3012 (night run 2026-12-31): the dense jungle around the Kharazi Jungle could not be cut, so nobody got in on foot. OSRS Wiki
 * "Jungle Bush" / "Jungle tree (dense Kharazi Jungle)": an axe and a machete, 100 Woodcutting xp for every log, sometimes none and
 * sometimes several before it falls, about 4.2 seconds whatever the axe or level, a full inventory only loses the logs, and the way out
 * for who is stuck. The bush lies cut for a few seconds (Darkan Karamja.java: 8 ticks). Without Legends' Quest: that quest is not here
 * and the donors ask for the machete only.
 */
val MACHETES = listOf(Items.MACHETE, Items.OPAL_MACHETE, Items.JADE_MACHETE, Items.RED_TOPAZ_MACHETE)
val LAST_STEP = AttributeKey<Pair<Int, Int>>()
val CUT_TICKS = 8

/** 4.2 seconds on average with a swing every 4 ticks. */
val FALLS_PER_7_SWINGS = 4

KharaziJungle.DENSE.forEach { id ->
    on_obj_option(obj = id, option = "chop-down") {
        val jungle = player.getInteractingGameObj()
        val def = world.definitions.get(ObjectDef::class.java, jungle.id)
        val step = KharaziJungle.towards(player.tile, jungle.tile, def.width, def.length) ?: wayOut(player, jungle.tile, def.width, def.length)
        val axe =
            AxeType.values().reversed().firstOrNull {
                player.skills.getMaxLevel(Skills.WOODCUTTING) >= it.level && (player.equipment.contains(it.item) || player.inventory.contains(it.item))
            }
        val machete = MACHETES.any { player.inventory.contains(it) || player.equipment.contains(it) }
        if (axe == null || !machete) {
            if (player.tile.z < KharaziJungle.NORTH_EDGE - 1) {
                player.queue { scrabbleOut(this) }
                return@on_obj_option
            }
            player.message(
                if (axe == null) {
                    "You'll need an axe to get through this rough jungle. You don't think it would be a good idea to continue without one you've got the level to use."
                } else {
                    "You need a machete to cut your way through this dense jungle bush."
                },
            )
            return@on_obj_option
        }
        player.queue {
            while (world.isSpawned(jungle)) {
                player.animate(axe.animation, idleOnly = true)
                wait(4)
                if (!world.isSpawned(jungle)) break
                if (world.random(1) == 0) {
                    player.addXp(Skills.WOODCUTTING, 100.0)
                    if (player.inventory.add(Items.LOGS).hasSucceeded()) player.filterableMessage("You get some logs.")
                }
                if (world.random(6) < FALLS_PER_7_SWINGS) break
            }
            player.animate(Anims.RESET)
            if (world.isSpawned(jungle)) {
                val cut = if (jungle.id in KharaziJungle.BUSHES) KharaziJungle.SLASHED_BUSH else def.depleted
                world.spawnTemporaryObject(DynamicObject(jungle, cut), CUT_TICKS, DynamicObject(jungle))
            }
            player.attr[LAST_STEP] = step
            obstacle {
                val far =
                    KharaziJungle.otherSide(player.tile, jungle.tile, def.width, def.length, step, ::standable)
                walkOverTile(player, far, Render.NONE)
            }
        }
    }
}

/** He chops the bush he stands in: on the way he was going, else past whichever side leads on. */
fun wayOut(
    player: Player,
    loc: Tile,
    width: Int,
    length: Int,
): Pair<Int, Int> {
    val steps = listOfNotNull(player.attr[LAST_STEP]) + listOf(0 to -1, -1 to 0, 1 to 0, 0 to 1)
    return steps.firstOrNull { (dx, dz) ->
        val out = KharaziJungle.otherSide(player.tile, loc, width, length, dx to dz, ::standable)
        KharaziJungle.towards(out, loc, width, length) != null
    } ?: steps.first()
}

/** Open ground, or the next dense bush or tree. */
fun standable(tile: Tile): Boolean = !Direction.NESW.all { world.collision.isBlocked(tile, it, projectile = false) } || denseAt(tile)

/** A dense bush or tree that covers [tile]: its own spot, or one of the 2x2 trees from the south-west. */
fun denseAt(tile: Tile): Boolean =
    listOf(0 to 0, -1 to 0, 0 to -1, -1 to -1).any { (dx, dz) ->
        val found = world.getObject(tile.transform(dx, dz), gg.rsmod.game.model.collision.ObjectType.INTERACTABLE) ?: return@any false
        found.id in KharaziJungle.DENSE && (dx == 0 && dz == 0 || found.id == 2890)
    }

suspend fun scrabbleOut(it: QueueTask) {
    val player = it.player
    it.messageBox("It looks like you're lost in the jungle! Would you like to try and scrabble out?")
    if (it.options("Yes, I'll scrabble out of this jungle.", "No, I think I can find my own way out.") != 1) return
    val x = player.tile.x
    val out =
        (0..12).asSequence().flatMap { off -> sequenceOf(x - off, x + off) }.map { Tile(it, KharaziJungle.NORTH_EDGE) }
            .firstOrNull { tile -> !world.collision.isClipped(tile) } ?: return
    player.moveTo(out)
    player.hit(1)
    player.message("You scrabble out of the jungle. You're scratched to pieces by the dense jungle trees, but at least you're alive and out of the jungle.")
}
