package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.items.osrs.CrystalColours
import gg.rsmod.plugins.content.items.osrs.FunnyGear
import gg.rsmod.plugins.content.mechanics.prayer.PrayerScrolls

/**
 * Nigel's Talk-to = Transcript:Nigel 'Standard dialogue' (Permanent Deadman), DMM2 punt 3 (Claude 18-11; owner 18-11 16:xx chose
 * 'OSRS-tekst, aangepast': the question branch keeps the OSRS lines and only changes what works differently on this server).
 * OSRS order: question | XP | rewards | (Wilderness theme only) blueprints | Goodbye. Ours adds 'Deadman armour.' (free reclaim of
 * the blood money armour - wiki Deadman's chest says it 'can be reclaimed for free' from Nigel, the route is not described).
 * The 667 chatbox holds 5 options, so a longer menu pages with OSRS 'More options...' / 'Previous options...'.
 * Changed against OSRS (no bank loss, no experience loss, no key/chest after a kill on this server; every world is Deadman):
 * 'How do I play Deadman mode?' is left out (it is about choosing a Deadman world), the death/kill/protect answers drop the
 * bank/experience/key parts, 'Lucrative' drops the bank and experience loss. Historical 'protect my stats' is not offered (OSRS
 * marks it historical). The Annihilation access/waiver branch is temporary-event only (OSRS 'Prior to the release').
 */
object NigelDialogue {
    private const val QUESTION = "I have a question about Deadman mode."
    private const val XP = "Could you stop me from gaining XP?"
    private const val REWARDS = "Can I purchase some Deadman rewards?"
    /** SIGILS-WINKEL (owner 06-12 wish, 13-12 price): our own line, the sigil store is not in Nigel's OSRS transcript. */
    private const val SIGIL_STORE = "Can I buy a sigil?"
    /** SPELER-20261210-9/06 (owner 13-12 'Winkel bij Nigel'): our own line too. */
    private const val SCROLLS = "Can I buy a prayer scroll?"
    private const val CRYSTALS = "Can I buy a clan crystal?"
    /** OSRS-ONTBREKEND-2012 / SPELER-20261219-8: OSRS gear whose OSRS source this server lacks ([NigelWares.Gear]). */
    private const val GEAR = "Can I buy some rare gear?"
    /** GRAPPIG-2912: the fifty funny OSRS items ([FunnyGear]). */
    private const val COSTUMES = "Do you have anything funny to wear?"
    private const val BLUEPRINTS = "Do you have any spare exit portal blueprints?"
    private const val ARMOUR = "Deadman armour."
    private const val GOODBYE = "Goodbye."
    private const val MORE = "More options..."
    private const val PREVIOUS = "Previous options..."
    const val SIGILS = "What are sigils?"
    const val BREACHES = "What are breaches?"
    const val KEYS = "What are loot keys?"
    const val STARTER_PACK = "What is in my starter pack?"

    /** Sigils.kt (MAX_ATTUNED 3, bank only, never skulled, attuned = kept + untradeable), SigilDrops.kt, AttunedSigilsUi.kt. */
    val SIGIL_LINES = listOf(
        "Sigils are rare stones that give you a special power. You can find them on monsters, while gathering, or in your starter pack.",
        "I also sell them: every sigil costs 5,000 Deadman Points, and I have one of each for you.",
        "New players may also claim a free sigil: click the Sigils button on the Worn Items side-panel.",
        "You can attune up to three sigils at once, but only at a bank and never while you have a PK skull.",
        "Sigils cannot be traded with other players, and they are not sold on the Grand Exchange.",
    )

    /** DeadmanBreach.kt (fixed times + one random, ~15 minutes of spawning, broadcast + Perdu, no fighting with PvP protection). */
    val BREACH_LINES = listOf(
        "A few times every day a breach opens and powerful breach monsters pour out for about fifteen minutes.",
        "Everyone is told when a breach opens, and Perdu at the Grand Exchange can tell you where it is.",
        "Breach monsters carry good rewards, so expect other players there. While your PvP protection lasts you cannot fight them.",
    )

    /** LootKeys.kt (every kill gives a key, Skully switches them off, max 5 keys, keys always lost on death; SkullyRoster.kt). */
    val KEY_LINES = listOf(
        "When you kill a player, you get their loot as a loot key. If you would rather have it on the ground, tell Skully.",
        "Open your keys at Skully's chest. He is at the Grand Exchange and in many banks. You can hold at most five keys, and keys are always lost when you die.",
    )

