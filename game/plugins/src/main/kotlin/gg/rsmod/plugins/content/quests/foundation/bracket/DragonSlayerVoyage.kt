package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.instance.InstancedChunkSet
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.instance.InstancedMapAttribute
import gg.rsmod.game.model.instance.InstancedMapConfiguration
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*

/**
 * The voyage of the Lady Lumbridge to Crandor (owner 27-12: "hebben we die niet in de donors"). Scene, places, camera, screens and effects:
 * Darkan quests/dragonslayer/BoatCutscene. The ship at sea is map square 8278 of our own cache; every player sails in his own copy of it.
 *
 * Until the ship is wrecked nothing is lost: whoever logs out at sea stands on the quay again and Ned still waits for him.
 */
object DragonSlayerVoyage {
    /** South-west corner of map square 8278 (32,86). */
    val SEA = Tile(2048, 5504, 0)

    /** The ship and its water fill the south-west 6 x 6 chunks of the square; around them lies more open sea, up to the edge of the view. */
    private const val SHIP_CHUNKS = 6
    private const val CHUNKS = 16
    private const val MARGIN = 5
    private val OPEN_SEA = Tile(SEA.x + 40, SEA.z + 24, 0)
    private const val DECK = 1

    val PLAYER_AT = 18 to 12
    val NED_AT = 18 to 13
    val JENKINS_AT = 15 to 14

    private const val FADE_IN = 115
    private const val FADE_OUT = 170
    private const val ROUTE_MAP = 299
    private const val ROUTE_TO_CRANDOR = 44
    private const val CLOUDS = 543
    private const val LIGHTNING = 545
    private const val DRAGON_OVERHEAD = 546

    private const val SONG_AT_SEA = 350
    private const val SONG_STORM = 360

    private const val DRAGONFIRE = 1155
    private const val FIRE_LANDS = 1154
    private const val FIRE_BURNS = 453
    private const val WAKE_UP = 4191

    fun chunks(): InstancedChunkSet {
        val builder = InstancedChunkSet.Builder()
        for (x in 0 until CHUNKS) for (z in 0 until CHUNKS) {
            val sx = x - MARGIN
            val sz = z - MARGIN
            if (sx in 0 until SHIP_CHUNKS && sz in 0 until SHIP_CHUNKS) {
                for (h in 0 until Tile.TOTAL_HEIGHT_LEVELS) builder.set(x, z, h, 0, Tile(SEA.x + sx * 8, SEA.z + sz * 8, h))
            } else {
                builder.set(x, z, 0, 0, OPEN_SEA)
            }
        }
        return builder.build()
    }

    private class Scene(val player: Player, val map: InstancedMap) {
        val burning = mutableListOf<Tile>()
        val actors = mutableListOf<Npc>()
        var over = false

        fun at(spot: Pair<Int, Int>) = Tile(map.area.bottomLeftX + MARGIN * 8 + spot.first, map.area.bottomLeftZ + MARGIN * 8 + spot.second, DECK)

        fun actor(id: Int, spot: Pair<Int, Int>): Npc {
            val npc = Npc(player, id, at(spot), player.world).apply { respawnOverride = false }
            player.world.spawn(npc)
            actors += npc
            return npc
        }

        /** Camera places are counted in the scene the client has loaded, not in the map copy (toLocal gives the chunk, not the tile). */
        private fun local(spot: Pair<Int, Int>): Tile? {
            val tile = at(spot)
            return player.lastKnownRegionBase?.toLocal(tile)?.transform(tile.x and 7, tile.z and 7)
        }

        fun cameraAt(x: Int, z: Int, height: Int) = local(x to z)?.let { player.moveCameraTo(100, it.x, it.z, height, 100) }

        fun cameraGlides(x: Int, z: Int, height: Int, speed: Int) = local(x to z)?.let { player.moveCameraTo(0, it.x, it.z, height, speed) }

        fun look(x: Int, z: Int, height: Int) = local(x to z)?.let { player.cameraLookAt(it.x, it.z, height, 100, 100) }

