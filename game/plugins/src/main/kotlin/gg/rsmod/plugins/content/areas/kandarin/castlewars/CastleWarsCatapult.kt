package gg.rsmod.plugins.content.areas.kandarin.castlewars

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.runClientScript
import gg.rsmod.plugins.api.ext.setComponentText

/**
 * SNELPLAN 31-12 (list 268): the Castle Wars catapults and flares, whose options answered nothing.
 *
 * OSRS Wiki "Catapult (Castle Wars)": one per castle, "can only be operated by their team", rocks are the ammunition, "often, the shot
 * will not go exactly at its intended target", "All players within the 5x5 area of impact will take between 5 and 15 points of damage,
 * regardless of which team they are on". The enemy destroys it with a tinderbox (it burns first; a bucket of water puts it out) or an
 * explosive potion; a toolkit repairs it and "never stops working". RuneScape Wiki 2011 "Flare": marks its tile on the operator's
 * screen, red for Zamorak and blue for Saradomin, not usable inside the castles.
 *
 * The window is this cache's own interface 54: a map of 8 x 8 squares over the 64 x 64 arena, without the squares of the two castles.
 * CUSTOM (no source gives a number): [BURN_TICKS], [FLIGHT_TICKS], [FLARE_TICKS], and the scatter: the rock lands anywhere in the square.
 */
object CastleWarsCatapult {
    const val INTERFACE = 54
    const val AMMO_TEXT = 6
    const val FIRE_BUTTON = 8
    private const val FIRST_SQUARE = 25

    /** [clientscript] 3430 clears every square, 3431 (column, row, colour) colours one. */
    private const val CLEAR_SCRIPT = 3430
    private const val COLOUR_SCRIPT = 3431
    private const val CHOSEN = 0xffff00

    const val BURN_TICKS = 20
    const val FLIGHT_TICKS = 3
    const val FLARE_TICKS = 100
    private const val OPERATE_DISTANCE = 6

    enum class State { WORKING, BURNING, DAMAGED }

    enum class Catapult(val team: CastleWarsTeam, val working: Int, val burning: Int, val damaged: Int) {
        ZAMORAK(CastleWarsTeam.ZAMORAK, Objs.CATAPULT_4381, Objs.CATAPULT_4904, Objs.CATAPULT_4385),
        SARADOMIN(CastleWarsTeam.SARADOMIN, Objs.CATAPULT_4382, Objs.CATAPULT_4905, Objs.CATAPULT_4386),
        ;

        fun objectFor(state: State) =
            when (state) {
                State.WORKING -> working
                State.BURNING -> burning
                State.DAMAGED -> damaged
            }
    }

    /** One square of the map: [column] 1..8 from the west, [row] 1..8 from the north, 8 x 8 tiles. */
    data class Square(val column: Int, val row: Int) {
        val west get() = 2368 + (column - 1) * 8
        val south get() = 3128 - (row - 1) * 8
    }

    /** Button component -> square, in the order of the interface. */
    val SQUARES: Map<Int, Square> =
        (1..8).flatMap { row -> (1..8).map { Square(it, row) } }
            .filterNot { (it.column <= 2 && it.row <= 2) || (it.column >= 7 && it.row >= 7) }
            .withIndex().associate { (index, square) -> FIRST_SQUARE + index * 2 to square }

    private val AIM = AttributeKey<Square>()

    /** Catapults that are not in working order, with the object that stands there. */
    private val changed = mutableMapOf<Catapult, Pair<State, FlagStand>>()
    private val flares = mutableMapOf<CastleWarsTeam, MutableList<Square>>()

    fun state(catapult: Catapult): State = changed[catapult]?.first ?: State.WORKING

    fun isDestroyed(team: CastleWarsTeam) = Catapult.values().any { it.team == team && state(it) == State.DAMAGED }

    /** The square of [tile], or null inside a castle or outside the arena. */
    fun squareAt(tile: Tile): Square? = SQUARES.values.firstOrNull { tile.x in it.west until it.west + 8 && tile.z in it.south until it.south + 8 }

    private fun plays(player: Player) = player.attr[CW_PLAYING] == true

    fun operate(player: Player, catapult: Catapult) {
        when {
            !plays(player) -> return
            player.attr[CW_TEAM] != catapult.team -> player.message("You can't use the other team's catapult.")
            else -> {
                player.attr.remove(AIM)
                player.openInterface(INTERFACE, InterfaceDestination.MAIN_SCREEN)
                refresh(player)
            }
        }
    }

    private fun refresh(player: Player) {
        val team = player.attr[CW_TEAM] ?: return
        player.setComponentText(INTERFACE, AMMO_TEXT, "Ammo: ${player.inventory.getItemCount(Items.ROCK_4043)}")
        player.runClientScript(CLEAR_SCRIPT)
        val flareColour = if (team == CastleWarsTeam.ZAMORAK) 0xff0000 else 0x0000ff
        flares[team].orEmpty().forEach { player.runClientScript(COLOUR_SCRIPT, it.column, it.row, flareColour) }
        player.attr[AIM]?.let { player.runClientScript(COLOUR_SCRIPT, it.column, it.row, CHOSEN) }
    }

    fun aim(player: Player, component: Int) {
        player.attr[AIM] = SQUARES[component] ?: return
        refresh(player)
    }

