package gg.rsmod.plugins.content.areas.grandexchange

import gg.rsmod.plugins.api.Spellbook
import gg.rsmod.plugins.api.Skills
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.magic.Spellbooks
import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency
import gg.rsmod.plugins.content.unlocks.UnlockNpcRewards
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.QuestStatus

create_shop(
    "Ancient Magicks Shop",
    CoinCurrency(),
    containsSamples = false,
    purchasePolicy = PurchasePolicy.BUY_STOCK,
) {
    items[0] = ShopItem(Items.ANCIENT_STAFF, 10)
}

/*
 * N501 (owner 2026-11-02 + 2026-11-05 12:5x choice A): the Archaeologist's Desert Treasure II reward shop, for players who finished the
 * quest. Prices are the OSRS making costs of the parts: Ancient staff = OSRS GE (prices.runescape.wiki latest 2026-11-05: low 58,802 /
 * high 61,229 -> 60,015); every part without a GE price (Ancient icon, the four quartzes - untradeable in OSRS) = 75,000, the Ring of
 * shadows' own OSRS price (Mysterious Bandit). Ancient sceptre = staff + icon (OSRS Wiki: "made by bringing the untradeable Ancient icon
 * and staff to Eblis"); a coloured sceptre = sceptre + its quartz. The Breach Trader keeps selling the sceptres for points (owner: both).
 * The DT2 boss rings/vestiges are not in it (economy decision still open).
 */
val DT2_STAFF = 60_015
val DT2_PART = 75_000
val DT2_SCEPTRE = DT2_STAFF + DT2_PART
val DT2_REWARDS =
    listOf(
        Items.RING_OF_SHADOWS_UNCHARGED to DT2_PART,
        Items.ANCIENT_ICON to DT2_PART,
        Items.ANCIENT_SCEPTRE to DT2_SCEPTRE,
        Items.BLOOD_QUARTZ to DT2_PART,
        Items.ICE_QUARTZ to DT2_PART,
        Items.SMOKE_QUARTZ to DT2_PART,
        Items.SHADOW_QUARTZ to DT2_PART,
        Items.BLOOD_ANCIENT_SCEPTRE to DT2_SCEPTRE + DT2_PART,
        Items.ICE_ANCIENT_SCEPTRE to DT2_SCEPTRE + DT2_PART,
        Items.SMOKE_ANCIENT_SCEPTRE to DT2_SCEPTRE + DT2_PART,
        Items.SHADOW_ANCIENT_SCEPTRE to DT2_SCEPTRE + DT2_PART,
    )

create_shop(
    "Desert Treasure II Rewards",
    CoinCurrency(),
    containsSamples = false,
    purchasePolicy = PurchasePolicy.BUY_STOCK,
) {
    DT2_REWARDS.forEachIndexed { slot, (item, price) -> items[slot] = ShopItem(item, 1_000, sellPrice = price) }
}

/*
 * Owner 2026-09-20: "all dialoge is not interesting make it interesting like for azzanadra say something like you
 * have unlocked a mysterious prayer please open your prayer book". Every line below is kept short enough to sit on
 * one chatbox row, and each one carries the facial expression that fits it instead of the default HAPPY_TALKING.
 */
/*
 * Owner 2026-09-26 (new-player foundation): Azzanadra no longer hands out the Ancient Curses or Desert Treasure II. He
 * takes part in the short quests (The Temple at Senntisten, Desert Treasure, Desert Treasure II - quests/foundation);
 * their rewards come only from those quests or the Quest Guide's permanent choice. Switching books stays here.
 */
