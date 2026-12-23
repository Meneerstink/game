package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.QuestTranscript

/**
 * QUESTS-VOLLEDIG: The Fremennik Exiles' conversations, the literal OSRS Wiki transcripts in the order donor TSPS-241 plays them.
 * Stages are varbit 9459's OSRS values. Objects, fights, the lock and the ferries are ExilesWorld.kt.
 */
object ExilesTalk : QuestTranscript.Hooks {
    val transcript = QuestTranscript("fremennik_exiles.json")

    const val STARTED = 5
    const val BRIEFED = 10
    const val INVESTIGATING = 15
    const val REPORTED = 20
    const val REPORT_ACK = 25
    const val REPORT_EXPLAINED = 30
    const val EXILED = 35
    const val EXILED_BRIEFED = 40
    const val COMPONENTS = 50
    const val SHIELD_GIVEN = 55
    const val KEGS_REQUESTED = 60
    const val KEGS_DRUNK = 65
    const val MARKET = 70
    const val MARKET_FIGHT = 77
    const val MARKET_DONE = 80
    const val BOAT = 85
    const val DOOR_TOLD = 90
    const val DOOR_OPEN = 95
    const val PRISON = 100
    const val TYPHOR_DEAD = 105
    const val JORMUNGAND_PHASE = 110
    const val JORMUNGAND_DEAD = 115
    const val CELEBRATION = 120
    const val COMPLETE = 130

    // The nine quest items of the import batch (work/run-2312/exiles/dry.txt).
    const val FANG = 26174
    const val VENOM_GLAND = 26175
    const val LETTER = 26176
    const val V_SIGIL = 26177
    const val V_SIGIL_E = 26178
    const val MOLTEN_GLASS_I = 26179
    const val LUNAR_GLASS = 26180
    const val POLISHING_ROCK = 26181
    const val VS_SHIELD = 26182

    private const val SHIELD_PRICE = 150_000
    private const val ASTRALS = 100
    private const val SIGIL_BARS = 3
    private val KEGS = listOf(Items.KEG_OF_BEER, Items.KEG_OF_BEER_3801)

    // ------------------------------------------------------------------------------------------- saved state

    private val flagsKey = AttributeKey<String>(persistenceKey = "exiles_flags")

    /** Who the running conversation is with: objects start some without an interacting npc. */
    private val talkingKey = AttributeKey<Int>()

    /** Everything the quest remembers besides its stage. */
    enum class Flag {
        YOUNGLING_KILLED, SAND_SEARCHED, LETTER_READ, FREYGERD_HEARD_ALL,
        ASKED_SHIELD, ASKED_GLASS, ASKED_ROCK, ASKED_SIGIL,
        BARDUR_GAVE, BABA_MET, GLASS_IMBUED, ROCK_TRIED, PEER_FORGOT, ROCK_IN_GEYSER,
    }

    private fun flags(player: Player) = player.attr[flagsKey]?.split(",")?.filter { it.isNotEmpty() } ?: emptyList()

    fun flag(player: Player, flag: Flag) = flag.name in flags(player)

    fun flag(player: Player, flag: Flag, on: Boolean) {
        player.attr[flagsKey] = (flags(player) - flag.name + if (on) listOf(flag.name) else emptyList()).joinToString(",")
    }

    fun reset(player: Player) = player.attr.remove(flagsKey)

    private fun stage(player: Player) = FremennikExiles.stage(player)

    private fun moveTo(player: Player, stage: Int) = FremennikExiles.moveOn(player, stage)

    fun held(player: Player, item: Int) = player.inventory.contains(item)

    fun owned(player: Player, item: Int) = held(player, item) || player.equipment.contains(item) || player.bank.contains(item)

    fun exiled(player: Player) = stage(player) in EXILED until MARKET

    private fun kegs(player: Player) = KEGS.sumOf { player.inventory.getItemCount(it) }

    private fun gloves(player: Player) = player.equipment.contains(Items.ICE_GLOVES)

    private fun give(player: Player, item: Int, what: String): Boolean {
        if (player.inventory.add(item, 1, assureFullInsertion = true).hasSucceeded()) return true
        player.message("You need a free inventory space for the $what.")
        return false
    }

