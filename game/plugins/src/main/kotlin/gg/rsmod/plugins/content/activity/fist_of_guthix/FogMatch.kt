package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.message.impl.HintArrowMessage
import gg.rsmod.game.message.impl.LocAnimMessage
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.MOVEMENT_RESTRICTION_ATTR
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.giveOrDrop
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.api.ext.setVarcString
import gg.rsmod.plugins.content.activity.duel_arena.DuelRestore
import gg.rsmod.plugins.content.combat.Combat
import kotlin.random.Random

/** One of the two players of a [FogMatch]. */
class FogSide(val player: Player) {
    /** Charges gathered as the hunted (at most [FogMatch.CHARGE_CAP]). */
    var score = 0
    var wasHunted = false
    var house: FogArena.House? = null
    var houseExit = -FogMatch.REENTRY_TICKS
    var houseClock = 0
    var scoringEvents = 0
    var lastRate = 0
    var teleporting = false
    var start: Tile = FogArena.DISPENSERS.first()

    /** Ammunition that would have landed on the floor (item id -> amount): "most of the arrows on the ground will be returned". */
    val ammo = linkedMapOf<Int, Int>()
}

/**
 * One match of two rounds. The world timer calls [tick] every game tick. Values: RuneScape Wiki (ten minutes, 5,000 charges, a pulse every
 * three seconds, a house takes 10% and then hurts, 20 seconds before the next house, 20 charges per portal with a 90% chance of another
 * house, 15% per bandage, 500/150 charges when the other one leaves); stone damage and drain: donor darkanrs `FogMatch.kt`.
 */
class FogMatch(first: Player, second: Player, private val random: Random = Random.Default) {
    enum class Phase { COUNTDOWN, ROUND, BREAK, FINISHED }

    val sides = listOf(FogSide(first), FogSide(second))
    var phase = Phase.COUNTDOWN
        private set
    private var hunted = sides[random.nextInt(2)]
    private var round = 1
    private var ticks = COUNTDOWN_TICKS
    private var clock = 0
    var elapsed = 0
        private set
    private var results: Map<FogSide, FogResult> = emptyMap()

    val players: List<Player> get() = sides.map { it.player }
    val roundActive: Boolean get() = phase == Phase.ROUND

    /** Both players are out: the queue forgets this match. */
    val over: Boolean get() = sides.none { inMatch(it) }

    fun side(player: Player): FogSide = if (player === sides[0].player) sides[0] else sides[1]

    fun other(player: Player): Player = otherSide(side(player)).player

    private fun otherSide(side: FogSide): FogSide = if (side === sides[0]) sides[1] else sides[0]

    fun isHunted(player: Player): Boolean = hunted.player === player

    fun inHouse(player: Player): Boolean = side(player).house != null

    fun keepAmmo(player: Player, item: Int, amount: Int) {
        side(player).ammo.merge(item, amount, Int::plus)
    }

    private fun inMatch(side: FogSide): Boolean = side.player.attr[FistOfGuthix.MATCH] === this

    // ---- flow ----

    fun begin() {
        for (side in sides) {
            val player = side.player
            player.attr[FistOfGuthix.MATCH] = this
            DuelRestore.atStart(player)
            player.message("You have been paired against ${other(player).username}. Your supplies must last both rounds.")
        }
        place()
    }

    fun tick() {
        clock++
        for (side in sides) {
            // Out of the arena some other way (a staff teleport, a jail): that is leaving the match.
            if (inMatch(side) && !side.player.isDead() && !FogArena.inArena(side.player.tile)) forfeit(side.player, moved = true)
        }
        when (phase) {
            Phase.COUNTDOWN -> {
                if (--ticks in 1..3) players.forEach { it.forceChat("$ticks") }
                if (ticks <= 0) startRound()
            }
            Phase.ROUND -> playRound()
            Phase.BREAK -> if (--ticks <= 0) startRound()
            Phase.FINISHED -> if (--ticks <= 0) sendHome()
        }
    }

