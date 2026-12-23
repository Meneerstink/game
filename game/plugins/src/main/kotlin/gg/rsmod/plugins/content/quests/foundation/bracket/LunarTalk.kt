package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.LunarDiplomacy
import gg.rsmod.plugins.content.quests.foundation.QuestTranscript

/**
 * QUESTS-VOLLEDIG: Lunar Diplomacy's conversations, the literal OSRS Wiki transcripts in the order donor TSPS-241 plays them
 * (LunarDiplomacy.Quest.js: which talk at which stage, the conditions, the actions and the hand-ins). Stages are varbit 2448's live values.
 * The world (ships, brazier, items on objects) is LunarWorld.kt, the Dream World LunarDream.kt.
 */
object LunarTalk : QuestTranscript.Hooks {
    val transcript = QuestTranscript("lunar_diplomacy.json")

    // Varbit 2448 on OSRS (rsprox capture in the donor); 150 is never set.
    const val STARTED = 10
    const val SEAL = 20
    const val SAILED = 30
    const val CIRCLED = 40
    const val JACK_HINT = 45
    const val NAVIGATOR = 50
    const val JINX = 60
    const val SHULTZ_LESSON = 70
    const val FEAST = 80
    const val SUSPECT_MATE = 90
    const val SUSPECT_BOY = 100
    const val SYMBOLS = 110
    const val SYMBOLS_DONE = 120
    const val LUNAR_ISLE = 125
    const val TOWN = 130
    const val POTION_TASK = 135
    const val VIAL_GIVEN = 140
    const val POTION_GIVEN = 145
    const val STAFF_GIVEN = 155
    const val KINDLING_GIVEN = 160
    const val DREAM = 165
    const val BEING = 170
    const val FIGHT = 175
    const val DEFEATED = 180
    const val COMPLETE = 190

    /** Any quest item can be lost: the 667 lantern has no "no oil" form (OSRS 20722). */
    val EMERALD_LANTERNS = listOf(Items.EMERALD_LANTERN, Items.EMERALD_LANTERN_9065)
    const val LANTERN_FRAME = 4544
    private val LANTERN_FRAMES = 4544..4550
    val LUNAR_VIALS = listOf(Items.EMPTY_VIAL, Items.VIAL_OF_WATER_9086, Items.GUAM_VIAL, Items.MARR_VIAL, Items.GUAMMARR_VIAL)

    /** The eight pieces the Oneiromancer collects: name to item, with the transcript's hand-in, "lost it" and "replaced" ids. */
    class Piece(val key: String, val item: Int, val given: String, val lost: String, val replaced: String)

    val PIECES =
        listOf(
            Piece("helm", Items.LUNAR_HELM, "Xkld-c", "8CB0D5", "rSaPSD"),
            Piece("cape", Items.LUNAR_CAPE, "v49byn", "g23gZP", "wRY0WN"),
            Piece("amulet", Items.LUNAR_AMULET, "fyzpa5", "OexXBx", "lrDU0g"),
            Piece("torso", Items.LUNAR_TORSO, "I_YEkw", "bD32x8", "2vyh9u"),
            Piece("gloves", Items.LUNAR_GLOVES, "I9GEFm", "NO8fFX", "W84mby"),
            Piece("boots", Items.LUNAR_BOOTS, "dThWTV", "Ytfm_P", "0pCQAg"),
            Piece("trousers", Items.LUNAR_LEGS, "QKXEla", "7aZ9A5", "Hu6CJp"),
            Piece("ring", Items.LUNAR_RING, "0JK6TX", "BzXgp-", "xQ1LfM"),
        )
    private val SYMBOL_COUNTS = listOf("bV84hf", "teW44a", "yDfJDc", "KyZD5w", "sJO6ZZ")
    private val NO_SPACE = setOf("pbv8wa", "HMhfrf", "p58bPl", "fALgrL", "3Y38H6", "dcxk0k", "uaEdIa", "fDDv2-", "S3JBPg", "Bo8uYb", "u2Z4yT", "Y6Ms41", "XEKJgl", "t0DKof", "ACTec0", "TGBE_k", "6_kZ4Q")
    private val NEVER = setOf("7a7rqR", "ePtAns", "qauKyj", "gOFPnU", "_ivUya", "cIIQOf", "1eOdjH", "QVabbc")

    // ------------------------------------------------------------------------------------------- saved state

    private val symbolsKey = AttributeKey<String>(persistenceKey = "lunar_symbols")
    private val givenKey = AttributeKey<String>(persistenceKey = "lunar_given")
    private val flagsKey = AttributeKey<String>(persistenceKey = "lunar_flags")