    // ------------------------------------------------------------------------------------------- which conversation

    private const val START = "starting-out-brundt-the-chieftain"
    private const val LOOK = "investigating-the-disturbance-"
    private const val LETTER_TALK = LOOK + "after-acquiring-the-unsealed-letter-"
    private const val MAKING = "making-v-s-shield-"
    private const val SHIELD = MAKING + "making-the-shield-"
    private const val NO_KEGS = SHIELD + "brundt-with-v-s-shield-without-two-kegs-of-beer"
    private const val KEGS_AFTER = "$NO_KEGS-bringing-the-kegs-afterwards"
    private const val WITH_KEGS = SHIELD + "brundt-with-v-s-shield-and-two-kegs-of-beer"
    private const val EXILED_AGAIN = "undoing-the-exilement-brundt-again"
    private const val BASILISKS = "basilisks-in-the-market-brundt"
    private const val ISLAND = "island-of-stone-brundt"
    const val PRISON_TALK = "$ISLAND-again-after-unlocking-the-door-going-into-jormungand-s-prison"
    const val DOOR_UNLOCKED = "$ISLAND-unlocking-the-door"
    const val JORMUNGAND_WAKES = "island-of-stone-the-jormungand"
    const val JORMUNGAND_FALLS = "island-of-stone-after-killing-the-jormungand"

    /** In KEGS_AFTER the camera cuts away twice ("unavailable"): the talk goes on after them. */
    private const val AFTER_FIRST_KEG = 4
    private const val AFTER_SECOND_KEG = 8

    fun atExile(tile: Tile) = tile.x in 2690..2720 && tile.z in 3620..3650

    /** The frozen shore stands in for the Island of Stone (owner 22-11). */
    fun atShore(tile: Tile) = tile.x in 2845..2890 && tile.z in 3910..3950

    /** A conversation and the stage that starting it leads to. */
    private class Talk(val variant: String, val stage: Int? = null)

    private fun pick(player: Player, npc: Int): Talk? {
        val stage = stage(player)
        return when (npc) {
            Npcs.BRUNDT_THE_CHIEFTAIN -> brundt(player, stage)
            Npcs.FREYGERD ->
                when {
                    stage !in STARTED until EXILED -> null
                    stage < INVESTIGATING -> Talk(LOOK + "freygerd", INVESTIGATING)
                    stage < REPORTED -> if (held(player, LETTER)) Talk(LETTER_TALK + "freygerd", REPORTED) else Talk(LOOK + "freygerd-again")
                    flag(player, Flag.FREYGERD_HEARD_ALL) -> Talk(LETTER_TALK + "freygerd-again-freygerd-after-telling-her-about-the-basilisk")
                    else -> Talk(LETTER_TALK + "freygerd-again")
                }
            Npcs.REESO ->
                when {
                    stage !in STARTED until EXILED -> null
                    stage < INVESTIGATING -> Talk(LOOK + "reeso", INVESTIGATING)
                    stage >= REPORTED -> Talk(LETTER_TALK + "reeso-again")
                    held(player, LETTER) -> Talk(LETTER_TALK + "reeso")
                    else -> Talk(LOOK + "reeso-again")
                }
            Npcs.BARDUR ->
                when {
                    !exiled(player) -> null
                    stage < COMPONENTS -> Talk("being-exiled-bardur")
                    flag(player, Flag.BARDUR_GAVE) -> Talk(MAKING + "fremennik-shield-bardur-after-receiving-a-fremennik-shield-from-him")
                    else -> Talk(MAKING + "fremennik-shield-bardur")
                }
            Npcs.BABA_YAGA ->
                when {
                    stage !in COMPONENTS until MARKET -> null
                    flag(player, Flag.GLASS_IMBUED) -> Talk(MAKING + "lunar-glass-baba-yaga-again-after-she-imbues-the-molten-glass")
                    flag(player, Flag.BABA_MET) -> Talk(MAKING + "lunar-glass-baba-yaga-again")
                    else -> Talk(MAKING + "lunar-glass-baba-yaga")
                }
            Npcs.PEER_THE_SEER ->
                if (stage in COMPONENTS until MARKET && flag(player, Flag.ROCK_TRIED) && !flag(player, Flag.PEER_FORGOT)) Talk(MAKING + "polishing-rock-peer-the-seer") else null
            Npcs.JARVALD -> exile(player, "jarvald-rellekka")
            Npcs.JARVALD_2437, Npcs.JARVALD_2438 -> exile(player, "jarvald-waterbirth-island")
            Npcs.SAILOR -> exile(player, "sailor-rellekka")
            Npcs.SAILOR_1385 -> exile(player, "sailor-miscellania")
            Npcs.ASKELADDEN -> exile(player, "askeladden")
            Npcs.THORODIN -> exile(player, "thorodin")
            Npcs.MARIA_GUNNARS, Npcs.MARIA_GUNNARS_5508 -> exile(player, "maria-gunnars")
            Npcs.MORD_GUNNARS, Npcs.MORD_GUNNARS_5482 -> exile(player, "mord-gunnars")
            in TOWNSPEOPLE -> exile(player, "any-other-fremennik-in-rellekka")
            else -> null
        }
    }

