package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.message.impl.LocAnimMessage
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.entity.AreaSound
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.Graphic
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.createProjectile
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.inter.emotes.Emote

/**
 * SPELER-20261231-20 (owner 'poh chest als je em bouwd kan niet openen zegt is empty maar kan ook geen gp erin') and 'construction volledig
 * afmaken': the games room. The prize chest was always empty and every game answered "There is nobody here to play with."
 *
 * After the donor TSPS-241 `Prizes` / `AttackStone` / `ElementalBalance` / `RangingGames` / `Jester` / `TreasureHunt` /
 * `Hangman.Construction.js` (OSRS Wiki and rsprox captures; the npc forms, sequences and graphics are the 2011 cache's own). Nobody else
 * comes into a house here, so the owner plays alone: the ten shots, the word, the ten copies and the stone all work with one player.
 */
object PohGames {
    // Sounds by their official names (osrs-dumps synth.sym).
    private const val PING = 933
    private const val CHEST_OPEN = 52
    private const val POH_FAIRY_APPEAR = 946
    private const val POH_HIT_CLAY = 948
    private const val POH_HIT_LIMESTONE = 949
    private const val POH_HIT_MARBLE = 950
    private const val POH_DART_MISS = 944
    private const val POH_DART_LAND = 943
    private const val POH_HOOP_MISSES = 951
    private const val POH_JESTER_APPEAR = 952
    private const val POH_SETUP_STONE = 971
    private const val POH_SPHERE_BALANCED = 973
    private const val POH_SPHERE_POWERDOWN = 974
    private const val POH_SPHERE_POWERUP = 975
    private const val POH_STICK_ON_HOOP = 976
    private const val POH_STONE_SHATTER = 977
    private const val POH_WRONG = 990

    private enum class Game(val winner: String) {
        DARTS("the winner of the darts game"),
        HOOP("the winner of the stick-and-hoop game"),
        ARCHERY("the winner of the archery game"),
        HANGMAN("the winner of the hangman game"),
        MIME("the winner of the mime game"),
        BALANCE("whoever balances the elemental balance"),
        STONE("whoever destroys the attack stone"),
        TREASURE("whoever finds the treasure fairy"),
    }

    private class State(val map: InstancedMap) {
        var prizeOn: Game? = null
        var stone: Stone? = null
        var balance: Balance? = null
        var show: Show? = null
        var hunt: Hunt? = null
        var hangman: Hangman? = null
        val shots = HashMap<Game, Shots>()
    }

    private class Stone(val npc: Npc, val piece: GameObject, val kind: StoneKind) {
        val dealt = IntArray(3)
    }

    private class Balance(val npc: Npc, val piece: GameObject, val kind: BalanceKind, var fire: Int, var earth: Int)

    private class Show(val piece: GameObject) {
        var open: GameObject? = null
        var npc: Npc? = null
        var emote: Emote? = null
        var copied = 0
    }

    private class Hunt(val tile: Tile) {
        var last = -1
    }

    private class Hangman(val npc: Npc, val piece: GameObject, val word: String) {
        val found = HashSet<Char>()
        var wrong = 0
        var picked: MutableList<Char>? = null
    }

    private class Shots {
        var shots = 0
        var score = 0
        var busyUntil = 0
    }

    private val STATE = AttributeKey<State>()

    private fun state(player: Player): State? {
        val map = player.world.instanceAllocator.getMap(player.tile) ?: return null
        if (!PlayerHouse.ownsHouseAt(player)) return null
        player.attr[STATE]?.let { if (it.map === map) return it }
        return State(map).also { player.attr[STATE] = it }
    }

    fun handles(id: Int): Boolean = id in PRIZE_CHESTS || id in STONES || id in BALANCES || id in RANGING || id == JESTER || id == JESTER_OPEN || id == HUNT || id == HANGMAN

    fun handle(
        player: Player,
        obj: GameObject,
    ): Boolean {
        val id = obj.id
        val state = state(player) ?: return false
        when {
            id in PRIZE_CHESTS -> openPrize(player, state, obj)
            id in STONES -> if (ready(player, "You cannot set up an attack stone while in building mode.")) {
                if (state.stone != null) player.message("The stone is already set up.") else offer(player, state, Game.STONE) { setUpStone(player, state, obj) }
            }
            id in BALANCES -> if (ready(player, "You cannot set up an elemental balance while in building mode.") && state.balance == null) {
                offer(player, state, Game.BALANCE) { startBalance(player, state, obj) }
            }
            id in RANGING -> if (ready(player, "You can't play games in building mode.")) shoot(player, state, obj)
            id == JESTER -> if (ready(player, "You cannot summon the jester while in building mode.") && state.show == null) {
                offer(player, state, Game.MIME) { summonJester(player, state, obj) }
            }
            id == JESTER_OPEN -> player.message("The jester is already out of his box.")
            id == HUNT -> if (ready(player, "You cannot summon the fairy while in building mode.")) {
                if (state.hunt != null) giveStone(player) else offer(player, state, Game.TREASURE) { hideFairy(player, state, obj) }
            }
            id == HANGMAN -> if (ready(player, "You cannot start a game while in building mode.")) {
                if (state.hangman != null) player.message("A game of hangman is already being played.") else offer(player, state, Game.HANGMAN) { startHangman(player, state, obj) }
            }
            else -> return false
        }
        return true
    }