    /** The symbol object just looked at with the lantern, until its menu rubs it out. */
    val pendingSymbol = AttributeKey<Int>()

    /** Who the running conversation is with: some start from an object, without an interacting npc. */
    private val talkingKey = AttributeKey<Int>()

    private fun talkingTo(player: Player) = player.attr[talkingKey] ?: -1

    suspend fun play(task: QueueTask, npc: Int, variant: String, from: Int = 0) {
        task.player.attr[talkingKey] = npc
        LunarWorld.cancelDeparture(task.player)
        transcript.play(task, npc, variant, this, from)
        LunarWorld.depart(task.player)
    }

    /** Whether [npc] has something to say now; never [variant], which may already move the quest on. */
    fun answers(player: Player, npc: Int): Boolean {
        val stage = stage(player)
        return when {
            LunarDream.answers(player, npc) -> true
            npc in LOKARS -> true
            npc == Npcs.BRUNDT_THE_CHIEFTAIN -> stage >= STARTED
            npc in BENTLEYS || npc == Npcs.BIRDSEYE_JACK || npc in CREW_NAMES -> stage >= SAILED
            npc in setOf(Npcs.ONEIROMANCER, Npcs.BABA_YAGA, Npcs.PAULINE_POLARIS, Npcs.METEORA, Npcs.SELENE, Npcs.RIMAE_SIRSALIS) -> stage >= LUNAR_ISLE
            else -> false
        }
    }

    suspend fun talk(task: QueueTask, npc: Int) {
        val player = task.player
        if (npc == LunarDream.MIMIC && LunarDream.mimicShows(player)) return
        (LunarDream.variant(player, npc) ?: variant(player, npc))?.let { play(task, npc, it) }
    }

    fun journalExtra(player: Player): List<String> {
        val stage = stage(player)
        return when {
            stage in SYMBOLS until SYMBOLS_DONE -> listOf("I have rubbed out ${symbols(player).size} of the 5 symbols.")
            stage == STAFF_GIVEN -> listOf("The Oneiromancer has ${givenCount(player)} of the 8 pieces.")
            else -> emptyList()
        }
    }

    private fun list(player: Player, key: AttributeKey<String>): List<String> = player.attr[key]?.split(",")?.filter { it.isNotEmpty() } ?: emptyList()

    private fun add(player: Player, key: AttributeKey<String>, value: String) {
        if (value !in list(player, key)) player.attr[key] = (list(player, key) + value).joinToString(",")
    }

    fun symbols(player: Player): List<Int> = list(player, symbolsKey).map { it.toInt() }

    fun given(player: Player, piece: Piece): Boolean = piece.key in list(player, givenKey)

    private fun givenCount(player: Player) = PIECES.count { given(player, it) }

    /** "baba", "selene", "meteora", "rimae", "pauline": that first talk was heard; "brazier" = lit. */
    fun flag(player: Player, name: String): Boolean = name in list(player, flagsKey)

    fun flag(player: Player, name: String, on: Boolean) {
        if (on) add(player, flagsKey, name) else player.attr[flagsKey] = (list(player, flagsKey) - name).joinToString(",")
        LunarWorld.HEARD[name]?.let { player.setVarbit(it, if (on) 1 else 0) }
    }

    fun reset(player: Player) {
        listOf(symbolsKey, givenKey, flagsKey).forEach { player.attr.remove(it) }
        player.attr.remove(pendingSymbol)
    }

    private fun stage(player: Player) = LunarDiplomacy.stage(player)

    private fun moveTo(player: Player, stage: Int) = LunarDiplomacy.moveOn(player, stage)

    private fun between(player: Player, from: Int, before: Int = COMPLETE) = stage(player).let { it >= from && it < before }

    fun held(player: Player, item: Int) = player.inventory.contains(item)

    fun owned(player: Player, item: Int) = held(player, item) || player.equipment.contains(item) || player.bank.contains(item)

    fun hasSeal(player: Player) = held(player, Items.SEAL_OF_PASSAGE) || player.equipment.contains(Items.SEAL_OF_PASSAGE)

    private fun hasFrame(player: Player) = LANTERN_FRAMES.any { held(player, it) }

    private fun hasLantern(player: Player) = EMERALD_LANTERNS.any { held(player, it) }

    private fun hasVial(player: Player) = LUNAR_VIALS.any { held(player, it) }

    private fun give(player: Player, item: Int, what: String, amount: Int = 1): Boolean {
        if (player.inventory.add(item, amount, assureFullInsertion = true).hasSucceeded()) return true
        player.message("You need a free inventory space for the $what.")
        return false
    }