on_npc_option(npc = Npcs.AZZANADRA, option = "talk-to") {
    player.queue {
        if (FoundationQuests.talk(this, Npcs.AZZANADRA)) return@queue
        val curses = player.attr[AncientCurses.UNLOCKED_ATTR] == true
        if (curses) {
            chatNpc(
                "The old words still sit well on your tongue,",
                "mortal. Zaros is not so easily forgotten.",
                facialExpression = FacialExpression.CALM_TALK,
            )
            // N489 (owner 2026-10-31 'wisselen bij de altaren waar Curses ook kan'): the Ruinous Powers - Zarosian prayers too - are
            // chosen here as well; AncientCurses.switchBook keeps every rule (not in combat, curses only when learned).
            when (
                options(
                    "Switch me to the Ancient Curses.", "Switch me to the Ruinous Powers.", "Switch me to the normal prayers.",
                    "I'll leave you to your rest.",
                )
            ) {
                1 -> AncientCurses.switchBook(player, AncientCurses.PrayerBook.ANCIENT)
                2 -> AncientCurses.switchBook(player, AncientCurses.PrayerBook.RUINOUS)
                3 -> AncientCurses.switchBook(player, AncientCurses.PrayerBook.NORMAL)
            }
        } else {
            chatNpc(
                "You stand before Azzanadra, Mahjarrat of Zaros.",
                "The curses of my god are earned in his temple,",
                "not given away to passers-by.",
                facialExpression = FacialExpression.CALM_TALK,
            )
            // N490: Ruinous is independent of Curses; switchBook requires DT2 and the consumed drop.
            when (options("Switch me to the Ruinous Powers.", "Switch me to the normal prayers.", "I'll leave you to your rest.")) {
                1 -> AncientCurses.switchBook(player, AncientCurses.PrayerBook.RUINOUS)
                2 -> AncientCurses.switchBook(player, AncientCurses.PrayerBook.NORMAL)
            }
        }
    }
}

on_item_option(item = Items.ANCIENT_HYMNAL, option = "read") {
    val slot = player.getInteractingItemSlot()
    player.queue {
        if (player.attr[AncientCurses.UNLOCKED_ATTR] == true) {
            messageBox("The hymnal's verses are the Ancient Curses you learned at the temple of Senntisten.")
            // Owner 2026-09-26: reading it turns to the curses at once, with a red line and the unlock sound.
            if (AncientCurses.getBook(player) != AncientCurses.PrayerBook.ANCIENT) {
                AncientCurses.switchBook(player, AncientCurses.PrayerBook.ANCIENT)
                player.message("<col=ef1020>The words of the hymnal fill your mind: your prayer book is now the Ancient Curses.</col>")
                // N198 (owner 2026-10-22: "verkeerd geluid", choice: Trailblazer unlock power) - not the key-in-a-lock UNLOCK.
                player.playSound(gg.rsmod.plugins.api.cfg.Sfx.TRAILBLAZER_UNLOCK_POWER)
            }
            // Owner 2026-10-07: once read, the hymnal is gone (the curses stay; Azzanadra switches books from then on).
            if (player.inventory.remove(Items.ANCIENT_HYMNAL, beginSlot = slot).hasSucceeded()) {
                player.message("The hymnal crumbles to dust as the last verse is spoken.")
            }
        } else {
            messageBox("The hymnal is written in an ancient Zarosian tongue you cannot follow.")
        }
    }
}
// The reward lamps are real cache items, but their selection is server-owned. Keep the choice
// deliberately short and grouped so the player never has to click through a long flat list.
on_item_option(item = Items.EXPERIENCE_LAMP, option = "rub") {
    player.queue { useGeLamp(Items.EXPERIENCE_LAMP, 23_000.0, combatOnly = false) }
}

on_item_option(item = Items.COMBAT_LAMP_15390, option = "rub") {
    player.queue { useGeLamp(Items.COMBAT_LAMP_15390, 20_000.0, combatOnly = true) }
}