    private fun exile(player: Player, who: String) = if (exiled(player)) Talk("being-exiled-$who") else null

    /** Rellekka's Fremenniks who turn their back on an exile. */
    val TOWNSPEOPLE =
        setOf(Npcs.OLAF_THE_BARD, Npcs.MANNI_THE_REVELLER, Npcs.SIGLI_THE_HUNTSMAN, Npcs.THORVALD_THE_WARRIOR, Npcs.SIGMUND_THE_MERCHANT, Npcs.SWENSEN_THE_NAVIGATOR, Npcs.SKULGRIMEN, Npcs.YRSA)

    private fun brundt(player: Player, stage: Int): Talk? {
        if (atExile(player.tile)) {
            return when {
                !exiled(player) -> null
                stage < EXILED_BRIEFED -> Talk("undoing-the-exilement-brundt", EXILED_BRIEFED)
                stage < COMPONENTS -> Talk(EXILED_AGAIN)
                stage < SHIELD_GIVEN ->
                    when {
                        held(player, VS_SHIELD) || player.equipment.contains(VS_SHIELD) -> Talk(NO_KEGS)
                        player.bank.contains(VS_SHIELD) -> Talk(SHIELD + "brundt-with-v-s-shield-in-the-bank")
                        else -> Talk(EXILED_AGAIN)
                    }
                stage == KEGS_DRUNK || kegs(player) >= 2 -> Talk(KEGS_AFTER)
                else -> Talk(NO_KEGS_YET)
            }
        }
        if (atShore(player.tile)) {
            return when (stage) {
                BOAT -> Talk(ISLAND, DOOR_TOLD)
                DOOR_TOLD -> Talk("$ISLAND-brundt-again")
                DOOR_OPEN -> Talk("$ISLAND-again-after-unlocking-the-door")
                in PRISON until JORMUNGAND_DEAD -> Talk(PRISON_TALK)
                JORMUNGAND_DEAD -> Talk(JORMUNGAND_FALLS)
                else -> null
            }
        }
        return when {
            stage <= 0 -> Talk(START)
            stage < INVESTIGATING -> Talk("$START-when-talked-to-again-before-going-to-investigate")
            stage < EXILED -> Talk(LETTER_TALK + "brundt")
            stage < MARKET -> Talk("being-exiled-brundt")
            stage == MARKET -> Talk(BASILISKS)
            stage < MARKET_DONE -> Talk("$BASILISKS-again")
            stage == MARKET_DONE -> Talk("$BASILISKS-again-after-killing-enough-basilisks", BOAT)
            stage in CELEBRATION until COMPLETE -> Talk("longhall-celebration")
            else -> null
        }
    }

    /** He keeps waiting for the kegs: only his question. */
    private const val NO_KEGS_YET = "kegs-asked"

    fun answers(player: Player, npc: Int): Boolean = pick(player, npc) != null