    private fun place() {
        val hunter = otherSide(hunted)
        val from = FogArena.DISPENSERS.random(random)
        val opposite = FogArena.DISPENSERS.maxByOrNull { it.getDistance(from) }!!
        hunted.start = standAt(hunted.player, from)
        hunter.start = standAt(hunter.player, opposite)
        sides.forEach {
            it.player.moveTo(it.start)
            it.player.attr[MOVEMENT_RESTRICTION_ATTR] = WAIT_MESSAGE
        }
    }

    private fun startRound() {
        phase = Phase.ROUND
        elapsed = 0
        hunted.wasHunted = true
        hunted.scoringEvents = 0
        hunted.lastRate = 0
        for (side in sides) {
            side.player.attr.remove(MOVEMENT_RESTRICTION_ATTR)
            side.player.forceChat("Go!")
            openOverlay(side)
        }
        val hunter = otherSide(hunted)
        hunted.player.message("<col=00ff00>You are the hunted. Take a stone from a dispenser and wield it to gather charge.</col>")
        hunter.player.message("<col=ff0000>You are the hunter. Kill ${hunted.player.username} before they gather $CHARGE_CAP charges.</col>")
        refreshArrows()
    }

    private fun playRound() {
        elapsed++
        val side = hunted
        val player = side.player
        if (elapsed % PULSE_TICKS == 0) pulse(side)
        if (phase != Phase.ROUND) return
        if (side.house != null && ++side.houseClock % HOUSE_DAMAGE_TICKS == 0 && !player.isDead()) player.hit(HOUSE_DAMAGE)
        sides.forEach { if (it.house == null && FogArena.distanceFromCentre(it.player.tile) < CENTRE_DISTANCE) it.player.runEnergy = (it.player.runEnergy + CENTRE_RUN).coerceAtMost(100.0) }
        if (elapsed % TIMER_STEP == 0) sides.forEach { it.player.setVarbit(TIME_VARBIT, elapsed) }
        if (elapsed >= ROUND_TICKS) endRound("Time is up")
    }

    /** Every three seconds the wielded stone draws charges; every sixth time it takes something back. */
    private fun pulse(side: FogSide) {
        val player = side.player
        if (player.isDead() || side.house != null || side.teleporting || !wieldsStone(player)) return
        val rate = FogArena.chargeRate(player.tile)
        side.score = (side.score + rate).coerceAtMost(CHARGE_CAP)
        side.lastRate = rate
        player.graphic(CHARGE_GFX)
        growStone(player, side.score)
        if (++side.scoringEvents % DAMAGE_EVENTS == 0) weaken(player, rate)
        refreshCharges()
        if (side.score >= CHARGE_CAP) endRound("${player.username} has gathered the full $CHARGE_CAP charges")
    }

    private fun weaken(player: Player, rate: Int) {
        for (skill in DRAINED) {
            val level = player.skills.getCurrentLevel(skill)
            val drained = drainedLevel(level, player.skills.getMaxLevel(skill), rate)
            if (drained < level) player.skills.setCurrentLevel(skill, drained)
        }
        player.graphic(DAMAGE_GFX)
        player.hit(if (rate > LOW_RATE) HIGH_STONE_DAMAGE else LOW_STONE_DAMAGE)
    }

    private fun wieldsStone(player: Player): Boolean = player.equipment[EquipmentType.WEAPON.id]?.id in FistOfGuthix.STONES

    /** The stone glows brighter with every thousand charges (five stones in the cache). */
    private fun growStone(player: Player, score: Int) {
        val stone = stoneFor(score)
        if (player.equipment[EquipmentType.WEAPON.id]?.id == stone) return
        player.equipment[EquipmentType.WEAPON.id] = Item(stone)
        player.addBlock(UpdateBlockType.APPEARANCE)
    }

