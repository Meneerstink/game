package gg.rsmod.plugins.content.activity.deadman_finale

import gg.rsmod.game.message.impl.HintArrowMessage
import gg.rsmod.game.message.impl.HintArrowTileMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.addPreservingAttr
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.closeModalInterface
import gg.rsmod.plugins.api.ext.giveOrDrop
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentPosition
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.content.activity.cox.CoxInterfaces
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.isBeingAttacked
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.teleportRefusal
import gg.rsmod.plugins.content.mechanics.pvp.BeginnerProtection
import gg.rsmod.plugins.content.mechanics.pvp.RemoteAccess
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction

/** The two teams of the first phase. OSRS: team capes 16 and 26. */
enum class FinaleTeam(val label: String, val cape: Int, val spawn: SafeZone) {
    BLUE("blue", Items.TEAM26_CAPE, FinaleArea.SOUTH_WEST),
    YELLOW("yellow", Items.TEAM16_CAPE, FinaleArea.SOUTH_EAST),
}

class Finalist(val player: Player, val team: FinaleTeam) {
    var kills = 0
    var fogTicks = 0
    var shownText = ""
    var borrowedCape = false
}

/**
 * The Deadman finale in the form of OSRS "Deadman: Annihilation" (OSRS Wiki, and the news posts "Everything You Need To Know"): everybody who
 * signed up is teleported to Daimon's Crater, split at random into two teams with team capes, and pushed north by lethal fog. When few enough
 * are left, the survivors go to the Fortis Colosseum, where gladiators keep the arena small and everybody fights everybody. The last one
 * standing wins. Deaths are real; loot falls on the ground ("Loot keys will be disabled during the finale").
 *
 * OSRS runs it on its own worlds, opened an hour ahead; here there is one world, so players sign up with ::finale and staff opens it.
 */
object DeadmanFinale {
    enum class Stage { CLOSED, SIGNUP, CRATER, COLOSSEUM, WON }

    var stage = Stage.CLOSED
        private set
    private val signedUp = LinkedHashSet<Player>()
    private val finalists = LinkedHashMap<Player, Finalist>()
    private var clock = 0
    private var threshold = 1
    private val gladiators = ArrayList<GameObject>()

    /** Combat levels that may enter: OSRS holds one finale per bracket. */
    var levels = 3..138
        private set

    /** What staff has put up for the winner. */
    var prize: Item? = null

    private var safe = FinaleArea.ISLAND

    val running: Boolean get() = stage == Stage.CRATER || stage == Stage.COLOSSEUM || stage == Stage.WON
    val alive: Collection<Finalist> get() = finalists.values

    fun isPlaying(player: Player): Boolean = player in finalists

    fun isSignedUp(player: Player): Boolean = player in signedUp

    // ---- signing up ----

    fun open(world: World, minutes: Int, levels: IntRange = 3..138) {
        if (stage != Stage.CLOSED) return
        this.levels = levels
        signedUp.clear()
        clock = minutes * TICKS_PER_MINUTE
        stage = Stage.SIGNUP
        val bracket = if (levels.first <= 3 && levels.last >= 138) "" else " for combat levels ${levels.first}-${levels.last}"
        announce(world, "The Deadman finale$bracket starts in ${minuteText(minutes)}. Type ::finale to take part.")
    }

    fun entryRefusal(player: Player): String? =
        when {
            stage == Stage.CLOSED -> "There is no Deadman finale at the moment."
            stage != Stage.SIGNUP -> "The finale has already begun."
            player.combatLevel !in levels -> "This finale is for combat levels ${levels.first} to ${levels.last}."
            BeginnerProtection.isProtected(player) -> "You can't take part while you have PvP protection."
            else -> null
        }

    fun signUp(player: Player) {
        if (entryRefusal(player) != null || !signedUp.add(player)) return
        player.message("You will be teleported to the finale when it starts. Type ::finale again to withdraw.")
    }