    /** The transcript [npc] plays now. */
    fun variant(player: Player, npc: Int): String? = pick(player, npc)?.variant?.takeUnless { it == NO_KEGS_YET }

    suspend fun talk(task: QueueTask, npc: Int) {
        val player = task.player
        val talk = pick(player, npc) ?: return
        // Freygerd takes the evidence along; it is hers before she speaks (donor freygerdVariants).
        if (npc == Npcs.FREYGERD && talk.stage == REPORTED) listOf(LETTER, VENOM_GLAND, FANG).forEach { player.inventory.remove(it) }
        talk.stage?.let { moveTo(player, it) }
        if (npc == Npcs.BABA_YAGA) flag(player, Flag.BABA_MET, true)
        when (talk.variant) {
            NO_KEGS_YET -> task.chatNpc("Have you got the two kegs of beer?", npc = npc)
            KEGS_AFTER -> kegs(task, npc)
            // Its first and last steps only point at the other two keg talks.
            NO_KEGS -> {
                play(task, npc, NO_KEGS)
                if (stage(player) == SHIELD_GIVEN) moveTo(player, KEGS_REQUESTED)
                if (stage(player) == KEGS_REQUESTED && kegs(player) >= 2) {
                    play(task, npc, WITH_KEGS, from = 2)
                    kegsTail(task, npc)
                }
            }
            else -> play(task, npc, talk.variant)
        }
    }

    private suspend fun kegs(task: QueueTask, npc: Int) {
        val player = task.player
        if (stage(player) < KEGS_DRUNK) {
            play(task, npc, KEGS_AFTER)
            if (!drinkKegs(player)) return
            task.messageBox("The chieftain takes both kegs and quickly drinks one.")
        }
        kegsTail(task, npc)
    }

    private suspend fun kegsTail(task: QueueTask, npc: Int) {
        val player = task.player
        if (stage(player) != KEGS_DRUNK) return
        play(task, npc, KEGS_AFTER, from = AFTER_FIRST_KEG)
        task.messageBox("The chieftain quickly drinks the second keg.")
        moveTo(player, MARKET)
        play(task, npc, KEGS_AFTER, from = AFTER_SECOND_KEG)
    }

    private fun drinkKegs(player: Player): Boolean {
        if (stage(player) !in SHIELD_GIVEN until KEGS_DRUNK || kegs(player) < 2) return false
        repeat(2) { player.inventory.remove(KEGS.first { held(player, it) }) }
        moveTo(player, KEGS_DRUNK)
        return true
    }

    suspend fun play(task: QueueTask, npc: Int, variant: String, from: Int = 0) {
        task.player.attr[talkingKey] = npc
        ExilesWorld.cancelDeparture(task.player)
        transcript.play(task, npc, variant, this, from)
        ExilesWorld.depart(task.player)
    }

    // ------------------------------------------------------------------------------------------- the transcript's questions

