package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.MovementQueue
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedChunkSet
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.instance.InstancedMapAttribute
import gg.rsmod.game.model.instance.InstancedMapConfiguration
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.LunarDiplomacy
import gg.rsmod.plugins.content.skills.agility.animateLoc
import gg.rsmod.plugins.content.skills.agility.exactMoveFrom
import gg.rsmod.plugins.content.skills.woodcutting.AxeType
import kotlin.math.abs
import kotlin.random.Random

/**
 * QUESTS-VOLLEDIG: Lunar Diplomacy's Dream World (donor TSPS-241 LunarDream.js, itself from an rsprox capture of OSRS): a private copy of
 * the map around 1763,5087 on plane 2 with the Ethereal Being, six islands with a challenge each, and the fight against Me. Tiles in this
 * file are cache tiles; [at] and [source] translate. Progress is kept in the quest's own varbits, so it is saved with the account.
 */
object LunarDream {
    private const val PLANE = 2
    private const val DREAM_X = 1728
    private const val ARENA_X = 1792
    private const val BASE_Z = 5056
    private val ENTRY = 1763 to 5087
    private val EXIT = Tile(2074, 3911, 0)
    private val ARENA_ENTRY = 1839 to 5088
    private val ME_SPAWN = 1814 to 5088

    val BEING = Npcs.ETHEREAL_MAN
    val BEINGS = setOf(Npcs.ETHEREAL_MAN, Npcs.ETHEREAL_LADY)
    /** The Mimic's own npc has no options or name: every player sees one of [MIMIC_FORMS] (varbit [MIMIC_LOOK]), and those are clicked. */
    const val MIMIC = 4508
    private const val MIMIC_LOOK = 8241
    val MIMIC_FORMS = listOf(Npcs.ETHEREAL_MIMIC, Npcs.ETHEREAL_MIMIC_135)

    fun mimicHead(player: Player) = MIMIC_FORMS[player.getVarbit(MIMIC_LOOK).coerceIn(0, 1)]

    private val MES = setOf(Npcs.ME, Npcs.ME_4510)
    private val SPAWNS =
        mapOf(
            BEING to (1761 to 5087), Npcs.ETHEREAL_EXPERT to (1783 to 5079), Npcs.ETHEREAL_PERCEPTIVE to (1765 to 5112), Npcs.ETHEREAL_FLUKE to (1737 to 5068),
            MIMIC to (1770 to 5070), Npcs.ETHEREAL_NUMERATOR to (1786 to 5066), Npcs.ETHEREAL_GUIDE to (1734 to 5111),
        )

    /** Everyone with a conversation in the Dream World. */
    val SPEAKERS: Set<Int> = SPAWNS.keys + Npcs.ETHEREAL_LADY

    private const val V = "visiting-the-dream-world-"

    /** [done]: the varbit value once won, [done] + 1 once told to the Ethereal Being. */
    enum class Challenge(val prog: Int, val done: Int, val platform: Int, val centre: Pair<Int, Int>, val island: Pair<Int, Int>, val report: String, val praise: String, val told: String) {
        RACE(2409, 1, 16634, 1770 to 5088, 1785 to 5078, "talking-to-the-ethereal-being-after-winning-the-race", "Very, very good!", "tkYqSR"),
        NUMBER(2406, 6, 16633, 1768 to 5080, 1787 to 5067, "talking-to-ethereal-being-after-finishing-the-number-puzzle", "Exactly. By understanding others", "zLllWz"),
        EMOTE(2405, 5, 16632, 1765 to 5079, 1773 to 5070, "talking-to-the-ethereal-being-after-finishing-the-emote-challenge", "That seems about right to me.", "U-czsD"),
        DICE(2410, 5, 16637, 1751 to 5080, 1735 to 5069, "talking-to-the-ethereal-being-after-finishing-the-dice-puzzle", "Spot on.", "t1XUsL"),
        MEMORY(2408, 1, 16636, 1751 to 5095, 1736 to 5112, "talking-to-the-ethereal-being-after-finishing-the-memory-puzzle", "Bingo!", "kJyxCu"),
        TREE(2407, 1, 16635, 1764 to 5098, 1768 to 5112, "talking-to-the-ethereal-being-after-completing-the-woodcutting-trial", "I am very impressed.", "BQo8YI"),
    }

    private const val DICE_TARGET = 2411
    private val FLOOR = listOf(2412, 2413, 2414, 2415)
    private const val NUMBER_INTRO = 2416
    private const val NUMBER_SEQUENCE = 2417
    private const val TREE_INTRO = 2418
    private const val EMOTE_CAN = 2419
    private const val EMOTE_AT = 2420
    private const val NUMBER_INDEX = 2421
    private const val TREE_HIS = 2422
    private const val RACE_INTRO = 2424
    private const val TREE_HIS_PILE = 2425
    private const val TREE_MY_PILE = 2426
    private const val TREE_MINE = 2427
    private const val SPOKEN = 2429
    private val DICE = listOf(2399, 2400, 2401, 2402, 2403, 2404)
    private val VARBITS = Challenge.values().map { it.prog } + DICE + FLOOR + listOf(DICE_TARGET, 2416, 2417, 2418, 2419, 2420, 2421, 2422, 2424, 2425, 2426, 2427, 2428, 2429)

    class Emote(val tile: Pair<Int, Int>, val anim: Int, val line: String, val condition: String)

    val EMOTES =
        listOf(
            Emote(1769 to 5057, 860, "Well done!", "jWfih2"), // Cry
            Emote(1770 to 5064, 858, "Woo hoo!", "675j-9"), // Bow
            Emote(1773 to 5070, 866, "That's it!", "oumczS"), // Dance
            Emote(1766 to 5061, 863, "Nice one!", "AeddfT"), // Wave
            Emote(1773 to 5070, 857, "Yep, you've got it!", "eqgwkv"), // Think
        )

