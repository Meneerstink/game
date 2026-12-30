package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.bracket.FremennikIsles.Progress
import gg.rsmod.plugins.content.skills.woodcutting.AxeType

/** The work and conversations of The Fremennik Isles between the start and the Ice Troll King (OSRS order and amounts, own words). */
object FremennikIslesTasks {
    val JESTER = listOf(Items.SILLY_JESTER_HAT, Items.SILLY_JESTER_TOP, Items.SILLY_JESTER_TIGHTS, Items.SILLY_JESTER_BOOTS)
    val TAX_BAGS = listOf(Items.EMPTY_TAX_BAG, Items.LIGHT_TAX_BAG, Items.NORMAL_TAX_BAG, Items.HEFTY_TAX_BAG, Items.BULGING_TAXBAG)
    val WINDOW_TAX =
        mapOf(Npcs.FLOSI_DALKSSON to 5_000, Npcs.KEEPA_KETTILON to 5_000, Npcs.VANLIGGA_GASTFRIHET to 5_000, Npcs.SKULI_MYRKA to 6_000, Npcs.RAUM_URDASTEIN to 8_000)
    val BEARD_TAX = listOf(Npcs.RAUM_URDASTEIN, Npcs.FLOSI_DALKSSON, Npcs.HRING_HRING, Npcs.SKULI_MYRKA, Npcs.KEEPA_KETTILON)
    val CAVE_TROLLS = setOf(Npcs.ICE_TROLL_RUNT, Npcs.ICE_TROLL_MALE, Npcs.ICE_TROLL_FEMALE, Npcs.ICE_TROLL_GRUNT)
    const val TROLLS_NEEDED = 10

    val CAVE_LANDING = Tile(2394, 10288, 1)
    val BRIDGE_NORTH = Tile(2385, 10264, 1)
    val BRIDGE_SOUTH = Tile(2385, 10259, 1)
    val RUNITE_WEST = Tile(2393, 10258, 1)
    val RUNITE_EAST = Tile(2398, 10258, 1)

    private val flagsKey = AttributeKey<String>(persistenceKey = "fremennik_isles_flags")
    private val killsKey = AttributeKey<Int>(persistenceKey = "fremennik_isles_trolls")

    private fun flags(player: Player): Set<String> = player.attr[flagsKey]?.split(',')?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()

    fun has(player: Player, flag: String): Boolean = flag in flags(player)

    internal fun set(player: Player, flag: String) {
        player.attr[flagsKey] = (flags(player) + flag).joinToString(",")
    }

    fun kills(player: Player): Int = player.attr[killsKey] ?: 0

    internal fun owns(player: Player, item: Int): Boolean = Possessions.owns(player, setOf(item))

    internal fun reset(player: Player) {
        player.attr.remove(flagsKey)
        player.attr.remove(killsKey)
    }

    /** What the journal adds to the lines of [now]: what is already done. */
    internal fun journalExtra(player: Player, now: Progress): List<String> =
        when (now) {
            Progress.ORES -> ores(player).let { (item, amount) -> listOf("He wants $amount ${oreName(item)}.") }
            Progress.WINDOW_TAX, Progress.BEARD_TAX -> listOf("Collected so far: ${taxes(player)} coins.")
            Progress.BRIDGES -> listOf("Repaired: ${BRIDGES.values.toSet().count { has(player, it) }} of 2.")
            Progress.TROLLS -> listOf("Killed so far: ${kills(player)} of $TROLLS_NEEDED.")
            else -> emptyList()
        }

    // ---- conversations -------------------------------------------------------------------------------------------------------------

    internal fun dialogue(player: Player, now: Progress, npc: Int): (suspend QueueTask.() -> Unit)? =
        when (npc) {
            Npcs.KING_GJUKI_SORVOTT_IV -> ({ king(now) })
            Npcs.THORKEL_SILKBEARD -> if (now == Progress.ORES) ({ thorkel() }) else null
            Npcs.SLUG_HEMLIGSSEN -> if (now in SLUG_BUSINESS) ({ slug(now) }) else null
            // The last step (the head) is an ordinary step of the quest.
            Npcs.MAWNIS_BUROWGAR_5503 -> if (now == Progress.HEAD) null else ({ mawnis(now) })
            Npcs.THAKKRAD_SIGMUNDSON_5506, Npcs.FRIDLEIF_SHIELDSON_5505 -> if (now in Progress.ROPES..Progress.SHIELD) ({ thakkrad(now, npc) }) else null
            Npcs.BORK_SIGMUNDSON -> if (now == Progress.TROLLS || now == Progress.KING) ({ bork() }) else null
            else ->
                when {
                    now == Progress.WINDOW_TAX && npc in WINDOW_TAX -> ({ windowTax(npc) })
                    now == Progress.BEARD_TAX && npc in BEARD_TAX -> ({ beardTax(npc) })
                    else -> null
                }
        }