    override fun condition(player: Player, id: String, text: String): Boolean? {
        val space = player.inventory.freeSlotCount > 0
        return when (id) {
            "GCFS54", "8Q-E67" -> !space
            "KGOb__", "c5H4CI" -> space
            "1QUfx_" -> held(player, LETTER)
            "DYv8e2" -> !held(player, LETTER) && !space
            "1STYgW", "IRogRM" -> !held(player, LETTER)
            "Ylqt5Q", "eFLDx5" -> !flag(player, Flag.LETTER_READ)
            "C5vRKR" -> flag(player, Flag.LETTER_READ)
            "1dygsA" -> held(player, Items.FREMENNIK_SHIELD)
            "rNkcIz" -> !held(player, Items.FREMENNIK_SHIELD)
            "0Ac_mq" -> owned(player, Items.FREMENNIK_SHIELD)
            "3ppJYa" -> !owned(player, Items.FREMENNIK_SHIELD)
            "a9NyLW" -> player.equipment.contains(Items.RING_OF_CHAROS_A)
            "hia57h", "L9f-vG", "GNSB41" -> !held(player, Items.MOLTEN_GLASS)
            "ffjoLb", "tEOn3E", "MaVS6z" -> held(player, Items.MOLTEN_GLASS)
            "wh85o9", "rKorlT" -> !held(player, MOLTEN_GLASS_I)
            "WsrhhY" -> held(player, MOLTEN_GLASS_I)
            "HVD0O6" -> held(player, MOLTEN_GLASS_I) && player.inventory.getItemCount(Items.ASTRAL_RUNE) < ASTRALS
            "Bsq0Q6" -> held(player, MOLTEN_GLASS_I) && player.inventory.getItemCount(Items.ASTRAL_RUNE) >= ASTRALS
            "JpJCRQ" -> owned(player, LUNAR_GLASS)
            "4wwkfk", "upcKPL" -> !held(player, Items.PET_ROCK)
            "mZk-yK", "tOBGEa" -> held(player, Items.PET_ROCK)
            "pqQg4L" -> !flag(player, Flag.ROCK_IN_GEYSER)
            "k6qIvx" -> flag(player, Flag.ROCK_IN_GEYSER)
            "G99VCG" -> !gloves(player)
            "cvO2CX" -> !held(player, Items.ICE_GLOVES)
            "k4hbGi" -> held(player, Items.ICE_GLOVES)
            "rrj50Q" -> gloves(player)
            "O4HyUr" -> held(player, POLISHING_ROCK)
            "gsF60N" -> player.bank.contains(POLISHING_ROCK)
            "Q7HhQQ" -> player.inventory.getItemCount(Items.LUNAR_BAR) < SIGIL_BARS
            "C4wsVN" -> player.inventory.getItemCount(Items.LUNAR_BAR) >= SIGIL_BARS
            "zuvNDl" -> !held(player, V_SIGIL)
            "-DcC04" -> held(player, V_SIGIL)
            "wOTBii" -> !held(player, Items.GLASSBLOWING_PIPE)
            "3gyYTy" -> held(player, Items.GLASSBLOWING_PIPE)
            "XQDsSf" -> !held(player, Items.RAW_SHARK)
            "2cvrfE" -> held(player, Items.RAW_SHARK) && held(player, Items.LYRE)
            "VZ9HOc" -> !held(player, Items.RAW_MANTA_RAY)
            "ehMRZB" -> held(player, Items.RAW_MANTA_RAY) && held(player, Items.LYRE)
            "iKrVZ5" -> !held(player, Items.RAW_SEA_TURTLE)
            "RASV7G" -> held(player, Items.RAW_SEA_TURTLE) && held(player, Items.LYRE)
            "C6zHQ6", "DLVETM" -> false
            else -> null
        }
    }

    /** The lyre offerings are The Fremennik Trials' own. */
    override fun entered(player: Player, id: String) {
        when (id) {
            "2cvrfE" -> FremennikTasks.enchant(player, Items.RAW_SHARK)
            "ehMRZB" -> FremennikTasks.enchant(player, Items.RAW_MANTA_RAY)
            "RASV7G" -> FremennikTasks.enchant(player, Items.RAW_SEA_TURTLE)
        }
    }

    override fun choice(player: Player, option: String) {
        when (player.attr[talkingKey]) {
            // Without a lyre the offering lines stay out (conditions above): say why.
            Npcs.FOSSEGRIMEN -> if (option == "Present offering of a single fish." && !held(player, Items.LYRE)) player.message("The Fossegrimen wants a fish, and a lyre to bless.")
            Npcs.BRUNDT_THE_CHIEFTAIN -> {
                if (option == "Yes." && stage(player) == 0) return FremennikExiles.begin(player)
                if (stage(player) !in EXILED until COMPONENTS) return
                val asked =
                    when (option) {
                        "Where can I find a Fremennik Shield?" -> Flag.ASKED_SHIELD
                        "Where can I get Lunar Glass?" -> Flag.ASKED_GLASS
                        "How do I make the Polishing Rock?" -> Flag.ASKED_ROCK
                        "How do I make V's Sigil?" -> Flag.ASKED_SIGIL
                        else -> return
                    }
                flag(player, asked, true)
                if (listOf(Flag.ASKED_SHIELD, Flag.ASKED_GLASS, Flag.ASKED_ROCK, Flag.ASKED_SIGIL).all { flag(player, it) }) moveTo(player, COMPONENTS)
            }
            Npcs.FREYGERD -> if (option == "Terrify her with all the details.") flag(player, Flag.FREYGERD_HEARD_ALL, true)
            Npcs.JARVALD -> if (option == "Please Jarvald, it's really important!") ExilesWorld.ferryAfterTalk(player, ExilesWorld.WATERBIRTH)
            Npcs.JARVALD_2437, Npcs.JARVALD_2438 -> if (option == "Yes please.") ExilesWorld.ferryAfterTalk(player, ExilesWorld.RELLEKKA_PIER)
        }
    }