    /** DeadmanStarterPack.kt (11 free spaces, contents(), rollStarterSigil). */
    val STARTER_PACK_LINES = listOf(
        "Every new player gets a Deadman starter pack. You need 11 free inventory spaces to open it.",
        "It holds starter weapons, armour, food, a Dramen staff and a Deadman's skull, and it can hold a random sigil too.",
        "Your very first one also comes with 50,000 coins and 30 tuna in your bank. The coins are given once per address.",
    )

    private suspend fun QueueTask.serverAnswer(lines: List<String>, npcId: Int) = lines.forEach { chatNpc(it, npc = npcId) }

    suspend fun talk(task: QueueTask, npc: Npc) = with(task) {
        if (!Dmm2Interactions.near(player, npc) || !Dmm2Interactions.isNigel(npc)) return@with
        chatPlayer("Hey, who are you?")
        chatNpc("I'm Nigel. It is my job to tell you about Deadman Mode.", npc = npc.id)
        repeat(20) {
            val blueprints = NigelRewardStore.unlocked(player, NigelRewardStore.Reward.BLUEPRINTS)
            val menu = listOfNotNull(QUESTION, XP, REWARDS, SIGIL_STORE, SCROLLS, CRYSTALS, GEAR, COSTUMES, if (blueprints) BLUEPRINTS else null, ARMOUR, GOODBYE)
            when (paged(menu)) {
                QUESTION -> if (!question(npc)) return@with
                XP -> { NigelExperience.adjust(this, npc.id); return@with }
                REWARDS -> { rewards(npc); return@with }
                SIGIL_STORE -> { sigils(npc); return@with }
                SCROLLS -> { scrolls(npc); return@with }
                CRYSTALS -> { crystals(npc); return@with }
                GEAR -> { gear(npc); return@with }
                COSTUMES -> { costumes(npc); return@with }
                BLUEPRINTS -> { blueprints(npc); return@with }
                ARMOUR -> { armour(npc); return@with }
                GOODBYE -> { chatPlayer("Goodbye."); return@with }
                else -> return@with
            }
            if (!Dmm2Interactions.near(player, npc)) return@with
        }
    }

    /**
     * NIGEL-UITLEG (owner 05-12 klikvraag 'Korte begroeting'): on a brand-new character's first login Nigel speaks by himself,
     * a few lines on the essentials (safe zones and skulls, what a death costs); everything else stays in his Talk-to menu.
     * Server rules as NigelDialogue's death answers: a player kill takes what you carry, the bank is never lost.
     */
    suspend fun greetNewPlayer(task: QueueTask): Unit = with(task) {
        val nigel = 15316
        // NIGEL-FACE-SCHOENEN-1812 (owner 18-12 'player facet nigel niet'): this greeting comes without a click on him (the
        // Delegate's teleport lands the player beside him), so the two turn to each other here - as a Talk-to would
        // (Friendscape LumbridgeAdvisors: startDialogue(npc)).
        val npc = nearbyNigel(player, nigel)
        npc?.let {
            player.facePawn(it)
            it.facePawn(player)
        }
        chatNpc("Welcome to Deadman Mode! I'm Nigel. Out here almost anyone can attack you, almost anywhere, so stay alert.", npc = nigel)
        chatNpc("Cities and banks are safe zones with very strong guards. They attack anyone who has a PK skull.", npc = nigel)
        chatNpc("If another player kills you, they get the items you carry. Your bank is never lost.", npc = nigel)
        chatNpc("You'll find me by the Lumbridge graveyard. Talk to me any time to learn more or to buy Deadman rewards.", npc = nigel)
        npc?.resetFacePawn()
    }

    /** The Nigel standing next to a player who has just landed at the Lumbridge graveyard (NewPlayerConfig.firstLoginTile). */
    fun nearbyNigel(player: gg.rsmod.game.model.entity.Player, id: Int = 15316): Npc? =
        player.world.npcs.firstOrNull { (it.id == id || Dmm2Interactions.isNigel(it)) && it.tile.height == player.tile.height && it.tile.getDistance(player.tile) <= 5 }