    val SEQUENCES =
        listOf(
            listOf(0, 1, 3, 4) to listOf(6, 7), listOf(1, 1, 1, 2, 1, 3, 1, 4) to listOf(1, 5), listOf(1, 1, 2, 2, 3) to listOf(3, 4),
            listOf(1, 1, 2, 3, 1, 1, 4) to listOf(5, 1), listOf(1, 2, 3) to listOf(4, 5), listOf(1, 3, 5) to listOf(7, 9),
            listOf(1, 4, 2, 5) to listOf(3, 6), listOf(1, 6, 2, 5) to listOf(3, 4), listOf(1, 9, 2, 8) to listOf(3, 7),
            listOf(2, 6, 3, 7) to listOf(4, 8), listOf(9, 7, 5) to listOf(3, 1), listOf(2, 3, 5, 6) to listOf(8, 9),
            listOf(3, 4, 2, 5) to listOf(1, 6), listOf(7, 3, 6, 2) to listOf(5, 1), listOf(9, 8, 7, 6) to listOf(5, 4), listOf(8, 6, 4) to listOf(2, 0),
        )
    private const val SEQUENCES_TO_WIN = 5
    private val DIGITS = listOf("Zero", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine")

    /** The dice stand on these tiles; each shows its number (1..6) or, after a roll, the opposite side. */
    val DICE_TILES = listOf(1735 to 5064, 1732 to 5060, 1739 to 5060, 1739 to 5067, 1732 to 5067, 1737 to 5063)
    val DICE_FLIPPED = listOf(5, 3, 1, 5, 3, 1)

    val COLUMNS = listOf(1731, 1734, 1737, 1740)
    private const val SOUTH_ROW = 5085
    private const val NORTH_ROW = 5106
    private const val NORTH_EDGE = 5108
    private const val SOUTH_EDGE = 5083
    val FLOOR_PATHS =
        listOf(
            listOf(220, 84, 116, 7), listOf(222, 82, 83, 112), listOf(224, 46, 42, 59), listOf(0, 206, 75, 120), listOf(14, 202, 74, 123),
            listOf(0, 206, 91, 112), listOf(14, 218, 115, 0), listOf(0, 206, 107, 56), listOf(119, 92, 192, 0), listOf(0, 3, 58, 238),
        )

    private val RACE_START = 1785 to 5081
    private val EXPERT_START = 1782 to 5081
    private const val RACE_FINISH = 5107
    private val MY_TREES = setOf(1749 to 5110, 1749 to 5112, 1751 to 5108, 1751 to 5114)
    private val HIS_TREES = listOf(1767 to 5113, 1768 to 5112, 1767 to 5110, 1768 to 5110)
    private val MY_PILE = 1759 to 5110
    private val HIS_PILE = 1760 to 5113
    private const val LOGS_TO_WIN = 20

    private val ALL_TOLD = setOf("dAdHHT", "hJaZXC", "wVQR7j", "bnzkn0", "EGce4M", "8KkPgr")
    private val CONTINUES = setOf("N5TggJ", "MVfi59", "5yDZWh", "ryda55", "EZWPaK", "h8X6ps")
    private const val CONTINUED = V + "continued-conversation-with-the-ethereal-being-after-finishing-all-the-challenges"

    private class Race {
        var go = false
        var fails = 0
        var ticks = 0
        var expertZ = EXPERT_START.second
        var jumping = false
    }

    private class Trees {
        var mine = 0
        var his = 0
    }

    private class Visit(val map: InstancedMap, val baseX: Int) {
        val npcs = mutableMapOf<Int, Npc>()
        var me: Npc? = null
        var busy = false
        var platform: Challenge? = null
        var back: Challenge? = null
        var race: Race? = null
        var emote = -1
        var emoteAsked = false
        var emoteAnswered = false
        var emoteAccepted = false
        var trees: Trees? = null
        var fight = false
        var battle = 0
    }

    private val visitKey = AttributeKey<Visit>()

    private fun visit(player: Player): Visit? = player.attr[visitKey]

    fun inDream(player: Player): Boolean = visit(player) != null

    /** OSRS Wiki quick guide: "Cannot equip any different equipment when fighting Me". */
    fun fightsMe(player: Player): Boolean = visit(player)?.me != null

    private fun Visit.tile(at: Pair<Int, Int>) = Tile(map.area.bottomLeftX + at.first - baseX, map.area.bottomLeftZ + at.second - BASE_Z, PLANE)

    private fun Visit.source(tile: Tile) = (tile.x - map.area.bottomLeftX + baseX) to (tile.z - map.area.bottomLeftZ + BASE_Z)

    private fun stage(player: Player) = LunarDiplomacy.stage(player)

    fun won(player: Player, challenge: Challenge) = player.getVarbit(challenge.prog) >= challenge.done

    private fun told(player: Player, challenge: Challenge) = player.getVarbit(challenge.prog) > challenge.done

    fun allWon(player: Player) = Challenge.values().all { won(player, it) }

    private fun allTold(player: Player) = Challenge.values().all { told(player, it) }

    private fun waiting(player: Player) = Challenge.values().firstOrNull { won(player, it) && !told(player, it) }

    fun hasAxe(player: Player) = AxeType.values().any { player.inventory.contains(it.item) || player.equipment.contains(it.item) }

    fun journalExtra(player: Player): List<String> =
        if (stage(player) == LunarTalk.BEING) Challenge.values().filter { won(player, it) }.let { listOf("I have won ${it.size} of the 6 challenges.") } else emptyList()

    // ------------------------------------------------------------------------------------------- visits

    private fun allocate(player: Player, baseX: Int): InstancedMap? {
        val chunks = InstancedChunkSet.Builder()
        for (x in 0 until 8) for (z in 0 until 8) for (plane in 0..3) chunks.set(x, z, plane, copy = Tile(baseX + x * 8, BASE_Z + z * 8, plane))
        val config = InstancedMapConfiguration.Builder().setExitTile(EXIT).addAttribute(InstancedMapAttribute.MANAGED_LIFETIME).build()
        return player.world.instanceAllocator.allocate(player.world, chunks.build(), config)
    }

    /** Runs [action] after [ticks], unless the player left this visit; independent of the conversations. */
    private fun later(player: Player, visit: Visit, ticks: Int, action: () -> Unit) {
        player.world.queue {
            wait(ticks)
            if (visit(player) === visit) action()
        }
    }

    private fun lock(player: Player, on: Boolean) {
        player.stopMovement()
        player.lock = if (on) LockState.FULL else LockState.NONE
    }

    private fun spawn(player: Player, visit: Visit, id: Int, at: Pair<Int, Int>): Npc {
        val npc = Npc(player, id, visit.tile(at), player.world).apply { respawnOverride = false; walkRadius = 0 }
        player.world.spawn(npc)
        return npc
    }

    private fun open(player: Player, baseX: Int, entry: Pair<Int, Int>): Visit? {
        val map = allocate(player, baseX) ?: return null
        close(player)
        val visit = Visit(map, baseX)
        player.attr[visitKey] = visit
        player.moveTo(visit.tile(entry)) // NOT-QUEST-TRAVEL: inside the dream, or waking up where it began
        return visit
    }

    /** Removes the visit's npcs and map; the player has left it, or leaves now. */
    private fun close(player: Player) {
        val visit = visit(player) ?: return
        player.attr.remove(visitKey)
        (visit.npcs.values + listOfNotNull(visit.me)).forEach { if (it.isSpawned()) player.world.remove(it) }
        dropLogs(player)
        player.world.queue {
            wait(2)
            player.world.instanceAllocator.release(player.world, visit.map)
        }
    }

    fun enter(player: Player) {
        if (inDream(player)) return
        player.lockingQueue(lockState = LockState.FULL) {
            player.graphic(1290)
            player.playJingle(96)
            wait(3)
            if (!dream(player)) {
                player.inventory.add(Items.SOAKED_KINDLING)
                player.message("The Dream World is out of reach for now. Try again in a moment.")
                return@lockingQueue
            }
            if (stage(player) < LunarTalk.DREAM) LunarDiplomacy.moveOn(player, LunarTalk.DREAM)
            player.animate(4191)
            wait(3)
            player.forceChat("Huh? Where am I?")
        }
    }

    private fun dream(player: Player): Boolean {
        val visit = open(player, DREAM_X, ENTRY) ?: return false
        SPAWNS.forEach { (id, at) -> visit.npcs[id] = spawn(player, visit, id, at) }
        listOf(EMOTE_AT, EMOTE_CAN).forEach { player.setVarbit(it, 0) }
        if (!won(player, Challenge.EMOTE)) player.setVarbit(Challenge.EMOTE.prog, 0)
        cleanDice(player)
        if (!won(player, Challenge.TREE)) resetTrees(player)
        player.world.queue {
            while (visit(player) === visit) {
                wait(1)
                if (visit(player) === visit) tick(player, visit)
            }
        }
        return true
    }

    /** The lectern "My life", at the end of its text. */
    private suspend fun wake(task: QueueTask, player: Player) {
        if (!inDream(player)) return
        player.playSound(2425)
        task.wait(3)
        LunarWorld.extinguish(player)
        close(player)
        player.moveTo(EXIT) // NOT-QUEST-TRAVEL: inside the dream, or waking up where it began
        player.animate(4191)
    }

    /** A death or a teleport by staff: the visit ends where the player is; a logout puts him by the brazier. */
    fun leave(player: Player, logout: Boolean) {
        if (!inDream(player)) return
        LunarWorld.extinguish(player)
        close(player)
        if (logout) player.moveTo(EXIT) // NOT-QUEST-TRAVEL: inside the dream, or waking up where it began
    }

    fun reset(player: Player) {
        if (inDream(player)) {
            close(player)
            player.moveTo(EXIT) // NOT-QUEST-TRAVEL: inside the dream, or waking up where it began
        }
        VARBITS.forEach { player.setVarbit(it, 0) }
    }

    private fun tick(player: Player, visit: Visit) {
        if (visit.map !== player.world.instanceAllocator.getMap(player.tile)) return leave(player, logout = false)
        visit.race?.let { if (it.go) raceTick(player, visit, it) }
    }

    private fun tell(player: Player, npc: Int, variant: String) {
        player.queue { LunarTalk.play(this, npc, V + variant) }
    }

    // ------------------------------------------------------------------------------------------- platforms

    fun step(player: Player, platform: GameObject) {
        val visit = visit(player) ?: return
        val challenge = Challenge.values().firstOrNull { it.platform == platform.id } ?: return
        if (visit.busy) return
        if (visit.source(platform.tile) == challenge.island) {
            if (challenge == Challenge.TREE && visit.trees != null) return tell(player, Npcs.ETHEREAL_PERCEPTIVE, "leaving-the-area-before-finishing-the-competition")
            if (challenge == Challenge.EMOTE && !won(player, challenge)) emoteRound(player, visit, -1)
            if (challenge == Challenge.RACE) endRace(visit)
            return fly(player, visit, challenge, out = false)
        }
        if (waiting(player) != null) {
            visit.platform = challenge
            return tell(player, BEING, "trying-to-step-on-a-spring-platform-from-the-center-island-after-just-finishing-a-challenge")
        }
        if (won(player, challenge)) return tell(player, BEING, "trying-to-step-on-a-spring-platform-to-an-already-completed-island")
        if (challenge == Challenge.MEMORY) FLOOR_PATHS.random().forEachIndexed { i, rows -> player.setVarbit(FLOOR[i], rows) }
        if (challenge == Challenge.TREE) player.setVarbit(TREE_INTRO, 0)
        animateLoc(player.world, platform, 4359)
        fly(player, visit, challenge, out = true)
    }

    private fun fly(player: Player, visit: Visit, challenge: Challenge, out: Boolean) {
        if (visit.busy) return
        visit.busy = true
        visit.back = null
        lock(player, true)
        if (out) player.moveTo(visit.tile(challenge.centre)) // NOT-QUEST-TRAVEL: inside the dream, or waking up where it began
        player.animate(4365)
        player.playSound(1694)
        later(player, visit, 4) {
            player.moveTo(visit.tile(if (out) challenge.island else challenge.centre)) // NOT-QUEST-TRAVEL: inside the dream, or waking up where it began
            player.animate(4367)
            player.playSound(1695)
        }
        later(player, visit, 6) {
            lock(player, false)
            visit.busy = false
        }
    }

    // ------------------------------------------------------------------------------------------- race

    private fun startRace(player: Player, visit: Visit) {
        endRace(visit)
        player.setVarbit(RACE_INTRO, 1)
        val race = Race().also { visit.race = it }
        val expert = visit.npcs[Npcs.ETHEREAL_EXPERT]
        lock(player, true)
        player.moveTo(visit.tile(RACE_START)) // NOT-QUEST-TRAVEL: inside the dream, or waking up where it began
        expert?.moveTo(visit.tile(EXPERT_START))
        listOf(4 to "On your marks!", 7 to "Get set!", 10 to "Go !!!").forEach { (ticks, line) ->
            later(player, visit, ticks) {
                if (visit.race !== race) return@later
                expert?.forceChat(line)
                if (ticks == 10) {
                    race.go = true
                    lock(player, false)
                }
            }
        }
    }

    private fun endRace(visit: Visit) {
        visit.race = null
        visit.npcs[Npcs.ETHEREAL_EXPERT]?.moveTo(visit.tile(EXPERT_START))
    }

    private fun raceTick(player: Player, visit: Visit, race: Race) {
        race.ticks++
        val (x, z) = visit.source(player.tile)
        if (!race.jumping && z >= RACE_FINISH && x >= 1783) return finishRace(player, visit, true)
        if (race.expertZ < RACE_FINISH && race.ticks % 4 == 0) {
            race.expertZ++
            // His lane is closed on the map (every tile from 5082 up): a path would leave him standing at the start, so he steps through.
            visit.npcs[Npcs.ETHEREAL_EXPERT]?.walkPath(
                java.util.ArrayDeque(listOf(visit.tile(EXPERT_START.first to race.expertZ))), MovementQueue.StepType.NORMAL, detectCollision = false,
            )
        }
        if (race.expertZ >= RACE_FINISH && !race.jumping) finishRace(player, visit, false)
    }

    private fun finishRace(player: Player, visit: Visit, won: Boolean) {
        endRace(visit)
        lock(player, false)
        player.moveTo(visit.tile(RACE_START)) // NOT-QUEST-TRAVEL: inside the dream, or waking up where it began
        if (won) {
            if (!won(player, Challenge.RACE)) player.setVarbit(Challenge.RACE.prog, 1)
            player.playJingle(95)
        }
        tell(player, Npcs.ETHEREAL_EXPERT, if (won) "winning-the-race" else "losing-the-race")
    }

    /** The hurdles lie across the player's lane, three tiles wide, jumped northwards. */
    fun hurdle(player: Player, hurdle: GameObject) {
        val visit = visit(player) ?: return
        val race = visit.race ?: return tell(player, Npcs.ETHEREAL_EXPERT, "trying-to-jump-the-hurdle-without-talking-to-the-ethereal-expert")
        val (hx, hz) = visit.source(hurdle.tile)
        val (x, z) = visit.source(player.tile)
        if (!race.go || race.jumping || z != hz - 1 || x !in hx..hx + 2) return
        race.jumping = true
        val passed = Random.nextDouble() < (0.55 + player.skills.getCurrentLevel(Skills.AGILITY) / 250.0).coerceAtMost(0.95)
        player.lockingQueue(lockState = LockState.FULL) {
            player.playSound(1696)
            player.animate(if (passed) 4380 else 4381)
            if (passed) {
                exactMoveFrom(this, player, visit.tile(x to hz + 1), delay = 90)
                wait(1)
            } else {
                player.graphic(720, 92)
                wait(3)
                player.hit(8)
                race.fails++
            }
            race.jumping = false
            if (race.fails >= 3 && visit.race === race) finishRace(player, visit, false)
        }
    }

    // ------------------------------------------------------------------------------------------- emotes

    private fun emoteRound(player: Player, visit: Visit, round: Int) {
        visit.emote = round
        visit.emoteAsked = false
        visit.emoteAnswered = false
        player.setVarbit(EMOTE_AT, round + 1)
        player.setVarbit(EMOTE_CAN, 0)
        visit.npcs[MIMIC]?.moveTo(visit.tile(EMOTES.getOrNull(round)?.tile ?: SPAWNS.getValue(MIMIC)))
    }

    /** Talking to the Mimic during the game makes it show its emote; true when it did. */
    fun mimicShows(player: Player): Boolean {
        val visit = visit(player) ?: return false
        val emote = EMOTES.getOrNull(visit.emote) ?: return false
        later(player, visit, 1) {
            visit.emoteAsked = true
            player.setVarbit(EMOTE_CAN, 1)
            visit.npcs[MIMIC]?.let {
                it.facePawn(player)
                it.animate(emote.anim)
            }
        }
        return true
    }

    /** The player's own emote (EmotesTab.performEmote). */
    fun emoted(player: Player, anim: Int) {
        val visit = visit(player) ?: return
        val emote = EMOTES.getOrNull(visit.emote) ?: return
        if (!visit.emoteAsked || visit.emoteAnswered) return
        val right = anim == emote.anim
        visit.npcs[MIMIC]?.animate(if (right) 855 else 856)
        visit.emoteAnswered = right
        if (!right) {
            visit.emoteAsked = false
            player.setVarbit(EMOTE_CAN, 0)
        }
        tell(player, MIMIC, if (right) "using-the-correct-emote" else "using-the-wrong-emote")
    }

    // ------------------------------------------------------------------------------------------- numbers

    private fun newSequence(player: Player) {
        player.setVarbit(NUMBER_INDEX, 0)
        player.setVarbit(NUMBER_SEQUENCE, SEQUENCES.indices.filter { it != player.getVarbit(NUMBER_SEQUENCE) }.random())
    }

    private fun sequenceText(player: Player, extra: Int = 0) = SEQUENCES[player.getVarbit(NUMBER_SEQUENCE)].let { (shown, answers) -> (shown + answers.take(extra)).joinToString(", ") }

    fun press(player: Player, digit: Int) {
        val visit = visit(player) ?: return
        if (player.getVarbit(NUMBER_INTRO) != 1) return tell(player, Npcs.ETHEREAL_NUMERATOR, "trying-to-press-numbers-before-talking-to-the-ethereal-numerator")
        if (visit.busy) return
        visit.busy = true
        player.animate(832)
        later(player, visit, 2) {
            visit.busy = false
            player.forceChat("${DIGITS[digit]}!")
            player.playSound(1698)
            if (!won(player, Challenge.NUMBER)) answer(player, digit)
        }
    }

    private fun answer(player: Player, digit: Int) {
        val index = player.getVarbit(NUMBER_INDEX)
        if (digit != SEQUENCES[player.getVarbit(NUMBER_SEQUENCE)].second[index]) {
            newSequence(player)
            return tell(player, Npcs.ETHEREAL_NUMERATOR, "pressing-numbers-picking-the-wrong-number")
        }
        if (index == 0) {
            player.setVarbit(NUMBER_INDEX, 1)
            return tell(player, Npcs.ETHEREAL_NUMERATOR, "pressing-numbers-picking-the-first-right-number")
        }
        val done = player.getVarbit(Challenge.NUMBER.prog) + 1
        if (done >= SEQUENCES_TO_WIN) {
            player.setVarbit(Challenge.NUMBER.prog, Challenge.NUMBER.done)
            player.playJingle(95)
            return tell(player, Npcs.ETHEREAL_NUMERATOR, "finishing-the-last-sequence")
        }
        player.setVarbit(Challenge.NUMBER.prog, done)
        newSequence(player)
        tell(player, Npcs.ETHEREAL_NUMERATOR, "pressing-numbers-picking-the-second-right-number")
    }

    // ------------------------------------------------------------------------------------------- dice

    fun diceTotal(values: List<Int>) = values.withIndex().sumOf { (die, value) -> (die + value) % 6 + 1 }

    /** 12..30 without 21 (what all six show at the start) and without the previous one. */
    private fun newTarget(player: Player): Int = (12..30).filter { it != 21 && it != player.getVarbit(DICE_TARGET) }.random().also { player.setVarbit(DICE_TARGET, it) }

    /** A die shows its own number or the opposite side; the rubbed-out symbols of the Lady Zay share bits with the first two (10 = no side). */
    fun cleanDice(player: Player) =
        DICE.forEachIndexed { index, varbit -> if (player.getVarbit(varbit) !in setOf(0, DICE_FLIPPED[index])) player.setVarbit(varbit, 0) }

    fun roll(player: Player, die: GameObject) {
        val visit = visit(player) ?: return
        val index = DICE_TILES.indexOf(visit.source(die.tile))
        if (index < 0 || visit.busy || won(player, Challenge.DICE)) return
        if (player.getVarbit(DICE_TARGET) == 0) return tell(player, Npcs.ETHEREAL_FLUKE, "trying-to-roll-dice-before-talking-to-the-ethereal-fluke")
        visit.busy = true
        lock(player, true)
        val next = if (player.getVarbit(DICE[index]) == 0) DICE_FLIPPED[index] else 0
        player.animate(423)
        player.playSound(1691)
        later(player, visit, 1) {
            player.setVarbit(DICE[index], 6)
            animateLoc(player.world, die, 4360)
            player.playSound(1693)
        }
        later(player, visit, 3) {
            player.setVarbit(DICE[index], next)
            animateLoc(player.world, die, 4361)
        }
        later(player, visit, 5) {
            visit.busy = false
            lock(player, false)
            checkDice(player, visit)
        }
    }

    private fun checkDice(player: Player, visit: Visit) {
        if (diceTotal(DICE.map { player.getVarbit(it) }) != player.getVarbit(DICE_TARGET)) return
        val rounds = player.getVarbit(Challenge.DICE.prog) + 1
        player.setVarbit(Challenge.DICE.prog, rounds)
        if (rounds >= Challenge.DICE.done) {
            player.playJingle(95)
            return tell(player, Npcs.ETHEREAL_FLUKE, "finishing-the-dice-puzzle")
        }
        DICE.forEach { player.setVarbit(it, 0) }
        val line = "The next number is: ${newTarget(player)}"
        player.message(line)
        visit.npcs[Npcs.ETHEREAL_FLUKE]?.forceChat("Well done! $line")
        tell(player, Npcs.ETHEREAL_FLUKE, "getting-the-right-number")
    }

    // ------------------------------------------------------------------------------------------- memory

    fun isPath(path: List<Int>, x: Int, z: Int): Boolean {
        val column = COLUMNS.indexOf(x)
        return column >= 0 && z in SOUTH_ROW..NORTH_ROW && (z - SOUTH_ROW) % 3 == 0 && path[column] shr (z - SOUTH_ROW) / 3 and 1 == 1
    }

    /** The puffs lie three tiles apart, the edges two from the outer rows: from the north edge to the south one. */
    fun jump(player: Player, puff: GameObject) {
        val visit = visit(player) ?: return
        if (visit.busy) return
        val (x, z) = visit.source(player.tile)
        val (tx, tz) = visit.source(puff.tile)
        if (puff.id == Objs.PLATFORM_EDGE && tz == NORTH_EDGE) return
        if (x != tx && z != tz) return tell(player, Npcs.ETHEREAL_GUIDE, "attempting-to-jump-diagonally-between-clouds")
        if (abs(x - tx) + abs(z - tz) != (if (z == NORTH_EDGE || tz == SOUTH_EDGE) 2 else 3)) return player.message("I can't reach that!")
        visit.busy = true
        player.lockingQueue(lockState = LockState.FULL) {
            player.faceTile(puff.tile)
            wait(1)
            player.animate(3067)
            exactMoveFrom(this, player, puff.tile, delay = 53)
            player.playSound(if (tz == SOUTH_EDGE) 2461 else 1697)
            if (tz == SOUTH_EDGE) {
                visit.busy = false
                if (!won(player, Challenge.MEMORY)) player.setVarbit(Challenge.MEMORY.prog, 1)
                player.playJingle(95)
                return@lockingQueue tell(player, Npcs.ETHEREAL_GUIDE, "reaching-the-end-of-the-path")
            }
            if (!isPath(FLOOR.map { player.getVarbit(it) }, tx, tz)) {
                wait(2)
                animateLoc(player.world, puff, 4363)
                player.animate(4366)
                wait(3)
                animateLoc(player.world, puff, 4364)
                player.animate(-1)
                player.moveTo(visit.tile(Challenge.MEMORY.island)) // NOT-QUEST-TRAVEL: inside the dream, or waking up where it began
            }
            visit.busy = false
        }
    }

    // ------------------------------------------------------------------------------------------- trees

    private fun resetTrees(player: Player) = listOf(TREE_HIS, TREE_HIS_PILE, TREE_MY_PILE, TREE_MINE).forEach { player.setVarbit(it, 0) }

    private fun dropLogs(player: Player) {
        player.inventory.remove(Items.DREAM_LOG, player.inventory.getItemCount(Items.DREAM_LOG))
    }

    private fun startTrees(player: Player, visit: Visit) {
        if (visit.trees != null || won(player, Challenge.TREE)) return
        resetTrees(player)
        dropLogs(player)
        val game = Trees().also { visit.trees = it }
        hisTrip(player, visit, game, 39)
    }

    /** One round of the Ethereal Perceptive: he fells a tree and brings two logs, every 50 ticks after the first. */
    private fun hisTrip(player: Player, visit: Visit, game: Trees, ticks: Int) {
        val him = visit.npcs[Npcs.ETHEREAL_PERCEPTIVE] ?: return
        val stand = HIS_TREES.random()
        fun on(before: Int, action: () -> Unit) = later(player, visit, ticks - before) { if (visit.trees === game) action() }
        on(35) { him.walkTo(visit.tile(stand)) }
        on(25) { him.animate(879) }
        on(20) {
            him.animate(-1)
            him.walkTo(visit.tile(1763 to 5112))
        }
        on(10) { him.walkTo(visit.tile(1761 to 5113)) }
        on(0) {
            game.his += 2
            him.forceChat("Dat's two more logs from dem troys.")
            him.animate(832)
            player.message("He's collected: ${game.his} logs so far!")
            player.setVarbit(TREE_HIS, game.his)
            player.setVarbit(TREE_HIS_PILE, (game.his / 2).coerceAtMost(9))
            if (game.his < LOGS_TO_WIN) return@on hisTrip(player, visit, game, 50)
            stopTrees(player, visit)
            tell(player, Npcs.ETHEREAL_PERCEPTIVE, "losing-the-competition")
        }
    }

    private fun stopTrees(player: Player, visit: Visit) {
        visit.trees = null
        resetTrees(player)
        dropLogs(player)
    }

    fun chop(player: Player, tree: GameObject) {
        val visit = visit(player) ?: return
        val game = visit.trees
        if (game == null) {
            if (!won(player, Challenge.TREE)) tell(player, Npcs.ETHEREAL_PERCEPTIVE, "trying-to-cut-the-dream-tree-before-talking-to-the-ethereal-perceptive")
            return
        }
        if (visit.source(tree.tile) !in MY_TREES) return tell(player, Npcs.ETHEREAL_PERCEPTIVE, "during-the-competition-trying-to-chop-his-trees")
        val axe = AxeType.values().filter { (player.inventory.contains(it.item) || player.equipment.contains(it.item)) && player.skills.getCurrentLevel(Skills.WOODCUTTING) >= it.level }.maxByOrNull { it.level }
        if (axe == null) return player.message("You need an axe to chop down this tree.")
        if (player.inventory.isFull) return player.message("Your inventory is too full to hold any more logs.")
        player.queue {
            repeat(7) {
                if (visit.trees !== game || !player.world.isSpawned(tree)) return@queue
                player.animate(axe.animation)
                player.playSound(1702)
                wait(1)
            }
            player.animate(-1)
            if (visit.trees !== game || !player.world.isSpawned(tree) || player.inventory.add(Items.DREAM_LOG).hasFailed()) return@queue
            player.message("You get some strange logs.")
            player.world.spawnTemporaryObject(DynamicObject(Objs.DREAM_TREE_STUMP, tree.type, tree.rot, tree.tile), 39, DynamicObject(tree))
        }
    }

    fun deposit(player: Player, pile: GameObject) {
        val visit = visit(player) ?: return
        val at = visit.source(pile.tile)
        if (at == HIS_PILE) return player.message("That's the woodcutter's pile. Why help him?")
        if (at != MY_PILE) return
        val logs = player.inventory.getItemCount(Items.DREAM_LOG)
        if (logs == 0) return player.message("You have no logs.")
        val game = visit.trees ?: return
        player.inventory.remove(Items.DREAM_LOG, logs)
        game.mine += logs
        player.setVarbit(TREE_MINE, game.mine.coerceAtMost(63))
        player.setVarbit(TREE_MY_PILE, (game.mine / 2).coerceAtMost(9))
        if (game.mine < LOGS_TO_WIN) return player.message("You deposited $logs logs, giving you ${game.mine} in total.")
        visit.trees = null
        player.setVarbit(Challenge.TREE.prog, 1)
        player.playJingle(95)
        tell(player, Npcs.ETHEREAL_PERCEPTIVE, "winning-the-competition")
    }

    // ------------------------------------------------------------------------------------------- Me

    private fun startFight(player: Player) {
        if (!inDream(player) || visit(player)?.me != null || stage(player) != LunarTalk.FIGHT) return
        player.lockingQueue(lockState = LockState.FULL) {
            player.playSound(2425)
            wait(3)
            val visit = open(player, ARENA_X, ARENA_ENTRY) ?: return@lockingQueue player.message("Not yet. Try again in a moment.")
            val me = spawn(player, visit, if (player.appearance.gender.isMale()) Npcs.ME else Npcs.ME_4510, ME_SPAWN)
            visit.me = me
            wait(1)
            me.attack(player)
            rounds(player, visit, me)
        }
    }

    /** Every 30 ticks both are moved; now and then Me speaks. */
    private fun rounds(player: Player, visit: Visit, me: Npc) {
        fun fighting() = me.isSpawned() && !me.isDead()
        player.world.queue {
            while (visit(player) === visit && fighting()) {
                wait(10)
                if (visit(player) !== visit || !fighting()) return@queue
                if (Random.nextInt(3) == 0) {
                    me.forceChat("Are you me? Am I you?")
                    wait(3)
                    if (visit(player) === visit && fighting()) player.forceChat("Leave me alone... Me...")
                }
                wait(17)
                if (visit(player) !== visit || !fighting()) return@queue
                player.message("You've been teleported for some unknown reason...")
                val odd = visit.battle++ % 2 == 0
                player.graphic(111, 92)
                me.graphic(111, 92)
                player.moveTo(visit.tile(if (odd) 1829 to 5082 else 1829 to 5095)) // NOT-QUEST-TRAVEL: inside the dream, or waking up where it began
                me.moveTo(visit.tile(if (odd) 1818 to 5096 else 1817 to 5080))
                me.attack(player)
            }
        }
    }

    fun onKilled(player: Player, npc: Npc) {
        val visit = visit(player) ?: return
        if (npc.id !in MES || visit.me !== npc) return
        if (stage(player) == LunarTalk.FIGHT) LunarDiplomacy.moveOn(player, LunarTalk.DEFEATED)
        player.lockingQueue(lockState = LockState.FULL) {
            player.playJingle(96)
            wait(3)
            if (!dream(player)) {
                leave(player, logout = true)
            } else {
                player.animate(4191)
            }
        }
    }

    // ------------------------------------------------------------------------------------------- conversations (LunarTalk's hooks)

    fun answers(player: Player, npc: Int) = inDream(player) && npc in SPEAKERS

    fun variant(player: Player, npc: Int): String? {
        val visit = visit(player) ?: return null
        val name =
            when (npc) {
                in BEINGS -> being(player)
                Npcs.ETHEREAL_EXPERT -> if (visit.race != null) "talking-to-the-ethereal-expert-during-the-race" else "talking-to-the-ethereal-expert"
                MIMIC -> "talking-to-the-ethereal-mimic"
                Npcs.ETHEREAL_NUMERATOR -> if (player.getVarbit(NUMBER_INTRO) == 1) "talking-to-ethereal-numerator-after-receiving-a-sequence" else "talking-to-the-ethereal-numerator"
                Npcs.ETHEREAL_FLUKE -> if (player.getVarbit(DICE_TARGET) > 0) "talking-to-the-ethereal-fluke-again" else "talking-to-the-ethereal-fluke"
                Npcs.ETHEREAL_GUIDE -> "talking-to-the-ethereal-guide"
                Npcs.ETHEREAL_PERCEPTIVE ->
                    when {
                        visit.trees != null -> "during-the-competition-talking-to-the-ethereal-perceptive-during-the-competition"
                        player.getVarbit(TREE_INTRO) == 1 -> "talking-to-the-ethereal-perceptive-again"
                        else -> "talking-to-the-ethereal-perceptive"
                    }
                else -> return null
            }
        return V + name
    }

    private fun being(player: Player): String {
        val stage = stage(player)
        return when {
            stage >= LunarTalk.DEFEATED -> "talking-to-the-ethereal-being-after-defeating-me"
            stage >= LunarTalk.FIGHT -> "talking-to-the-ethereal-being-after-learning-about-the-final-challenge"
            stage < LunarTalk.BEING -> "talking-to-the-ethereal-being-in-the-dream-world"
            waiting(player) != null -> waiting(player)!!.report
            allTold(player) -> CONTINUED.removePrefix(V)
            Challenge.values().any { told(player, it) } -> "talking-to-the-ethereal-being-after-completing-some-trials"
            else -> "talking-to-the-ethereal-being-again"
        }
    }

    fun condition(player: Player, id: String): Boolean? {
        val visit = visit(player) ?: return null
        return when {
            id == "0qwE7F" -> visit.platform == Challenge.EMOTE
            id == "3Cg30p" -> true
            id in ALL_TOLD -> allTold(player)
            else -> Challenge.values().firstOrNull { it.told == id }?.let { told(player, it) } ?: EMOTES.indexOfFirst { it.condition == id }.takeIf { it >= 0 }?.let { it == visit.emote }
        }
    }

    fun choice(player: Player, npc: Int, option: String): Boolean {
        val visit = visit(player) ?: return false
        when {
            npc == Npcs.ETHEREAL_EXPERT && option == "Ok." && visit.race != null -> startRace(player, visit)
            npc == MIMIC && option == "Suppose I may as well have a go." -> visit.emoteAccepted = true
            npc == Npcs.ETHEREAL_PERCEPTIVE && option == "That's ok." -> {
                stopTrees(player, visit)
                fly(player, visit, Challenge.TREE, out = false)
            }
        }
        return true
    }

    suspend fun action(task: QueueTask, player: Player, id: String, text: String): Boolean {
        val visit = visit(player) ?: return false
        when (id) {
            "UGBC3o", "4ew6ZW" -> player.message(sequenceText(player))
            "9KMyyp", "EJZ-fm" -> {}
            "hCGtYM" -> player.message(text.replace("[number]", player.getVarbit(DICE_TARGET).toString()))
            "LWBOM9" -> {
                player.message("Go go go!")
                startTrees(player, visit)
            }
            "YcUAR4" -> startRace(player, visit)
            in CONTINUES -> LunarTalk.play(task, BEING, CONTINUED)
            else -> return false
        }
        return true
    }

    /** After the player clicked through [text]; true = this npc belongs to the dream. */
    suspend fun line(task: QueueTask, player: Player, npc: Int, text: String): Boolean {
        val visit = visit(player) ?: return false
        if (text.startsWith("'It was in the age of the fifth")) {
            wake(task, player)
            return true
        }
        when (npc) {
            in BEINGS -> beingLine(player, text)
            Npcs.ETHEREAL_EXPERT -> if (text.endsWith("Now be gone!") && won(player, Challenge.RACE)) fly(player, visit, Challenge.RACE, out = false)
            Npcs.ETHEREAL_NUMERATOR ->
                if (text.startsWith("Erm, ok, I can't turn down") && player.getVarbit(NUMBER_INTRO) != 1) {
                    player.setVarbit(NUMBER_INTRO, 1)
                    newSequence(player)
                } else if (text == "Off you go!" && won(player, Challenge.NUMBER)) {
                    fly(player, visit, Challenge.NUMBER, out = false)
                }
            Npcs.ETHEREAL_FLUKE ->
                if (text == "Ok..." && player.getVarbit(DICE_TARGET) == 0) {
                    newTarget(player)
                } else if (text == "Ok, back you go!" && won(player, Challenge.DICE)) {
                    fly(player, visit, Challenge.DICE, out = false)
                }
            MIMIC -> mimicLine(player, visit, text)
            Npcs.ETHEREAL_GUIDE -> if (text.startsWith("Very deep!") && won(player, Challenge.MEMORY)) fly(player, visit, Challenge.MEMORY, out = false)
            Npcs.ETHEREAL_PERCEPTIVE ->
                when {
                    text == "Wew ya." -> player.setVarbit(TREE_INTRO, 1)
                    text.startsWith("We ow you gonna chop dem troys?") -> if (!hasAxe(player)) player.inventory.add(Items.BRONZE_HATCHET)
                    text.endsWith("Now off ya go!") && won(player, Challenge.TREE) || text.startsWith("Ah new ya wud.") -> fly(player, visit, Challenge.TREE, out = false)
                }
        }
        return true
    }

    private fun beingLine(player: Player, text: String) {
        val stage = stage(player)
        when {
            text == "Good point." && stage < LunarTalk.BEING -> LunarDiplomacy.moveOn(player, LunarTalk.BEING)
            text == "Would you like to face your final challenge?" && stage == LunarTalk.BEING && allTold(player) -> LunarDiplomacy.moveOn(player, LunarTalk.FIGHT)
            text == "Of course. I'm ready." && stage == LunarTalk.FIGHT -> startFight(player)
            else ->
                Challenge.values().firstOrNull { text.startsWith(it.praise) && won(player, it) && !told(player, it) }?.let {
                    player.setVarbit(it.prog, it.done + 1)
                    player.setVarbit(SPOKEN, 0)
                }
        }
    }

    private fun mimicLine(player: Player, visit: Visit, text: String) {
        when {
            text == "Follow!" && visit.emoteAccepted -> {
                visit.emoteAccepted = false
                visit.npcs[MIMIC]?.animate(863)
                later(player, visit, 2) { emoteRound(player, visit, 0) }
            }
            text == "Ok, back you go!" && won(player, Challenge.EMOTE) -> fly(player, visit, Challenge.EMOTE, out = false)
            !visit.emoteAnswered || EMOTES.getOrNull(visit.emote)?.line != text -> {}
            visit.emote == EMOTES.lastIndex -> {
                visit.emote = EMOTES.size
                player.setVarbit(EMOTE_AT, 6)
                player.setVarbit(Challenge.EMOTE.prog, Challenge.EMOTE.done)
            }
            else -> emoteRound(player, visit, visit.emote + 1)
        }
    }

    fun words(player: Player, text: String): String {
        if (!inDream(player)) return text
        val solved = player.getVarbit(Challenge.NUMBER.prog)
        return when {
            "[sequence]" in text -> text.replace("[sequence]", sequenceText(player, if (text.startsWith("So far we have")) 1 else 0))
            text.startsWith("That's it! You've completed") ->
                text.replaceFirst("[number]", "$solved").replace("[sequence/sequences]", if (solved == 1) "sequence" else "sequences").replace("[number]", "${SEQUENCES_TO_WIN - solved}")
            else -> text.replace("[number]", player.getVarbit(DICE_TARGET).toString())
        }
    }

    fun readMyLife(player: Player) = tell(player, BEING, "reading-my-life")

    fun refuseEquipment(player: Player) = tell(player, BEING, "trying-to-unequip-lunar-items-while-in-the-dream-world")
}