    /** Fires one rock at the chosen square; false when nothing was fired. */
    fun fire(player: Player, catapultTile: (Catapult) -> Tile = ::tileOf): Boolean {
        val catapult = Catapult.values().firstOrNull { it.team == player.attr[CW_TEAM] } ?: return false
        if (!plays(player) || !player.tile.isWithinRadius(catapultTile(catapult), OPERATE_DISTANCE)) return false
        if (state(catapult) != State.WORKING) {
            player.message("The catapult is damaged.")
            return false
        }
        val square = player.attr[AIM]
        if (square == null) {
            player.message("Select where you want to fire first.")
            return false
        }
        if (!player.inventory.remove(Items.ROCK_4043, 1).hasSucceeded()) {
            player.message("You need a rock to fire the catapult.")
            return false
        }
        player.playSound(Sfx.CASTLEWARS_CATAPULT_FIRE)
        refresh(player)
        val world = player.world
        val impact = Tile(square.west + world.random(0..7), square.south + world.random(0..7))
        world.queue {
            wait(FLIGHT_TICKS)
            land(world, impact)
        }
        return true
    }

    fun tileOf(catapult: Catapult) = if (catapult == Catapult.ZAMORAK) Tile(2384, 3117) else Tile(2413, 3088)

    /** 5 to 15 damage (50 to 150 life points) for everybody of both teams within the 5 x 5 tiles around [impact]. */
    fun land(world: World, impact: Tile) {
        if (!CastleWarsRound.matchRunning) return
        CastleWarsRound.playing.values.flatten()
            .filter { it.tile.height == impact.height && it.tile.isWithinRadius(impact, 2) }
            .forEach { it.hit(world.random(5..15) * 10) }
    }

    private fun change(world: World, catapult: Catapult, from: GameObject, state: State) {
        val now = DynamicObject(catapult.objectFor(state), from.type, from.rot, from.tile)
        world.spawn(now)
        if (state == State.WORKING) changed.remove(catapult) else changed[catapult] = state to FlagStand(world, now)
        CastleWarsHandler.refreshAllPlaying()
    }

    private fun mayDestroy(player: Player, catapult: Catapult): Boolean {
        if (!plays(player)) return false
        if (player.attr[CW_TEAM] == catapult.team) {
            player.message("That's your own team's catapult.")
            return false
        }
        return state(catapult) == State.WORKING
    }

    fun setAlight(player: Player, catapult: Catapult, obj: GameObject): Boolean {
        if (!mayDestroy(player, catapult)) return false
        val world = player.world
        change(world, catapult, obj, State.BURNING)
        player.playSound(Sfx.CASTLEWARS_ONFIRE)
        val fire = changed[catapult]
        world.queue {
            wait(BURN_TICKS)
            // Put out, or a new game, in the meantime: this fire is over.
            if (changed[catapult] === fire && fire != null) change(world, catapult, fire.second.obj, State.DAMAGED)
        }
        return true
    }

    fun blowUp(player: Player, catapult: Catapult, obj: GameObject): Boolean {
        if (!mayDestroy(player, catapult) || !player.inventory.remove(Items.EXPLOSIVE_POTION, 1).hasSucceeded()) return false
        change(player.world, catapult, obj, State.DAMAGED)
        player.playSound(Sfx.CASTLEWARS_CATAPULT_DESTROYED)
        return true
    }

    fun putOut(player: Player, catapult: Catapult, obj: GameObject): Boolean {
        if (!plays(player) || state(catapult) != State.BURNING || !player.inventory.remove(Items.BUCKET_OF_WATER, 1).hasSucceeded()) return false
        player.inventory.add(Items.BUCKET, 1)
        change(player.world, catapult, obj, State.WORKING)
        player.playSound(Sfx.CASTLEWARS_PUTOUT)
        return true
    }

    fun repair(player: Player, catapult: Catapult, obj: GameObject): Boolean {
        if (!plays(player) || state(catapult) != State.DAMAGED) return false
        if (!player.inventory.contains(Items.TOOLKIT_4051)) {
            player.message("You need a toolkit to repair the catapult.")
            return false
        }
        change(player.world, catapult, obj, State.WORKING)
        player.playSound(Sfx.CASTLEWARS_CATAPULT_REPAIRED)
        return true
    }

    fun ignite(player: Player, slot: Int): Boolean {
        val team = player.attr[CW_TEAM]
        if (team == null || !plays(player)) {
            player.message("You can only use a flare during a game of Castle Wars.")
            return false
        }
        val square = squareAt(player.tile)
        if (square == null) {
            player.message("You can't use a flare inside a castle.")
            return false
        }
        if (player.inventory[slot]?.id != Items.FLARE || !player.inventory.remove(Items.FLARE, 1, beginSlot = slot).hasSucceeded()) return false
        val mine = flares.getOrPut(team) { mutableListOf() }
        mine += square
        player.world.queue {
            wait(FLARE_TICKS)
            mine.remove(square)
        }
        return true
    }

    /** A new game starts with both catapults whole and no flares. */
    fun reset() {
        changed.toMap().forEach { (catapult, now) -> change(now.second.world, catapult, now.second.obj, State.WORKING) }
        flares.clear()
    }
}