    fun wearsCeremonial(player: Player): Boolean = (PIECES.map { it.item } + Items.LUNAR_STAFF).all { player.equipment.contains(it) }

    // ------------------------------------------------------------------------------------------- which conversation

    private const val COVE = "pirates-cove-talking-to-"
    private const val CREW = "pirates-cove-talking-to-the-crew-"
    private const val START = "getting-started-"
    private const val POTION = "obtaining-the-waking-sleep-potion-talking-to-"
    private const val CLOTHES = "obtaining-the-lunar-clothing-talking-to-"
    const val LOST_ITEMS = "obtaining-the-lunar-clothing-talking-to-the-oneironmancer-after-losing-some-items"

    private val RELLEKKA_DOCK = Tile(2620, 3693, 0)

    fun atRellekka(tile: Tile) = tile.x in 2600..2640 && tile.z in 3670..3710

    fun atCove(tile: Tile) = tile.x in 2200..2240 && tile.z in 3780..3822

    fun atLunarShip(tile: Tile) = tile.x in 2110..2152 && tile.z in 3880..3925

    val CREW_NAMES =
        mapOf(
            Npcs.CABIN_BOY to "cabin-boy", Npcs.BEEFY_BURNS to "beefy-burns", Npcs.EAGLEEYE_SHULTZ to "eagle-eye-shultz",
            Npcs.FIRST_MATE_DAVEYBOY to "first-mate-davey-boy", Npcs.PICARRON_PETE to "picarron-pete", Npcs.BEDREAD_THE_BOLD to "bedread-the-bold",
            Npcs.TOMMY_2TIMES to "tommy-2-times", Npcs.MURKY_PAT to "murky-pat", Npcs.JACK_SAILS to "jack-sails", Npcs.BETTY_BBOPPIN to "betty-b-boppin",
            Npcs.BEEDYEYE_JONES to "beedy-eye-jones", Npcs.JENNY_BLADE to "jenny-blade", Npcs.LECHEROUS_LEE to "lecherous-lee", Npcs.STICKY_SANDERS to "sticky-sanders",
        )
    val LOKARS = setOf(Npcs.LOKAR_SEARUNNER, Npcs.LOKAR_SEARUNNER_4537)
    val BENTLEYS = setOf(Npcs.CAPTAIN_BENTLEY, Npcs.CAPTAIN_BENTLEY_408)

    /** What [npc] says now, or null when this quest has nothing for them. Picking some talks already moves the quest on (as the donor). */
    fun variant(player: Player, npc: Int): String? {
        val stage = stage(player)
        return when {
            npc in LOKARS -> lokar(player, stage)
            npc == Npcs.BRUNDT_THE_CHIEFTAIN -> brundt(player, stage)
            stage < SAILED -> null
            npc in BENTLEYS -> bentley(player, stage)
            npc == Npcs.BIRDSEYE_JACK -> jack(player, stage)
            npc in CREW_NAMES -> crew(player, CREW_NAMES.getValue(npc), stage)
            stage < LUNAR_ISLE -> null
            npc == Npcs.ONEIROMANCER -> oneiromancer(player, stage)
            npc == Npcs.BABA_YAGA ->
                if (stage >= POTION_GIVEN) {
                    "lunar-isle-talking-to-baba-yaga-after-after-arriving-to-lunar-isle"
                } else if (flag(player, "baba")) {
                    POTION + "baba-yaga-again"
                } else {
                    POTION + "baba-yaga"
                }
            npc == Npcs.PAULINE_POLARIS -> {
                flag(player, "pauline", true)
                CLOTHES + if (stage >= STAFF_GIVEN && !held(player, Items.LUNAR_CAPE)) "pauline-polaris-to-get-the-lunar-cape" else "pauline-polaris-after-guessing-her-alias-name-correctly"
            }
            npc == Npcs.METEORA -> meteora(player, stage)
            npc == Npcs.SELENE ->
                CLOTHES + if (stage >= STAFF_GIVEN && !held(player, Items.LUNAR_RING) && flag(player, "selene")) "selene-after-getting-the-clue-for-the-ring" else "selene-to-get-the-ring"
            npc == Npcs.RIMAE_SIRSALIS -> {
                flag(player, "rimae", true)
                CLOTHES +
                    when {
                        stage < STAFF_GIVEN -> "rimae-sirsalis-about-the-ceremonial-clothes"
                        held(player, Items.SUQAH_HIDE) -> "rimae-sirsalis-while-holding-suqah-hides"
                        else -> "rimae-sirsalis-before-getting-suqah-hides"
                    }
            }
            else -> null
        }
    }