    private fun ready(
        player: Player,
        refusal: String,
    ): Boolean {
        if (!PlayerHouse.isBuildMode(player)) return true
        player.message(refusal)
        return false
    }

    // ---- shared ----

    private fun current(
        player: Player,
        state: State,
    ) = player.isOnline && player.attr[STATE] === state && state(player) === state && !PlayerHouse.isBuildMode(player)

    private fun after(
        player: Player,
        state: State,
        ticks: Int,
        action: () -> Unit,
    ) {
        player.world.queue {
            wait(ticks)
            if (current(player, state)) action()
        }
    }

    private fun stand(
        player: Player,
        id: Int,
        piece: GameObject,
        tile: Tile = piece.tile,
    ): Npc {
        val npc = Npc(id, tile, player.world)
        npc.walkRadius = 0
        npc.respawnOverride = false
        npc.setSpawnFacing(PohDummies.facing(piece.rot))
        return npc
    }

    private fun hide(
        player: Player,
        piece: GameObject,
    ) = player.world.remove(piece)

    private fun show(
        player: Player,
        piece: GameObject,
    ) = player.world.spawn(DynamicObject(piece.id, piece.type, piece.rot, piece.tile))

    private fun gone(
        player: Player,
        npc: Npc?,
    ) {
        if (npc != null && npc.isSpawned()) player.world.remove(npc)
    }

    private fun sound(
        player: Player,
        tile: Tile,
        id: Int,
    ) = player.world.spawn(AreaSound(tile, id, 5, 1))

    private fun amount(coins: Int) = "%,d".format(java.util.Locale.US, coins)

    // ---- the prize chest ----

    /** Prize chest -> how many coins it holds (OSRS Wiki). */
    val PRIZE_CHESTS: Map<Int, Int> = mapOf(13385 to 20_000, 13387 to 50_000, 13389 to 100_000)
    private const val PRIZE_KEY = 7678
    private const val CHEST_ANIM = 8778
    private val PRIZE_ATTR = AttributeKey<Int>(persistenceKey = "poh_prize")

    private fun prize(player: Player) = player.attr[PRIZE_ATTR] ?: 0

    /** The prize of a chest that is taken down, for the owner to get back. */
    fun emptyPrize(player: Player): Int = prize(player).also { player.attr[PRIZE_ATTR] = 0 }

    fun fillPrize(
        player: Player,
        chest: Int,
    ) {
        val limit = PRIZE_CHESTS[chest] ?: return
        if (!PlayerHouse.ownsHouseAt(player)) {
            player.message("Only the owner of the house can put a prize in the chest.")
            return
        }
        val room = limit - prize(player)
        if (room <= 0) {
            player.message("The chest can't hold a prize of more than ${amount(limit)} coins.")
            return
        }
        val coins = minOf(room, player.inventory.getItemCount(Items.COINS_995))
        if (coins <= 0 || !player.inventory.remove(Items.COINS_995, coins).hasSucceeded()) return
        player.attr[PRIZE_ATTR] = prize(player) + coins
        player.message("You put ${amount(coins)} coins into the prize chest.")
    }

    private fun openPrize(
        player: Player,
        state: State,
        chest: GameObject,
    ) {
        val coins = prize(player)
        val owner = PlayerHouse.isBuildMode(player)
        val keyed = !owner && player.inventory.contains(PRIZE_KEY)
        if (!owner && !keyed) {
            val status = state.prizeOn?.let { "The prize will be awarded to ${it.winner}." } ?: "No game is currently being played for the prize."
            player.queue { messageBox("You must have a prize key or be in building mode to take the prize. Prize amount: <col=ff0000>${amount(coins)}</col>. $status") }
            return
        }
        if (coins <= 0) {
            player.queue { messageBox("The chest is empty. Use coins on it to put a prize inside.") }
            return
        }
        // The whole prize or none; the key goes first, so a last key frees its slot for the coins.
        if (keyed && !player.inventory.remove(PRIZE_KEY, 1).hasSucceeded()) return
        if (!player.inventory.add(Items.COINS_995, coins, assureFullInsertion = true).hasSucceeded()) {
            if (keyed) player.inventory.add(PRIZE_KEY, 1)
            player.message("You don't have enough inventory space.")
            return
        }
        player.attr[PRIZE_ATTR] = 0
        state.prizeOn = null
        player.animate(CHEST_ANIM)
        sound(player, chest.tile, CHEST_OPEN)
        player.message("You take the prize: ${amount(coins)} coins.")
    }