    private val SLUG_BUSINESS = setOf(Progress.SLUG, Progress.PERFORM, Progress.REPORT_SPY, Progress.PERFORM_AGAIN, Progress.REPORT_AGAIN)

    private suspend fun QueueTask.king(now: Progress) {
        when (now) {
            Progress.TUNA -> {
                chatNpc("A visitor! Before you say a word: have you brought something for Hrafn, my cat? He only eats raw tuna.", facialExpression = FacialExpression.CALM_TALK)
                if (!feedCat(player)) {
                    chatPlayer("Not yet. I'll find a raw tuna.", facialExpression = FacialExpression.WORRIED)
                    return
                }
                chatNpc("He likes you. Good. Now for the kingdom: we are short of ore.", facialExpression = FacialExpression.HAPPY)
                val (item, amount) = ores(player)
                chatNpc("Bring $amount ${oreName(item)} to Thorkel here, my chamberlain. You will be paid.", facialExpression = FacialExpression.CALM_TALK)
            }
            Progress.ORES -> chatNpc("Thorkel is waiting for that ore: ${ores(player).let { (item, amount) -> "$amount ${oreName(item)}" }}.", facialExpression = FacialExpression.CALM_TALK)
            Progress.SLUG, Progress.PERFORM, Progress.REPORT_SPY ->
                chatNpc("Take the jester outfit from the chest, wear all of it and go to Neitiznot. Slug Hemligssen is my man there. Find out what that burgher is planning!", facialExpression = FacialExpression.CALM_TALK)
            Progress.WINDOW_TAX -> windowTaxReport()
            Progress.BEARD_TAX -> beardTaxReport()
            Progress.PERFORM_AGAIN, Progress.REPORT_AGAIN ->
                chatNpc("Put the jester outfit on again and listen to Mawnis once more. Slug wants to hear everything.", facialExpression = FacialExpression.CALM_TALK)
            Progress.DECREE -> {
                chatPlayer("Neitiznot has a fleet near Etceteria, Queen Sigrid helps them, and they are all going to fight the trolls.")
                chatNpc("The trolls? Not me? Then he means to be a hero while I sit here. That will not do.", facialExpression = FacialExpression.WORRIED)
                chatNpc("Give him this decree. It names you, my best servant, as the one who will deal with the trolls.", facialExpression = FacialExpression.HAPPY)
                FoundationRewards.grant(player, Items.ROYAL_DECREE, 1)
                FremennikIsles.moveOn(player, Progress.DELIVER_DECREE)
            }
            Progress.DELIVER_DECREE -> {
                if (!owns(player, Items.ROYAL_DECREE)) {
                    chatPlayer("I lost the decree.", facialExpression = FacialExpression.WORRIED)
                    chatNpc("Thorkel writes everything twice. Here.", facialExpression = FacialExpression.CALM_TALK)
                    FoundationRewards.grant(player, Items.ROYAL_DECREE, 1)
                } else {
                    chatNpc("Bring my decree to Mawnis Burowgar on Neitiznot.", facialExpression = FacialExpression.CALM_TALK)
                }
            }
            Progress.ROPES, Progress.LOGS, Progress.BRIDGES ->
                chatNpc("Stay close to Mawnis for now and do as he asks. I will need you again later.", facialExpression = FacialExpression.CALM_TALK)
            else -> chatNpc("Bring me word when those trolls are dealt with.", facialExpression = FacialExpression.CALM_TALK)
        }
    }

    internal fun feedCat(player: Player): Boolean {
        if (FremennikIsles.progress(player) != Progress.TUNA || !player.inventory.remove(Items.RAW_TUNA).hasSucceeded()) return false
        // The order is fixed now, so a Mining level gained on the way does not change it.
        set(player, "ORE_${orderFor(player.skills.getMaxLevel(Skills.MINING)).first}")
        FremennikIsles.moveOn(player, Progress.ORES)
        return true
    }

    /** OSRS Wiki: the ore depends on the Mining level: mithril from 55, coal from 2, else tin. */
    internal fun orderFor(mining: Int): Pair<Int, Int> =
        when {
            mining >= 55 -> Items.MITHRIL_ORE to 6
            mining >= 2 -> Items.COAL to 7
            else -> Items.TIN_ORE to 8
        }

    private val ORDERS = listOf(55, 2, 1).map { orderFor(it) }

    internal fun ores(player: Player): Pair<Int, Int> =
        ORDERS.firstOrNull { has(player, "ORE_${it.first}") } ?: orderFor(player.skills.getMaxLevel(Skills.MINING))