    private fun lokar(player: Player, stage: Int): String =
        when {
            stage >= SAILED && atRellekka(player.tile) -> COVE + "lokar-searunner-in-rellekka-after-visiting-pirates-cove-" + if (hasSeal(player)) "with-a-seal-of-passage" else "without-a-seal-of-passage"
            stage >= SAILED -> COVE + "lokar-searunner-at-pirates-cove"
            stage >= SEAL -> START + if (hasSeal(player)) "returning-to-lokar-searunner-holding-the-seal-of-passage" else "returning-to-lokar-searunner-after-losing-the-seal-of-passage"
            stage >= STARTED -> START + "talking-to-lokar-searunner-before-getting-the-seal-of-passage"
            else -> START + "talking-to-lokar-searunner"
        }

    private fun brundt(player: Player, stage: Int): String? =
        when {
            stage < STARTED -> null
            stage < SEAL -> START + "talking-to-brundt-the-chieftain-before-getting-the-seal-of-passage"
            !hasSeal(player) -> START + "talking-to-brundt-the-chieftain-after-losing-the-seal-of-passage"
            stage >= COMPLETE -> "post-quest-talking-to-brundt-the-chieftain-after-the-quest"
            else -> START + "talking-to-brundt-the-chieftain-holding-the-seal-of-passage"
        }

    private fun bentley(player: Player, stage: Int): String =
        when {
            stage >= LUNAR_ISLE -> if (atCove(player.tile)) "lunar-isle-talking-to-captain-bentley-on-pirates-cove-after-visiting-lunar-isle" else "lunar-isle-talking-to-captain-bentley-on-lunar-isle"
            stage >= SYMBOLS_DONE -> COVE + "captain-bentley-after-removing-the-jinx"
            stage >= SYMBOLS -> CREW + "after-learning-about-the-symbols-captain-bentley"
            stage >= SUSPECT_BOY -> CREW + "after-suspecting-the-cabin-boy-captain-bentley"
            stage >= SUSPECT_MATE -> CREW + "after-suspecting-the-first-mate-captain-bentley"
            stage >= FEAST -> CREW + "about-the-feast-captain-bentley"
            stage >= SHULTZ_LESSON -> CREW + "while-in-search-of-the-jinx-captain-bentley"
            stage >= JINX -> CREW + "after-learning-about-the-jinx-captain-bentley"
            stage >= NAVIGATOR -> CREW + "after-suggesting-it-s-the-navigator-s-fault-captain-bentley"
            stage >= JACK_HINT -> COVE + "captain-bentley-after-speaking-with-birds-eye-jack"
            stage >= CIRCLED -> COVE + "captain-bentley-after-sailing-in-a-circle"
            else -> COVE + "captain-bentley-before-setting-sail"
        }

    private fun jack(player: Player, stage: Int): String =
        when {
            stage >= LUNAR_ISLE -> CREW + "after-sailing-to-lunar-isle-bird-s-eye-jack"
            stage >= SYMBOLS_DONE -> CREW + "after-removing-the-jinx-bird-s-eye-jack"
            stage >= SYMBOLS -> CREW + "after-learning-about-the-symbols-bird-s-eye-jack"
            stage >= SUSPECT_BOY -> CREW + "after-suspecting-the-cabin-boy-bird-s-eye-jack"
            stage >= SUSPECT_MATE -> CREW + "after-suspecting-the-first-mate-birds-eye-jack"
            stage >= FEAST -> CREW + "about-the-feast-birds-eye-jack"
            stage >= SHULTZ_LESSON -> CREW + "while-in-search-of-the-jinx-birds-eye-jack"
            stage >= JINX -> CREW + "after-learning-about-the-jinx-birds-eye-jack"
            stage >= NAVIGATOR -> {
                moveTo(player, JINX)
                COVE + "birds-eye-jack-after-suggesting-it-s-the-navigator-s-fault"
            }
            stage >= JACK_HINT -> COVE + "birds-eye-jack-at-the-captain-s-suggestion-talking-to-birds-eye-jack-again"
            stage >= CIRCLED -> {
                moveTo(player, JACK_HINT)
                COVE + "birds-eye-jack-at-the-captain-s-suggestion"
            }
            else -> CREW + "before-setting-sail-birds-eye-jack"
        }