    private fun offer(
        player: Player,
        state: State,
        game: Game,
        start: () -> Unit,
    ) {
        val chest = PohRooms.furniture(player).values.any { v -> PohFurniture.DECOS[PohRooms.decoKey(v)]?.objs?.any { it in PRIZE_CHESTS } == true }
        if (prize(player) <= 0 || state.prizeOn != null || !chest) return start()
        player.queue {
            val yes = options("Yes", "No", title = "Offer the prize for this game?") == 1
            if (!current(player, state)) return@queue
            if (yes && state.prizeOn == null && prize(player) > 0) state.prizeOn = game
            start()
        }
    }

    private fun award(
        player: Player,
        state: State,
        game: Game,
    ) {
        if (state.prizeOn != game) return
        state.prizeOn = null
        player.playSound(PING)
        if (player.inventory.add(PRIZE_KEY, 1).hasSucceeded()) {
            player.message("A little key appears in your pack!")
        } else {
            player.world.spawn(gg.rsmod.game.model.entity.GroundItem(PRIZE_KEY, 1, player.tile, player))
            player.message("A little key falls to the floor!")
        }
    }

    private fun withdraw(
        state: State,
        game: Game,
    ) {
        if (state.prizeOn == game) state.prizeOn = null
    }

    // ---- attack stones ----

    /** [whole] is the uncracked form; its 64 crack forms follow it (crush, stab, slash: 0-3 each) and the broken one precedes it. */
    enum class StoneKind(val loc: Int, val whole: Int, val hitpoints: Int, val hitSound: Int) {
        CLAY(13392, 4097, 40, POH_HIT_CLAY),
        LIMESTONE(13393, 3957, 80, POH_HIT_LIMESTONE),
        MARBLE(13394, 4162, 120, POH_HIT_MARBLE),
    }

    private val STONES = StoneKind.values().associateBy { it.loc }
    val STONE_FORMS: List<Int> = StoneKind.values().flatMap { k -> (k.whole until k.whole + 64) }
    private val STONE_ATTR = AttributeKey<Boolean>()

    /** OSRS Wiki "Attack stone": "2.5% of the damage dealt" as experience; the usual is four a hitpoint. */
    const val STONE_XP = 0.025 / 4

    fun isStone(npc: Npc): Boolean = npc.attr[STONE_ATTR] == true

    private fun setUpStone(
        player: Player,
        state: State,
        piece: GameObject,
    ) {
        if (state.stone != null) return
        val kind = STONES.getValue(piece.id)
        val npc = stand(player, kind.whole, piece)
        val stone = Stone(npc, piece, kind)
        state.stone = stone
        hide(player, piece)
        npc.static = true
        player.world.spawn(npc)
        // It never hits back (as the combat dummy, PlayerHouse.spawnDummy).
        npc.lock = LockState.FULL
        npc.attr[STONE_ATTR] = true
        npc.attr[Combat.PLAYER_ATTACKABLE_ATTR] = true
        npc.hitModifier = { hit -> stoneHit(player, stone, hit.hitmarks.sumOf { it.damage }) }
        sound(player, piece.tile, POH_SETUP_STONE)
        player.message("You activate the stone.")
    }

    private fun stoneHit(
        player: Player,
        stone: Stone,
        damage: Int,
    ) {
        if (damage <= 0) return
        val world = player.world
        if (stone.npc.getCurrentLifepoints() - damage <= 0) {
            stone.npc.setTransmogId(stone.kind.whole - 1)
            return
        }
        sound(player, stone.npc.tile, stone.kind.hitSound)
        val part =
            when (runCatching { gg.rsmod.plugins.content.combat.CombatConfigs.getCombatStyle(player) }.getOrNull()) {
                StyleType.CRUSH -> 0
                StyleType.SLASH -> 2
                else -> 1
            }
        stone.dealt[part] += damage
        stone.npc.setTransmogId(stone.kind.whole + crack(stone.dealt, stone.npc.getMaximumLifepoints()))
        if (world.random(9) == 0) {
            player.hit(damage = world.random(1..2) * 10)
            player.message("Fragments of stone hit you in the face!")
        }
    }

