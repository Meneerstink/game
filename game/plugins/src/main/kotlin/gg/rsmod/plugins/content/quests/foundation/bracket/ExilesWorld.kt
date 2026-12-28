package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.pvp.AreaState
import gg.rsmod.plugins.content.mechanics.pvp.DangerWarning
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
import gg.rsmod.plugins.content.quests.foundation.QuestFights

/**
 * QUESTS-VOLLEDIG: The Fremennik Exiles outside the conversations (donor TSPS-241 FremennikExiles.Quest.js): Freygerd's yard, the shield's
 * parts, the market, the lock and the two fights. The Island of Stone does not exist here: the frozen shore stands in (owner 22-11).
 */
object ExilesWorld {
    private const val FADE_IN = 115
    private const val FADE_OUT = 170

    val WATERBIRTH = Tile(2544, 3759, 0)
    val RELLEKKA_PIER = Tile(2620, 3684, 0)
    val MISCELLANIA = Tile(2581, 3847, 0)
    val LONGHALL = Tile(2658, 3667, 0)
    val SHORE = Tile(2862, 3928, 0)
    val EXILE_POST = Tile(2705, 3634, 0)
    val SHORE_POST = Tile(2861, 3930, 0)
    private val SAND_PIT = Tile(2660, 3703, 0)
    private val MARKET = Tile(2644, 3677, 0)
    private val PRISON = Tile(2866, 3932, 0)

    /** Donor: a basilisk counts 1, a monstrous basilisk 3; waves of five and one until 31. */
    const val MARKET_TARGET = 31
    private const val WAVE = 5

    const val LOCK_SLOTS = 4
    const val LOCK_ATTEMPTS = 8
    val RUNES = listOf("Air", "Water", "Earth", "Fire", "Astral", "Cosmic")

    private val departKey = AttributeKey<Tile>()
    private val brundtKey = AttributeKey<Npc>()
    private val foesKey = AttributeKey<List<Npc>>()
    private val pointsKey = AttributeKey<Int>(persistenceKey = "exiles_market")
    private val lockKey = AttributeKey<List<Int>>()
    private val attemptsKey = AttributeKey<Int>()

    private fun stage(player: Player) = FremennikExiles.stage(player)

    private fun making(player: Player) = stage(player) in ExilesTalk.COMPONENTS until ExilesTalk.MARKET

    private fun investigating(player: Player) = stage(player) in ExilesTalk.STARTED until ExilesTalk.EXILED

    // ------------------------------------------------------------------------------------------- Brundt outside Rellekka

    private fun own(player: Player, id: Int, tile: Tile) =
        Npc(player, id, tile, player.world).apply { respawnOverride = false; walkRadius = 0 }

    /** The player's own Brundt waits at the camp of the exile, later on the shore. */
    fun sync(player: Player) {
        val stage = stage(player)
        val want =
            when {
                ExilesTalk.exiled(player) -> EXILE_POST
                stage in ExilesTalk.BOAT until ExilesTalk.CELEBRATION -> SHORE_POST
                else -> null
            }
        val old = player.attr[brundtKey]
        if (old != null && old.isSpawned() && old.tile == want) return
        removeBrundt(player)
        if (want == null) return
        val brundt = own(player, Npcs.BRUNDT_THE_CHIEFTAIN, want)
        player.world.spawn(brundt)
        player.attr[brundtKey] = brundt
    }

    private fun removeBrundt(player: Player) {
        player.attr[brundtKey]?.let { if (it.isSpawned()) player.world.remove(it) }
        player.attr.remove(brundtKey)
    }

    fun leave(player: Player) {
        removeBrundt(player)
        clearFoes(player)
    }

    // ------------------------------------------------------------------------------------------- travel