suspend fun QueueTask.useGeLamp(item: Int, fixedXp: Double, combatOnly: Boolean) {
    // Owner 2026-09-26: quest lamps are these items now; a waiting quest-lamp record decides the experience and the skills.
    val questLamp = gg.rsmod.plugins.content.quests.foundation.FoundationRewards.peekLamp(player, item)
    val xp = questLamp?.xp?.toDouble() ?: fixedXp
    val allGroups =
        if (combatOnly) {
            arrayOf(
                "Attack" to Skills.ATTACK,
                "Strength" to Skills.STRENGTH,
                "Defence" to Skills.DEFENCE,
                "Ranged" to Skills.RANGED,
                "Magic" to Skills.MAGIC,
                "Constitution" to Skills.CONSTITUTION,
            )
        } else {
            arrayOf(
                "Attack" to Skills.ATTACK,
                "Defence" to Skills.DEFENCE,
                "Strength" to Skills.STRENGTH,
                "Ranged" to Skills.RANGED,
                "Magic" to Skills.MAGIC,
                "Prayer" to Skills.PRAYER,
                "Cooking" to Skills.COOKING,
                "Woodcutting" to Skills.WOODCUTTING,
                "Fletching" to Skills.FLETCHING,
                "Fishing" to Skills.FISHING,
                "Firemaking" to Skills.FIREMAKING,
                "Crafting" to Skills.CRAFTING,
                "Smithing" to Skills.SMITHING,
                "Mining" to Skills.MINING,
                "Herblore" to Skills.HERBLORE,
                "Agility" to Skills.AGILITY,
                "Thieving" to Skills.THIEVING,
                "Slayer" to Skills.SLAYER,
                "Runecrafting" to Skills.RUNECRAFTING,
                "Hunter" to Skills.HUNTER,
                "Construction" to Skills.CONSTRUCTION,
                "Summoning" to Skills.SUMMONING,
            )
        }
    val groups = if (questLamp == null) allGroups else Skills.run { questLamp.skills.map { getSkillName(world, it) to it }.toTypedArray() }
    // Three skills a page: with "More skills" and "Cancel" that is the chatbox's limit of five (seven were cut off).
    val pageSize = 3
    var page = 0
    while (true) {
        val pageItems = groups.drop(page * pageSize).take(pageSize)
        val labels = pageItems.map { it.first }.toMutableList()
        val hasMore = (page + 1) * pageSize < groups.size
        if (hasMore) labels += "More skills"
        labels += "Cancel"
        val choice = options(*labels.toTypedArray(), title = "Choose a skill (${String.format(java.util.Locale.US, "%,d", xp.toInt())} XP)")
        when {
            choice <= 0 -> return
            choice == labels.size -> return
            hasMore && choice == labels.size - 1 -> {
                page++
                continue
            }
            else -> {
                val selected = pageItems[choice - 1]
                if (!player.inventory.remove(item).hasSucceeded()) return
                if (questLamp != null) {
                    gg.rsmod.plugins.content.quests.foundation.FoundationRewards.takeLamp(player, item)
                }
                // N376: a lamp gives its exact experience, no bracket rate; N38: the line names the gain really made.
                val gained = gg.rsmod.plugins.content.items.lamps.ExperienceLamps.grant(player, selected.second, xp)
                player.playSound(gg.rsmod.plugins.api.cfg.Sfx.UNLOCK)
                player.message("The lamp grants you ${String.format(java.util.Locale.US, "%,d", gained)} ${selected.first} experience.")
                return
            }
        }
    }
}

on_npc_option(npc = Npcs.PIKKUPSTIX, option = "talk-to") {
    player.queue {
        // K03 N410: Pikkupstix sells the Summoning cape.
        if (gg.rsmod.plugins.content.skills.SkillcapeSeller.offer(this, Npcs.PIKKUPSTIX)) return@queue
        // SPELER-20261211-5 (owner 2026-12-13, the Quest Tutor is gone): the one-time Summoning start comes from Pikkupstix.
        val kit = gg.rsmod.plugins.content.newplayer.SummoningKit
        chatNpc("Hello! I can explain how to use your familiars.")
        val menu = (if (player.attr[kit.CLAIMED] != true) listOf(kit.OFFER) else emptyList()) + "How does Summoning work?" + "Goodbye."
        when (menu.getOrNull(options(*menu.toTypedArray()) - 1)) {
            kit.OFFER -> kit.offer(this)
            "How does Summoning work?" -> chatNpc(
                "Infuse pouches at an obelisk and use them to summon",
                "familiars. My shop sells the pouches and shards.",
            )
        }
    }
}

on_npc_option(npc = Npcs.ARCHAEOLOGIST, option = "talk-to") {
    player.queue {
        // The hall post still handles reward and quest follow-up conversations.
        if (FoundationQuests.talk(this, Npcs.ARCHAEOLOGIST)) return@queue
        chatNpc(
            "Asgarnia Smith, at your service - archaeologist",
            "extraordinaire, voted best in the field four years running.",
            facialExpression = FacialExpression.HAPPY,
        )
        // N501: the Desert Treasure II rewards only for players who finished it (OSRS: the quest's rewards).
        val dt2 = gg.rsmod.plugins.content.quests.foundation.DesertTreasureII.isFinished(player)
        val choice =
            if (dt2) {
                options("Switch me to Ancient Magicks.", "Sell me an ancient staff.", "Show me the Desert Treasure II rewards.", "Good luck with the dig.")
            } else {
                options("Switch me to Ancient Magicks.", "Sell me an ancient staff.", "Good luck with the dig.")
            }
        when (choice) {
            1 -> {
                chatPlayer("Switch me to Ancient Magicks.", facialExpression = FacialExpression.CALM_TALK)
                Spellbooks.select(player, Spellbook.ANCIENT)
            }
            2 -> player.openShop("Ancient Magicks Shop")
            3 -> if (dt2) player.openShop("Desert Treasure II Rewards")
        }
    }
}
/*
 * Owner 2026-09-20: "when talking to oneiromancer and if u select one of the option the client crashes... he should
 * only unlock lunar spellbook". The crash was Recipe for Disaster's 13 reward lines overflowing the quest-finish
 * interface (fixed in QuestExt.buildQuestFinish); the Oneiromancer is now lunar-only regardless, and Recipe for
 * Disaster moved to Evil Dave below, who is an actual Recipe for Disaster character and already stands at the hub.
 */