    /** Which of the 64 crack forms: a base-4 number of the quarters of [max] dealt with crush, stab and slash. */
    internal fun crack(
        dealt: IntArray,
        max: Int,
    ): Int = dealt.fold(0) { form, damage -> form * 4 + (4 * damage / max).coerceIn(0, 3) }

    fun stoneBroke(
        player: Player,
        npc: Npc,
    ) {
        val state = player.attr[STATE] ?: return
        val stone = state.stone?.takeIf { it.npc === npc } ?: return
        state.stone = null
        sound(player, npc.tile, POH_STONE_SHATTER)
        player.message("You shatter the stone!")
        award(player, state, Game.STONE)
        after(player, state, 4) { show(player, stone.piece) }
    }

    // ---- elemental balance ----

    /** [white] is the balanced form; six red, blue, green and cyan shades follow it. */
    enum class BalanceKind(val loc: Int, val white: Int, val start: Int) {
        LESSER(13395, 4021, 3),
        MEDIUM(13396, 4046, 5),
        GREATER(13397, 4071, 6),
    }

    private val BALANCES = BalanceKind.values().associateBy { it.loc }
    val BALANCE_FORMS: List<Int> = BalanceKind.values().flatMap { (it.white..it.white + 24) }
    private const val MAX_SHADE = 6

    /** Fire is red, water blue, earth green and air cyan; the stronger pair is shown. */
    internal fun shade(
        fire: Int,
        earth: Int,
    ): Int =
        when {
            fire == 0 && earth == 0 -> 0
            Math.abs(fire) >= Math.abs(earth) -> (if (fire > 0) 0 else 6) + Math.abs(fire)
            else -> (if (earth > 0) 12 else 18) + Math.abs(earth)
        }

    private fun startBalance(
        player: Player,
        state: State,
        piece: GameObject,
    ) {
        if (state.balance != null) return
        val kind = BALANCES.getValue(piece.id)
        val world = player.world
        var fire = world.random(-kind.start..kind.start)
        val earth = world.random(-kind.start..kind.start)
        if (fire == 0 && earth == 0) fire = kind.start
        val npc = stand(player, kind.white, piece)
        npc.setTransmogId(kind.white + shade(fire, earth))
        hide(player, piece)
        npc.static = true
        world.spawn(npc)
        npc.lock = LockState.FULL
        npc.attr[Combat.PLAYER_ATTACKABLE_ATTR] = true
        // Weapons do nothing to it; only [cast] moves it.
        npc.hitModifier = { hit -> hit.hitmarks.forEach { it.damage = 0 } }
        state.balance = Balance(npc, piece, kind, fire, earth)
        sound(player, piece.tile, POH_SPHERE_POWERUP)
        player.message("Cast fire against water and earth against air until the balance is white.")
    }

    /** A spell on the balance ([gg.rsmod.plugins.content.combat.strategy.MagicCombatStrategy]) shifts it instead of hitting it; true when it was one. */
    fun cast(
        player: Player,
        npc: Npc,
        spell: CombatSpell,
        delay: Int,
    ): Boolean {
        val state = player.attr[STATE] ?: return false
        val balance = state.balance?.takeIf { it.npc === npc } ?: return false
        val parts = spell.name.split("_")
        val strength = STRENGTH.indexOf(parts.getOrNull(1)) + 1
        if (parts.size != 2 || parts[0] !in ELEMENTS || strength == 0) {
            player.message("Only elemental strike, bolt, blast, wave and surge spells affect the balance.")
            return true
        }
        after(player, state, delay) {
            if (state.balance !== balance) return@after
            spell.impactGfx?.let { npc.graphic(it) }
            when (parts[0]) {
                "FIRE" -> balance.fire = (balance.fire + strength).coerceAtMost(MAX_SHADE)
                "WATER" -> balance.fire = (balance.fire - strength).coerceAtLeast(-MAX_SHADE)
                "EARTH" -> balance.earth = (balance.earth + strength).coerceAtMost(MAX_SHADE)
                else -> balance.earth = (balance.earth - strength).coerceAtLeast(-MAX_SHADE)
            }
            npc.setTransmogId(balance.kind.white + shade(balance.fire, balance.earth))
            if (balance.fire != 0 || balance.earth != 0) return@after
            sound(player, npc.tile, POH_SPHERE_BALANCED)
            player.message("You have balanced the elements!")
            award(player, state, Game.BALANCE)
            after(player, state, 3) { endBalance(player, state, balance) }
        }
        return true
    }

    private val ELEMENTS = setOf("FIRE", "WATER", "EARTH", "WIND")
    private val STRENGTH = listOf("STRIKE", "BOLT", "BLAST", "WAVE", "SURGE")

