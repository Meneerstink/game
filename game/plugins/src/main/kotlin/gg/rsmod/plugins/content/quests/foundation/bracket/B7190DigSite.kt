package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.digsite.Panning
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

/**
 * PROJECT48 Q22 + QUESTS-VOLLEDIG 11: The Dig Site in full (donors: Darkan quests/dig_site and 2009scape misthalin/digsite on this 667 map; order and
 * places of the OSRS quest from RuneLite's Quest Helper). 10 Agility, 10 Herblore, 25 Thieving (boostable); 2 QP, 15,300 Mining XP, 2,000 Herblore XP,
 * 2 gold bars. Conversations: [DigSiteTalk]; bindings: dig_site.plugin.kts; panning: areas/digsite. Accounts of the old short version (five steps)
 * stand on the step with the same number and play on from there: nothing a later step needs comes only from an earlier one.
 */
object TheDigSite : ShortQuest(
    name = "The Dig Site",
    startPoint = "Speak to an examiner in the Exam Centre south of the Digsite.",
    rewards = "2 Quest Points, 15,300 Mining XP, 2,000 Herblore XP, 2 gold bars.",
    pointReward = 2,
    questId = Varps.THE_DIG_SITE_PROGRESS,
    slot = 32,
    completedValue = 12, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.EXAMINER,
    startNpcName = "Examiner",
    startPlace = "the Exam Centre",
    startLocation = Tile(3364, 3342, 0),
) {
    // The steps, in the order they are played.
    const val LETTER = 1
    const val RETURN = 2
    const val EXAM_1 = 3
    const val EXAM_2 = 4
    const val EXAM_3 = 5
    const val TALISMAN = 6
    const val INVITATION = 7
    const val SHAFT = 8
    const val EXPLOSIVE = 9
    const val IGNITE = 10
    const val TABLET = 11

    val EXAMINERS = setOf(Npcs.EXAMINER, Npcs.EXAMINER_4566, Npcs.EXAMINER_4567)
    val WORKMEN = setOf(Npcs.DIGSITE_WORKMAN, Npcs.DIGSITE_WORKMAN_4564, Npcs.DIGSITE_WORKMAN_4565)

    /** The three students, each with the thing they lost before the first exam. */
    enum class Student(val npc: Int, val lost: Int, val tile: Tile, val nickname: String) {
        GREEN(Npcs.STUDENT, Items.ANIMAL_SKULL, Tile(3363, 3397, 0), "green top"),
        ORANGE(Npcs.STUDENT_616, Items.SPECIAL_CUP, Tile(3370, 3416, 0), "orange top"),
        PURPLE(Npcs.STUDENT_617, Items.TEDDY, Tile(3348, 3424, 0), "purple skirt"),
    }

    // Places on the 667 map (cache dump 25-12-2026).
    private val EXAMINER_POST = Tile(3364, 3342, 0)
    private val CURATOR_POST = Tile(3257, 3447, 0)
    private val EXPERT_POST = Tile(3355, 3333, 0)
    val TEDDY_BUSH = Tile(3357, 3372, 0)
    private val TRAY = Tile(3369, 3378, 0)
    private val PANNING_GUIDE_POST = Tile(3376, 3379, 0)
    private val WORKMAN_POST = Tile(3370, 3387, 0)
    private val JAR_CUPBOARD = Tile(3354, 3333, 0)
    private val TALISMAN_DIG = Tile(3374, 3438, 0)
    val WEST_WINCH = Tile(3354, 3417, 0)
    val NORTH_EAST_WINCH = Tile(3370, 3427, 0)
    val CHEST = Tile(3373, 3378, 0)
    val BARREL = Tile(3364, 3377, 0)

    /** The two shafts lie twice in the cache, 64 tiles apart: the northern copy with the bricks, the southern one after the explosion. */
    val ALTAR_CAVE = Tile(3369, 9827, 0)
    val DOUGS_CAVE = Tile(3352, 9818, 0)
    val BRICKS = Tile(3378, 9825, 0)
    val AFTER_EXPLOSION = Tile(3367, 9766, 0)
    val TABLET_TILE = Tile(3373, 9747, 0)
    private const val BLOWN_UP = -64

    private val stateKey = AttributeKey<Int>(persistenceKey = "dig_site_state")
    private const val OPAL_ASKED = 1 shl 12
    private const val WEST_ROPE = 1 shl 13
    private const val NORTH_EAST_ROPE = 1 shl 14
    private const val CHEST_UNLOCKED = 1 shl 15

    override val ownSteps: Boolean get() = true

    override val needs =
        QuestRequirements(
            skills = listOf(Skills.AGILITY to 10, Skills.HERBLORE to 10, Skills.THIEVING to 25),
            boostable = setOf(Skills.AGILITY, Skills.HERBLORE, Skills.THIEVING),
        )

    override val recommendation = Recommendation.combat(5)

    override val reward =
        QuestReward(
            icon = Items.TROWEL,
            xp = listOf(Skills.MINING to 15_300.0, Skills.HERBLORE to 2_000.0),
            items = listOf(Items.GOLD_BAR to 2),
            lines = listOf("2 Quest Points", "15,300 Mining XP", "2,000 Herblore XP", "2 gold bars"),
        )

    override fun matchesNpc(expected: Int, actual: Int): Boolean =
        when (expected) {
            in EXAMINERS -> actual in EXAMINERS
            in WORKMEN -> actual in WORKMEN
            else -> expected == actual
        }

    override suspend fun QueueTask.intro(): Boolean = with(DigSiteTalk) { examinerIntro() }

    override val steps =
        listOf(
            QuestStep(
                npc = Npcs.CURATOR_HAIG_HALEN,
                journal = listOf("I should take the ${red("letter")} the examiner has given me to the", "${red("Curator")} of ${red("Varrock Museum")}, for his approval."),
                done = listOf("The Curator of Varrock Museum approved of me."),
                place = "the Varrock Museum",
                location = CURATOR_POST,
                talk = { with(DigSiteTalk) { curatorStamp() } },
            ),
            QuestStep(
                npc = Npcs.EXAMINER,
                journal = listOf("I need to return the ${red("letter of recommendation")} to the ${red("Examiner")}", "at the Exam Centre for inspection."),
                done = listOf("I returned the letter of recommendation to the Examiner."),
                place = "the Exam Centre",
                location = EXAMINER_POST,
                talk = { with(DigSiteTalk) { examinerLetter() } },
            ),
            examStep(1, "I need to study for my first exam. Perhaps the ${red("students")} on the", "site can help? Then I should take the exam at the ${red("Exam Centre")}."),
            examStep(2, "I need to study for my second exam. Perhaps the ${red("students")} on the", "site can help? Then I should take the exam at the ${red("Exam Centre")}."),
            examStep(3, "I need to study for my third exam. Perhaps the ${red("students")} on the", "site can help? Then I should take the exam at the ${red("Exam Centre")}."),
            QuestStep(
                npc = Npcs.ARCHAEOLOGICAL_EXPERT,
                journal = listOf("I need a ${red("find")} from the digsite to impress the ${red("Archaeological")}", "${red("expert")}. A level 3 dig should have something worthwhile."),
                done = listOf("I found an ancient talisman and showed it to the expert."),
                place = "the Exam Centre",
                location = EXPERT_POST,
                tip = "Bring a trowel, a specimen jar and a specimen brush to the north-east dig.",
                talk = { with(DigSiteTalk) { expertTalisman() } },
            ),
            QuestStep(
                npc = Npcs.DIGSITE_WORKMAN,
                journal = listOf("The expert was impressed with my find. I should show his", "${red("invitation letter")} to a ${red("workman")}, who will let me use the shafts."),
                done = listOf("The workmen let me use the mineshafts."),
                place = "the Digsite",
                location = WORKMAN_POST,
                talk = { with(DigSiteTalk) { workmanInvitation() } },
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I should investigate the ${red("mineshafts")} of the Digsite. A ${red("rope")} should", "help me down the winches."),
                done = listOf("I found a shaft blocked by a pile of bricks."),
                place = "the west winch of the Digsite",
                location = WEST_WINCH,
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I found a room behind a pile of ${red("bricks")}. I need a way to move them.", "Perhaps somebody in the other shaft knows how."),
                done = listOf("I covered the bricks with an explosive compound."),
                place = "the north-east winch of the Digsite",
                location = NORTH_EAST_WINCH,
            ),
            QuestStep(
                npc = -1,
                journal = listOf("The bricks are covered with the compound. I need to ${red("ignite")} it."),
                done = listOf("I blew up the bricks."),
                place = "the west winch of the Digsite",
                location = WEST_WINCH,
                tip = "Use a tinderbox on the bricks.",
            ),
            QuestStep(
                npc = Npcs.ARCHAEOLOGICAL_EXPERT,
                journal = listOf("I found an altar behind the bricks. There may be ${red("something")} there", "the ${red("Archaeological expert")} will want to see."),
                done = listOf("I showed the stone tablet to the expert."),
                place = "the Exam Centre",
                location = EXPERT_POST,
                talk = { with(DigSiteTalk) { expertTablet() } },
            ),
        )

    private fun examStep(exam: Int, vararg journal: String) =
        QuestStep(
            npc = Npcs.EXAMINER,
            journal = journal.toList(),
            done = listOf("I passed the level $exam Earth Sciences exam."),
            place = "the Exam Centre",
            location = EXAMINER_POST,
            talk = { with(DigSiteTalk) { examinerExam(exam) } },
        )

    // ------------------------------------------------------------------------------------------------ the Quest Helper

    private fun clue(npc: Int, line: String, place: String, tile: Tile, tip: String? = null) = QuestStep(npc, listOf(line), emptyList(), place, tile, tip = tip)

    private fun owns(player: Player, vararg items: Int) = Possessions.owns(player, items.toSet())

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        when (stage) {
            LETTER -> if (owns(player, Items.UNSTAMPED_LETTER)) null else clue(Npcs.EXAMINER, "Ask an examiner for another letter.", "the Exam Centre", EXAMINER_POST)
            RETURN -> if (owns(player, Items.SEALED_LETTER)) null else clue(Npcs.CURATOR_HAIG_HALEN, "Ask the curator for the stamped letter.", "the Varrock Museum", CURATOR_POST)
            EXAM_1, EXAM_2, EXAM_3 -> Student.values().reversed().firstOrNull { !learned(player, it, examOf(stage)) }?.let { study(player, it, examOf(stage)) }
            TALISMAN ->
                when {
                    owns(player, Items.ANCIENT_TALISMAN) -> null
                    !player.inventory.contains(Items.TROWEL) && !owns(player, Items.TROWEL) -> clue(Npcs.EXAMINER, "Ask an examiner for another trowel.", "the Exam Centre", EXAMINER_POST)
                    !owns(player, Items.SPECIMEN_JAR) -> clue(-1, "Search the cupboard in the west room of the Exam Centre for a specimen jar.", "the Exam Centre", JAR_CUPBOARD)
                    !owns(player, Items.SPECIMEN_BRUSH) -> clue(Npcs.DIGSITE_WORKMAN, "Steal a specimen brush from a workman.", "the Digsite", WORKMAN_POST)
                    else -> clue(-1, "Use the trowel on the soil of the north-east dig until you find a talisman.", "the north-east dig of the Digsite", TALISMAN_DIG, "Carry the specimen jar and the specimen brush.")
                }
            INVITATION -> if (owns(player, Items.INVITATION_LETTER)) null else clue(Npcs.ARCHAEOLOGICAL_EXPERT, "Ask the Archaeological expert for another letter.", "the Exam Centre", EXPERT_POST)
            SHAFT ->
                when {
                    inAltarCave(player.tile) -> clue(-1, "Search the bricks to the south.", "the shaft under the Digsite", BRICKS, "Pick up an arcenia root on the way: you need it later.")
                    !hasRope(player, west = true) -> clue(-1, "Use a rope on the west winch.", "the west winch of the Digsite", WEST_WINCH)
                    else -> clue(-1, "Operate the west winch.", "the west winch of the Digsite", WEST_WINCH)
                }
            EXPLOSIVE -> explosive(player)
            IGNITE ->
                if (inAltarCave(player.tile)) clue(-1, "Use a tinderbox on the bricks.", "the shaft under the Digsite", BRICKS) else null
            TABLET ->
                when {
                    owns(player, Items.STONE_TABLET) -> null
                    inAltarCave(player.tile) -> clue(-1, "Take the stone tablet on the altar.", "the altar under the Digsite", TABLET_TILE)
                    else -> clue(-1, "Go down the west winch and take the stone tablet.", "the west winch of the Digsite", WEST_WINCH)
                }
            else -> null
        } ?: super.helperStep(player, stage)

    private fun study(player: Player, student: Student, exam: Int): QuestStep {
        val talk = clue(student.npc, "Ask the student in the ${student.nickname} about the exam.", "the Digsite", student.tile)
        if (exam == 3 && student == Student.PURPLE && !owns(player, Items.OPAL, Items.UNCUT_OPAL) && opalAsked(player)) {
            return clue(-1, "Find an opal for the student in the purple skirt: pan in the river.", "the panning points of the Digsite", PANNING_GUIDE_POST)
        }
        if (exam != 1 || owns(player, student.lost)) return talk
        return when (student) {
            Student.PURPLE -> clue(-1, "Search the bushes north of the Exam Centre for a teddy.", "the bushes north of the Exam Centre", TEDDY_BUSH.transform(0, 1))
            Student.GREEN -> clue(Npcs.DIGSITE_WORKMAN, "Steal an animal skull from a workman.", "the Digsite", WORKMAN_POST)
            Student.ORANGE ->
                when {
                    !owns(player, Items.PANNING_TRAY, Items.PANNING_TRAY_679) -> clue(-1, "Take the panning tray in the south-east of the Digsite.", "the Digsite", TRAY)
                    player.attr[Panning.PERMISSION] != true -> clue(Npcs.PANNING_GUIDE, "Bring the panning guide a cup of tea.", "the panning points of the Digsite", PANNING_GUIDE_POST, "The tea stall in Varrock has tea.")
                    else -> clue(-1, "Pan in the river and search the tray until you find a special cup.", "the panning points of the Digsite", PANNING_GUIDE_POST)
                }
        }
    }

    private fun explosive(player: Player): QuestStep {
        val expert = { line: String -> clue(Npcs.ARCHAEOLOGICAL_EXPERT, line, "the Exam Centre", EXPERT_POST) }
        val root = owns(player, Items.ARCENIA_ROOT)
        return when {
            owns(player, Items.CHEMICAL_COMPOUND) ->
                if (inAltarCave(player.tile)) clue(-1, "Use the compound on the bricks.", "the shaft under the Digsite", BRICKS, "Bring a tinderbox.") else clue(-1, "Go down the west winch with the compound and a tinderbox.", "the west winch of the Digsite", WEST_WINCH)
            !root && inAltarCave(player.tile) -> clue(-1, "Pick up an arcenia root.", "the shaft under the Digsite", ALTAR_CAVE)
            owns(player, Items.MIXED_CHEMICALS_706) -> if (root) clue(-1, "Add the arcenia root to the mixture.", "the Digsite", BARREL) else clue(-1, "Fetch an arcenia root from the west shaft.", "the west winch of the Digsite", WEST_WINCH)
            owns(player, Items.MIXED_CHEMICALS) -> clue(-1, "Grind charcoal with a pestle and mortar and add it to the mixture.", "the Digsite", BARREL, "The specimen trays on the Digsite can hold charcoal.")
            owns(player, Items.AMMONIUM_NITRATE) && owns(player, Items.NITROGLYCERIN) -> clue(-1, "Mix the ammonium nitrate with the nitroglycerin.", "the Digsite", BARREL)
            !owns(player, Items.CHEMICAL_POWDER, Items.AMMONIUM_NITRATE) ->
                when {
                    unlocked(player) || owns(player, Items.CHEST_KEY_709) -> clue(-1, "Open the chest in the tent in the south of the Digsite.", "the tent on the Digsite", CHEST)
                    inDougsCave(player.tile) -> clue(Npcs.DOUG_DEEPING, "Ask Doug Deeping how to move a large pile of rocks.", "the north-east shaft", DOUGS_CAVE)
                    !hasRope(player, west = false) -> clue(-1, "Use a rope on the north-east winch.", "the north-east winch of the Digsite", NORTH_EAST_WINCH)
                    else -> clue(-1, "Go down the north-east winch and speak to Doug Deeping.", "the north-east winch of the Digsite", NORTH_EAST_WINCH)
                }
            !owns(player, Items.UNIDENTIFIED_LIQUID, Items.NITROGLYCERIN) -> clue(-1, "Open the barrel west of the tent with the trowel and fill a vial.", "the barrel on the Digsite", BARREL, "Never drop the liquid: it explodes.")
            owns(player, Items.CHEMICAL_POWDER) -> expert("Use the chemical powder on the Archaeological expert.")
            else -> expert("Use the unidentified liquid on the Archaeological expert.")
        }
    }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        if (stage !in LETTER..TABLET || matchesNpc(steps[stage - 1].npc, npc)) return null
        val student = Student.values().firstOrNull { it.npc == npc }
        return when {
            student != null -> ({ with(DigSiteTalk) { student(student, stage) } })
            npc in EXAMINERS -> ({ with(DigSiteTalk) { examinerWaits(stage) } })
            npc in WORKMEN -> ({ with(DigSiteTalk) { workman() } })
            npc == Npcs.ARCHAEOLOGICAL_EXPERT -> ({ with(DigSiteTalk) { expert() } })
            npc == Npcs.DOUG_DEEPING -> ({ with(DigSiteTalk) { doug(stage) } })
            npc == Npcs.CURATOR_HAIG_HALEN && stage == RETURN -> ({ with(DigSiteTalk) { curatorAgain() } })
            npc == Npcs.CURATOR_HAIG_HALEN && CERTIFICATES.any { player.inventory.contains(it) } -> ({ with(DigSiteTalk) { curatorCertificates() } })
            else -> null
        }
    }

    override fun onReset(player: Player) {
        player.attr.remove(stateKey)
        player.attr.remove(Panning.PERMISSION)
        player.setVarbit(BARREL_VARBIT, 0)
        player.setVarbit(TABLET_VARBIT, 0)
    }

    // ------------------------------------------------------------------------------------------------ state

    fun examOf(stage: Int): Int = stage - EXAM_1 + 1

    private fun state(player: Player): Int = player.attr[stateKey] ?: 0

    private fun has(player: Player, bit: Int): Boolean = state(player) and bit != 0

    private fun mark(player: Player, bit: Int) {
        player.attr[stateKey] = state(player) or bit
        QuestHelper.start(player)
    }

    private fun askedBit(student: Student) = 1 shl student.ordinal

    private fun learnedBit(student: Student, exam: Int) = 1 shl (exam * 3 + student.ordinal)

    /** The student has told what he lost. */
    fun asked(player: Player, student: Student): Boolean = has(player, askedBit(student))

    fun ask(player: Player, student: Student) = mark(player, askedBit(student))

    /** The student has given his answer for [exam]; only then does the right answer show up in the exam. */
    fun learned(player: Player, student: Student, exam: Int): Boolean = has(player, learnedBit(student, exam))

    fun learn(player: Player, student: Student, exam: Int) = mark(player, learnedBit(student, exam))

    fun opalAsked(player: Player): Boolean = has(player, OPAL_ASKED)

    fun askOpal(player: Player) = mark(player, OPAL_ASKED)

    private fun unlocked(player: Player): Boolean = has(player, CHEST_UNLOCKED)

    fun hasRope(player: Player, west: Boolean): Boolean = has(player, if (west) WEST_ROPE else NORTH_EAST_ROPE)

    fun give(player: Player, item: Int) = FoundationRewards.grant(player, item, 1)

    /** Steps completed outside a step conversation (a lever, a find, the exam taken in the same breath as the letter). */
    fun complete(player: Player, stage: Int): Boolean {
        if (isFinished(player) || stage(player) != stage) return false
        FoundationQuests.completeStep(player, this, stage)
        return true
    }

    fun stageOf(player: Player): Int = if (isFinished(player)) completedValue else stage(player)

    /** The student in the green top's skull, the cup: only while its student still waits for it. */
    fun wantsLost(player: Player, student: Student): Boolean = stageOf(player) == EXAM_1 && !learned(player, student, 1) && !owns(player, student.lost)

    fun inAltarCave(tile: Tile): Boolean = tile.x in 3358..3393 && tile.z in 9728..9855

    fun inDougsCave(tile: Tile): Boolean = tile.x in 3338..3357 && tile.z in 9728..9855

    // ------------------------------------------------------------------------------------------------ digging

    /** What a dig can turn up: item (null = nothing), amount, weight (2009scape TheDigSiteListeners). */
    class Find(val item: Int?, val weight: Int = 1, val amount: Int = 1)

    enum class Dig(val from: Int, val finds: List<Find>) {
        TRAINING(
            EXAM_1,
            listOf(Find(null, 8), Find(Items.COINS_995), Find(Items.CHARCOAL), Find(Items.BROKEN_ARROW), Find(Items.CRACKED_SAMPLE), Find(Items.VASE)),
        ),
        LEVEL_1(
            EXAM_2,
            listOf(Find(null, 2)) + listOf(Items.BUTTONS, Items.VASE, Items.COPPER_ORE, Items.LEATHER_BOOTS, Items.OPAL, Items.OLD_TOOTH, Items.ROTTEN_APPLE, Items.BROKEN_GLASS, Items.RUSTY_SWORD, Items.BONES).map { Find(it) },
        ),
        LEVEL_2(
            EXAM_3,
            listOf(Find(null, 3), Find(Items.BONES, 2)) +
                listOf(Items.DAMAGED_ARMOUR, Items.LEATHER_BOOTS, Items.BOWL, Items.BROKEN_STAFF, Items.BROKEN_ARMOUR, Items.UNCUT_JADE, Items.BROKEN_GLASS, Items.JUG, Items.EMPTY_POT, Items.CLAY, Items.UNCUT_OPAL).map { Find(it) },
        ),
        LEVEL_3(
            TALISMAN,
            listOf(Find(null), Find(Items.COINS_995, 2, 10), Find(Items.ANCIENT_TALISMAN), Find(Items.BELT_BUCKLE, 2)) +
                listOf(
                    Items.BLACK_MED_HELM, Items.BONES, Items.BROKEN_ARMOUR, Items.BROKEN_ARROW, Items.BROKEN_STAFF, Items.BRONZE_SPEAR, Items.BUTTONS, Items.CERAMIC_REMAINS,
                    Items.CLAY, Items.DAMAGED_ARMOUR, Items.IRON_KNIFE, Items.LEATHER_BOOTS, Items.NEEDLE, Items.OLD_TOOTH, Items.PIE_DISH,
                ).map { Find(it) },
        ),
        PRIVATE(Int.MAX_VALUE, emptyList()),
    }

    val SPECIMEN_TRAY =
        listOf(Find(null, 2), Find(Items.BONES, 2)) +
            listOf(Items.COINS_995, Items.IRON_DAGGER, Items.CHARCOAL, Items.BROKEN_ARROW, Items.BROKEN_GLASS, Items.CERAMIC_REMAINS, Items.CRACKED_SAMPLE).map { Find(it) }

    /** The find for [roll] in 0 until the total weight. */
    fun find(finds: List<Find>, roll: Int): Find {
        var left = roll
        for (find in finds) {
            if (left < find.weight) return find
            left -= find.weight
        }
        error("roll $roll outside ${finds.sumOf { it.weight }}")
    }

    /** Which dig the soil at [soil] belongs to (the signposts of the 667 map and Darkan's areas). */
    fun digAt(soil: Tile): Dig =
        when {
            soil.z in 3396..3400 -> Dig.TRAINING
            soil.x in 3360..3372 && soil.z in 3402..3414 -> Dig.LEVEL_1
            soil.x in 3350..3363 && soil.z in 3424..3430 -> Dig.LEVEL_2
            soil.x in 3350..3356 && soil.z in 3415..3418 -> Dig.LEVEL_2
            soil.x in 3350..3357 && soil.z in 3404..3412 -> Dig.LEVEL_3
            soil.x in 3370..3377 && soil.z in 3437..3442 -> Dig.LEVEL_3
            else -> Dig.PRIVATE
        }

    /** Null = this player may dig here now with [tool] in hand, else why not. */
    fun digRefusal(player: Player, dig: Dig, tool: Int): String? {
        if (dig == Dig.PRIVATE) return "This is a private dig area - you cannot dig here!"
        if (stageOf(player) < dig.from) {
            return if (dig == Dig.TRAINING) "You are not qualified to dig here yet." else "You are not qualified to dig here. You must complete the Earth Sciences Level ${dig.ordinal} exam."
        }
        return when (dig) {
            Dig.TRAINING -> if (tool == Items.TROWEL) null else "You need a trowel to dig here."
            Dig.LEVEL_1 ->
                if (tool == Items.TROWEL && player.hasEquipped(EquipmentType.GLOVES, Items.LEATHER_GLOVES) && player.hasEquipped(EquipmentType.BOOTS, Items.LEATHER_BOOTS)) {
                    null
                } else {
                    "You will need to wear leather gloves and boots, and have a trowel, to dig here."
                }
            Dig.LEVEL_2 -> if (tool == Items.ROCK_PICK) null else "You need a rock pick to dig here."
            else ->
                if (tool == Items.TROWEL && player.inventory.contains(Items.SPECIMEN_BRUSH) && player.inventory.contains(Items.SPECIMEN_JAR)) {
                    null
                } else {
                    "You need a trowel, a specimen brush and a specimen jar to dig here."
                }
        }
    }

    /** The talisman turns up only while the expert still waits for it. */
    private fun allowed(player: Player, item: Int): Boolean = item != Items.ANCIENT_TALISMAN || (stageOf(player) == TALISMAN && !owns(player, Items.ANCIENT_TALISMAN))

    fun dig(player: Player, soil: Tile, tool: Int) {
        val dig = digAt(soil)
        digRefusal(player, dig, tool)?.let { return player.message(it) }
        if (!player.inventory.hasSpace) return player.message("You do not have enough inventory space to do that.")
        player.lockingQueue(TaskPriority.STANDARD, LockState.DELAY_ACTIONS) {
            player.filterableMessage("You dig through the earth...")
            player.faceTile(soil)
            player.animate(if (tool == Items.ROCK_PICK) ROCK_PICK_ANIM else TROWEL_ANIM)
            wait(4)
            val find = find(dig.finds, player.world.random(dig.finds.sumOf { it.weight } - 1))
            val item = find.item?.takeIf { allowed(player, it) }
            if (item == null || !player.inventory.add(item, find.amount).hasSucceeded()) {
                player.message("You don't find anything.")
                return@lockingQueue
            }
            player.message(if (dig == Dig.LEVEL_3) "You carefully clean your find with the specimen brush." else "You find something in the earth.")
            if (item == Items.ANCIENT_TALISMAN) {
                QuestHelper.start(player)
                player.queue { itemMessageBox("You find a strange talisman.", Items.ANCIENT_TALISMAN) }
            }
        }
    }

    fun searchTray(player: Player, tray: Tile) {
        when {
            stageOf(player) <= EXAM_1 -> player.message("You are not qualified to search here yet.")
            !player.inventory.contains(Items.SPECIMEN_JAR) -> player.message("You need a specimen jar to be able to search the tray.")
            !player.inventory.hasSpace -> player.message("You do not have enough inventory space to do that.")
            else ->
                player.lockingQueue(TaskPriority.STANDARD, LockState.DELAY_ACTIONS) {
                    player.filterableMessage("You sift through the earth in the tray.")
                    player.faceTile(tray)
                    player.animate(TROWEL_ANIM)
                    wait(4)
                    val found = find(SPECIMEN_TRAY, player.world.random(SPECIMEN_TRAY.sumOf { it.weight } - 1)).item
                    if (found != null && player.inventory.add(found).hasSucceeded()) player.message("You find something amongst the earth.") else player.message("You don't find anything.")
                }
        }
    }

    /** A workman's pocket: three in eleven it holds the skull, while the student in the green top still wants it. */
    fun stealSkull(player: Player): Boolean {
        if (!wantsLost(player, Student.GREEN) || player.world.random(10) >= 3 || !player.inventory.add(Items.ANIMAL_SKULL).hasSucceeded()) return false
        player.message("You steal an animal skull.")
        QuestHelper.start(player)
        return true
    }

    /** The bush with the teddy; true when it is found now. */
    fun searchBush(player: Player): Boolean = wantsLost(player, Student.PURPLE) && player.inventory.add(Items.TEDDY).hasSucceeded().also { if (it) QuestHelper.start(player) }

    // ------------------------------------------------------------------------------------------------ the shafts

    /** Rope on a winch: true when it is tied now. */
    fun tieRope(player: Player, west: Boolean): Boolean {
        if (stageOf(player) !in SHAFT..IGNITE || hasRope(player, west)) return false
        if (!player.inventory.remove(Items.ROPE).hasSucceeded()) return false
        mark(player, if (west) WEST_ROPE else NORTH_EAST_ROPE)
        return true
    }

    /** Where this winch puts the player down now, or null when he cannot go down (yet). */
    fun shaft(player: Player, west: Boolean): Tile? {
        val stage = stageOf(player)
        val cave = if (west) ALTAR_CAVE else DOUGS_CAVE
        return when {
            stage >= TABLET -> cave.transform(0, BLOWN_UP)
            stage >= SHAFT && hasRope(player, west) -> cave
            else -> null
        }
    }

    fun winch(player: Player, west: Boolean) {
        if (stageOf(player) < SHAFT) return player.queue { with(DigSiteTalk) { privateShaft() } }
        val down = shaft(player, west)
        player.lockingQueue(TaskPriority.STANDARD, LockState.DELAY_ACTIONS) {
            if (down == null) {
                player.message("You operate the winch...")
                wait(2)
                player.message("The bucket descends, but does not reach the bottom.")
                player.queue { with(DigSiteTalk) { bucket() } }
                return@lockingQueue
            }
            if (west) layTablet(player)
            player.message("You try to climb down the rope...")
            wait(1)
            player.message("You lower yourself into the shaft...")
            player.animate(BEND_DOWN_ANIM)
            wait(2)
            player.moveTo(down) // NOT-QUEST-TRAVEL: the shaft on the spot
            wait(1)
            player.message("You find yourself in a cavern...")
            QuestHelper.start(player)
        }
    }

    /** The tablet lies on the altar again for a player who lost it. */
    private fun layTablet(player: Player) {
        if (stageOf(player) == TABLET) player.setVarbit(TABLET_VARBIT, if (owns(player, Items.STONE_TABLET)) 1 else 0) else if (isFinished(player)) player.setVarbit(TABLET_VARBIT, 1)
    }

    fun takeTablet(player: Player) {
        if (stageOf(player) != TABLET || owns(player, Items.STONE_TABLET)) return player.message("Nothing interesting happens.")
        if (!player.inventory.add(Items.STONE_TABLET).hasSucceeded()) return player.message("You do not have enough inventory space to take the stone tablet.")
        player.setVarbit(TABLET_VARBIT, 1)
        player.message("You pick the stone tablet up.")
        QuestHelper.start(player)
    }

    // ------------------------------------------------------------------------------------------------ the explosive

    /** The key turns once; from then on the chest opens for this player. */
    fun openChest(player: Player): Boolean {
        if (!unlocked(player)) {
            if (!player.inventory.remove(Items.CHEST_KEY_709).hasSucceeded()) return false
            mark(player, CHEST_UNLOCKED)
            player.message("You use the key in the chest.")
        }
        return true
    }

    /** True when the chest gives up the powder now. */
    fun searchChest(player: Player): Boolean =
        unlocked(player) && stageOf(player) == EXPLOSIVE && !owns(player, Items.CHEMICAL_POWDER, Items.AMMONIUM_NITRATE) && player.inventory.add(Items.CHEMICAL_POWDER).hasSucceeded().also { if (it) QuestHelper.start(player) }

    fun openBarrel(player: Player): Boolean {
        if (stageOf(player) < SHAFT) return false
        player.setVarbit(BARREL_VARBIT, 1)
        return true
    }

    /** A vial of the liquid; the lid goes back on. */
    fun fillVial(player: Player): Boolean {
        if (player.getVarbit(BARREL_VARBIT) != 1 || !player.inventory.remove(Items.VIAL).hasSucceeded()) return false
        player.inventory.add(Items.UNIDENTIFIED_LIQUID)
        player.setVarbit(BARREL_VARBIT, 0)
        QuestHelper.start(player)
        return true
    }

    class Mix(val first: Int, val second: Int, val result: Int, val lines: List<String>)

    val MIXES =
        listOf(
            Mix(Items.AMMONIUM_NITRATE, Items.NITROGLYCERIN, Items.MIXED_CHEMICALS, listOf("You mix the nitrate powder into the liquid.", "It has produced a foul mixture.")),
            Mix(Items.MIXED_CHEMICALS, Items.GROUND_CHARCOAL, Items.MIXED_CHEMICALS_706, listOf("You mix the charcoal into the liquid.", "It has produced an even fouler mixture.")),
            Mix(Items.MIXED_CHEMICALS_706, Items.ARCENIA_ROOT, Items.CHEMICAL_COMPOUND, listOf("You mix the root into the mixture.", "You produce a potentially explosive compound.")),
        )

    fun mix(player: Player, mix: Mix): Boolean {
        if (player.skills.getCurrentLevel(Skills.HERBLORE) < 10) {
            player.message("You need level 10 Herblore to combine the chemicals.")
            return false
        }
        if (!player.inventory.contains(mix.first) || !player.inventory.contains(mix.second)) return false
        player.inventory.remove(mix.first)
        player.inventory.remove(mix.second)
        player.inventory.add(mix.result)
        mix.lines.forEach { player.message(it) }
        QuestHelper.start(player)
        return true
    }

    /** Liquids that go off when dropped, and for how many hitpoints (2009scape; as in Darkan never the last one). */
    val VOLATILE = mapOf(Items.UNIDENTIFIED_LIQUID to 25, Items.NITROGLYCERIN to 35, Items.MIXED_CHEMICALS to 45, Items.MIXED_CHEMICALS_706 to 55, Items.CHEMICAL_COMPOUND to 65)

    fun dropLiquid(player: Player, item: Int) {
        val damage = VOLATILE[item] ?: return
        if (!player.inventory.remove(item).hasSucceeded()) return
        player.forceChat(if (item == Items.NITROGLYCERIN) "Ow! The nitroglycerin exploded!" else "Ow! The liquid exploded!")
        player.message("You were injured by the burning liquid.")
        val hit = (damage * 10).coerceAtMost(player.getCurrentLifepoints() - 1)
        if (hit > 0) player.hit(hit, HitType.REGULAR_HIT)
    }

    fun pourCompound(player: Player): Boolean {
        if (stageOf(player) != EXPLOSIVE || !player.inventory.remove(Items.CHEMICAL_COMPOUND).hasSucceeded()) return false
        player.inventory.add(Items.VIAL)
        player.message("You pour the compound over the bricks...")
        return complete(player, EXPLOSIVE)
    }

    fun ignite(player: Player) {
        if (stageOf(player) != IGNITE) return player.message("Nothing interesting happens.")
        player.lockingQueue(TaskPriority.STRONG, LockState.FULL) {
            player.animate(BEND_DOWN_ANIM)
            player.message("You strike the tinderbox...")
            wait(3)
            player.message("Fizz...")
            player.forceChat("Woah! This is going to blow! I'd better run!")
            wait(1)
            player.walkTo(this, RUN_TO)
            var steps = 14
            while (steps-- > 0 && !player.tile.sameAs(RUN_TO)) wait(1)
            player.shakeCamera(frequency = 8, index = 0, time = 40, center = 20, amplitude = 128)
            wait(4)
            player.resetCamera()
            complete(player, IGNITE)
            layTablet(player)
            player.moveTo(AFTER_EXPLOSION) // NOT-QUEST-TRAVEL: the shaft on the spot
            player.queue { with(DigSiteTalk) { afterExplosion() } }
        }
    }

    val RUN_TO = Tile(3367, 9830, 0)

    val CERTIFICATES = listOf(Items.LEVEL_1_CERTIFICATE, Items.LEVEL_2_CERTIFICATE, Items.LEVEL_3_CERTIFICATE)

    const val BARREL_VARBIT = Varbits.VARBIT_2547
    const val TABLET_VARBIT = Varbits.VARBIT_2548
    private const val BEND_DOWN_ANIM = 827
    private const val TROWEL_ANIM = 2272
    private const val ROCK_PICK_ANIM = 4592
}