    fun withdraw(player: Player) {
        if (stage == Stage.SIGNUP && signedUp.remove(player)) player.message("You no longer take part in the finale.")
    }

    // ---- flow ----

    fun tick(world: World) {
        when (stage) {
            Stage.CLOSED -> return
            Stage.SIGNUP -> signupTick(world)
            Stage.CRATER -> craterTick(world)
            Stage.COLOSSEUM -> colosseumTick(world)
            Stage.WON -> if (++clock >= LOOT_TICKS) stop(world)
        }
    }

    private fun signupTick(world: World) {
        signedUp.removeAll { !it.isOnline }
        clock--
        if (clock > 0 && clock % TICKS_PER_MINUTE == 0 && clock / TICKS_PER_MINUTE in REMINDERS) {
            announce(world, "The Deadman finale starts in ${minuteText(clock / TICKS_PER_MINUTE)}. ${signedUp.size} signed up. Type ::finale to take part.")
        }
        if (clock <= 0) start(world)
    }

    fun start(world: World) {
        if (stage != Stage.SIGNUP) return
        val entrants = signedUp.filter { it.isOnline && !it.isDead() && it.lock.canTeleport() }.filter { player ->
            val refusal = entryRefusal(player) ?: startRefusal(player)
            if (refusal != null) player.message("You could not be taken to the finale: $refusal")
            refusal == null
        }
        signedUp.clear()
        if (entrants.size < 2) {
            stage = Stage.CLOSED
            announce(world, "The Deadman finale is cancelled: not enough players took part.")
            return
        }
        stage = Stage.CRATER
        clock = 0
        safe = FinaleArea.ISLAND
        threshold = secondPhaseAt(entrants.size)
        divide(entrants.shuffled()).forEach { (player, team) -> enter(world, Finalist(player, team)) }
        announce(world, "The Deadman finale has begun: ${entrants.size} players fight on Daimon's Crater!")
    }

    /** Nobody is pulled out of a fight, a Tele Block or another activity. A skull is no reason to stay behind: this is no escape. */
    private fun startRefusal(player: Player): String? =
        if (player.isBeingAttacked()) "You are in combat." else player.teleportRefusal(TeleportType.MODERN)?.let { it.firstOrNull() ?: RemoteAccess.NOT_NOW }

    /** Teams of the same size, by the order drawn. */
    fun <T> divide(entrants: List<T>): List<Pair<T, FinaleTeam>> = entrants.mapIndexed { i, p -> p to FinaleTeam.values()[i % 2] }

    /** OSRS goes on at "around 100 players remaining" of up to 2,000; a smaller field goes on when a third is left. */
    fun secondPhaseAt(entrants: Int): Int = (entrants / 3).coerceIn(2, SECOND_PHASE)

    private fun enter(world: World, finalist: Finalist) {
        val player = finalist.player
        finalists[player] = finalist
        Combat.reset(player)
        player.closeModalInterface()
        player.teleportTo(spawnTile(world, finalist.team.spawn))
        wearCape(player, finalist.team)
        openOverlay(player)
        player.message("<col=ef1020>You are on the ${finalist.team.label} team. Stay with your team and make your way north before the fog reaches you!")
        point(player, FinaleArea.NORTH.centre())
    }

    private fun spawnTile(world: World, zone: SafeZone): Tile =
        FinaleArea.tiles(zone).filter { !world.collision.isClipped(it) }.randomOrNull() ?: zone.centre()

    private fun craterTick(world: World) {
        clock++
        removeAbsent(world)
        safe = zoneAt(clock)
        when (clock) {
            FOG_WARNING -> tell("<col=ef1020>Lethal fog will soon fill the crater from the south. Get to the frozen temple in the north!")
            FOG_START -> tell("<col=ef1020>The fog is closing in!")
            FOG_START + CLOSING_TICKS -> tell("<col=ef1020>The fog creeps into the last square.")
        }
        if (clock >= FOG_START && clock % FOG_STEP == 0) {
            FinaleFog.show(world, safe)
            if (clock > FOG_START + CLOSING_TICKS) finalists.keys.forEach { point(it, FinaleArea.LAST_SQUARE.centre()) }
        }
        fogDamage()
        refreshOverlays(craterStatus())
        if (readyForColosseum()) colosseum(world) else checkWinner(world)
    }