    private fun endBalance(
        player: Player,
        state: State,
        balance: Balance,
    ) {
        if (state.balance !== balance) return
        state.balance = null
        withdraw(state, Game.BALANCE)
        sound(player, balance.npc.tile, POH_SPHERE_POWERDOWN)
        gone(player, balance.npc)
        show(player, balance.piece)
    }

    // ---- hoop and stick, darts, archery ----

    private class Range(val game: Game, val anims: List<Int>, val gfx: Int, val land: Int, val miss: Int)

    private const val HOOP = 13398
    private const val DARTS = 13400
    private const val TARGET = 13402
    private val RANGING: Map<Int, Range> =
        mapOf(
            HOOP to Range(Game.HOOP, listOf(3602, 3603), 612, POH_STICK_ON_HOOP, POH_HOOP_MISSES),
            DARTS to Range(Game.DARTS, listOf(5061), 613, POH_DART_LAND, POH_DART_MISS),
            TARGET to Range(Game.ARCHERY, listOf(426), 614, POH_DART_LAND, POH_DART_MISS),
        )
    private const val SHOTS = 10
    private const val SHOT_TICKS = 3
    private const val SCORE_SCREEN = 401
    private const val PLAYER_TEXT = 6
    private const val SHOTS_TEXT = 10
    private const val SCORE_TEXT = 14
    private const val WINNER_TEXT = 18

    private fun shoot(
        player: Player,
        state: State,
        obj: GameObject,
    ) {
        val range = RANGING.getValue(obj.id)
        val running = state.shots[range.game]
        val now = player.world.currentCycle
        if (running != null && now < running.busyUntil) return
        if (!armed(player, range.game)) return
        if (running == null) {
            offer(player, state, range.game) {
                if (state.shots[range.game] == null && armed(player, range.game)) {
                    state.shots[range.game] = Shots()
                    fire(player, state, obj, range)
                }
            }
        } else {
            fire(player, state, obj, range)
        }
    }

    private fun armed(
        player: Player,
        game: Game,
    ): Boolean {
        fun name(slot: EquipmentType) = player.getEquipment(slot)?.getName(player.world.definitions)?.lowercase().orEmpty()
        return when (game) {
            Game.DARTS -> {
                val ok = Regex("dart|knife|thrownaxe|throwing axe|javelin").containsMatchIn(name(EquipmentType.WEAPON))
                if (!ok) player.message("You must wield a thrown weapon.")
                ok
            }
            Game.ARCHERY -> {
                val bow = name(EquipmentType.WEAPON)
                when {
                    !bow.contains("bow") || bow.contains("crossbow") -> {
                        player.message("You need to wield a bow to shoot at the target.")
                        false
                    }
                    !name(EquipmentType.AMMO).contains("arrow") -> {
                        player.message("There is no ammo left in your quiver.")
                        false
                    }
                    else -> true
                }
            }
            else -> true
        }
    }

    private fun fire(
        player: Player,
        state: State,
        obj: GameObject,
        range: Range,
    ) {
        val game = state.shots[range.game] ?: return
        val world = player.world
        player.faceTile(obj.tile)
        player.animate(range.anims.first())
        range.anims.getOrNull(1)?.let { second -> after(player, state, 1) { player.animate(second) } }
        val projectile = player.createProjectile(obj.tile, range.gfx, ProjectileType.THROWN)
        world.spawn(projectile)
        val points = score(world.randomDouble(), world.randomDouble(), range.game == Game.HOOP, player.skills.getCurrentLevel(Skills.RANGED))
        game.shots++
        game.score += points
        game.busyUntil = world.currentCycle + SHOT_TICKS
        after(player, state, 2) {
            sound(player, obj.tile, if (points > 0) range.land else range.miss)
            board(player, game)
            player.message("Shot ${game.shots} of $SHOTS: ${if (points == 0) "a miss" else "$points point${if (points == 1) "" else "s"}"}. Your score is ${game.score}.")
            if (game.shots >= SHOTS && state.shots[range.game] === game) {
                state.shots.remove(range.game)
                player.setComponentText(SCORE_SCREEN, WINNER_TEXT, "Winner!")
                player.message("You've had your ten shots. Your score is ${game.score}.")
                award(player, state, range.game)
                after(player, state, 8) { if (state.shots.isEmpty()) player.closeInterface(SCORE_SCREEN) }
            }
        }
    }

    /** One shot's score: hoops land or miss, darts and arrows land nearer the middle with more Ranged (TSPS). */
    internal fun score(
        roll: Double,
        spot: Double,
        hoop: Boolean,
        level: Int,
    ): Int {
        if (hoop) return if (roll < minOf(0.95, 0.4 + level / 165.0)) 1 else 0
        if (roll >= minOf(0.95, 0.5 + level / 200.0)) return 0
        return 1 + (spot * minOf(10, 2 + level / 12)).toInt()
    }