    /** One 'Select an option' menu of at most 5 rows; longer lists show 4 rows + 'More options...' and back. */
    private suspend fun QueueTask.paged(all: List<String>): String? {
        if (all.size <= 5) return all.getOrNull(options(*all.toTypedArray()) - 1)
        var page = 0
        repeat(10) {
            // 4 rows per page: the last page leads back to the first ('Previous options...'), the pages before it on to the next.
            val rows = all.drop(page * 4).take(4) + if (page == (all.size - 1) / 4) PREVIOUS else MORE
            when (val picked = rows.getOrNull(options(*rows.toTypedArray()) - 1)) {
                MORE -> page++
                PREVIOUS -> page = 0
                else -> return picked
            }
        }
        return null
    }

    /** Transcript 'I have a question about Deadman mode.'; true = back to the first menu (OSRS 'initial'). */
    private suspend fun QueueTask.question(npc: Npc): Boolean {
        chatPlayer(QUESTION)
        chatNpc("What would you like to know?", npc = npc.id)
        val asked = listOf(
            "What is Deadman mode?",
            "What happens when I die in Deadman mode?",
            "What happens when I kill a player in Deadman mode?",
            "How can I protect my items in Deadman mode?",
            "What are safe zones in Deadman mode?",
            // NIGEL-UITLEG (owner 05-12 'Korte begroeting': the rest via Talk-to - sigils, breaches, keys, starter pack). Not OSRS
            // transcript lines: they describe this server's rules (Sigils.kt, DeadmanBreach.kt, LootKeys.kt, DeadmanStarterPack.kt).
            // More than five rows: options() pages them OSRS-style (four + "More...", OptionsPagingTests).
            SIGILS,
            BREACHES,
            KEYS,
            STARTER_PACK,
        )
        val picked = asked.getOrNull(options(*asked.toTypedArray()) - 1) ?: return false
        if (!Dmm2Interactions.near(player, npc)) return false
        chatPlayer(picked)
        when (picked) {
            asked[0] -> {
                chatNpc("Deadman mode is an incredibly dangerous survival game mode. Outside the safe zones every player in your combat bracket can attack you. Death comes at a huge cost and killing other players can be extremely lucrative.", npc = npc.id)
                chatPlayer("Lucrative, you say?")
                chatNpc("Killing a player will earn you the items they had on them. For the unfortunate soul, it's quite the set-back.", npc = npc.id)
                chatPlayer("Wow, that is brutal!")
                chatNpc("It is, but it is no simple task to kill someone in Deadman mode.", npc = npc.id)
                chatNpc("Very high level guards patrol every major city and bank. They will kill anyone who has a skull. Getting yourself a kill is only half the battle.", npc = npc.id)
            }
            asked[1] -> {
                chatNpc("If you die to a player you will lose all items that you have on your person.", npc = npc.id)
                chatNpc("If you die to a monster when you have a PK skull you will lose all items that you have on your person.", npc = npc.id)
                chatNpc("If you die to a monster when you do not have a PK skull you will lose all of the items on your person except for the 3 most valuable. You will not lose experience or any items from your bank.", npc = npc.id)
            }
            asked[2] -> chatNpc("When you kill a player you will receive the items they have on their person. Of a stack, such as coins or runes, you receive 80%.", npc = npc.id)
            asked[3] -> chatNpc("You can protect up to 10 items by placing them in your safe deposit box. Items in your safe deposit box will never be lost. Remember that you can only place 10 single items into your safe deposit box, no stacks.", npc = npc.id)
            SIGILS -> serverAnswer(SIGIL_LINES, npc.id)
            BREACHES -> serverAnswer(BREACH_LINES, npc.id)
            KEYS -> serverAnswer(KEY_LINES, npc.id)
            STARTER_PACK -> serverAnswer(STARTER_PACK_LINES, npc.id)
            asked[4] -> chatNpc("Safe zones are areas patrolled by very high level guards which can be found in various places across the map. The guards watch out for any player with a PK skull and will attack them if they're spotted. Players cannot attack each other inside safe zones.", npc = npc.id)
        }
        return true
    }

    /** Transcript: the player asks, Nigel 'Certainly! ...' and the store opens; a closed store = 'Unfortunately ...'. */
    private suspend fun QueueTask.rewards(npc: Npc) {
        if (NigelRewardStore.active == null) {
            chatNpc("Unfortunately the store is not currently available.", npc = npc.id)
            return
        }
        chatPlayer(REWARDS)
        chatNpc("Certainly! I have a number of unique rewards which you might be interested in.", npc = npc.id)
        Dmm2Interactions.openRewards(player, npc)
    }