    /** Opens a main-screen window and waits: only in a WEAK task or a conversation, a STANDARD task is paused by its own fade (N49). */
    private suspend fun QueueTask.fadeTo(tile: Tile) {
        player.openInterface(FADE_IN, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(3)
        player.moveTo(tile) // NOT-QUEST-TRAVEL: every caller asks confirmQuestTravel first
        player.openInterface(FADE_OUT, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(3)
        player.closeMainInterface()
    }

    /**
     * A crossing picked in the middle of a conversation leaves when that conversation is over: its remaining lines are actions, and
     * any action breaks off the 7-second countdown (bot 23-12: "Your action was cancelled." and the boat never left).
     */
    fun ferryAfterTalk(player: Player, to: Tile) { player.attr[departKey] = to }

    /** Around each transcript: [ferryAfterTalk]'s crossing starts here. */
    fun depart(player: Player) {
        val to = player.attr[departKey] ?: return
        player.attr.remove(departKey)
        ferry(player, to)
    }

    fun cancelDeparture(player: Player) = player.attr.remove(departKey)

    /**
     * Owner 2026-09-26/27: a Dangerous landing always asks first (interface 382), a safe one never. Its own task: the 7-second
     * countdown starts after the answer.
     */
    fun ferry(player: Player, landing: Tile) {
        if (!AreaState.isDangerous(landing)) return cross(player, landing)
        player.queue(TaskPriority.WEAK) { if (DangerWarning.confirmQuestTravel(this, landing)) cross(player, landing) }
    }

    private fun cross(player: Player, landing: Tile) {
        DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
            player.lockingQueue(TaskPriority.WEAK, lockState = LockState.FULL) { fadeTo(landing) }
        }
    }

    /** Brundt's boat: from the longhall to the shore, as long as the island matters. */
    fun mayTravel(player: Player) = stage(player) in ExilesTalk.BOAT until ExilesTalk.CELEBRATION

    fun celebrate(player: Player) {
        FremennikExiles.moveOn(player, ExilesTalk.CELEBRATION)
        player.message("You sail back to Rellekka with Brundt.")
        ferryAfterTalk(player, LONGHALL)
    }

    // ------------------------------------------------------------------------------------------- Freygerd's yard

    private const val YARD = "investigating-the-disturbance-searching-outside-the-house-"

    private fun narrate(player: Player, npc: Int, variant: String) = player.queue { ExilesTalk.play(this, npc, variant) }

    fun searchBoxes(player: Player) = search(player, "box", ExilesTalk.VENOM_GLAND, "inspecting-the-gland")

    fun searchRocks(player: Player) = search(player, "rockslide", ExilesTalk.FANG, "inspecting-the-fang")

    /** Investigate on the venom gland and the fang in the backpack. */
    fun investigate(player: Player, inspected: String) {
        narrate(player, Npcs.FREYGERD, YARD + inspected)
    }

    private fun search(player: Player, what: String, item: Int, again: String) {
        if (!investigating(player)) return player.message("You find nothing of interest.")
        narrate(player, Npcs.FREYGERD, YARD + if (ExilesTalk.held(player, item)) "$what-$again" else what)
    }

    fun searchSand(player: Player) {
        if (!investigating(player)) return player.message("You find nothing of interest.")
        val killed = ExilesTalk.flag(player, ExilesTalk.Flag.YOUNGLING_KILLED)
        val searched = ExilesTalk.flag(player, ExilesTalk.Flag.SAND_SEARCHED)
        if (killed) ExilesTalk.flag(player, ExilesTalk.Flag.SAND_SEARCHED, true)
        narrate(
            player,
            Npcs.FREYGERD,
            YARD +
                when {
                    !killed -> "sand-pit"
                    !searched -> "sand-pit-after-killing-the-basilisk-youngling"
                    else -> "sand-pit-search-the-sandpit-again-after-killing-the-basilisk-youngling"
                },
        )
    }

    fun findYoungling(player: Player) {
        if (investigating(player) && foes(player).isEmpty()) fight(player, listOf(XNpcs.BASILISK_YOUNGLING to SAND_PIT))
    }

    val LETTER_LINES =
        listOf(
            "You read the unsealed letter.",
            "For years we have waited and at last, our time to rise has come. Soon, we will bring terror to the Fremennik Province.",
            "Go forth brothers and sisters. Go forth and wreak havoc amongst their people. Once they are distracted, we will tear down the walls that hold our king.",
            "We will finally free the Jormungand! The time is ours. They will be unprepared. Their ban on magic shall be their downfall.",
            "They have no champion to defend them this time. No V.",
            "- Bakuna",
        )

    fun readLetter(player: Player) {
        if (ExilesTalk.flag(player, ExilesTalk.Flag.LETTER_READ)) return player.message("You have already read the letter.")
        ExilesTalk.flag(player, ExilesTalk.Flag.LETTER_READ, true)
        LETTER_LINES.forEach { player.message(it) }
    }

    // ------------------------------------------------------------------------------------------- V's shield

    private const val ROCK = "making-v-s-shield-polishing-rock-"
    private const val FORGOTTEN = ROCK + "large-geyser-after-the-player-has-forgotten-their-memories-with-their-pet-rock-"

    fun smallGeyser(player: Player) {
        if (making(player)) narrate(player, Npcs.BABA_YAGA, ROCK + "small-geyser") else player.message("The water is boiling hot.")
    }

    /** What the large geyser tells: null when the quest does not need it. */
    fun geyserTalk(player: Player): String? {
        val rod = ExilesTalk.held(player, Items.FISHING_ROD)
        val rock = ExilesTalk.held(player, Items.PET_ROCK)
        return when {
            !making(player) -> null
            ExilesTalk.owned(player, ExilesTalk.POLISHING_ROCK) -> ROCK + "inspecting-either-geyser-with-a-polishing-rock-in-the-player-s-inventory-or-bank"
            ExilesTalk.flag(player, ExilesTalk.Flag.ROCK_IN_GEYSER) ->
                when {
                    rod -> FORGOTTEN + "with-a-fishing-rod"
                    rock -> FORGOTTEN + "without-a-fishing-rod-inspecting-again-with-another-pet-rock"
                    else -> FORGOTTEN + "without-a-fishing-rod-inspecting-again"
                }
            !rock -> ROCK + "large-geyser"
            !ExilesTalk.flag(player, ExilesTalk.Flag.PEER_FORGOT) -> ROCK + if (ExilesTalk.flag(player, ExilesTalk.Flag.ROCK_TRIED)) "large-geyser-when-tried-again" else "large-geyser"
            else -> FORGOTTEN + if (rod) "with-a-fishing-rod" else "without-a-fishing-rod"
        }
    }

    fun largeGeyser(player: Player) {
        val talk = geyserTalk(player) ?: return player.message("The water is boiling hot.")
        if (ExilesTalk.held(player, Items.PET_ROCK)) ExilesTalk.flag(player, ExilesTalk.Flag.ROCK_TRIED, true)
        narrate(player, Npcs.BABA_YAGA, talk)
    }

    /** At the Astral altar. */
    fun enchantGlass(player: Player) {
        if (making(player)) narrate(player, Npcs.BABA_YAGA, "making-v-s-shield-lunar-glass-enchanting-the-molten-glass-i") else player.message("Nothing interesting happens.")
    }

    /** A lunar bar on an anvil; false = not this quest's. */
    fun smithSigil(player: Player): Boolean {
        if (!making(player) || ExilesTalk.owned(player, ExilesTalk.V_SIGIL) || ExilesTalk.owned(player, ExilesTalk.V_SIGIL_E)) return false
        if (!ExilesTalk.held(player, Items.HAMMER)) player.message("You need a hammer to work the lunar bars.")
        else narrate(player, Npcs.BABA_YAGA, "making-v-s-shield-v-sigil-anvil")
        return true
    }

    /** The sigil at the Fossegrimen's altar. */
    fun summonFossegrimen(player: Player) {
        if (making(player)) narrate(player, Npcs.FOSSEGRIMEN, "making-v-s-shield-v-sigil-fossegrimen") else player.message("Nothing interesting happens.")
    }

    fun assemble(player: Player) {
        when {
            !making(player) -> player.message("Nothing interesting happens.")
            !ExilesTalk.held(player, Items.GLASSBLOWING_PIPE) -> player.message("You need a glassblowing pipe to work the lunar glass.")
            !ExilesTalk.held(player, ExilesTalk.LUNAR_GLASS) || !ExilesTalk.held(player, ExilesTalk.POLISHING_ROCK) -> player.message("You need the lunar glass and the polishing rock as well.")
            !ExilesTalk.held(player, ExilesTalk.V_SIGIL_E) -> player.message("The V sigil must be enchanted first.")
            else -> narrate(player, Npcs.BABA_YAGA, "making-v-s-shield-making-the-shield-using-the-items-on-each-other")
        }
    }

    // ------------------------------------------------------------------------------------------- fights

    private fun foes(player: Player) = player.attr[foesKey]?.filter { it.isSpawned() && it.isAlive() } ?: emptyList()

    private fun clearFoes(player: Player) {
        foes(player).forEach { player.world.remove(it) }
        player.attr.remove(foesKey)
    }

    private fun fight(player: Player, list: List<Pair<Int, Tile>>) {
        val added =
            list.mapNotNull { (id, tile) ->
                own(player, id, QuestFights.spawnTile(player, id, tile)).takeIf { player.world.spawn(it) }?.also { it.attack(player) }
            }
        player.attr[foesKey] = foes(player) + added
    }

    private fun wave(player: Player) =
        fight(player, List(WAVE) { Npcs.BASILISK to Tile(MARKET.x + it % 3 * 2 - 2, MARKET.z + it / 3 * 3 - 2, 0) } + (XNpcs.MONSTROUS_BASILISK to MARKET))

    fun marketPoints(player: Player) = player.attr[pointsKey] ?: 0

    /** The end of Brundt's talk (FremennikExiles.extraDialogue) calls resumeMarket: starting the wave here as well gave two. */
    fun startMarket(player: Player) = FremennikExiles.moveOn(player, ExilesTalk.MARKET_FIGHT)

    /** Brundt sends whoever left the market back into it; basilisks he ran away from are replaced by a new wave, his points stay. */
    fun resumeMarket(player: Player) {
        if (stage(player) !in ExilesTalk.MARKET_FIGHT until ExilesTalk.MARKET_DONE) return
        clearFoes(player)
        player.lockingQueue(TaskPriority.WEAK, lockState = LockState.FULL) {
            fadeTo(Tile(MARKET.x, MARKET.z - 3, 0))
            wave(player)
        }
    }

    fun clearMarket(player: Player) = clearFoes(player)

    /** The prison: Typhor first, then the Jormungand. */
    fun enterPrison(player: Player) {
        val stage = stage(player)
        if (stage !in ExilesTalk.DOOR_OPEN until ExilesTalk.JORMUNGAND_DEAD || foes(player).isNotEmpty()) return
        FremennikExiles.moveOn(player, ExilesTalk.PRISON)
        fight(player, listOf((if (stage < ExilesTalk.TYPHOR_DEAD) XNpcs.TYPHOR else XNpcs.JORMUNGAND) to PRISON))
        if (stage < ExilesTalk.PRISON) narrate(player, Npcs.BRUNDT_THE_CHIEFTAIN, ExilesTalk.PRISON_TALK)
    }

    fun onKilled(killer: Player, npc: Npc) {
        if (npc !== killer.attr[foesKey]?.firstOrNull { it === npc }) return
        val stage = stage(killer)
        when (npc.id) {
            XNpcs.BASILISK_YOUNGLING -> if (investigating(killer)) ExilesTalk.flag(killer, ExilesTalk.Flag.YOUNGLING_KILLED, true)
            Npcs.BASILISK, XNpcs.MONSTROUS_BASILISK -> {
                if (stage !in ExilesTalk.MARKET until ExilesTalk.MARKET_DONE) return
                val points = marketPoints(killer) + if (npc.id == XNpcs.MONSTROUS_BASILISK) 3 else 1
                killer.attr[pointsKey] = points
                if (points >= MARKET_TARGET) {
                    clearFoes(killer)
                    FremennikExiles.moveOn(killer, ExilesTalk.MARKET_DONE)
                    killer.message("You have held back the basilisk invasion. Speak to Brundt in the longhall.")
                } else if (foes(killer).none { it !== npc }) {
                    wave(killer)
                }
            }
            XNpcs.TYPHOR ->
                if (stage == ExilesTalk.PRISON) {
                    FremennikExiles.moveOn(killer, ExilesTalk.TYPHOR_DEAD)
                    fight(killer, listOf(XNpcs.JORMUNGAND to PRISON))
                    narrate(killer, XNpcs.JORMUNGAND, ExilesTalk.JORMUNGAND_WAKES)
                }
            XNpcs.JORMUNGAND ->
                if (stage in ExilesTalk.TYPHOR_DEAD until ExilesTalk.JORMUNGAND_DEAD) {
                    FremennikExiles.moveOn(killer, ExilesTalk.JORMUNGAND_DEAD)
                    narrate(killer, Npcs.BRUNDT_THE_CHIEFTAIN, ExilesTalk.JORMUNGAND_FALLS)
                }
        }
    }

    // ------------------------------------------------------------------------------------------- the lock

    /** How many runes are in the right place, and how many of the others belong elsewhere. */
    fun hints(guess: List<Int>, solution: List<Int>): Pair<Int, Int> {
        val right = guess.indices.count { guess[it] == solution[it] }
        val left = solution.filterIndexed { i, rune -> guess[i] != rune }.toMutableList()
        return right to guess.filterIndexed { i, rune -> solution[i] != rune }.count { left.remove(it) }
    }

    fun door(player: Player) {
        when (stage(player)) {
            in ExilesTalk.DOOR_OPEN until ExilesTalk.JORMUNGAND_DEAD -> enterPrison(player)
            in ExilesTalk.BOAT..ExilesTalk.DOOR_TOLD -> player.queue { lock(this) }
            else -> player.message("The door is sealed.")
        }
    }

    private suspend fun lock(task: QueueTask) {
        val player = task.player
        val solution = player.attr[lockKey] ?: List(LOCK_SLOTS) { player.world.random(RUNES.lastIndex) }.also { player.attr[lockKey] = it; player.attr[attemptsKey] = 0 }
        val guess = mutableListOf<Int>()
        while (guess.size < LOCK_SLOTS) {
            val slot = "Rune ${guess.size + 1} of $LOCK_SLOTS"
            val pick = task.options(*RUNES.take(3).toTypedArray(), "More runes...", title = slot)
            guess += if (pick in 1..3) pick - 1 else 2 + task.options(*RUNES.drop(3).toTypedArray(), title = slot)
        }
        if (stage(player) !in ExilesTalk.BOAT..ExilesTalk.DOOR_TOLD) return
        if (guess == solution) {
            player.attr.remove(lockKey)
            FremennikExiles.moveOn(player, ExilesTalk.DOOR_OPEN)
            return ExilesTalk.play(task, Npcs.BRUNDT_THE_CHIEFTAIN, ExilesTalk.DOOR_UNLOCKED)
        }
        val attempts = (player.attr[attemptsKey] ?: 0) + 1
        if (attempts > LOCK_ATTEMPTS) {
            player.attr.remove(lockKey)
            return player.message("You fail to open the doors and the lock resets.")
        }
        player.attr[attemptsKey] = attempts
        val (right, elsewhere) = hints(guess, solution)
        task.messageBox("${guess.joinToString(", ") { RUNES[it] }}: $right in the right place, $elsewhere in the wrong place. Attempt $attempts of $LOCK_ATTEMPTS.")
    }

    fun reset(player: Player) {
        listOf(pointsKey, attemptsKey).forEach { player.attr.remove(it) }
        player.attr.remove(lockKey)
        leave(player)
    }
}