    private fun board(
        player: Player,
        game: Shots,
    ) {
        if (!player.interfaces.isVisible(SCORE_SCREEN)) {
            player.openInterface(SCORE_SCREEN, InterfaceDestination.MAIN_SCREEN_OVERLAY)
            (PLAYER_TEXT..WINNER_TEXT + 3).forEach { player.setComponentText(SCORE_SCREEN, it, "") }
        }
        player.setComponentText(SCORE_SCREEN, PLAYER_TEXT, player.username)
        player.setComponentText(SCORE_SCREEN, SHOTS_TEXT, "${game.shots}")
        player.setComponentText(SCORE_SCREEN, SCORE_TEXT, "${game.score}")
        player.setComponentText(SCORE_SCREEN, WINNER_TEXT, "")
    }

    // ---- mimic the jester ----

    private const val JESTER = 13390
    private const val JESTER_OPEN = 13391
    const val JESTER_NPC = 3955
    private const val JESTER_ELEVATE = 3588
    private const val JESTER_GFX = 610
    private const val EMOTE_TICKS = 8
    private const val COPIES = 10

    /** The default emotes, everybody has them. */
    private val EMOTES = Emote.values().filter { it.varbit == -1 && it.component in 2..23 }

    private fun summonJester(
        player: Player,
        state: State,
        piece: GameObject,
    ) {
        if (state.show != null) return
        val show = Show(piece)
        state.show = show
        player.message("You summon a jester.")
        sound(player, piece.tile, POH_JESTER_APPEAR)
        player.write(LocAnimMessage(piece, JESTER_ELEVATE))
        after(player, state, 3) {
            if (state.show !== show) return@after
            hide(player, piece)
            show.open = DynamicObject(JESTER_OPEN, piece.type, piece.rot, piece.tile).also { player.world.spawn(it) }
        }
        after(player, state, 5) {
            if (state.show !== show) return@after
            val tile = beside(player, piece)
            val npc = stand(player, JESTER_NPC, piece, tile)
            player.world.spawn(npc)
            npc.graphic(Graphic(JESTER_GFX, 0))
            show.npc = npc
            player.world.queue {
                wait(1)
                npc.forceChat("Let's play a game!")
                wait(2)
                npc.forceChat("Everyone copy me!")
                wait(2)
                while (state.show === show && npc.isSpawned() && current(player, state)) {
                    val emote = EMOTES[player.world.random(EMOTES.size - 1)]
                    show.emote = emote
                    npc.animate(emote.anim)
                    if (emote.gfx != -1) npc.graphic(emote.gfx)
                    wait(EMOTE_TICKS)
                }
            }
        }
    }

    private fun beside(
        player: Player,
        piece: GameObject,
    ): Tile =
        listOf(0 to 2, 1 to 2, 2 to 0, 2 to 1, 0 to -1, 1 to -1, -1 to 0, -1 to 1)
            .map { (x, z) -> piece.tile.transform(x, z) }
            .firstOrNull { !player.world.collision.isClipped(it) } ?: piece.tile

    /** [gg.rsmod.plugins.content.inter.emotes.EmotesTab]: a copy of the jester's last emote, from close by, counts once. */
    fun emoted(
        player: Player,
        emote: Emote,
    ) {
        val state = player.attr[STATE] ?: return
        val show = state.show ?: return
        val npc = show.npc ?: return
        if (show.emote != emote || !current(player, state) || !player.tile.isWithinRadius(npc.tile, 5)) return
        show.emote = null
        show.copied++
        if (show.copied < COPIES) {
            player.message("You copy the jester. (${show.copied}/$COPIES)")
            return
        }
        player.message("You have copied the jester ten times and win!")
        award(player, state, Game.MIME)
        endShow(player, state, show)
    }

    private fun endShow(
        player: Player,
        state: State,
        show: Show,
    ) {
        if (state.show !== show) return
        state.show = null
        withdraw(state, Game.MIME)
        gone(player, show.npc)
        show.open?.let { player.world.remove(it) }
        show(player, show.piece)
    }

    // ---- treasure hunt ----

    private const val HUNT = 13379
    const val TREASURE_STONE = 7677
    private const val FAIRY = 3954

