package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.SimplePolygonArea
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.bracket.Regicide.Flag
import gg.rsmod.plugins.content.quests.foundation.bracket.Regicide.Progress
import gg.rsmod.plugins.content.skills.agility.animateLoc
import java.util.concurrent.ThreadLocalRandom

// QUESTS-VOLLEDIG 10: Regicide outside the conversations: the Well of Voyage, the arrival in Isafdar, the tracks, the camp, the catapult
// and the King's messenger (Darkan regicide package). Animations and graphics: RuneLite gameval names (REGICIDE_*, FIRE_CATAPULT).
object RegicideWorld {
    /** Where Darkan lands the player on either side of the Well of Voyage. */
    val WELL_EAST = Tile(2009, 4710, 1)
    internal val WELL_WEST = Tile(2341, 9620, 0)
    internal val CAVE_INSIDE = Tile(2314, 9624, 0)
    val ISAFDAR_ENTRY = Tile(2312, 3216, 0)
    val CATAPULT_VIEW = Tile(2183, 3183, 0)
    internal val TENT = Tile(2186, 3145, 0)

    val ARRIVAL_AREA = SimplePolygonArea(arrayOf(Tile(2310, 3212), Tile(2314, 3217)))
    val CAMP_AREA = SimplePolygonArea(arrayOf(Tile(2175, 3137), Tile(2200, 3158)))
    val CASTLE_AREA = SimplePolygonArea(arrayOf(Tile(2565, 3285), Tile(2590, 3306)))

    /** Lord Iorwerth's letter, opened by Arianwyn: the 16 lines of the scroll window. */
    const val LETTER = 174
    private val LETTER_TEXT =
        listOf("", "King Lathas,", "", "Your agent did well. The road into this realm now lies", "open for the Dark Lord. You will live to see Camelot fall.", "", "Warmaster Iorwerth")

    private const val WIND_ANIM = 1239
    private const val LOAD_ANIM = 832
    private const val TRIGGER_ANIM = 1240
    private const val CATAPULT_FIRE_ANIM = 1227
    private const val BARREL_FLIGHT = 286
    private const val BARREL_EXPLODING = 287
    private const val IMPACT = 303

    private val mealKey = AttributeKey<Int>()
    private val koftikFoodKey = AttributeKey<Int>()
    val messengerTimer = TimerKey()

    fun forget(player: Player) {
        player.attr.remove(mealKey)
        player.attr.remove(koftikFoodKey)
        scheduleMessenger(player)
    }

    // ---- the Well of Voyage and Isafdar -----------------------------------------------------------------------------------------

    fun climbIntoWell(player: Player, fromEast: Boolean) {
        if (!Regicide.started(player)) {
            player.message("You must speak to King Lathas and start Regicide before entering the well.")
            return
        }
        player.message("You climb into the well.")
        player.moveTo(if (fromEast) WELL_WEST else WELL_EAST) // NOT-QUEST-TRAVEL: the well and the caves of the pass
    }

    fun leaveCave(player: Player) {
        player.moveTo(ISAFDAR_ENTRY) // NOT-QUEST-TRAVEL: the well and the caves of the pass
        arrive(player)
    }

    fun enterCave(player: Player) {
        if (Regicide.started(player)) {
            player.moveTo(CAVE_INSIDE) // NOT-QUEST-TRAVEL: the well and the caves of the pass
        } else {
            player.queue { chatPlayer("I don't think I should go in there. I don't know where I'll end up.") }
        }
    }

    private fun actor(player: Player, id: Int, distance: Int): Npc {
        val near = Landing.pocket(player.world.collision, player.tile, 40).filter { it != player.tile }
        val spot = near.filter { it.getDistance(player.tile) == distance }.randomOrNull() ?: near.firstOrNull() ?: player.tile
        val npc = Npc(player, id, spot, player.world).apply { respawnOverride = false }
        player.world.spawn(npc)
        npc.facePawn(player)
        return npc
    }

    /** A broken off task never reaches its finally block, so every scene also cleans up in its terminateAction. */
    private fun leave(player: Player, npc: Npc) {
        if (npc.isSpawned()) player.world.remove(npc)
    }