    /** Few enough left, or one whole team is gone: nobody could fight any more. */
    private fun readyForColosseum(): Boolean = finalists.size >= 2 && (finalists.size <= threshold || finalists.values.map { it.team }.distinct().size == 1)

    /** The part of the crater without fog after [ticks]: first north to the temple, then into the last square. */
    fun zoneAt(ticks: Int): SafeZone {
        val moving = ticks - FOG_START
        if (moving <= 0) return FinaleArea.ISLAND
        if (moving <= CLOSING_TICKS) return FinaleArea.ISLAND.towards(FinaleArea.NORTH, moving, CLOSING_TICKS)
        return FinaleArea.NORTH.towards(FinaleArea.LAST_SQUARE, moving - CLOSING_TICKS, LAST_TICKS)
    }

    private fun fogDamage() {
        for (finalist in finalists.values.toList()) {
            val player = finalist.player
            val depth = if (clock < FOG_START) 0 else safe.depth(player.tile)
            if (depth == 0 || player.isDead()) {
                finalist.fogTicks = 0
                continue
            }
            if (finalist.fogTicks++ == 0) player.message("<col=ef1020>You are in the lethal fog!")
            if (clock % FinaleFog.DAMAGE_EVERY == 0) player.hit((1..FinaleFog.maxDamage(depth, finalist.fogTicks)).random())
        }
    }