    private suspend fun QueueTask.sigils(npc: Npc) {
        chatPlayer(SIGIL_STORE)
        chatNpc("Certainly! I have one of each for you. Every sigil costs 5,000 Deadman Points.", npc = npc.id)
        SigilStoreUi.open(player, npc)
    }

    private suspend fun QueueTask.scrolls(npc: Npc) {
        chatPlayer(SCROLLS)
        chatNpc("Certainly! I have scrolls of Deadeye and Mystic Vigour. Each one costs 5,000 Deadman Points.", npc = npc.id)
        val scrolls = PrayerScrolls.Upgrade.values()
        val scroll = scrolls.getOrNull(options(*scrolls.map { "${it.named}." }.toTypedArray(), "Never mind.") - 1) ?: return
        if (options("Yes.", "No.", title = "Buy ${scroll.named} for 5,000 Deadman Points?") != 1) return
        if (!Dmm2Interactions.near(player, npc)) return
        when (NigelWares.buyScroll(player, scroll)) {
            NigelWares.Result.OK -> chatNpc("Here you go. Read it to learn ${scroll.named}. You need a Prayer level of ${scroll.level}.", npc = npc.id)
            NigelWares.Result.ALREADY_LEARNED -> chatNpc("You already know ${scroll.named}. You don't need another scroll.", npc = npc.id)
            NigelWares.Result.NOT_ENOUGH -> player.message("You don't have enough Deadman Points.")
            NigelWares.Result.NO_SPACE -> player.message("You don't have enough inventory space.")
            NigelWares.Result.NO_HELMET, NigelWares.Result.NO_ITEM -> Unit
        }
    }

    private suspend fun QueueTask.crystals(npc: Npc) {
        chatPlayer(CRYSTALS)
        chatNpc("Certainly! A crystal of an elven clan recolours one piece of crystal armour or a corrupted Bow of Faerdhinen. Each one costs 500,000 coins.", npc = npc.id)
        val clans = CrystalColours.Clan.values()
        val names = clans.map { it.name.lowercase().replaceFirstChar(Char::uppercase) }
        val index = options(*names.toTypedArray(), "Never mind.") - 1
        val clan = clans.getOrNull(index) ?: return
        if (options("Yes.", "No.", title = "Buy a crystal of ${names[index]} for 500,000 coins?") != 1) return
        if (!Dmm2Interactions.near(player, npc)) return
        when (NigelWares.buyCrystal(player, clan)) {
            NigelWares.Result.OK -> chatNpc("Here you go. Use it on a piece of crystal armour or on a corrupted bow.", npc = npc.id)
            NigelWares.Result.NO_SPACE -> player.message("You don't have enough inventory space.")
            else -> player.message("You don't have enough coins.")
        }
    }

    private suspend fun QueueTask.gear(npc: Npc) {
        chatPlayer(GEAR)
        chatNpc("Certainly! This gear comes from places you can't reach here, so I sell it for Deadman Points.", npc = npc.id)
        val wares = NigelWares.Gear.values()
        val helms = NigelWares.HELM_COLOURS
        val upgrades = gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.Upgrade.values()
        val rows = wares.map { "${it.named} (${"%,d".format(java.util.Locale.ENGLISH, it.price)})" } +
            helms.map { "${it.named} (${"%,d".format(java.util.Locale.ENGLISH, it.nigelPrice)})" } +
            upgrades.map { "${it.named} (${"%,d".format(java.util.Locale.ENGLISH, it.price)})" } + "Never mind."
        val picked = paged(rows) ?: return
        val index = rows.indexOf(picked)
        // OSRS-ONTBREKEND-2012/09: a colour recolours the Slayer helmet (or (i)) the player brings.
        helms.getOrNull(index - wares.size)?.takeIf { index >= wares.size }?.let { helmColour(npc, it); return }
        // OSRS-ONTBREKEND-2012/03+04: an upgrade of the player's own item.
        upgrades.getOrNull(index - wares.size - helms.size)?.takeIf { index >= wares.size + helms.size }?.let { upgradeItem(npc, it); return }
        val gear = wares.getOrNull(index) ?: return
        if (options("Yes.", "No.", title = "Buy a ${gear.named} for ${"%,d".format(java.util.Locale.ENGLISH, gear.price)} Deadman Points?") != 1) return
        if (!Dmm2Interactions.near(player, npc)) return
        when (NigelWares.buyGear(player, gear)) {
            NigelWares.Result.OK -> chatNpc("Here you go. Use it well.", npc = npc.id)
            NigelWares.Result.NO_SPACE -> player.message("You don't have enough inventory space.")
            else -> player.message("You don't have enough Deadman Points.")
        }
    }