    private fun crew(player: Player, name: String, stage: Int): String {
        val known = transcript.variants

        fun of(family: String, vararg other: String) = (listOf(name) + other).map { "$CREW$family-$it" }.first { it in known }
        return when {
            stage >= LUNAR_ISLE -> of("after-sailing-to-lunar-isle", "other-crewmembers")
            stage >= SYMBOLS_DONE -> of("after-removing-the-jinx", "other-crewmembers")
            stage >= SYMBOLS -> of("after-learning-about-the-symbols", "lecherous-lee-or-sticky-sanders".takeIf { name in it } ?: "eagle-eye-shultz-or-beefy-burns".takeIf { name in it } ?: "first-mate-davey-boy-or-picarron-pete")
            stage >= SUSPECT_BOY -> if (name == "cabin-boy") COVE + "the-cabin-boy-after-suspecting-him" else of("after-suspecting-the-cabin-boy", "other-crewmembers")
            stage >= SUSPECT_MATE && name == "first-mate-davey-boy" -> {
                moveTo(player, SUSPECT_BOY)
                COVE + "first-mate-davey-boy-after-suspecting-him"
            }
            stage >= SUSPECT_MATE -> of("after-suspecting-the-first-mate")
            stage >= FEAST && name == "lecherous-lee" -> {
                moveTo(player, SUSPECT_MATE)
                COVE + "lecherous-lee-about-the-feast"
            }
            stage >= FEAST -> of("about-the-feast")
            stage >= SHULTZ_LESSON && name == "beefy-burns" -> {
                moveTo(player, FEAST)
                COVE + "beefy-burns-while-in-search-of-the-jinx"
            }
            stage >= SHULTZ_LESSON -> of("while-in-search-of-the-jinx")
            stage >= JINX && name == "eagle-eye-shultz" -> {
                moveTo(player, SHULTZ_LESSON)
                COVE + "eagle-eye-shultz-after-learning-about-the-jinx"
            }
            stage >= JINX -> of("after-learning-about-the-jinx")
            stage >= NAVIGATOR -> of("after-suggesting-it-s-the-navigator-s-fault")
            stage < CIRCLED && "${CREW}before-setting-sail-$name" in known -> of("before-setting-sail")
            else -> of("after-sailing-in-a-circle")
        }
    }

    private fun oneiromancer(player: Player, stage: Int): String =
        when {
            stage >= COMPLETE -> "post-quest-talking-to-the-oneiromancer-after-the-quest"
            stage >= DEFEATED -> "finishing-up-talking-to-the-oneiromancer-after-defeating-me"
            stage >= DREAM ->
                "visiting-the-dream-world-talking-to-the-oneiromancer-after-" +
                    if (LunarDream.allWon(player)) "completing-the-6-challenges" else if (stage >= BEING) "talking-to-the-ethereal-being" else "entering-the-dream-world"
            stage >= KINDLING_GIVEN -> if (missingCeremonial(player)) LOST_ITEMS else CLOTHES + "the-oneiromancer-after-getting-the-kindling"
            stage >= STAFF_GIVEN -> CLOTHES + "oneiromancer-after-obtaining-some-lunar-clothing"
            stage >= POTION_GIVEN -> if (held(player, Items.LUNAR_STAFF)) CLOTHES + "the-oneiromancer-while-holding-the-lunar-staff" else "obtaining-the-lunar-staff-talking-to-the-oneiromancer-again"
            stage >= POTION_TASK && held(player, Items.WAKING_SLEEP_VIAL) -> "obtaining-the-lunar-staff-talking-to-the-oneiromancer-with-a-waking-sleep-vial"
            stage >= POTION_TASK -> POTION + if (hasVial(player)) "the-oneiromancer-again" else "the-oneiromancer-without-a-waking-sleep-vial"
            else -> {
                if (hasSeal(player)) moveTo(player, POTION_TASK) else player.message("You need your Seal of passage before the Oneiromancer will begin the ceremony.")
                POTION + "the-oneiromancer"
            }
        }

    private fun missingCeremonial(player: Player): Boolean =
        (!held(player, Items.KINDLING) && !held(player, Items.SOAKED_KINDLING)) || (listOf(Items.WAKING_SLEEP_VIAL, Items.LUNAR_STAFF) + PIECES.map { it.item }).any { !held(player, it) }

    private fun meteora(player: Player, stage: Int): String =
        when {
            stage < STAFF_GIVEN || held(player, Items.LUNAR_AMULET) -> "lunar-isle-talking-to-meteora"
            held(player, Items.A_SPECIAL_TIARA) -> CLOTHES + "meteora-while-holding-the-tiara"
            !flag(player, "meteora") -> {
                flag(player, "meteora", true)
                CLOTHES + "meteora-about-the-amulet"
            }
            else -> CLOTHES + "meteora-before-getting-the-tiara"
        }

    // ------------------------------------------------------------------------------------------- the conversation's questions