    private fun endRound(reason: String) {
        if (phase != Phase.ROUND) return
        val done = hunted
        for (side in sides) {
            side.player.message("<col=ffff00>$reason. ${done.player.username} finished the round with ${done.score} charges.</col>")
            FistOfGuthix.takeStones(side.player)
            side.house = null
            side.houseExit = clock - REENTRY_TICKS
            side.teleporting = false
        }
        if (round == 2) {
            finish()
            return
        }
        round = 2
        phase = Phase.BREAK
        ticks = BREAK_TICKS
        hunted = otherSide(hunted)
        players.forEach { DuelRestore.betweenRounds(it) }
        place()
        refreshArrows()
    }

    private fun finish() {
        val (a, b) = sides
        val winner = if (a.score == b.score) null else if (a.score > b.score) a else b
        results = sides.associateWith { FogResults.of(it.player, it.score, otherSide(it).score, won = it === winner) }
        FogResults.record(a.player.username, a.score, b.player.username, b.score, winner?.player?.username)
        close()
    }

    /** The fighting is over; after a moment everybody goes back to the lobby. */
    private fun close() {
        phase = Phase.FINISHED
        ticks = FINISH_TICKS
        refreshArrows()
        sides.filter { inMatch(it) }.forEach { DuelRestore.stopFighting(it.player) }
    }

    private fun sendHome() {
        for (side in sides) {
            if (!inMatch(side)) continue
            val player = side.player
            leave(player, move = true)
            results[side]?.let { result ->
                FogResults.apply(player, result)
                if (result.won) celebrate(player)
            }
        }
    }

    private fun celebrate(player: Player) =
        player.queue {
            wait(2)
            player.animate(WINNER_ANIM)
            player.graphic(WINNER_GFX)
        }

    /** Leaving early: the other one wins. [moved] = the player is already somewhere else and stays there. */
    fun forfeit(player: Player, moved: Boolean = false) {
        val quitter = side(player)
        if (!inMatch(quitter)) return
        if (phase == Phase.FINISHED) {
            leave(player, move = !moved)
            results[quitter]?.let { FogResults.apply(player, it) }
            return
        }
        val stayer = otherSide(quitter)
        stayer.score = compensation(stayer.score, stayer.wasHunted, phase == Phase.ROUND && hunted === stayer)
        results = mapOf(stayer to FogResults.of(stayer.player, stayer.score, quitter.score, won = true))
        FogResults.record(quitter.player.username, quitter.score, stayer.player.username, stayer.score, stayer.player.username)
        leave(player, move = !moved)
        FogResults.applyForfeit(player)
        stayer.player.message("<col=ffff00>${player.username} has left the arena. You win by forfeit with ${stayer.score} charges.</col>")
        close()
    }

    private fun leave(player: Player, move: Boolean) {
        val side = side(player)
        side.house = null
        player.attr.remove(FistOfGuthix.MATCH)
        cleanUp(player)
        if (move) player.moveTo(FogArena.LOBBY_RETURN)
        side.ammo.forEach { (item, amount) -> giveOrDrop(player, Item(item, amount)) }
        side.ammo.clear()
        DuelRestore.atEnd(player)
        refreshArrows()
    }

    /** Called after the death of [player] (always a safe one in here). */
    fun died(player: Player) {
        val side = side(player)
        side.house = null
        side.teleporting = false
        if (phase == Phase.ROUND && hunted === side) {
            player.message("You have been killed. Your charge for this round stands at ${side.score}.")
            other(player).message("You have killed ${player.username}!")
            player.moveTo(side.start)
            endRound("${player.username} has been killed")
            return
        }
        // "If the Hunted kills the Hunter, the Hunter respawns in a random location."
        val far = FogArena.DISPENSERS.filter { it.getDistance(hunted.player.tile) >= RESPAWN_DISTANCE }.ifEmpty { FogArena.DISPENSERS }
        player.moveTo(if (phase == Phase.ROUND) standAt(player, far.random(random)) else side.start)
        if (phase == Phase.ROUND) {
            player.message("You have been killed. The hunt goes on.")
            refreshArrows()
        }
    }