        /** Dragonfire from [from] onto the deck at [to], which burns from then on. */
        fun fire(from: Pair<Int, Int>, to: Pair<Int, Int>) {
            val target = at(to)
            player.world.spawn(
                Projectile.Builder().setTiles(start = at(from), target = target).setGfx(gfx = DRAGONFIRE)
                    .setHeights(startHeight = 99, endHeight = 0).setSlope(angle = 0, steepness = 0).setTimes(delay = 0, lifespan = 30).build(),
            )
            // 'player' inside a world queue is the queue's own (it has none).
            val world = player.world
            world.queue {
                wait(1)
                if (over) return@queue
                world.spawn(TileGraphic(target, FIRE_LANDS, 0))
                burning += target
            }
        }

        fun end() {
            if (over) return
            over = true
            actors.forEach { if (it.isSpawned()) player.world.remove(it) }
            player.resetCamera()
            player.setMinimapState(0)
            player.world.instanceAllocator.release(player.world, map)
        }
    }

    private suspend fun QueueTask.say(npc: Int, vararg lines: String, mood: FacialExpression = FacialExpression.HAPPY) =
        chatNpc(*lines, npc = npc, facialExpression = mood)

    private suspend fun QueueTask.screen(id: Int, ticks: Int) {
        player.openInterface(id, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(ticks)
        player.closeMainInterface()
    }

    /** Sails to Crandor; the caller has already asked the player whether he accepts the Dangerous landing. */
    suspend fun sail(task: QueueTask) {
        val player = task.player
        val world = player.world
        if (!DragonSlayer.nedWaits(player)) return
        val config =
            InstancedMapConfiguration.Builder()
                .setOwner(player.uid)
                .setExitTile(DragonSlayer.SHIP_QUAY)
                .addAttribute(InstancedMapAttribute.DEALLOCATE_ON_LOGOUT, InstancedMapAttribute.OBJECTS_OVERFLOW_INTO_NEIGHBOUR_CHUNK)
                .addAttribute(InstancedMapAttribute.DEALLOCATE_ON_DEATH)
                .build()
        val map = world.instanceAllocator.allocate(world, chunks(), config)
        if (map == null) {
            player.message("The harbour is too busy to set sail. Try again in a moment.")
            return
        }
        val scene = Scene(player, map)
        val before = player.lock
        player.lock = LockState.FULL
        task.terminateAction = {
            scene.end()
            player.closeMainInterface()
            player.lock = LockState.NONE
        }
        task.play(player, scene)
        task.terminateAction = null
        player.lock = before
        task.messageBox("You are knocked unconscious and later awake on an ash-strewn", "beach.")
        task.chatPlayer("The volcano must be the way down to Elvarg's lair.", facialExpression = FacialExpression.THINKING)
    }

    private suspend fun QueueTask.play(
        player: Player,
        scene: Scene,
    ) {
        val world = player.world
        player.openInterface(FADE_IN, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(3)
        player.setMinimapState(2)
        player.moveTo(scene.at(PLAYER_AT)) // NOT-QUEST-TRAVEL: his own copy of the ship at sea
        val ned = scene.actor(Npcs.CAPTAIN_NED, NED_AT)
        val jenkins = scene.actor(Npcs.CABIN_BOY_JENKINS, JENKINS_AT)
        player.playSong(SONG_AT_SEA)
        // The route on the chart, from Port Sarim to Crandor.
        player.openInterface(ROUTE_MAP, InterfaceDestination.MAIN_SCREEN_FULL)
        player.setComponentHidden(ROUTE_MAP, ROUTE_TO_CRANDOR, false)
        wait(7)
        player.facePawn(ned)
        ned.faceTile(scene.at(26 to 13))
        player.shakeCamera(frequency = 8, index = 1, time = 0, center = 5, amplitude = 8)
        scene.cameraAt(28, 14, 600)
        scene.look(21, 13, 0)
        scene.cameraGlides(26, 13, 600, 4)
        player.closeMainInterface()

        say(Npcs.CAPTAIN_NED, "Ah, it's good to feel the salt spray on my face once", "again!")
        scene.cameraGlides(26, 9, 2050, 4)
        say(Npcs.CAPTAIN_NED, "And this is a mighty fine ship. She don't look much but", "she handles like a dream.")
        chatPlayer("How much longer until we reach Crandor?")
        say(Npcs.CAPTAIN_NED, "Not long now! According to the chart, we'd be able to", "see Crandor if it wasn't for the clouds on the horizon.")

        player.playSong(SONG_STORM)
        screen(CLOUDS, 4)
        messageBox("Clouds surround the ship.")
        player.faceTile(scene.at(JENKINS_AT))
        jenkins.walkTo(scene.at(18 to 14))
        say(Npcs.CABIN_BOY_JENKINS, "Looks like there's a storm coming up, cap'n. Soon we", "won't be able to see anything!", mood = FacialExpression.WORRIED)
        scene.cameraAt(23, 21, 1900)
        scene.look(14, 14, 0)
        scene.cameraGlides(18, 21, 1900, 4)
        ned.facePawn(jenkins)
        say(Npcs.CAPTAIN_NED, "Oh, well. The weather had been so good up until now.", mood = FacialExpression.CALM_TALK)

        screen(LIGHTNING, 2)
        chatPlayer("Did you see that?", facialExpression = FacialExpression.SCARED)
        say(Npcs.CAPTAIN_NED, "See what?", mood = FacialExpression.CALM_TALK)
        chatPlayer("I thought I saw something above us.", facialExpression = FacialExpression.SCARED)

        world.queue {
            while (!scene.over) {
                scene.burning.toList().forEach { world.spawn(TileGraphic(it, FIRE_BURNS, 0)) }
                wait(1)
            }
        }
        scene.cameraAt(24, 13, 1150)
        scene.look(18, 13, 0)
        scene.cameraGlides(24, 19, 1150, 4)
        listOf(ned, jenkins).forEach { it.faceTile(scene.at(17 to 12)) }
        player.faceTile(scene.at(17 to 12))
        scene.fire(17 to 9, 17 to 12)
        wait(2)
        say(Npcs.CAPTAIN_NED, "It's the dragon!", mood = FacialExpression.SCARED)
        scene.fire(17 to 9, 16 to 12)
        wait(1)
        scene.fire(17 to 9, 15 to 12)
        wait(1)
        screen(DRAGON_OVERHEAD, 4)
        scene.fire(17 to 9, 13 to 12)

        scene.cameraAt(19, 14, 1200)
        scene.look(17, 14, 700)
        scene.cameraGlides(26, 14, 1200, 6)
        listOf(ned, jenkins).forEach { it.faceTile(scene.at(13 to 14)) }
        scene.fire(13 to 11, 13 to 14)
        wait(1)
        scene.fire(15 to 11, 15 to 14)
        jenkins.animate(JENKINS_PANICS)
        wait(1)
        scene.fire(16 to 17, 16 to 14)
        ned.animate(NED_DUCKS)
        wait(1)
        scene.fire(17 to 17, 17 to 14)
        jenkins.animate(JENKINS_BURNS)
        wait(1)
        scene.fire(18 to 17, 18 to 14)
        wait(1)
        jenkins.animate(JENKINS_FALLS)
        scene.fire(19 to 17, 19 to 14)
        scene.cameraAt(34, 14, 1900)
        scene.look(17, 14, 0)
        scene.cameraGlides(28, 14, 1200, 6)
        wait(2)
        say(Npcs.CAPTAIN_NED, "We're going to sink!", mood = FacialExpression.SCARED)
        player.shakeCamera(frequency = 8, index = 1, time = 5, center = 25, amplitude = 8)
        messageBox("CRASH!")

        player.openInterface(FADE_IN, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(3)
        // NOT-QUEST-TRAVEL: confirmQuestTravel asked before the ship set sail.
        player.moveTo(DragonSlayer.CRANDOR_BEACH)
        DragonSlayer.wrecked(player)
        scene.end()
        player.openInterface(FADE_OUT, InterfaceDestination.MAIN_SCREEN_FULL)
        player.animate(WAKE_UP)
        wait(3)
        player.closeMainInterface()
    }

    private const val JENKINS_PANICS = 2105
    private const val NED_DUCKS = 4280
    private const val JENKINS_BURNS = 6649
    private const val JENKINS_FALLS = 836
}