    override fun condition(player: Player, id: String, text: String): Boolean? {
        LunarDream.condition(player, id)?.let { return it }
        if (id in NO_SPACE) return player.inventory.isFull
        if (id in NEVER) return false
        PIECES.firstOrNull { it.given == id }?.let { return stage(player) == STAFF_GIVEN && !given(player, it) && held(player, it.item) }
        PIECES.firstOrNull { it.lost == id }?.let { return between(player, KINDLING_GIVEN) && givenCount(player) == PIECES.size && !owned(player, it.item) }
        SYMBOL_COUNTS.indexOf(id).takeIf { it >= 0 }?.let { return symbols(player).size == it }
        return when (id) {
            "KxhOJ0", "TVf6v-", "dzXdii" -> !hasSeal(player)
            "LzKm31" -> hasSeal(player)
            "Vgk7Rd" -> held(player, Items.EMERALD_LENS) && hasFrame(player)
            "t_H1vo" -> hasLantern(player)
            "_IbvpA" -> !held(player, Items.EMERALD_LENS)
            "RXAabR", "Y-2VRV", "G7EcK0" -> !player.inventory.isFull
            "FmtD0s" -> hasFrame(player) || hasLantern(player)
            "6rhuqK", "Y3lkJM" -> !hasFrame(player) && !hasLantern(player)
            "uRl4W4" -> held(player, Items.EMERALD_LENS)
            "whemhk" -> player.inventory.getItemCount(Items.COINS_995) < tanCost(player)
            "WOLXB-" -> givenCount(player) < PIECES.size
            "5Nc7Zr" -> givenCount(player) == PIECES.size
            "DlGcHU" -> player.inventory.freeSlotCount < 11
            "DP04RI" -> between(player, KINDLING_GIVEN) && !owned(player, Items.LUNAR_STAFF)
            "Jivpuw" -> between(player, KINDLING_GIVEN) && !held(player, Items.KINDLING) && !held(player, Items.SOAKED_KINDLING)
            "2V5QKg" -> between(player, KINDLING_GIVEN) && !held(player, Items.WAKING_SLEEP_VIAL)
            "ecGB7P" -> !flag(player, "brazier")
            "3o6J8_" -> !wearsCeremonial(player)
            "6Ps_KA" -> !LunarDream.hasAxe(player)
            else -> null
        }
    }

    override fun entered(player: Player, id: String) {
        if (id in SYMBOL_COUNTS) return rubOut(player)
        PIECES.firstOrNull { it.given == id }?.let { piece ->
            if (player.inventory.remove(piece.item).hasSucceeded()) add(player, givenKey, piece.key)
            return
        }
        when (id) {
            // OSRS Wiki: used without the full Lunar equipment the kindling "will not work and will be lost".
            "3o6J8_" -> player.inventory.remove(Items.SOAKED_KINDLING)
            "DP04RI" -> give(player, Items.LUNAR_STAFF, "lunar staff")
            "Jivpuw" -> give(player, Items.KINDLING, "kindling")
            "2V5QKg" -> give(player, Items.WAKING_SLEEP_VIAL, "waking sleep vial")
        }
    }

    /** The menu after the lantern showed a symbol: it is gone for good, stage 110 + 2 a symbol. */
    private fun rubOut(player: Player) {
        val symbol = player.attr[pendingSymbol] ?: return
        player.attr.remove(pendingSymbol)
        if (!between(player, SYMBOLS, LUNAR_ISLE) || symbol in symbols(player)) return
        add(player, symbolsKey, symbol.toString())
        LunarWorld.rubbed(player, symbol)
        moveTo(player, SYMBOLS + 2 * symbols(player).size.coerceAtMost(5))
    }

    override fun choice(player: Player, option: String) {
        val npc = talkingTo(player)
        if (LunarDream.choice(player, npc, option)) return
        val stage = stage(player)
        when (option) {
            "Yes." -> if (npc in LOKARS && stage == 0) LunarDiplomacy.begin(player)
            "That's fine, I'm just going to Pirates' Cove." -> if (npc in LOKARS && stage >= SAILED && atRellekka(player.tile)) LunarWorld.ferryAfterTalk(player, LunarWorld.Route.COVE)
            "Can you take me back to Rellekka?" -> if (npc in LOKARS && stage >= SAILED && atCove(player.tile)) LunarWorld.ferryAfterTalk(player, LunarWorld.Route.RELLEKKA)
            "Go now." -> if (npc in LOKARS && stage >= SAILED && hasSeal(player)) LunarWorld.ferryAfterTalk(player, LunarWorld.Route.COVE)
            "Perhaps it's the Navigator's fault?" -> if (npc in BENTLEYS && stage == JACK_HINT) moveTo(player, NAVIGATOR)
            "That seems like a fair deal." -> if (npc == Npcs.RIMAE_SIRSALIS && between(player, STAFF_GIVEN, KINDLING_GIVEN)) tan(player)
            "Jane Blud-Hagic-Maid" -> if (npc == Npcs.PAULINE_POLARIS && between(player, STAFF_GIVEN, KINDLING_GIVEN) && !held(player, Items.LUNAR_CAPE)) give(player, Items.LUNAR_CAPE, "cape")
            "I'm looking for a ring." -> if (npc == Npcs.SELENE && between(player, STAFF_GIVEN, KINDLING_GIVEN)) flag(player, "selene", true)
        }
    }