    private suspend fun QueueTask.costumes(npc: Npc) {
        chatPlayer(COSTUMES)
        chatNpc("Funny? I'm a serious man. But I do have a chest full of costumes, and I want to get rid of them.", npc = npc.id)
        val costumes = FunnyGear.FOR_SALE
        val rows = costumes.map { "${it.named} (${"%,d".format(java.util.Locale.ENGLISH, it.price)})" } + "Never mind."
        val picked = paged(rows) ?: return
        val costume = costumes.getOrNull(rows.indexOf(picked)) ?: return
        if (options("Yes.", "No.", title = "Buy: ${costume.named}, for ${"%,d".format(java.util.Locale.ENGLISH, costume.price)} Deadman Points?") != 1) return
        if (!Dmm2Interactions.near(player, npc)) return
        when (NigelWares.buyCostume(player, costume)) {
            NigelWares.Result.OK -> chatNpc("Here you go. Please don't wear it near me.", npc = npc.id)
            NigelWares.Result.NO_SPACE -> player.message("You don't have enough inventory space.")
            else -> player.message("You don't have enough Deadman Points.")
        }
    }

    private suspend fun QueueTask.helmColour(npc: Npc, colour: gg.rsmod.plugins.content.items.osrs.SlayerHelmColours.Colour) {
        val price = "%,d".format(java.util.Locale.ENGLISH, colour.nigelPrice)
        if (options("Yes.", "No.", title = "Make your Slayer helmet a ${colour.named} for $price Deadman Points?") != 1) return
        if (!Dmm2Interactions.near(player, npc)) return
        when (NigelWares.recolourHelm(player, colour)) {
            NigelWares.Result.OK -> chatNpc("There you go, a ${colour.named}.", npc = npc.id)
            NigelWares.Result.NO_HELMET -> chatNpc("Bring me a Slayer helmet or a Slayer helmet (i) and I'll recolour it.", npc = npc.id)
            else -> player.message("You don't have enough Deadman Points.")
        }
    }

    private suspend fun QueueTask.upgradeItem(npc: Npc, upgrade: gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.Upgrade) {
        val price = "%,d".format(java.util.Locale.ENGLISH, upgrade.price)
        val base = player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, upgrade.base).name
        if (options("Yes.", "No.", title = "Turn your $base into a ${upgrade.named} for $price Deadman Points?") != 1) return
        if (!Dmm2Interactions.near(player, npc)) return
        when (NigelWares.upgrade(player, upgrade)) {
            NigelWares.Result.OK -> chatNpc("There you go, a ${upgrade.named}.", npc = npc.id)
            NigelWares.Result.NO_ITEM -> chatNpc("Bring me your $base and I'll do it.", npc = npc.id)
            else -> player.message("You don't have enough Deadman Points.")
        }
    }

    /** Transcript: only once the Wilderness house theme is unlocked; 'Of course, here you go.' / 'Thank you, Nigel.'. */
    private suspend fun QueueTask.blueprints(npc: Npc) {
        val store = NigelRewardStore.active ?: return
        chatPlayer("Do you have any spare blueprints to recolour my exit portal in my player-owned house?")
        if (!Dmm2Interactions.near(player, npc)) return
        when (store.reclaimExitBlueprints(player)) {
            NigelRewardStore.Result.OK -> {
                chatNpc("Of course, here you go.", npc = npc.id)
                chatPlayer("Thank you, Nigel.")
            }
            NigelRewardStore.Result.NO_SPACE -> player.message("You don't have enough inventory space.")
            else -> Unit
        }
    }

    /** Ours (no OSRS route): reclaim an unlocked blood money armour piece for free, or unlock one for 1 blood money. */
    private suspend fun QueueTask.armour(npc: Npc) {
        val index = options("Deadman's chest.", "Deadman's legs.", "Deadman's cape.", "Never mind.") - 1
        val armour = BloodMoney.Armour.values().getOrNull(index) ?: return
        if (!Dmm2Interactions.near(player, npc)) return
        if (player.attr[armour.unlocked] == 1) BloodMoney.reclaim(player, armour)
        else if (options("Yes.", "No.", title = "Unlock this armour for 1 blood money?") == 1 && Dmm2Interactions.near(player, npc)) BloodMoney.unlock(player, armour)
    }
}