    // ---- the arena ----

    fun takeStone(player: Player) {
        val refusal =
            when {
                !roundActive || !isHunted(player) -> "Only the hunted may take a stone from the dispenser."
                wieldsStone(player) || FistOfGuthix.STONES.any { player.inventory.contains(it) } -> "You already have a stone."
                !player.inventory.hasSpace -> "You need a free inventory space to take a stone."
                else -> null
            }
        if (refusal != null) {
            player.message(refusal)
            return
        }
        player.animate(TAKE_ANIM)
        player.inventory.add(stoneFor(side(player).score))
        player.setComponentHidden(GAME_OVERLAY, PICK_UP_LAYER, true)
        player.message("You take a stone from the dispenser. Wield it to begin gathering charge.")
    }

    fun passBarrier(player: Player, barrier: GameObject) {
        val house = FogArena.houseOfBarrier(barrier.tile) ?: return
        val side = side(player)
        val leaving = house.inside(player.tile)
        val refusal =
            when {
                leaving -> null
                !roundActive || !isHunted(player) -> "Only the hunted may enter the houses."
                clock - side.houseExit < REENTRY_TICKS -> "You must wait before entering another house."
                else -> null
            }
        if (refusal != null) {
            player.message(refusal)
            return
        }
        val inner = house.innerSide(barrier.tile)
        val (from, to) = if (leaving) inner to barrier.tile else barrier.tile to inner
        player.lockingQueue(lockState = LockState.DELAY_ACTIONS) {
            player.walkTo(this, from)
            var waited = 0
            while (!player.tile.sameAs(from) && waited++ < WALK_TICKS) wait(1)
            if (!player.tile.sameAs(from)) return@lockingQueue
            players.forEach { it.write(LocAnimMessage(barrier, BARRIER_ANIM)) }
            player.walkTo(this, to, detectCollision = false)
            wait(1)
            if (!roundActive || !inMatch(side) || player.isDead()) return@lockingQueue
            if (leaving) {
                side.house = null
                side.houseExit = clock
                refreshArrows()
            } else {
                enterHouse(side, house)
                player.hit(player.getCurrentLifepoints() * HOUSE_ENTRY_PERCENT / 100)
            }
        }
    }

    /** Nobody sees or hits the hunted in here: the hunter's attack and every arrow in the air stop. */
    private fun enterHouse(side: FogSide, house: FogArena.House) {
        side.house = house
        side.houseClock = 0
        Combat.reset(other(side.player))
        Combat.reset(side.player)
        side.player.clearHits()
        side.player.hiddenFromOthers = true
        refreshArrows()
    }

    fun usePortal(player: Player) {
        val side = side(player)
        val house = side.house ?: return
        if (!roundActive || side.teleporting) return
        if (side.score < PORTAL_COST) {
            player.message("You need at least $PORTAL_COST charges to activate the portal.")
            return
        }
        side.score -= PORTAL_COST
        refreshCharges()
        val target = if (random.nextInt(100) < PORTAL_SUCCESS) FogArena.HOUSES.filter { it !== house }.random(random) else null
        teleport(side, target?.interior()?.random(random) ?: openGround(player), PORTAL_ANIM, PORTAL_GFX, PORTAL_ARRIVE_ANIM, PORTAL_ARRIVE_GFX) {
            if (target != null) {
                enterHouse(side, target)
                player.message("The portal carries you to another house.")
            } else {
                side.house = null
                side.houseExit = clock
                refreshArrows()
                player.message("The portal's energy fizzles and throws you out into the open!")
            }
        }
    }