on_npc_option(npc = Npcs.ONEIROMANCER, option = "talk-to") {
    player.queue {
        // Lunar Diplomacy starts with Lokar. The Oneiromancer handles the lunar rewards.
        if (FoundationQuests.talk(this, Npcs.ONEIROMANCER)) return@queue
        chatNpc(
            "You dream loudly, you know. I heard you from",
            "Lunar Isle.",
            facialExpression = FacialExpression.CALM_TALK,
        )
        when (options("Switch me to the Lunar spellbook.", "What is a Lunar spell good for?", "Let me dream on it.")) {
            1 -> {
                chatPlayer("Switch me to the Lunar spellbook.", facialExpression = FacialExpression.CALM_TALK)
                Spellbooks.select(player, Spellbook.LUNAR)
            }
            2 -> {
                chatPlayer("What is a Lunar spell good for?", facialExpression = FacialExpression.THINKING)
                chatNpc(
                    "Not for killing. For mending, for carrying,",
                    "for sharing what you have with a friend.",
                    facialExpression = FacialExpression.CALM_TALK,
                )
                chatNpc("Humans always ask what a thing kills first.", facialExpression = FacialExpression.DISDAIN)
            }
        }
    }
}
/*
 * Owner 2026-09-27 (final check): the old quest-claim npcs are gone from the Grand Exchange hall. Evil Dave no longer
 * completes Recipe for Disaster, Lucien no longer completes While Guthix Sleeps and King Narnode no longer completes
 * Monkey Madness: every account has those quests completed through QuestStatus, which is what the unlocks below read.
 */
on_npc_option(npc = Npcs.EVIL_DAVE, option = "talk-to") {
    player.queue {
        chatNpc(
            "Muahahaha! You dare approach the Evil Dave?",
            facialExpression = FacialExpression.EVIL,
        )
        chatNpc(
            "...mum says I have to be back upstairs by six.",
            facialExpression = FacialExpression.SAD,
        )
        when (options("Evil, you say?", "I'll leave you to it.")) {
            1 -> {
                chatPlayer("Evil, you say?", facialExpression = FacialExpression.THINKING)
                chatNpc(
                    "EVIL! I once dyed every stew in Lumbridge black.",
                    facialExpression = FacialExpression.EVIL,
                )
                chatNpc(
                    "Nobody noticed. It was already stew.",
                    facialExpression = FacialExpression.DEPRESSED,
                )
            }
        }
    }
}

listOf(Items.EMBERLIGHT, Items.SCORCHING_BOW, Items.PURGING_STAFF).forEach { weapon ->
    can_equip_item(weapon) {
        if (QuestStatus.isCompleted(player, "While Guthix Sleeps")) {
            true
        } else {
            player.message("You must complete While Guthix Sleeps before you can wear that weapon.")
            false
        }
    }
}

can_attack { attacker, target ->
    if (attacker is Player && target is Npc && target.id in 8349..8369 && !QuestStatus.isCompleted(attacker, "While Guthix Sleeps")) {
        attacker.message("You must complete While Guthix Sleeps before you can attack Tormented demons.")
        false
    } else {
        true
    }
}

on_npc_option(npc = Npcs.KING_NARNODE_SHAREEN, option = "talk-to") {
    player.queue {
        // The Grand Tree post starts Monkey Madness II. The hall post still accepts the report.
        if (FoundationQuests.talk(this, Npcs.KING_NARNODE_SHAREEN)) return@queue
        chatNpc(
            "Welcome, friend of the gnomes. The Grand Tree",
            "stands tall thanks to you.",
            facialExpression = FacialExpression.HAPPY,
        )
    }
}