    private fun tanCost(player: Player) = player.inventory.getItemCount(Items.SUQAH_HIDE) * 100

    private fun tan(player: Player) {
        val hides = player.inventory.getItemCount(Items.SUQAH_HIDE)
        val cost = tanCost(player)
        if (hides == 0) return player.message("You have no Suqah hides for Rimae to tan.")
        if (player.inventory.remove(Items.COINS_995, cost, assureFullRemoval = true).hasFailed()) return player.message("Rimae needs $cost coins to tan $hides hide${if (hides == 1) "" else "s"}.")
        player.inventory.remove(Items.SUQAH_HIDE, hides)
        player.inventory.add(Items.SUQAH_LEATHER, hides)
    }

    override suspend fun action(task: QueueTask, player: Player, id: String, text: String): Boolean {
        if (LunarDream.action(task, player, id, text)) return true
        val stage = stage(player)
        PIECES.firstOrNull { it.replaced == id }?.let { piece ->
            if (between(player, KINDLING_GIVEN) && given(player, piece) && !owned(player, piece.item)) give(player, piece.item, "replacement")
            return true
        }
        when (id) {
            // Digging up Selene's ring: the box first, then the ring.
            "-xX3Sr" -> {
                task.messageBox(text)
                val ring = PIECES.first { it.key == "ring" }
                if (between(player, STAFF_GIVEN, KINDLING_GIVEN) && !held(player, ring.item) && !given(player, ring)) give(player, ring.item, "ring")
            }
            "Zy03Vt", "1iO5AM" -> if (stage >= SAILED && atRellekka(player.tile)) LunarWorld.ferryAfterTalk(player, LunarWorld.Route.COVE)
            "XRE4z2" -> if (stage >= SAILED && atCove(player.tile)) LunarWorld.ferryAfterTalk(player, LunarWorld.Route.RELLEKKA)
            "1gG1ox", "mmhSS4", "_IDJDQ" -> if (between(player, DREAM, DEFEATED)) play(task, Npcs.ONEIROMANCER, LOST_ITEMS, from = 2)
            "szE3tO" ->
                if (stage >= LUNAR_ISLE && atCove(player.tile)) {
                    if (hasSeal(player)) LunarWorld.ferryAfterTalk(player, LunarWorld.Route.LUNAR_ISLE) else player.message("Captain Bentley will not sail without a Seal of passage.")
                }
            "QIGQSG" -> if (stage >= LUNAR_ISLE && atLunarShip(player.tile)) LunarWorld.ferryAfterTalk(player, LunarWorld.Route.COVE_FROM_ISLE)
            "jJ33Bh" ->
                if (stage == STARTED) {
                    giveSeal(player)
                    if (hasSeal(player)) moveTo(player, SEAL)
                }
            "-i30_x" ->
                if (stage == SUSPECT_BOY) {
                    giveLens(player)
                    giveFrame(player)
                    if (hasLantern(player) || (held(player, Items.EMERALD_LENS) && hasFrame(player))) moveTo(player, SYMBOLS)
                }
            "YeWGnS" -> if (between(player, SUSPECT_BOY, LUNAR_ISLE)) giveLens(player)
            "7DnFjZ" -> if (between(player, SUSPECT_BOY, LUNAR_ISLE)) giveFrame(player)
            // Played at the line before it (the sails, the lectern's fade, the glimpse of the symbol).
            "LjKMYd", "ML3CY4", "EJZ-fm", "2BWxI9", "2cuAAO", "5X1hUh", "7CiwxU" -> {}
            "coPu8b" -> LunarWorld.useKindling(player)
            else -> return false
        }
        return true
    }

    private fun giveSeal(player: Player) {
        if (!hasSeal(player)) give(player, Items.SEAL_OF_PASSAGE, "Seal of passage")
    }

    private fun giveLens(player: Player) {
        if (!held(player, Items.EMERALD_LENS) && !hasLantern(player)) give(player, Items.EMERALD_LENS, "emerald lens")
    }