    /** The three elves at the cave mouth, once (Darkan playIsafdarArrival). */
    fun arrive(player: Player) {
        if (Regicide.progress(player) != Progress.ENTER_ISAFDAR || !ARRIVAL_AREA.containsTile(player.tile)) return
        player.lockingQueue(lockState = LockState.FULL) {
            if (Regicide.progress(player) != Progress.ENTER_ISAFDAR) return@lockingQueue
            val actors = mutableListOf<Npc>()
            terminateAction = { actors.forEach { leave(player, it) } }
            try {
                val idris = actor(player, Npcs.IDRIS, 2).also { actors += it }
                wait(2)
                chatNpc("Halt, human! What are you doing here?", npc = Npcs.IDRIS, facialExpression = FacialExpression.WORRIED)
                chatNpc("Quiet... what was that?", npc = Npcs.IDRIS, facialExpression = FacialExpression.WORRIED)
                val essyllt = actor(player, Npcs.ESSYLLT, 3).also { actors += it }
                actor(player, Npcs.MORVRAN, 3).also { actors += it }
                essyllt.facePawn(idris)
                essyllt.animate(422)
                wait(1)
                idris.animate(836)
                wait(4)
                player.world.remove(idris)
                chatNpc("Are you the human called ${player.username}?", npc = Npcs.MORVRAN, facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("Yes, that's me.")
                chatNpc("Good, we were expecting you. Speak to Lord Iorwerth; he will help you find that brigand Tyras.", npc = Npcs.ESSYLLT, facialExpression = FacialExpression.HAPPY)
                chatNpc("His camp is in the north-west of the forest.", npc = Npcs.ESSYLLT, facialExpression = FacialExpression.CALM_TALK)
                Regicide.advance(player, Progress.MEET_IORWERTH)
            } finally {
                actors.forEach { leave(player, it) }
            }
        }
    }

    // ---- the tracks and the dense forest ----------------------------------------------------------------------------------------

    fun followTracks(player: Player) {
        when {
            !Regicide.reached(player, Progress.FIND_TRACKS) -> player.message("You are unable to make anything of the markings.")
            Regicide.reached(player, Progress.FOLLOW_TRACKS) -> player.message("The tracks lead through the dense forest. You can follow them now.")
            else -> {
                player.message("You try to follow the footprints, but they lead into impassable woodland.")
                Regicide.advance(player, Progress.REPORT_TRACKS)
            }
        }
    }

    /** The two forests on the way to Tyras's camp stay shut until the tracker explained the tracks; the way back is always open. */
    fun blocksForest(player: Player, forest: Tile): Boolean {
        val inwards =
            when {
                forest.x in 2232..2238 && forest.z == 3148 -> player.tile.x > forest.x
                forest.x == 2187 && forest.z in 3163..3169 -> player.tile.z > forest.z
                else -> return false
            }
        return inwards && !Regicide.reached(player, Progress.FOLLOW_TRACKS)
    }

    fun findCamp(player: Player) {
        if (Regicide.progress(player) == Progress.FIND_CAMP) Regicide.advance(player, Progress.REPORT_CAMP)
    }

    // ---- the catapult -----------------------------------------------------------------------------------------------------------

    fun guardIsEating(player: Player): Boolean = player.world.currentCycle < (player.attr[mealKey] ?: 0)

    /** One minute, as in Darkan. */
    fun startMeal(player: Player) {
        player.attr[mealKey] = player.world.currentCycle + 100
    }

    fun fireCatapult(player: Player, catapult: GameObject) {
        val now = Regicide.progress(player)
        when {
            now == Progress.PREPARE_BOMB -> player.message("You should show the Big book of bangs to the chemist first.")
            Regicide.reached(player, Progress.REPORT_DEATH) -> player.message("You have already destroyed Tyras's tent.")
            now != Progress.DESTROY_TENT -> player.message("You have no reason to use the catapult.")
            !player.inventory.contains(RegicideBomb.BOMB) -> player.message("The barrel bomb needs a fuse of cloth first.")
            !player.inventory.contains(Items.TINDERBOX_590) -> player.message("You need a tinderbox to light the fuse.")
            !guardIsEating(player) ->
                player.queue { chatNpc("Oi! Don't mess with that.", npc = Npcs.TYRAS_GUARD_7120, facialExpression = FacialExpression.WORRIED) }
            else -> player.lockingQueue(lockState = LockState.FULL) { shoot(catapult) }
        }
    }

    private suspend fun QueueTask.shoot(catapult: GameObject) {
        val world = player.world
        terminateAction = { player.resetCamera() }
        try {
            player.faceTile(catapult.tile)
            player.animate(WIND_ANIM)
            wait(4)
            player.animate(LOAD_ANIM)
            wait(2)
            if (!player.inventory.remove(RegicideBomb.BOMB).hasSucceeded()) return
            // From here on the shot counts, whatever interrupts the scene.
            Regicide.advance(player, Progress.REPORT_DEATH)
            player.animate(TRIGGER_ANIM)
            animateLoc(world, catapult, CATAPULT_FIRE_ANIM)
            world.spawn(
                Projectile.Builder().setTiles(start = catapult.tile, target = TENT).setGfx(gfx = BARREL_FLIGHT)
                    .setHeights(startHeight = 45, endHeight = 0).setSlope(angle = 45, steepness = 0).setTimes(delay = 20, lifespan = 140).build(),
            )
            wait(2)
            player.lastKnownRegionBase?.toLocal(TENT)?.let { spot ->
                player.moveCameraTo(100, spot.x + 3, spot.z + 6, 1100, 100)
                player.cameraLookAt(spot.x, spot.z, 450, 100, 100)
            }
            wait(3)
            world.spawn(TileGraphic(TENT, IMPACT, 0))
            world.spawn(TileGraphic(TENT, BARREL_EXPLODING, 0))
            player.message("The barrel bomb hits Tyras's tent, which goes up in a ball of flame.")
            wait(4)
        } finally {
            player.resetCamera()
        }
        chatPlayer("That must be the end of King Tyras. I should tell Lord Iorwerth.")
    }

    // ---- the way back ------------------------------------------------------------------------------------------------------------

    fun showLetter(player: Player) {
        player.openInterface(LETTER, InterfaceDestination.MAIN_SCREEN)
        for (line in 1..16) player.setComponentText(LETTER, line, LETTER_TEXT.getOrElse(line - 1) { "" })
    }

    /** Arianwyn waits for the player on the castle grounds. */
    fun meetArianwyn(player: Player) {
        if (Regicide.progress(player) != Progress.RETURN_TO_LATHAS || !CASTLE_AREA.containsTile(player.tile)) return
        if (Regicide.LETTERS.none { player.inventory.contains(it) }) return
        // No lock: a locked player could not close the letter. Whoever walks away meets Arianwyn again at the castle or at the King.
        player.stopMovement()
        player.queue {
            val elf = actor(player, Npcs.ARIANWYN, 2)
            terminateAction = { leave(player, elf) }
            try {
                wait(1)
                with(RegicideTalk) { arianwyn() }
            } finally {
                leave(player, elf)
            }
        }
    }

    fun readKingsMessage(player: Player) =
        player.queue { messageBox("Squire ${player.username}, the kingdom of Kandarin needs you. The Well of Voyage works again. Come to me to discuss your next task.<br>King Lathas") }

    fun readSealedMessage(player: Player) {
        player.message("You try to open the message, but the seal on the scroll won't break.")
    }

    // ---- the King's messenger ----------------------------------------------------------------------------------------------------

    private fun expectsMessenger(player: Player): Boolean =
        UndergroundPass.isFinished(player) && !Regicide.started(player) && !Regicide.has(player, Flag.KINGS_MESSAGE)

    /** 4 to 30 minutes after Underground Pass (Darkan); it is only an invitation, King Lathas also helps without it. */
    fun scheduleMessenger(player: Player) {
        if (expectsMessenger(player)) player.timers[messengerTimer] = ThreadLocalRandom.current().nextInt(400, 3001)
    }

    fun messengerArrives(player: Player) {
        if (!expectsMessenger(player)) return
        val busy =
            player.isDead() || player.isLocked() || player.timers.has(ACTIVE_COMBAT_TIMER) || player.interfaces.getModal() != -1 ||
                player.inventory.freeSlotCount == 0 || player.tile.getWildernessLevel() > 0
        if (busy) {
            player.timers[messengerTimer] = 50
            return
        }
        val messenger = actor(player, Npcs.KINGS_MESSENGER, 1)
        player.queue {
            terminateAction = { leave(player, messenger) }
            try {
                wait(1)
                if (!expectsMessenger(player)) return@queue
                Regicide.mark(player, Flag.KINGS_MESSAGE)
                FoundationRewards.grant(player, Items.KINGS_MESSAGE, 1)
                player.message("The messenger gives you a scroll.")
                chatNpc("${player.username}? King Lathas sent you this message. Better not keep him waiting.", npc = Npcs.KINGS_MESSENGER, facialExpression = FacialExpression.CALM_TALK)
            } finally {
                leave(player, messenger)
            }
        }
    }

    suspend fun QueueTask.koftikAtWell(npc: Int) {
        chatPlayer("Hello, Koftik.")
        if (player.world.currentCycle >= (player.attr[koftikFoodKey] ?: 0)) {
            player.attr[koftikFoodKey] = player.world.currentCycle + 500
            chatPlayer("Those traps don't get any easier.")
            chatNpc("They don't. Here, eat this, it should help.", npc = npc, facialExpression = FacialExpression.CALM_TALK)
            FoundationRewards.grant(player, Items.BREAD, 2)
            FoundationRewards.grant(player, Items.STEW, 1)
        }
        chatNpc("The mages have repaired the Well of Voyage. Step into it when you're ready.", npc = npc, facialExpression = FacialExpression.HAPPY)
        chatPlayer("Thank you, Koftik.")
    }
}