    override suspend fun action(task: QueueTask, player: Player, id: String, text: String): Boolean {
        val stage = stage(player)
        when (id) {
            "GlBLqd" -> { if (!held(player, VENOM_GLAND)) give(player, VENOM_GLAND, "venom gland"); return false }
            "VS6v4T" -> { if (!held(player, FANG)) give(player, FANG, "fang"); return false }
            "2ifb16" -> ExilesWorld.findYoungling(player)
            "-FwZ36", "7GSRhQ" -> { if (!held(player, LETTER)) give(player, LETTER, "letter"); return false }
            "3GZ_6N" -> if (stage in REPORTED until EXILED) moveTo(player, EXILED)
            "0vNIwJ" -> buyShield(player)
            "rVPVWw" -> if (stage in COMPONENTS until MARKET && !held(player, Items.FREMENNIK_SHIELD) && give(player, Items.FREMENNIK_SHIELD, "shield")) flag(player, Flag.BARDUR_GAVE, true)
            "RavOEl" -> if (!owned(player, Items.PET_ROCK) && !flag(player, Flag.ROCK_IN_GEYSER)) give(player, Items.PET_ROCK, "pet rock")
            "hsbo5w", "jql-pN", "EmHvKv" -> {
                if (swap(player, listOf(Items.MOLTEN_GLASS), MOLTEN_GLASS_I)) flag(player, Flag.GLASS_IMBUED, true)
                return false
            }
            "ozZK9D" -> {
                if (held(player, MOLTEN_GLASS_I) && player.inventory.remove(Items.ASTRAL_RUNE, ASTRALS, assureFullRemoval = true).hasSucceeded()) swap(player, listOf(MOLTEN_GLASS_I), LUNAR_GLASS)
                return false
            }
            "E44eQ-" -> {
                if (player.inventory.remove(Items.LUNAR_BAR, SIGIL_BARS, assureFullRemoval = true).hasSucceeded()) player.inventory.add(V_SIGIL)
                return false
            }
            "6KqfTH", "A8Q8So" -> {
                if (!flag(player, Flag.ROCK_IN_GEYSER) && player.inventory.remove(Items.PET_ROCK).hasSucceeded()) flag(player, Flag.ROCK_IN_GEYSER, true)
                return false
            }
            "YkBPHX" -> {
                if (gloves(player) && held(player, Items.FISHING_ROD) && flag(player, Flag.ROCK_IN_GEYSER) && give(player, POLISHING_ROCK, "polishing rock")) flag(player, Flag.ROCK_IN_GEYSER, false)
                return false
            }
            "VDjcbX" -> {
                if (held(player, Items.GLASSBLOWING_PIPE) && swap(player, listOf(Items.FREMENNIK_SHIELD, LUNAR_GLASS, POLISHING_ROCK, V_SIGIL_E), VS_SHIELD)) player.inventory.add(Items.PET_ROCK)
                return false
            }
            "jcMyFM" -> {
                if (player.inventory.remove(VS_SHIELD).hasSucceeded() || player.equipment.remove(VS_SHIELD).hasSucceeded()) moveTo(player, SHIELD_GIVEN)
                return false
            }
            "CyJ-jx" -> { drinkKegs(player); return false }
            "mSB9hO" -> { if (!owned(player, VS_SHIELD)) give(player, VS_SHIELD, "shield"); return false }
            "M7J2_U" -> if (stage == MARKET) ExilesWorld.startMarket(player)
            "GciOqM" -> { ExilesWorld.clearMarket(player); return false }
            "1175cH" -> ExilesWorld.ferryAfterTalk(player, ExilesWorld.MISCELLANIA)
            "ymoK4k" -> ExilesWorld.ferryAfterTalk(player, ExilesWorld.RELLEKKA_PIER)
            "2pgrdA" -> if (stage in CELEBRATION until COMPLETE) FremennikExiles.finishQuest(player)
            // The lyre messages: FremennikTasks.enchant gives its own.
            "wcVeEi", "5LXXhp", "ZB99cI" -> {}
            else -> return false
        }
        return true
    }