    private fun giveFrame(player: Player) {
        if (!hasFrame(player) && !hasLantern(player)) give(player, LANTERN_FRAME, "lantern frame")
    }

    override suspend fun line(task: QueueTask, player: Player, speaker: String, text: String) {
        val npc = talkingTo(player)
        if (LunarDream.line(task, player, npc, text)) return
        val stage = stage(player)
        when (npc) {
            in LOKARS -> if (text == "I suppose that will have to do." && stage == SEAL && hasSeal(player)) LunarWorld.sailToCove(task, player)
            in BENTLEYS ->
                if (text in CIRCLE_LINES && stage >= SAILED && stage < SYMBOLS_DONE) {
                    LunarWorld.sailCircle(task, player)
                } else if (text == "Very well. It's off we go!" && stage == SYMBOLS_DONE) {
                    if (hasSeal(player)) LunarWorld.sailToIsle(task, player) else player.message("You need your Seal of passage before you can land on Lunar Isle.")
                }
            Npcs.BRUNDT_THE_CHIEFTAIN -> if (stage >= STARTED && (text.startsWith("Then you had better take a replacement") || text.startsWith("Ok, here you go."))) giveSeal(player)
            Npcs.BABA_YAGA ->
                // Both talks have the recipe line, only the first the vial line.
                if (stage >= POTION_TASK && (text.startsWith("You'll also need a special vial") || text.startsWith("You'll need 1 guam leaf"))) {
                    flag(player, "baba", true)
                    if (!hasVial(player) && !held(player, Items.WAKING_SLEEP_VIAL)) give(player, Items.EMPTY_VIAL, "special vial")
                    if (stage == POTION_TASK) moveTo(player, VIAL_GIVEN)
                }
            Npcs.ONEIROMANCER -> oneiromancerLine(player, stage, text)
            Npcs.METEORA ->
                if (text.startsWith("Sure, yeah, gimmie it yo.") && between(player, STAFF_GIVEN, KINDLING_GIVEN) && !held(player, Items.LUNAR_AMULET) && player.inventory.remove(Items.A_SPECIAL_TIARA).hasSucceeded()) {
                    player.inventory.add(Items.LUNAR_AMULET)
                }
        }
    }

    private fun oneiromancerLine(player: Player, stage: Int, text: String) {
        when {
            text.startsWith("Well done, I'll take that for safe keeping.") && stage in POTION_TASK until POTION_GIVEN ->
                if (player.inventory.remove(Items.WAKING_SLEEP_VIAL).hasSucceeded()) moveTo(player, POTION_GIVEN)
            text.startsWith("Well done, pass it here.") && stage == POTION_GIVEN ->
                if (player.inventory.remove(Items.LUNAR_STAFF).hasSucceeded()) moveTo(player, STAFF_GIVEN)
            text == "Thanks!" && stage == STAFF_GIVEN && givenCount(player) == PIECES.size -> returnClothes(player)
            text.startsWith("Well done! You must be rewarded for this great deed.") && stage == DEFEATED ->
                if (hasSeal(player)) LunarDiplomacy.finishQuest(player) else player.message("You need your Seal of passage before the Oneiromancer can complete the ceremony.")
        }
    }

    /** Everything comes back, with the kindling: 11 spaces. */
    private fun returnClothes(player: Player) {
        if (player.inventory.freeSlotCount < 11) return player.message("You need more inventory space to carry everything back.")
        (PIECES.map { it.item } + Items.LUNAR_STAFF + Items.WAKING_SLEEP_VIAL).forEach { player.inventory.add(it) }
        if (!held(player, Items.KINDLING) && !held(player, Items.SOAKED_KINDLING)) player.inventory.add(Items.KINDLING)
        moveTo(player, KINDLING_GIVEN)
    }

    /** We have no Fremennik names (left out of The Fremennik Trials): the player's own. */
    override fun words(player: Player, text: String): String =
        LunarDream.words(player, text).replace("[Fremennik name]", player.username).let {
            if (talkingTo(player) == Npcs.RIMAE_SIRSALIS) it.replace("[number]", tanCost(player).toString()) else it
        }

    override fun speaker(player: Player, speaker: String): Int? =
        when (speaker) {
            "Parrot" -> Npcs.PARROT_4535
            "Ethereal Mimic" -> LunarDream.mimicHead(player)
            else -> null
        }

    /** The lines after which the Lady Zay sails round the island. */
    private val CIRCLE_LINES =
        setOf("She's blowing a storm, cap'n! *Brarrrrrk*", "Yes, you're right, perhaps it was just a freak wind. Off we go!", "I suppose so. Off we go!")
}
