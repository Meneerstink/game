package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.CombatConfigs
import gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.QuestFight
import gg.rsmod.plugins.content.quests.foundation.QuestFights
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

/**
 * PROJECT48 Q26 + QUESTS-VOLLEDIG 16: Temple of Ikov in full, with both endings (donors: 2009scape kandarin/quest/templeofikov and Darkan
 * quests/templeofikov on this 667 map). 42 Thieving (boostable), 40 Ranged, a level 84 Fire Warrior that only ice arrows hurt; 1 QP, 10,500 Ranged XP and
 * 8,000 Fletching XP. Conversations: [IkovTalk]; bindings: temple_of_ikov.plugin.kts. Accounts of the old short version (five steps) stand
 * on the step with the same number and play on from there; Lucien hands out a lost pendant.
 */
object TempleOfIkov : ShortQuest(
    name = "Temple of Ikov",
    startPoint = "Speak to Lucien at the Flying Horse Inn in the north-west of East Ardougne.",
    rewards = "1 Quest Point, 10,500 Ranged XP, 8,000 Fletching XP.",
    pointReward = 1,
    questId = Varps.TEMPLE_OF_IKOV_PROGRESS,
    slot = 106,
    completedValue = 7, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.LUCIEN_273,
    startNpcName = "Lucien",
    startPlace = "East Ardougne",
    startLocation = Tile(2573, 3321, 0), // [TempleOfIkov.INN]
) {
    // The steps, in the order they are played.
    const val GATE = 1
    const val LEVER = 2
    const val WARRIOR = 3
    const val WITCH = 4
    const val TEMPLE = 5
    const val LUCIEN = 6

    const val ROOTS = 20
    const val TRAP_LEVEL = 42

    /** How the player chose: for the Guardians of Armadyl or for Lucien. */
    const val FOR_ARMADYL = 1
    const val FOR_LUCIEN = 2

    // Places on the 667 map (cache dump 25-12-2026).
    private val INN = Tile(2573, 3321, 0)
    val FEAR_GATE = Tile(2661, 9815, 0)
    val TRAPPED_LEVER = Tile(2665, 9855, 0)
    val PIT = Tile(2682, 9854, 0)
    val WARRIOR_DOOR = Tile(2648, 9857, 0)
    val WARRIOR_FIGHT = Tile(2646, 9866, 0)
    val BACK_DOOR = Tile(2646, 9871, 0)
    val WINELDA_POST = Tile(2656, 9875, 0)
    val ACROSS_THE_LAVA = Tile(2664, 9876, 0)
    val GUARDIAN_POST = Tile(2648, 9904, 0)
    val STAFF = Tile(2638, 9906, 0)
    val LUCIENS_HOUSE = Tile(3122, 3484, 0)
    val ICE_GATE = Tile(2661, 9802, 0)
    val LEVER_BRACKET = Tile(2671, 9804, 0)
    val LOST_LEVER = Tile(2637, 9819, 0)
    val BRIDGE_EAST = Tile(2650, 9829, 0)
    val BRIDGE_WEST = Tile(2647, 9829, 0)
    val SHALLOW_LAVA = Tile(2648, 9826, 0)
    val BOOTS = Tile(2654, 9767, 0)
    val DARK_STAIRS = Tile(2649, 9804, 0)
    val CHESTS = listOf(Tile(2710, 9850, 0), Tile(2719, 9838, 0), Tile(2729, 9850, 0), Tile(2747, 9848, 0), Tile(2738, 9835, 0), Tile(2745, 9821, 0))

    private val stateKey = AttributeKey<Int>("temple_of_ikov_state")
    private val endingKey = AttributeKey<Int>("temple_of_ikov_ending")
    private val chestKey = AttributeKey<Int>()

    private const val TRAP_FOUND = 1
    private const val ICE_ROOM = 2
    private const val MET_WINELDA = 4

    override val ownSteps: Boolean get() = true

    override val needs =
        QuestRequirements(
            skills = listOf(Skills.THIEVING to TRAP_LEVEL, Skills.RANGED to 40),
            boostable = setOf(Skills.THIEVING),
            extra = listOf("Must be able to defeat a level 84 Fire Warrior of Lesarkus with Ranged."),
        )

    override val recommendation = Recommendation.combat(55)

    override val reward =
        QuestReward(
            icon = Items.YEW_LONGBOW,
            xp = listOf(Skills.RANGED to 10_500.0, Skills.FLETCHING to 8_000.0),
            lines = listOf("1 Quest Point", "10,500 Ranged XP", "8,000 Fletching XP"),
        )

    override suspend fun QueueTask.intro(): Boolean = with(IkovTalk) { lucienIntro() }

    private fun step(npc: Int, journal: List<String>, done: String, place: String, tile: Tile, tip: String? = null, fight: QuestFight? = null, talk: suspend QueueTask.() -> Boolean = { false }) =
        QuestStep(npc = npc, journal = journal, done = listOf(done), place = place, location = tile, tip = tip, fight = fight, talk = talk)

    override val steps =
        listOf(
            step(
                -1,
                listOf("Lucien wants the Staff of Armadyl from the Temple of Ikov, near", "Hemenster. With his ${red("pendant")} on I can enter the ${red("Chamber of Fear")}."),
                "I entered the Chamber of Fear with the Pendant of Lucien.",
                "the Temple of Ikov",
                Tile(2661, 9813, 0),
                "Wear the Pendant of Lucien at the northern gate.",
            ),
            step(
                -1,
                listOf("There is a ${red("lever")} in the Chamber of Fear. I should search it for", "traps before I pull it."),
                "I disabled the trap on the lever and pulled it.",
                "the Chamber of Fear",
                TRAPPED_LEVER,
                "Searching for traps takes 42 Thieving.",
            ),
            step(
                -1,
                listOf("The door past the lever is open now. The ${red("Fire Warrior")} (level 84)", "guards the ${red("back door")} of the next chamber."),
                "I killed the Fire Warrior of Lesarkus with arrows of ice.",
                "the chamber of the Fire Warrior",
                WARRIOR_FIGHT,
                "Only ice arrows hurt him: they lie in the chests of the ice room.",
                fight = QuestFight(Npcs.FIRE_WARRIOR_OF_LESARKUS, "Fire Warrior of Lesarkus", 84, WARRIOR_FIGHT, "You will not pass!", challenge = true),
            ),
            step(
                Npcs.WINELDA,
                listOf("Lava blocks my path. ${red("Winelda")} the witch may know a way", "across: she wants ${red("20 limpwurt roots")}."),
                "Winelda took me over the lava for 20 limpwurt roots.",
                "the Temple of Ikov",
                WINELDA_POST,
                "Bring 20 limpwurt roots.",
            ) { with(IkovTalk) { winelda() } },
            step(
                Npcs.GUARDIAN_OF_ARMADYL,
                listOf("I reached the temple. I can speak to a ${red("Guardian of Armadyl")}", "without Lucien's pendant on, or take the ${red("staff")} for Lucien."),
                "I chose my side in the temple.",
                "the Temple of Ikov sanctuary",
                GUARDIAN_POST,
            ) { with(IkovTalk) { guardian() } },
            step(
                Npcs.LUCIEN,
                listOf("I should visit ${red("Lucien")} in his house west of the Grand Exchange:", "with the staff, or to kill him with the Armadyl pendant on."),
                "I settled things with Lucien.",
                "Lucien's house",
                LUCIENS_HOUSE,
            ) { with(IkovTalk) { lucienAtHome() } },
        )

    // ------------------------------------------------------------------------------------------------ the Quest Helper

    private fun clue(npc: Int, line: String, place: String, tile: Tile, tip: String? = null) = QuestStep(npc, listOf(line), emptyList(), place, tile, tip = tip)

    fun owns(player: Player, item: Int) = Possessions.owns(player, setOf(item))

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        when {
            stage == GATE && !owns(player, Items.PENDANT_OF_LUCIEN) -> clue(Npcs.LUCIEN_273, "Ask Lucien for another pendant.", "the Flying Horse Inn", INN)
            stage == LEVER && has(player, TRAP_FOUND) -> clue(-1, "Pull the lever: the trap is disabled.", "the Chamber of Fear", TRAPPED_LEVER)
            stage == WARRIOR && !owns(player, Items.ICE_ARROWS) -> iceClue(player)
            stage == WARRIOR -> clue(-1, "Open the back door and kill the Fire Warrior of Lesarkus with ice arrows.", "the chamber of the Fire Warrior", BACK_DOOR, "Only ice arrows hurt him.")
            stage == LUCIEN && endingOf(player) == FOR_LUCIEN && !owns(player, Items.STAFF_OF_ARMADYL) -> clue(-1, "Take the Staff of Armadyl from the temple again.", "the Temple of Ikov sanctuary", STAFF)
            stage == LUCIEN && endingOf(player) == FOR_LUCIEN -> clue(Npcs.LUCIEN, "Bring Lucien the Staff of Armadyl.", "Lucien's house", LUCIENS_HOUSE)
            stage == LUCIEN && !owns(player, Items.ARMADYL_PENDANT) -> clue(Npcs.GUARDIAN_OF_ARMADYL, "Ask a guardian for another Armadyl pendant.", "the Temple of Ikov sanctuary", GUARDIAN_POST)
            stage == LUCIEN -> clue(Npcs.LUCIEN, "Kill Lucien with the Armadyl pendant on.", "Lucien's house", LUCIENS_HOUSE)
            else -> super.helperStep(player, stage)
        }

    private fun iceClue(player: Player): QuestStep =
        when {
            has(player, ICE_ROOM) -> clue(-1, "Search the chests of the ice room for ice arrows; one of the six has some, each time another.", "the ice room", ICE_GATE)
            owns(player, Items.LEVER) -> clue(-1, "Fit the lever into the bracket and pull it.", "the Temple of Ikov", Tile(2671, 9805, 0))
            player.weight > 0 && !owns(player, Items.BOOTS_OF_LIGHTNESS) ->
                clue(-1, "Take the boots of lightness down the dark stairs.", "the Temple of Ikov", DARK_STAIRS, "Bring a light source. Nothing with weight goes over the lava bridge.")
            else -> clue(-1, "Cross the lava bridge without any weight and take the lever in the room behind it.", "the lava bridge", BRIDGE_EAST)
        }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        if (stage !in GATE..LUCIEN || steps[stage - 1].npc == npc) return null
        return when (npc) {
            Npcs.LUCIEN_273 -> ({ with(IkovTalk) { lucienAtTheInn() } })
            Npcs.LUCIEN -> ({ with(IkovTalk) { lucienNotYet() } })
            Npcs.WINELDA -> if (stage > WITCH) ({ with(IkovTalk) { wineldaAgain() } }) else null
            Npcs.GUARDIAN_OF_ARMADYL, Npcs.GUARDIAN_OF_ARMADYL_275 -> ({ with(IkovTalk) { guardianWaits(stage) } })
            else -> null
        }
    }

    override suspend fun QueueTask.afterStep(stage: Int) {
        if (stage == WITCH) with(IkovTalk) { wineldasMagic() }
    }

    override fun onReset(player: Player) {
        player.attr.remove(stateKey)
        player.attr.remove(endingKey)
        player.attr.remove(chestKey)
    }

    // ------------------------------------------------------------------------------------------------ state

    fun stageOf(player: Player): Int = if (isFinished(player)) completedValue else stage(player)

    fun complete(player: Player, stage: Int): Boolean {
        if (isFinished(player) || stage(player) != stage) return false
        FoundationQuests.completeStep(player, this, stage)
        return true
    }

    private fun has(player: Player, flag: Int): Boolean = (player.attr[stateKey] ?: 0) and flag != 0

    private fun set(player: Player, flag: Int) {
        player.attr[stateKey] = (player.attr[stateKey] ?: 0) or flag
        QuestHelper.start(player)
    }

    fun metWinelda(player: Player): Boolean = has(player, MET_WINELDA)

    fun meetWinelda(player: Player) = set(player, MET_WINELDA)

    fun endingOf(player: Player): Int = player.attr[endingKey] ?: if (stageOf(player) >= LUCIEN) FOR_ARMADYL else 0

    /** The choice in the temple: the pendant of the guardians or the staff itself. */
    fun choose(player: Player, ending: Int): Boolean {
        if (stageOf(player) != TEMPLE) return false
        player.attr[endingKey] = ending
        return complete(player, TEMPLE)
    }

    fun wears(player: Player, item: Int): Boolean = player.equipment.contains(item)

    // ------------------------------------------------------------------------------------------------ the Chamber of Fear

    /** The gate to the chamber: only with Lucien's pendant on; whoever is inside may always leave. */
    fun passFearGate(player: Player): Boolean {
        if (player.tile.z >= FEAR_GATE.z) return true
        if (!wears(player, Items.PENDANT_OF_LUCIEN)) return false
        complete(player, GATE)
        return true
    }

    /** "Search for traps": true when the player finds (and disables) it. */
    fun searchForTraps(player: Player): Boolean {
        if (player.skills.getCurrentLevel(Skills.THIEVING) < TRAP_LEVEL) return false
        if (stageOf(player) == LEVER) set(player, TRAP_FOUND)
        return true
    }

    /** False = the floor opens under the player. */
    fun pullTrappedLever(player: Player): Boolean {
        if (stageOf(player) > LEVER) return true
        if (!has(player, TRAP_FOUND)) return false
        complete(player, LEVER)
        return true
    }

    fun passWarriorDoor(player: Player): Boolean = player.tile.z > WARRIOR_DOOR.z || stageOf(player) > LEVER

    // ------------------------------------------------------------------------------------------------ the lava bridge and the ice room

    /** The far end for a player who steps on one end of the bridge (Darkan IkovDungeon.handleBridge). */
    fun otherEnd(tile: Tile): Tile? =
        when {
            tile.height != 0 || tile.z !in 9828..9829 -> null
            tile.x == BRIDGE_EAST.x -> Tile(BRIDGE_WEST.x, tile.z, 0)
            tile.x == BRIDGE_WEST.x + 1 -> Tile(BRIDGE_EAST.x + 1, tile.z, 0)
            else -> null
        }

    fun openIceRoom(player: Player) = set(player, ICE_ROOM)

    /** Donor 2009scape: the hidden machinery stays for the account; the way out is always open. */
    fun passIceGate(player: Player): Boolean = player.tile.z <= ICE_GATE.z || has(player, ICE_ROOM) || stageOf(player) > WARRIOR

    /** How many ice arrows the chest at [tile] holds for this player (1..5), else 0. One of the six has some; a find moves them to another. */
    fun searchChest(player: Player, tile: Tile): Int {
        val here = CHESTS.indexOfFirst { it.sameAs(tile) }
        if (here < 0) return 0
        val full = player.attr[chestKey] ?: player.world.random(CHESTS.size - 1).also { player.attr[chestKey] = it }
        if (full != here) return 0
        val amount = player.world.random(4) + 1
        if (!player.inventory.add(Items.ICE_ARROWS, amount).hasSucceeded()) return -1
        player.attr.remove(chestKey)
        QuestHelper.start(player)
        return amount
    }

    // ------------------------------------------------------------------------------------------------ the Fire Warrior and Lucien

    enum class BackDoor { OPEN, SHUT, WARRIOR }

    fun backDoor(player: Player): BackDoor {
        if (player.tile.z >= BACK_DOOR.z || stageOf(player) > WARRIOR) return BackDoor.OPEN
        if (stageOf(player) != WARRIOR || QuestFights.active(player) != null) return BackDoor.SHUT
        if (!QuestFights.start(player, this, WARRIOR)) return BackDoor.SHUT
        QuestFights.active(player)?.let { warrior ->
            // Whatever is not one of his own ice arrows (a familiar, a thrall, recoil) does nothing.
            warrior.hitModifier = { hit -> if (hit.source !== player || CombatConfigs.getCombatClass(player) != gg.rsmod.game.model.combat.CombatClass.RANGED) hit.hitmarks.forEach { it.damage = 0 } }
        }
        return BackDoor.WARRIOR
    }

    fun firesIce(player: Player): Boolean =
        CombatConfigs.getCombatClass(player) == gg.rsmod.game.model.combat.CombatClass.RANGED && RangedAmmo.fired(player)?.item?.id == Items.ICE_ARROWS

    /** Combat.canEngage: why [attacker] may not attack [target], or null. */
    fun refusal(attacker: Pawn, target: Pawn): String? {
        if (attacker !is Player || target !is Npc) return null
        return when (target.id) {
            Npcs.FIRE_WARRIOR_OF_LESARKUS -> if (firesIce(attacker)) null else "Your puny weapons do nothing against me human! Come back when you can give me a real fight!"
            Npcs.LUCIEN ->
                when {
                    isFinished(attacker) -> "You feel that fighting this individual will be of little practical use."
                    wears(attacker, Items.ARMADYL_PENDANT) -> null
                    else -> "You don't want to attack me. I am your friend."
                }
            else -> null
        }
    }

    /** Lucien dies only for the guardians' champion. */
    fun lucienKilled(killer: Player, npc: Npc) {
        if (npc.id != Npcs.LUCIEN || endingOf(killer) != FOR_ARMADYL || stageOf(killer) != LUCIEN) return
        killer.queue {
            // Walking off during his last words costs nothing.
            terminateAction = { complete(killer, LUCIEN) }
            with(IkovTalk) { lucienFalls() }
            complete(killer, LUCIEN)
        }
    }

    // ------------------------------------------------------------------------------------------------ the staff

    enum class Staff { TAKE, AGREED, GUARDED, NO_REASON }

    /** What happens when the player reaches for the Staff of Armadyl (donor 2009scape TempleOfIkovListeners). */
    fun reachForStaff(player: Player): Staff {
        val stage = stageOf(player)
        val fetching = stage == TEMPLE || (stage == LUCIEN && endingOf(player) == FOR_LUCIEN && !owns(player, Items.STAFF_OF_ARMADYL))
        if (stage == LUCIEN && endingOf(player) == FOR_ARMADYL) return Staff.AGREED
        if (!fetching) return Staff.NO_REASON
        val guard = guardianNear(player) ?: return Staff.TAKE.also { if (player.inventory.hasSpace && stage == TEMPLE) choose(player, FOR_LUCIEN) }
        guard.forceChat("That is not thine to take!")
        guard.attack(player)
        return Staff.GUARDED
    }

    private fun guardianNear(player: Player): Npc? {
        var found: Npc? = null
        player.world.npcs.forEach { npc ->
            if ((npc.id == Npcs.GUARDIAN_OF_ARMADYL || npc.id == Npcs.GUARDIAN_OF_ARMADYL_275) && npc.isSpawned() && npc.isAlive() && npc.tile.isWithinRadius(player.tile, 4)) found = npc
        }
        return found
    }

}