    private fun swap(player: Player, take: List<Int>, give: Int): Boolean {
        if (take.any { !held(player, it) }) return false
        take.forEach { player.inventory.remove(it) }
        player.inventory.add(give)
        return true
    }

    private fun buyShield(player: Player) {
        if (stage(player) !in COMPONENTS until MARKET) return
        if (player.inventory.getItemCount(Items.COINS_995) < SHIELD_PRICE) return player.message("You don't have 150,000 coins.")
        if (!give(player, Items.FREMENNIK_SHIELD, "shield")) return
        player.inventory.remove(Items.COINS_995, SHIELD_PRICE)
        flag(player, Flag.BARDUR_GAVE, true)
    }

    override suspend fun line(task: QueueTask, player: Player, speaker: String, text: String) {
        val stage = stage(player)
        when (player.attr[talkingKey]) {
            Npcs.FOSSEGRIMEN -> if (text.startsWith("There you go! Go forth mighty warrior.") && stage in COMPONENTS until MARKET) swap(player, listOf(V_SIGIL), V_SIGIL_E)
            Npcs.PEER_THE_SEER -> if (text.startsWith("Now be gone with you, exile!")) flag(player, Flag.PEER_FORGOT, true)
            Npcs.BRUNDT_THE_CHIEFTAIN ->
                when {
                    text.contains("Freygerd and Reeso run the sandpit") && stage == STARTED -> moveTo(player, BRIEFED)
                    text.startsWith("Dalkar, I'm glad") && stage == REPORTED -> moveTo(player, REPORT_ACK)
                    text.startsWith("Exactly. Now the Moon Clan") && stage == REPORT_ACK -> moveTo(player, REPORT_EXPLAINED)
                    text.startsWith("Leave at once. Do not attempt") && stage in REPORTED until EXILED -> moveTo(player, EXILED)
                    text.startsWith("Then you have the Polishing Rock") && stage == EXILED_BRIEFED -> moveTo(player, COMPONENTS)
                    text.startsWith("You worry too much") && stage == JORMUNGAND_DEAD -> ExilesWorld.celebrate(player)
                }
        }
    }

    /** We have no Fremennik names (left out of The Fremennik Trials): the player's own. */
    override fun words(player: Player, text: String): String {
        val male = player.appearance.gender != gg.rsmod.game.model.Gender.FEMALE
        return text.replace("[Fremennik name]", player.username)
            .replace("[He/She]", if (male) "He" else "She")
            .replace("[he/she]", if (male) "he" else "she")
            .replace("[him/her]", if (male) "him" else "her")
            .replace("[his/her]", if (male) "his" else "her")
    }

    /** Bakuna and Vritra have no npc here: their own basilisk stands in. */
    override fun speaker(player: Player, speaker: String): Int? =
        when (speaker) {
            "Typhor" -> XNpcs.TYPHOR
            "The Jormungand" -> XNpcs.JORMUNGAND
            "Bakuna", "Vritra" -> XNpcs.MONSTROUS_BASILISK
            "Olaf the Bard" -> Npcs.OLAF_THE_BARD
            "Manni the Reveller" -> Npcs.MANNI_THE_REVELLER
            "Brundt the Chieftain" -> Npcs.BRUNDT_THE_CHIEFTAIN
            "Freygerd" -> Npcs.FREYGERD
            "Reeso" -> Npcs.REESO
            "Agnar", "Fremennik Warrior" -> Npcs.THORVALD_THE_WARRIOR
            else -> null
        }
}