    private fun hideFairy(
        player: Player,
        state: State,
        piece: GameObject,
    ) {
        if (state.hunt != null) return
        val area = PlayerHouse.houseAreaOf(player) ?: return
        val rooms = PohRooms.rooms(player).filter { it.plane == piece.tile.height && it.type.kind == PohRooms.Kind.CHAMBER }
        val world = player.world
        val tile =
            (0 until 40).asSequence().mapNotNull { rooms.getOrNull(world.random(rooms.size.coerceAtLeast(1) - 1)) }
                .map { PohRooms.cornerOf(area.bottomLeftX, area.bottomLeftZ, it.x, it.z, it.plane).transform(1 + world.random(5), 1 + world.random(5)) }
                .firstOrNull { !world.collision.isClipped(it) }
        if (tile == null) {
            player.message("There is nowhere in the house for the fairy to hide.")
            withdraw(state, Game.TREASURE)
            return
        }
        state.hunt = Hunt(tile)
        sound(player, piece.tile, POH_FAIRY_APPEAR)
        player.message("The fairy hides somewhere in the house.")
        giveStone(player)
    }

    private fun giveStone(player: Player) {
        if (player.inventory.contains(TREASURE_STONE)) {
            player.message("You already have the magic stone. Feel it to look for the fairy.")
        } else if (player.inventory.add(TREASURE_STONE, 1).hasSucceeded()) {
            PohKitchen.watch(player)
            player.message("You take a magic stone that can lead you to the treasure.")
        } else {
            player.message("You don't have enough inventory space.")
        }
    }

    fun feel(player: Player) {
        val state = state(player)
        val hunt = state?.hunt
        if (state == null || hunt == null || !current(player, state)) {
            player.message("The stone is inert. No fairy is hidden in the house.")
            return
        }
        val here = player.tile
        if (here.height != hunt.tile.height) {
            player.message("Cold.")
            return
        }
        val distance = maxOf(Math.abs(here.x - hunt.tile.x), Math.abs(here.z - hunt.tile.z))
        val last = hunt.last
        hunt.last = distance
        when {
            distance == 0 -> found(player, state, hunt)
            distance <= 2 -> player.message("Very hot!")
            distance <= 4 -> player.message("Hot!")
            last == -1 || last == distance || distance > 12 -> player.message("Cold.")
            else -> player.message(if (distance < last) "Warmer..." else "Colder...")
        }
    }

    private fun found(
        player: Player,
        state: State,
        hunt: Hunt,
    ) {
        state.hunt = null
        player.animate(Emote.DANCE.anim)
        player.message("You've found the fairy!")
        val fairy = Npc(FAIRY, hunt.tile, player.world)
        fairy.walkRadius = 0
        fairy.respawnOverride = false
        player.world.spawn(fairy)
        after(player, state, 10) { gone(player, fairy) }
        player.inventory.remove(TREASURE_STONE, player.inventory.getItemCount(TREASURE_STONE))
        award(player, state, Game.TREASURE)
    }

    // ---- hangman ----

    private const val HANGMAN = 13404

    /** The mannequin with 0 to 9 pieces of armour on. */
    val MANNEQUINS: IntRange = 3944..3953
    const val HANGMAN_SCREEN = 393
    const val GUESS_BUTTON = 27
    private const val GUESS_BOX = 28
    private const val WORD_BOX = 29
    private const val INSTRUCTIONS = 30
    private const val PIECES = 10
    private const val MAX_GUESS = 5

    /** OSRS Wiki "Hangman game": the words. */
    private val WORDS =
        (
            "ABYSSAL ADAMANTITE ALKHARID ARDOUGNE ASGARNIA AVANTOE BANSHEE BARROWS BASILISK BLOODVELD BOBTHECAT BRIMHAVEN BURTHORPE CADANTINE CAMELOT " +
                "CANIFIS CATHERBY CHAOSDRUID CHAOSDWARF CHOMPYBIRD COCKATRICE CRANDOR DAGANNOTH DORGESHUUN DRAGON DRAYNOR DUSTDEVIL DWARFWEED EDGEVILLE " +
                "ENTRANA FALADOR FELDIP FIREGIANT FREMENNIK GARGOYLE GOBLIN GRANDTREE GUAMLEAF GUTANOTH GUTHIX HELLHOUND HIGHWAYMAN HILLGIANT HOBGOBLIN " +
                "ICEGIANT ICEQUEEN ICETROLL ICEWARRIOR ICEWOLF IRITLEAF ISAFDAR JOGRE KALPHITE KANDARIN KARAMJA KELDAGRIM KHAZARD KWUARM LANTADYME LLETYA " +
                "LUMBRIDGE MARRENTILL MENAPHOS MISTHALIN MITHRIL MORTTON MORYTANIA MOSSGIANT NECHRYAEL NIGHTSHADE PALADIN PHASMATYS PORTSARIM PRIFDDINAS " +
                "PYREFIEND RANARRWEED RELLEKKA RIMMINGTON RUNESCAPE RUNITE SARADOMIN SKELETON SNAPDRAGON SNAPEGRASS SOPHANEM SOULLESS SPIRITTREE TARROMIN " +
                "TAVERLEY TERRORBIRD TIRANNWN TOADFLAX TORSTOL UGTHANKI UNICORN VARROCK YANILLE ZAMORAK"
        ).split(" ")