    private fun oreName(item: Int): String =
        when (item) {
            Items.MITHRIL_ORE -> "mithril ore"
            Items.COAL -> "coal"
            else -> "tin ore"
        }

    private suspend fun QueueTask.thorkel() {
        val (item, amount) = ores(player)
        chatNpc("The king's ore: $amount ${oreName(item)}. Do you have it?", facialExpression = FacialExpression.CALM_TALK)
        if (!deliverOres(player)) {
            chatPlayer("Not all of it yet.", facialExpression = FacialExpression.WORRIED)
            return
        }
        chatNpc("All there. 5,000 coins for your trouble.", facialExpression = FacialExpression.HAPPY)
        chatNpc("His majesty has another idea. Mawnis Burowgar on Neitiznot is up to something, and nobody suspects a jester.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("The outfit is in the chest beside the throne. Wear all of it, carry nothing in your hands, and find our spy Slug Hemligssen on Neitiznot. Maria Gunnars sails there from Rellekka.", facialExpression = FacialExpression.CALM_TALK)
    }

    /** Takes [amount] of [item] for [coins] (0: nothing) and moves on to [next]; false, and nothing taken, without all of it. */
    private fun deliver(player: Player, at: Progress, item: Int, amount: Int, coins: Int, next: Progress, take: Boolean = true): Boolean {
        if (FremennikIsles.progress(player) != at || player.inventory.getItemCount(item) < amount) return false
        if (take && !player.inventory.remove(item, amount, assureFullRemoval = true).hasSucceeded()) return false
        if (coins > 0) FoundationRewards.grant(player, Items.COINS_995, coins)
        FremennikIsles.moveOn(player, next)
        return true
    }

    internal fun deliverOres(player: Player): Boolean = ores(player).let { (item, amount) -> deliver(player, Progress.ORES, item, amount, 5_000, Progress.SLUG) }

    /** OSRS: the ropes stay with the player, they are for the bridges. */
    internal fun showRopes(player: Player): Boolean = deliver(player, Progress.ROPES, Items.ROPE, 8, 1_000, Progress.LOGS, take = false)

    /** Thakkrad only counts the split logs: the bridges take four each. */
    internal fun showLogs(player: Player): Boolean = deliver(player, Progress.LOGS, Items.SPLIT_LOG, 8, 1_500, Progress.BRIDGES, take = false)

    // ---- the jester ----------------------------------------------------------------------------------------------------------------

    fun openChest(player: Player) {
        if (!FremennikIsles.reached(player, Progress.SLUG)) {
            player.message("You should speak to the king before rummaging through his chest.")
            return
        }
        val missing = JESTER.filter { !owns(player, it) }
        if (missing.isEmpty()) {
            player.message("You have already taken the jester costume.")
            return
        }
        if (player.inventory.freeSlotCount < missing.size) {
            player.message("You need some free inventory space to take the costume.")
            return
        }
        missing.forEach { player.inventory.add(it) }
        player.message("You take the silly jester costume from the chest.")
    }

    internal fun dressedUp(player: Player): Boolean =
        JESTER.all { player.equipment.contains(it) } && player.equipment[EquipmentType.WEAPON.id] == null && player.equipment[EquipmentType.SHIELD.id] == null

    private suspend fun QueueTask.slug(now: Progress) {
        val spy = Npcs.SLUG_HEMLIGSSEN
        when (now) {
            Progress.SLUG -> {
                if (!dressedUp(player)) {
                    chatNpc("I only talk to jesters. The whole outfit, and nothing in your hands.", npc = spy, facialExpression = FacialExpression.CALM_TALK)
                    return
                }
                chatNpc("Psst. The king sent you? Good. Perform for Mawnis; he talks while he laughs. Remember every word he says.", npc = spy, facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("What am I listening for?")
                chatNpc("Bridges, militia, and when it all happens. Off you go.", npc = spy, facialExpression = FacialExpression.CALM_TALK)
                FremennikIsles.moveOn(player, Progress.PERFORM)
            }
            Progress.PERFORM, Progress.PERFORM_AGAIN -> chatNpc("Mawnis is just south of here. Outfit on, hands empty, ears open.", npc = spy, facialExpression = FacialExpression.CALM_TALK)
            Progress.REPORT_SPY -> if (quiz(QUIZ_ONE)) finishSpying(player, Progress.REPORT_SPY, Progress.ROPES, "Two bridges and seventeen men. The king pays well for that: 2,500 coins. Now make yourself useful to Mawnis, so that he trusts you.")
            else -> if (quiz(QUIZ_TWO)) finishSpying(player, Progress.REPORT_AGAIN, Progress.DECREE, "A fleet! Here, 2,500 coins. Tell the king yourself, and quickly.")
        }
    }

    private suspend fun QueueTask.finishSpying(player: Player, at: Progress, next: Progress, line: String) {
        chatNpc(line, npc = Npcs.SLUG_HEMLIGSSEN, facialExpression = FacialExpression.HAPPY)
        if (FremennikIsles.progress(player) != at) return
        FoundationRewards.grant(player, Items.COINS_995, 2_500)
        FremennikIsles.moveOn(player, next)
    }

    /** A question of Slug and its answers; the first one is right (it is what Mawnis says during the performance). */
    internal class Question(val ask: String, val answers: List<String>)

    internal val QUIZ_ONE =
        listOf(
            Question("When will they be ready?", listOf("They will be ready in two days.", "They are ready now.", "They will be ready tomorrow.")),
            Question("How many militia have been trained?", listOf("Seventeen militia have been trained.", "Sixteen militia have been trained.", "Eighteen militia have been trained.")),
            Question("How many bridges need repairs?", listOf("There are two bridges to repair.", "There are three bridges to repair.", "There are four bridges to repair.")),
        )

    internal val QUIZ_TWO =
        listOf(
            Question("Where is the fleet hidden?", listOf("They are in a secluded bay, near Etceteria.", "They are in a secluded bay, near Miscellania.", "They are in a secluded bay, near Rellekka.")),
            Question("What will the men be given?", listOf("They will be given some potions.", "They will be given some fine ale and meat.", "They will be given some party hats and balloons.")),
            Question("Who has been helping Neitiznot?", listOf("Queen Sigrid of Etceteria.", "Chieftain Brundt of Rellekka.", "Advisor Ghrim of Miscellania.")),
        )

    private suspend fun QueueTask.quiz(questions: List<Question>): Boolean {
        val spy = Npcs.SLUG_HEMLIGSSEN
        chatNpc("Quickly now, before anyone sees us.", npc = spy, facialExpression = FacialExpression.CALM_TALK)
        for (question in questions) {
            chatNpc(question.ask, npc = spy, facialExpression = FacialExpression.CALM_TALK)
            val order = question.answers.shuffled()
            val answer = order[options(*order.toTypedArray()) - 1]
            chatPlayer(answer)
            if (answer != question.answers.first()) {
                chatNpc("That doesn't fit with what I heard. Think again, and then come back to me.", npc = spy, facialExpression = FacialExpression.THINKING)
                return false
            }
        }
        return true
    }

    /** A request of the audience, what is heard after it; the answers are the acts on offer. */
    private val ACTS = listOf("Dance." to 866, "Spin around." to 2107, "Do a jig." to 2106, "Jump for joy." to 2109)
    private val FIRST_SHOW =
        listOf(
            Triple("Dance for us, fool!", 0, "Seventeen militia have been trained, Fridleif. It is not many, but it is enough."),
            Triple("Now spin around!", 1, "The trolls broke two of our bridges. We cannot reach them before those are repaired."),
            Triple("A jig, a jig!", 2, "In two days everyone will be ready."),
        )
    private val SECOND_SHOW =
        listOf(
            Triple("Our jester is back! Jump for joy!", 3, "The fleet is in a secluded bay, near Etceteria. Nobody will look there."),
            Triple("Spin around, fool!", 1, "The men will be given some potions before the battle."),
            Triple("And a dance to finish!", 0, "We owe Queen Sigrid of Etceteria a great deal for her help."),
        )

    private suspend fun QueueTask.perform(at: Progress, next: Progress) {
        if (!dressedUp(player)) {
            chatNpc("What do you want? I was hoping for a jester today.", facialExpression = FacialExpression.THINKING)
            player.message("You need the whole jester outfit on and nothing in your hands.")
            return
        }
        for ((ask, act, heard) in if (at == Progress.PERFORM) FIRST_SHOW else SECOND_SHOW) {
            while (true) {
                chatNpc(ask, facialExpression = FacialExpression.HAPPY)
                val choice = options(*ACTS.map { it.first }.toTypedArray(), title = "What do you do?") - 1
                player.animate(ACTS[choice].second)
                wait(4)
                if (choice == act) break
                chatNpc("Boo! That is not what I asked for.", facialExpression = FacialExpression.ANGRY)
            }
            chatNpc("Ha! Wonderful. Fridleif, while the fool catches a breath...", facialExpression = FacialExpression.HAPPY)
            chatNpc(heard, facialExpression = FacialExpression.CALM_TALK)
        }
        if (FremennikIsles.progress(player) == at) FremennikIsles.moveOn(player, next)
        chatNpc("Enough for today. Thank you, fool.", facialExpression = FacialExpression.HAPPY)
    }

    // ---- Neitiznot -----------------------------------------------------------------------------------------------------------------

    private suspend fun QueueTask.mawnis(now: Progress) {
        when (now) {
            Progress.PERFORM -> perform(now, Progress.REPORT_SPY)
            Progress.PERFORM_AGAIN -> perform(now, Progress.REPORT_AGAIN)
            Progress.ROPES ->
                if (showRopes(player)) {
                    chatNpc("Eight good ropes! Take 1,000 coins, and keep the ropes: you will need them for the bridges.", facialExpression = FacialExpression.HAPPY)
                    chatNpc("Thakkrad next to me needs eight split logs. Cut arctic pine and split the logs on a woodcutting stump.", facialExpression = FacialExpression.CALM_TALK)
                } else {
                    chatNpc("You want to help? The bridges to the troll island are broken. Bring me eight ropes. Our women spin them from yak hair.", facialExpression = FacialExpression.CALM_TALK)
                }
            Progress.LOGS -> chatNpc("Thakkrad is waiting for eight split logs.", facialExpression = FacialExpression.CALM_TALK)
            Progress.BRIDGES ->
                if (finishBridges(player)) {
                    chatNpc("Both bridges hold! 1,500 coins, well earned. We will strike the trolls soon.", facialExpression = FacialExpression.HAPPY)
                    chatNpc("But what does Jatizso know? Go and see what King Gjuki is up to.", facialExpression = FacialExpression.WORRIED)
                } else {
                    chatNpc("Repair the two bridges north of the village: four ropes and four split logs each. Take a knife.", facialExpression = FacialExpression.CALM_TALK)
                }
            Progress.DELIVER_DECREE ->
                if (deliver(player, now, Items.ROYAL_DECREE, 1, 0, Progress.ARMOUR)) {
                    messageBox("Mawnis reads the decree and folds it up without a word.")
                    chatNpc("So the king sends you to fight our trolls. Very well, but a champion of Neitiznot looks like one.", facialExpression = FacialExpression.CALM_TALK)
                    chatNpc("Make yourself a top and legs of yak-hide first. Thakkrad cures the hides.", facialExpression = FacialExpression.CALM_TALK)
                } else {
                    chatNpc("A decree from the king? Then where is it?", facialExpression = FacialExpression.THINKING)
                }
            Progress.ARMOUR ->
                if (showArmour(player)) {
                    chatNpc("A fine suit. Now the shield: two arctic pine logs, a rope and a bronze nail, put together on a woodcutting stump with a hammer.", facialExpression = FacialExpression.HAPPY)
                } else {
                    chatNpc("I want to see the yak-hide top and the legs, on you or with you.", facialExpression = FacialExpression.CALM_TALK)
                }
            Progress.SHIELD ->
                if (showShield(player)) {
                    chatNpc("Then I name you champion of Neitiznot! Swear that you will not rest before the troll king is dead.", facialExpression = FacialExpression.HAPPY)
                    chatPlayer("I swear it.")
                    chatNpc("Cross the bridges and go into the eastern cave. Bork and the honour guard hold the entrance. Kill ten trolls, then their king.", facialExpression = FacialExpression.ANGRY)
                } else {
                    chatNpc("You still need your shield: two arctic pine logs, a rope and a bronze nail, on a woodcutting stump with a hammer.", facialExpression = FacialExpression.CALM_TALK)
                }
            Progress.TROLLS, Progress.KING -> chatNpc("The eastern cave on the troll island, champion. Ten trolls, then their king.", facialExpression = FacialExpression.CALM_TALK)
            else -> chatNpc("Neitiznot stands proud. Leave me to my work, please.", facialExpression = FacialExpression.CALM_TALK)
        }
    }

    private fun carries(player: Player, item: Int): Boolean = player.inventory.contains(item) || player.equipment.contains(item)

    internal fun showArmour(player: Player): Boolean {
        if (FremennikIsles.progress(player) != Progress.ARMOUR || !carries(player, Items.YAKHIDE_ARMOUR) || !carries(player, Items.YAKHIDE_ARMOUR_10824)) return false
        FremennikIsles.moveOn(player, Progress.SHIELD)
        return true
    }

    internal fun showShield(player: Player): Boolean {
        if (FremennikIsles.progress(player) != Progress.SHIELD || !carries(player, Items.FREMENNIK_ROUND_SHIELD)) return false
        FremennikIsles.moveOn(player, Progress.TROLLS)
        return true
    }

    private suspend fun QueueTask.thakkrad(now: Progress, npc: Int) {
        val line =
            when (now) {
                Progress.LOGS ->
                    if (npc == Npcs.THAKKRAD_SIGMUNDSON_5506 && showLogs(player)) {
                        "Eight split logs, dry and straight. 1,500 coins. Take them to the two bridges north of the village and repair them; you have the ropes already."
                    } else {
                        "We need eight split logs: arctic pine, split with an axe on a woodcutting stump. Bring them to Thakkrad."
                    }
                Progress.ROPES -> "Mawnis is looking for eight ropes. Yak hair makes a good rope on the spinning wheel."
                Progress.BRIDGES -> "Four ropes and four split logs for each bridge, and a knife to cut them to size."
                Progress.ARMOUR -> "Yaks give good hides. Bring them to Thakkrad to be cured for 5 coins each, then sew them with a needle and thread."
                Progress.SHIELD -> "The shield is made on the woodcutting stump: two arctic pine logs, a rope, a bronze nail and a hammer."
                else -> "Welcome to Neitiznot."
            }
        chatNpc(line, facialExpression = FacialExpression.CALM_TALK)
    }

    /** The end locs of the two bridges to the troll island and the flag of each. */
    val BRIDGES = mapOf(21310 to "WEST_BRIDGE", 21311 to "WEST_BRIDGE", 21312 to "MIDDLE_BRIDGE", 21313 to "MIDDLE_BRIDGE")

    /** Closed only for a player who is in the quest and has not repaired it yet. */
    fun broken(player: Player, bridge: Int): Boolean {
        val flag = BRIDGES[bridge] ?: return false
        val now = FremennikIsles.progress(player) ?: return false
        return now <= Progress.BRIDGES && !has(player, flag)
    }

    fun repair(player: Player, bridge: Int) {
        val flag = BRIDGES[bridge] ?: return
        val now = FremennikIsles.progress(player)
        val problem =
            when {
                !broken(player, bridge) -> "The bridge does not need any repairs."
                now != Progress.BRIDGES -> "You should ask Mawnis Burowgar on Neitiznot about this bridge first."
                !player.inventory.contains(Items.KNIFE) -> "You will need a knife to repair the bridge."
                player.skills.getCurrentLevel(Skills.CONSTRUCTION) < 20 -> "You need a Construction level of 20 to repair the bridge."
                player.inventory.getItemCount(Items.SPLIT_LOG) < 4 -> "You need four split logs to repair the bridge."
                player.inventory.getItemCount(Items.ROPE) < 4 -> "You need four lengths of rope to repair the bridge."
                else -> null
            }
        if (problem != null) {
            player.message(problem)
            return
        }
        player.inventory.remove(Items.SPLIT_LOG, 4)
        player.inventory.remove(Items.ROPE, 4)
        set(player, flag)
        player.animate(REPAIR_ANIM)
        player.message(if (BRIDGES.values.all { has(player, it) }) "You repair the bridge. Both bridges are safe again." else "You repair the bridge.")
    }

    internal fun finishBridges(player: Player): Boolean {
        if (FremennikIsles.progress(player) != Progress.BRIDGES || BRIDGES.values.any { !has(player, it) }) return false
        FoundationRewards.grant(player, Items.COINS_995, 1_500)
        FremennikIsles.moveOn(player, Progress.WINDOW_TAX)
        return true
    }

    // ---- taxes ---------------------------------------------------------------------------------------------------------------------

    internal fun taxes(player: Player): Int = WINDOW_TAX.entries.sumOf { (npc, amount) -> if (has(player, "WINDOW_$npc")) amount else 0 } + BEARD_TAX.count { has(player, "BEARD_$it") } * 1_000

    internal fun bagFor(coins: Int): Int =
        when {
            coins >= 29_000 -> Items.BULGING_TAXBAG
            coins >= 20_000 -> Items.HEFTY_TAX_BAG
            coins >= 10_000 -> Items.NORMAL_TAX_BAG
            coins > 0 -> Items.LIGHT_TAX_BAG
            else -> Items.EMPTY_TAX_BAG
        }

    private fun hasBag(player: Player): Boolean = TAX_BAGS.any { player.inventory.contains(it) }

    /** Marks [flag] and swaps the bag for the one of the new total; false without a tax bag. */
    internal fun collect(player: Player, flag: String): Boolean {
        val bag = TAX_BAGS.firstOrNull { player.inventory.contains(it) }
        if (bag == null) {
            player.message("You need the king's tax bag. King Gjuki will give you a new one.")
            return false
        }
        if (has(player, flag)) return true
        set(player, flag)
        val next = bagFor(taxes(player))
        if (next != bag) {
            player.inventory.remove(bag)
            player.inventory.add(next)
        }
        return true
    }

    fun checkBag(player: Player) = player.message("The bag contains ${taxes(player)} gold pieces.")

    private suspend fun QueueTask.newBag(): Boolean {
        if (hasBag(player)) return false
        chatNpc("Here is the tax bag. Don't lose it.", facialExpression = FacialExpression.CALM_TALK)
        if (TAX_BAGS.any { owns(player, it) }) {
            chatNpc(FoundationRewards.IN_BANK_LINE, facialExpression = FacialExpression.CALM_TALK)
        } else {
            FoundationRewards.grant(player, bagFor(taxes(player)), 1)
        }
        return true
    }

    private suspend fun QueueTask.windowTaxReport() {
        val open = WINDOW_TAX.keys.filter { !has(player, "WINDOW_$it") }
        if (open.size == WINDOW_TAX.size) {
            chatNpc("There you are. The treasury is empty, so I have invented a tax: every shop pays for its windows!", facialExpression = FacialExpression.HAPPY)
            newBag()
            chatNpc("Flosi, Keepa and Vanligga owe 5,000 each, Skuli 6,000 and Raum 8,000. Off you go, collector.", facialExpression = FacialExpression.CALM_TALK)
            return
        }
        if (newBag()) return
        if (open.isNotEmpty()) {
            chatNpc("Not everyone has paid. There are ${open.size} left.", facialExpression = FacialExpression.ANGRY)
            return
        }
        chatNpc("29,000! Splendid. You know what else they all have? Beards. 1,000 coins for each beard: Raum, Flosi, Hring, Skuli and Keepa.", facialExpression = FacialExpression.HAPPY)
        if (FremennikIsles.progress(player) == Progress.WINDOW_TAX) FremennikIsles.moveOn(player, Progress.BEARD_TAX)
    }

    private suspend fun QueueTask.beardTaxReport() {
        if (newBag()) return
        val open = BEARD_TAX.count { !has(player, "BEARD_$it") }
        if (open > 0) {
            chatNpc("I still see $open untaxed beards.", facialExpression = FacialExpression.ANGRY)
            return
        }
        if (!handInTaxes(player)) return
        chatNpc("My treasury! Now, one more job. Neitiznot is far too quiet. Be a jester again, listen to Mawnis and report to Slug.", facialExpression = FacialExpression.HAPPY)
    }

    internal fun handInTaxes(player: Player): Boolean {
        if (FremennikIsles.progress(player) != Progress.BEARD_TAX || !hasBag(player) || BEARD_TAX.any { !has(player, "BEARD_$it") }) return false
        TAX_BAGS.forEach { player.inventory.remove(it, player.inventory.getItemCount(it)) }
        FremennikIsles.moveOn(player, Progress.PERFORM_AGAIN)
        return true
    }

    private suspend fun QueueTask.windowTax(npc: Int) {
        val flag = "WINDOW_$npc"
        val amount = WINDOW_TAX.getValue(npc)
        if (has(player, flag)) {
            chatNpc("I have paid for my windows already!", facialExpression = FacialExpression.ANGRY)
            return
        }
        chatPlayer("The king has put a tax on windows. That is ${amount / 1000},000 coins, please.")
        if (npc == Npcs.VANLIGGA_GASTFRIHET) {
            chatNpc("5,000? I hardly sell anything. If I pay that, I can close my shop.", facialExpression = FacialExpression.SAD)
            if (options("The king wants his money.", "I suppose I could pay the tax for you.") == 2) {
                if (!hasBag(player) || player.inventory.getItemCount(Items.COINS_995) < amount) {
                    chatPlayer("I'll be back with the coins and the tax bag.")
                    return
                }
                if (player.inventory.remove(Items.COINS_995, amount, assureFullRemoval = true).hasSucceeded() && collect(player, flag)) {
                    chatNpc("You would do that for me? Thank you!", facialExpression = FacialExpression.HAPPY)
                }
                return
            }
        }
        if (collect(player, flag)) {
            chatNpc("For windows? This is robbery! Take it, and tell the king what I think of him.", facialExpression = FacialExpression.ANGRY)
        }
    }

    private suspend fun QueueTask.beardTax(npc: Int) {
        val flag = "BEARD_$npc"
        if (has(player, flag)) {
            chatNpc("My beard has been paid for.", facialExpression = FacialExpression.ANGRY)
            return
        }
        chatPlayer("The king has put a tax on beards. That is 1,000 coins, please.")
        if (collect(player, flag)) chatNpc("On beards? Next he will tax the air. Here, take it.", facialExpression = FacialExpression.ANGRY)
    }

    // ---- the woodcutting stump -----------------------------------------------------------------------------------------------------

    suspend fun QueueTask.useStump() {
        val inventory = player.inventory
        if (!inventory.contains(Items.ARCTIC_PINE_LOGS)) {
            player.message("Only arctic pine may be cut here.")
            return
        }
        if (player.skills.getCurrentLevel(Skills.WOODCUTTING) < 56) {
            player.message("You need a Woodcutting level of 56 to do that.")
            return
        }
        when (options("Neitiznot shield.", "Arctic pine split logs.", "Nothing.", title = "What do you wish to make?")) {
            1 -> makeShield(player)
            2 -> {
                if (AxeType.values().none { inventory.contains(it.item) || player.equipment.contains(it.item) }) {
                    player.message("You need an axe to split the logs.")
                    return
                }
                wait(2)
                while (split(player)) wait(3)
            }
        }
    }

    internal fun split(player: Player): Boolean {
        if (!player.inventory.remove(Items.ARCTIC_PINE_LOGS).hasSucceeded()) return false
        player.inventory.add(Items.SPLIT_LOG)
        player.animate(REPAIR_ANIM)
        player.playSound(2101)
        player.addXp(Skills.WOODCUTTING, 5.0)
        player.filterableMessage("You split some arctic pine logs.")
        return true
    }

    internal fun makeShield(player: Player): Boolean {
        val inventory = player.inventory
        if (inventory.getItemCount(Items.ARCTIC_PINE_LOGS) < 2 || !inventory.contains(Items.ROPE) || !inventory.contains(Items.BRONZE_NAILS)) {
            player.message("You need 2 arctic pine logs, a bronze nail and some rope to make a Neitiznot shield.")
            return false
        }
        if (!inventory.contains(Items.HAMMER)) {
            player.message("You need a hammer to make a Neitiznot shield.")
            return false
        }
        inventory.remove(Items.ARCTIC_PINE_LOGS, 2)
        inventory.remove(Items.ROPE)
        inventory.remove(Items.BRONZE_NAILS)
        inventory.add(Items.FREMENNIK_ROUND_SHIELD)
        player.animate(REPAIR_ANIM)
        player.playSound(2101)
        player.addXp(Skills.CRAFTING, 34.0)
        player.message("You make a Neitiznot shield.")
        gg.rsmod.plugins.content.diaries.Diaries.event(player, "craft:neitiznot shield") // DIARIES-OSRS Fremennik hard 5
        return true
    }

    // ---- the troll cave ------------------------------------------------------------------------------------------------------------

    fun enterEastCave(player: Player) {
        if (!FremennikIsles.reached(player, Progress.TROLLS)) {
            player.message("Only the champion of Neitiznot may lead the attack on this cave.")
            return
        }
        player.moveTo(CAVE_LANDING) // NOT-QUEST-TRAVEL: a cave or bridge on the spot
    }

    /** The bridge inside the cave to the troll king (21316/21317). */
    fun crossToKing(player: Player) {
        if (player.tile.z < BRIDGE_NORTH.z) {
            player.moveTo(BRIDGE_NORTH) // NOT-QUEST-TRAVEL: a cave or bridge on the spot
            return
        }
        if (!FremennikIsles.reached(player, Progress.KING)) {
            val left = (TROLLS_NEEDED - kills(player)).coerceAtLeast(1)
            player.message(if (left == 1) "You have one more troll to kill before you can kill the Troll King." else "You have $left more trolls to kill before you can kill the Troll King.")
            return
        }
        player.moveTo(BRIDGE_SOUTH) // NOT-QUEST-TRAVEL: a cave or bridge on the spot
    }

    /** The bridge from the king's lair to the rest of the cave (21318/21319): only once he is dead. */
    fun crossPastKing(player: Player) {
        if (player.tile.x > RUNITE_WEST.x) {
            player.moveTo(RUNITE_WEST) // NOT-QUEST-TRAVEL: a cave or bridge on the spot
            return
        }
        if (!FremennikIsles.reached(player, Progress.HEAD)) {
            player.message("You cannot get past the Troll King while he lives.")
            return
        }
        player.moveTo(RUNITE_EAST) // NOT-QUEST-TRAVEL: a cave or bridge on the spot
    }

    fun onKilled(player: Player, npc: Npc) {
        if (npc.id !in CAVE_TROLLS || npc.tile.z < 10_000 || FremennikIsles.progress(player) != Progress.TROLLS) return
        val now = kills(player) + 1
        player.attr[killsKey] = now
        if (now < TROLLS_NEEDED) return
        FremennikIsles.moveOn(player, Progress.KING)
        player.message("You have defeated enough trolls to attack the King.")
    }

    private suspend fun QueueTask.bork() {
        if (has(player, "SUPPLIES")) {
            chatNpc("That was all I could spare, champion. The trolls are further in; their king is over the rope bridge to the south.", facialExpression = FacialExpression.CALM_TALK)
            return
        }
        chatNpc("Champion! We hold the entrance, you go further in. Take what we have: food, and something to drink.", facialExpression = FacialExpression.HAPPY)
        if (has(player, "SUPPLIES")) return
        set(player, "SUPPLIES")
        FoundationRewards.grant(player, Items.TUNA, (8..10).random())
        FoundationRewards.grant(player, Items.STRENGTH_POTION_4, (2..4).random())
        FoundationRewards.grant(player, Items.PRAYER_POTION_3, (2..4).random())
    }

    private const val REPAIR_ANIM = 898
}