    fun useOrb(player: Player) {
        val side = side(player)
        val refusal =
            when {
                !roundActive -> "You can only use the tele-orb while a round is under way."
                side.house != null -> "You can't use the tele-orb inside a house."
                side.teleporting -> "You can't do that right now."
                else -> null
            }
        if (refusal != null) {
            player.message(refusal)
            return
        }
        if (!player.inventory.remove(FistOfGuthix.TELE_ORB).hasSucceeded()) return
        teleport(side, FogArena.CENTRE_TILES.random(random), ORB_ANIM, ORB_GFX, ORB_ARRIVE_ANIM, ORB_ARRIVE_GFX) {}
    }

    private fun teleport(side: FogSide, to: Tile, anim: Int, gfx: Int, arriveAnim: Int, arriveGfx: Int, arrived: () -> Unit) {
        val player = side.player
        val started = round
        side.teleporting = true
        player.lockingQueue(lockState = LockState.DELAY_ACTIONS) {
            player.animate(anim)
            player.graphic(gfx)
            wait(TELEPORT_TICKS)
            side.teleporting = false
            if (!roundActive || round != started || !inMatch(side) || player.isDead()) return@lockingQueue
            player.moveTo(to)
            player.animate(arriveAnim)
            player.graphic(arriveGfx)
            arrived()
        }
    }