    private fun startHangman(
        player: Player,
        state: State,
        piece: GameObject,
    ) {
        if (state.hangman != null) return
        val npc = stand(player, MANNEQUINS.first, piece)
        npc.static = true
        hide(player, piece)
        player.world.spawn(npc)
        val game = Hangman(npc, piece, WORDS[player.world.random(WORDS.size - 1)])
        state.hangman = game
        player.message("You activate the hangman game.")
        player.message("Hangman word: ${pattern(game)}")
    }

    private fun pattern(game: Hangman) = game.word.map { if (it in game.found) it else '_' }.joinToString("")

    private fun hangman(player: Player): Pair<State, Hangman>? {
        val state = state(player) ?: return null
        return state.hangman?.let { state to it }
    }

    fun guessLetter(player: Player) {
        val (_, game) = hangman(player) ?: return
        game.picked = null
        openBoard(player, game)
    }

    private fun openBoard(
        player: Player,
        game: Hangman,
    ) {
        player.openChatboxInterface(interfaceId = HANGMAN_SCREEN, child = 13, dest = InterfaceDestination.CHAT_BOX_PANE)
        player.setComponentText(HANGMAN_SCREEN, WORD_BOX, pattern(game))
        player.setComponentText(HANGMAN_SCREEN, GUESS_BOX, "")
        player.setComponentHidden(HANGMAN_SCREEN, INSTRUCTIONS, true)
    }

    private fun closeBoard(player: Player) = player.closeInterface(HANGMAN_SCREEN)

    /** A click on the board: one letter guesses it; "Guess" first collects up to five letters and then sends them. */
    fun board(
        player: Player,
        component: Int,
    ) {
        val (state, game) = hangman(player) ?: return closeBoard(player)
        val picked = game.picked
        if (component == GUESS_BUTTON) {
            if (picked == null) {
                game.picked = mutableListOf()
                player.setComponentHidden(HANGMAN_SCREEN, INSTRUCTIONS, false)
            } else {
                game.picked = null
                if (picked.isNotEmpty()) guess(player, state, game, picked) else openBoard(player, game)
            }
            return
        }
        if (component !in 0..25) return
        val letter = 'A' + component
        when {
            picked == null -> guess(player, state, game, listOf(letter))
            letter in picked || letter in game.found -> {}
            picked.size >= MAX_GUESS -> player.message("You can only guess five letters.")
            else -> {
                picked += letter
                player.setComponentText(HANGMAN_SCREEN, GUESS_BOX, picked.joinToString(""))
            }
        }
    }

    private fun guess(
        player: Player,
        state: State,
        game: Hangman,
        letters: List<Char>,
    ) {
        if (letters.all { it in game.word && it !in game.found }) {
            game.found += letters
        } else {
            game.wrong++
            player.playSound(POH_WRONG)
            if (game.wrong < PIECES) game.npc.setTransmogId(MANNEQUINS.first + game.wrong)
        }
        val shown = pattern(game)
        when {
            '_' !in shown -> {
                closeBoard(player)
                player.message("Hangman word: ${game.word}! You are the winner!")
                award(player, state, Game.HANGMAN)
                endHangman(player, state, game)
            }
            game.wrong >= PIECES -> {
                closeBoard(player)
                player.message("Hangman word: ${game.word}! The mannequin is fully dressed: nobody wins.")
                endHangman(player, state, game)
            }
            else -> {
                game.npc.forceChat(shown)
                openBoard(player, game)
            }
        }
    }

    private fun endHangman(
        player: Player,
        state: State,
        game: Hangman,
    ) {
        if (state.hangman !== game) return
        state.hangman = null
        withdraw(state, Game.HANGMAN)
        gone(player, game.npc)
        show(player, game.piece)
    }

    // ---- "Banish" ----

    suspend fun banish(
        task: QueueTask,
        npc: Npc,
    ) {
        val player = task.player
        val state = state(player) ?: return
        state.balance?.takeIf { it.npc === npc }?.let { return endBalance(player, state, it) }
        state.hangman?.takeIf { it.npc === npc }?.let {
            closeBoard(player)
            return endHangman(player, state, it)
        }
        val show = state.show?.takeIf { it.npc === npc } ?: return
        task.chatNpc("Have you had enough fun for now?", npc = JESTER_NPC)
        if (task.options("Yes, go back in your box.", "No, let's keep playing.") == 1) endShow(player, state, show)
    }
}