    private fun colosseum(world: World) {
        stage = Stage.COLOSSEUM
        clock = 0
        FinaleFog.clear(world)
        FinaleArea.gladiators().forEach { (tile, rotation) ->
            val gladiator = DynamicObject(GLADIATORS.random(), SCENERY, rotation, tile)
            world.spawn(gladiator)
            gladiators += gladiator
        }
        for (finalist in finalists.values) {
            val player = finalist.player
            finalist.fogTicks = 0
            takeCape(player)
            Combat.reset(player)
            player.clearHits()
            player.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_CLEAR))
            if (!player.isDead()) player.teleportTo(spawnTile(world, FinaleArea.RING))
            player.message("<col=ef1020>${finalists.size} players remain. There are no teams any more: the last one standing wins!")
        }
        announce(world, "The last ${finalists.size} finalists fight it out in the Fortis Colosseum!")
    }

    private fun colosseumTick(world: World) {
        clock++
        removeAbsent(world)
        val wait = COLOSSEUM_COUNTDOWN - clock
        if (wait in 1..3) finalists.keys.forEach { it.forceChat("$wait") }
        if (wait == 0) finalists.keys.forEach { it.forceChat("FIGHT!") }
        if (clock == COLOSSEUM_FOG) tell("<col=ef1020>Lethal fog seeps into the arena. It will not stop until one of you is left!")
        // "fog creeps into the final square, ramping up in intensity until only one remains" (Deadman: Apocalypse).
        val hardest = arenaFog(clock)
        if (hardest > 0 && clock % FinaleFog.DAMAGE_EVERY == 0) finalists.keys.filter { !it.isDead() }.forEach { it.hit((1..hardest).random()) }
        refreshOverlays(if (wait > 0) "Get ready" else if (hardest > 0) "Closing in" else "None")
        checkWinner(world)
    }

    /** One harder every half minute, up to the ten of the greater fog. */
    fun arenaFog(ticks: Int): Int = if (ticks < COLOSSEUM_FOG) 0 else (1 + (ticks - COLOSSEUM_FOG) / 50).coerceAtMost(10)

    /** Someone who got out some other way (a staff teleport, a jail) no longer takes part. */
    private fun removeAbsent(world: World) {
        finalists.keys.filter { !it.isOnline || (!it.isDead() && !FinaleArea.contains(it.tile)) }.forEach { eliminate(world, it) }
    }

    private fun checkWinner(world: World) {
        if (finalists.size > 1) return
        val winner = finalists.keys.firstOrNull()
        if (winner == null || winner.isDead()) {
            if (winner == null) {
                announce(world, "The Deadman finale is over: nobody survived.")
                stop(world)
            }
            return
        }
        stage = Stage.WON
        clock = 0
        refreshOverlays("None")
        FinaleFog.clear(world)
        takeCape(winner)
        winner.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_CLEAR))
        announce(world, "${winner.username} is the last player standing and wins the Deadman finale!")
        winner.message("<col=00c000>You have won the finale! You leave in one minute: take what you want.")
        prize?.let {
            giveOrDrop(winner, Item(it))
            winner.message("Your prize is waiting in your inventory.")
        }
        prize = null
    }

    fun stop(world: World) {
        finalists.keys.toList().forEach { player ->
            release(player)
            if (player.isOnline && !player.isDead()) player.teleportTo(home(player))
        }
        finalists.clear()
        signedUp.clear()
        FinaleFog.clear(world)
        gladiators.forEach { world.remove(it) }
        gladiators.clear()
        stage = Stage.CLOSED
    }

    private fun home(player: Player): Tile = player.world.gameContext.home.transform(0, -1)

    // ---- deaths and leaving ----

    /** At the start of the death, before his items are divided: the borrowed cape is not his to lose. */
    fun dying(player: Player) {
        if (isPlaying(player)) takeCape(player)
    }

    /** After the death: he is at home again and out of the finale. */
    fun died(player: Player, killer: Player?) {
        if (!isPlaying(player)) return
        killer?.let { finalists[it] }?.let { it.kills++ }
        val place = finalists.size
        eliminate(player.world, player)
        player.message("You are out of the finale. You came in place $place.")
    }

    fun loggedOut(player: Player) {
        signedUp.remove(player)
        if (isPlaying(player)) eliminate(player.world, player)
    }

    private fun eliminate(world: World, player: Player) {
        if (!isPlaying(player)) return
        release(player)
        finalists.remove(player)
        if (stage == Stage.CRATER || stage == Stage.COLOSSEUM) {
            if (finalists.size > 1) tell("${player.username} is out. ${finalists.size} players remain.")
        }
    }

    private fun release(player: Player) {
        takeCape(player)
        if (!player.isOnline) return
        player.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_CLEAR))
        player.closeInterface(InterfaceDestination.PVP_OVERLAY)
    }

    // ---- rules other systems ask for ----

    /** Before the Deadman rules (levels, protection, guarded zones): null = none of the two is in the finale. */
    fun fightRule(attacker: Player, target: Player): Boolean? {
        if (!isPlaying(attacker) && !isPlaying(target)) return null
        return areOpponents(attacker, target)
    }

    fun areOpponents(attacker: Player, target: Player): Boolean {
        val a = finalists[attacker] ?: return false
        val b = finalists[target] ?: return false
        return when (stage) {
            Stage.CRATER -> a.team != b.team
            Stage.COLOSSEUM -> clock >= COLOSSEUM_COUNTDOWN
            else -> false
        }
    }

    /** Why [attacker] can't fight [target]; null = no rule of the finale forbids it. */
    fun attackRefusal(attacker: Player, target: Pawn): String? {
        if (target !is Player || fightRule(attacker, target) != false) return null
        if (!isPlaying(attacker) || !isPlaying(target)) return "That player is taking part in the Deadman finale."
        return if (stage == Stage.CRATER) "You can't attack players on your own team." else "The fight has not started yet."
    }

    fun activityRefusal(player: Player, action: RestrictedAction): String? =
        "You can't teleport out of the finale.".takeIf { action == RestrictedAction.TELEPORT && isPlaying(player) }

    // ---- the team cape ----

    private fun wearCape(player: Player, team: FinaleTeam) {
        player.equipment[EquipmentType.CAPE.id]?.let { own ->
            player.equipment[EquipmentType.CAPE.id] = null
            gg.rsmod.game.action.EquipAction.onItemUnequip(player, own.id, EquipmentType.CAPE.id)
            if (player.inventory.hasFreeSpace()) player.inventory.addPreservingAttr(own)
            else if (player.bank.addPreservingAttr(own).hasSucceeded()) player.message("Your own cape has been sent to your bank.")
            else giveOrDrop(player, own)
        }
        player.equipment[EquipmentType.CAPE.id] = Item(team.cape)
        finalists[player]?.borrowedCape = true
        player.addBlock(UpdateBlockType.APPEARANCE)
    }

    fun wearsTeamCape(player: Player): Boolean =
        finalists[player]?.borrowedCape == true

    private fun takeCape(player: Player) {
        val finalist = finalists[player] ?: return
        if (!finalist.borrowedCape) return
        finalist.borrowedCape = false
        player.equipment[EquipmentType.CAPE.id] = null
        player.addBlock(UpdateBlockType.APPEARANCE)
    }

    // ---- what the players see ----

    private fun point(player: Player, tile: Tile) = player.write(HintArrowTileMessage(slot = HINT_SLOT, x = tile.x, z = tile.z, level = 0))

    private fun openOverlay(player: Player) {
        val overlay = CoxInterfaces.of(CoxInterfaces.POINTS) ?: return
        player.openInterface(overlay, InterfaceDestination.PVP_OVERLAY)
        player.setComponentPosition(overlay, OVERLAY_DODGER, 0, OVERLAY_OFFSET)
        player.setComponentText(overlay, OVERLAY_LABELS, "Survivors:<br>Kills:<br>Fog:")
    }

    private fun refreshOverlays(fog: String) {
        val overlay = CoxInterfaces.of(CoxInterfaces.POINTS) ?: return
        for (finalist in finalists.values) {
            if (!finalist.player.interfaces.isVisible(overlay)) {
                openOverlay(finalist.player)
                finalist.shownText = ""
            }
            val text = "${finalists.size}<br>${finalist.kills}<br>$fog"
            if (text == finalist.shownText) continue
            finalist.shownText = text
            finalist.player.setComponentText(overlay, OVERLAY_VALUES, text)
        }
    }

    private fun craterStatus(): String =
        when {
            clock < FOG_START -> "%d:%02d".format((FOG_START - clock) * 6 / 600, (FOG_START - clock) * 6 / 10 % 60)
            clock < FOG_START + CLOSING_TICKS + LAST_TICKS -> "Closing in"
            else -> "Last square"
        }

    private fun tell(text: String) = finalists.keys.forEach { it.message(text) }

    private fun announce(world: World, text: String) = world.players.forEach { it.message("<col=ef1020>$text") }

    private fun minuteText(minutes: Int): String = if (minutes == 1) "1 minute" else "$minutes minutes"

    const val TICKS_PER_MINUTE = 100
    const val FOG_WARNING = 50
    const val FOG_START = 100
    const val CLOSING_TICKS = 600
    const val LAST_TICKS = 200
    const val COLOSSEUM_COUNTDOWN = 10
    const val COLOSSEUM_FOG = 500
    private const val FOG_STEP = 5
    private const val LOOT_TICKS = 100
    private const val SECOND_PHASE = 100
    private const val SCENERY = 10
    private const val HINT_SLOT = 4
    private const val OVERLAY_DODGER = 2
    private const val OVERLAY_OFFSET = 23
    private const val OVERLAY_LABELS = 7
    private const val OVERLAY_VALUES = 8
    private val REMINDERS = setOf(45, 30, 15, 10, 5, 2, 1)

    /** The gladiators of the barricade (OSRS 50753-50758). */
    val GLADIATORS = 73602..73607
}