    /** A free tile beside [dispenser], on the side of the centre when there is one. */
    private fun standAt(player: Player, dispenser: Tile): Tile {
        val around = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).map { (dx, dz) -> dispenser.transform(dx, dz) }
        return around.filter { !player.world.collision.isClipped(it) }.minByOrNull { FogArena.distanceFromCentre(it) } ?: around.first()
    }

    /** Somewhere between the houses, where a failed portal drops you. */
    private fun openGround(player: Player): Tile {
        val centre = FogArena.CENTRE_TILES.first()
        return generateSequence { player.world.findRandomTileAround(centre, radius = OPEN_GROUND_RADIUS) }.take(50)
            .firstOrNull { FogArena.houseAt(it) == null && FogArena.houseOfBarrier(it) == null } ?: centre
    }

    // ---- the overlay (interface 730) ----

    private fun openOverlay(side: FogSide) {
        val player = side.player
        val hunting = side !== hunted
        player.openInterface(GAME_OVERLAY, InterfaceDestination.PVP_OVERLAY)
        player.setVarbit(ROLE_VARBIT, if (hunting) ROLE_HUNTER else ROLE_HUNTED)
        player.setVarbit(TIME_VARBIT, 0)
        player.setVarcString(OPPONENT_VARC, other(player).username)
        player.setComponentHidden(GAME_OVERLAY, HUNTING_LAYER, !hunting)
        player.setComponentHidden(GAME_OVERLAY, HUNTED_LAYER, hunting)
        player.setComponentHidden(GAME_OVERLAY, PICK_UP_LAYER, hunting)
        refreshCharges()
    }

    private fun refreshCharges() = sides.filter { inMatch(it) }.forEach { it.player.setComponentText(GAME_OVERLAY, CHARGE_TEXT, "Charge: ${hunted.score}") }

    /** Each sees an arrow over the other; the hunter loses it while the hunted hides in a house. */
    private fun refreshArrows() {
        for (side in sides) {
            val target = otherSide(side)
            if (!side.player.isOnline) continue
            val shown = roundActive && inMatch(side) && inMatch(target) && target.house == null
            side.player.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_CLEAR))
            if (shown) side.player.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_PLAYER, target = target.player.index))
            if (side.house == null) side.player.hiddenFromOthers = false
        }
    }

    companion object {
        const val ROUND_TICKS = 1000
        const val CHARGE_CAP = 5000
        const val PORTAL_COST = 20
        const val REENTRY_TICKS = 34
        private const val COUNTDOWN_TICKS = 5
        private const val BREAK_TICKS = 5
        private const val FINISH_TICKS = 5
        private const val PULSE_TICKS = 5
        private const val DAMAGE_EVENTS = 6
        private const val LOW_RATE = 15
        private const val LOW_STONE_DAMAGE = 1
        private const val HIGH_STONE_DAMAGE = 2
        private const val HOUSE_DAMAGE = 3
        private const val HOUSE_DAMAGE_TICKS = 8
        private const val HOUSE_ENTRY_PERCENT = 10
        private const val PORTAL_SUCCESS = 90
        private const val TELEPORT_TICKS = 3
        private const val RESPAWN_DISTANCE = 20
        private const val OPEN_GROUND_RADIUS = 14
        private const val CENTRE_DISTANCE = 4.0
        private const val CENTRE_RUN = 1.0
        private const val TIMER_STEP = 5
        private const val STONE_STAGE = 1000
        private const val UNSEEN_COMPENSATION = 500
        private const val MIDTURN_COMPENSATION = 150
        private const val WAIT_MESSAGE = "The round hasn't started yet."
        private val DRAINED = listOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE, Skills.RANGED, Skills.MAGIC)

        private const val GAME_OVERLAY = 730
        private const val CHARGE_TEXT = 17
        private const val HUNTING_LAYER = 19
        private const val HUNTED_LAYER = 20
        /** "Please pick up a stone!"; clientscript 955 brings it back when the hunted holds no stone. */
        private const val PICK_UP_LAYER = 24
        private const val WALK_TICKS = 6
        private const val ROLE_VARBIT = 4540
        private const val TIME_VARBIT = 4564
        private const val OPPONENT_VARC = 217
        private const val ROLE_HUNTER = 2
        private const val ROLE_HUNTED = 3
        private const val HINT_SLOT = 4

        // Sequences and spot animations of this minigame, told apart by their skeletons, lengths and the orb held in 9012.
        private const val TAKE_ANIM = 832
        private const val CHARGE_GFX = 1585
        private const val DAMAGE_GFX = 1584
        private const val BARRIER_ANIM = 9006
        private const val ORB_ANIM = 9012
        private const val ORB_GFX = 1589
        private const val ORB_ARRIVE_ANIM = 9013
        private const val ORB_ARRIVE_GFX = 1590
        private const val PORTAL_ANIM = 9016
        private const val PORTAL_GFX = 1591
        private const val PORTAL_ARRIVE_ANIM = 9018
        private const val PORTAL_ARRIVE_GFX = 1592
        private const val WINNER_ANIM = 8996
        private const val WINNER_GFX = 1586

        fun stoneFor(score: Int): Int = FistOfGuthix.STONES[(score / STONE_STAGE).coerceIn(0, FistOfGuthix.STONES.lastIndex)]

        /** The energy drains the combat skills, more near the centre, never below half. */
        fun drainedLevel(level: Int, maximum: Int, rate: Int): Int {
            val drain = if (rate >= FogArena.CENTRE_RATE) 3 else if (rate > LOW_RATE) 2 else 1
            return maxOf(minOf(level, maximum / 2), level - drain)
        }

        /** What the one who stays gets on top when the other leaves: 500 without a turn as the hunted, 150 during that turn. */
        fun compensation(score: Int, wasHunted: Boolean, isHuntedNow: Boolean): Int =
            when {
                !wasHunted -> maxOf(score, UNSEEN_COMPENSATION)
                isHuntedNow -> score + MIDTURN_COMPENSATION
                else -> score
            }.coerceAtMost(CHARGE_CAP)

        /** Everything the match put on a player, also after a crash (login). */
        fun cleanUp(player: Player) {
            FistOfGuthix.takeSupplies(player)
            player.attr.remove(MOVEMENT_RESTRICTION_ATTR)
            player.hiddenFromOthers = false
            player.setVarbit(ROLE_VARBIT, 0)
            player.setVarbit(TIME_VARBIT, 0)
            if (player.isOnline) player.closeInterface(InterfaceDestination.PVP_OVERLAY)
        }
    }
}
