package gg.rsmod.plugins.content.areas.lumbridge

import gg.rsmod.plugins.content.quests.QuestList
import gg.rsmod.plugins.content.quests.QuestStatus

/**
 * NPC-OPTIES-TELLING/17: Phileas, the Lumbridge Guide (OSRS npc 306, here 15321 via data/cfg/clue/npcs.tsv), outside the
 * castle's east door. Ported from the donor OpenRune-Server content/areas/city/lumbridge/.../npcs/LumbridgeGuide.kt (the
 * current OSRS conversation): main menu quest/monsters/money/information/more options, the food/weapon/fishing/smithing
 * branches, security + Stronghold of Security (hands out the Security book) and the quest advice (first quest of the line
 * not yet completed). Differences, both forced by our data: the quest line only holds the quests this server has
 * ([QUEST_LINE]; X Marks the Spot, Sheep Shearer and Misthalin Mystery do not exist here), and the Combat tutor / Smithing
 * tutor icon boxes are plain message boxes because OSRS items 22574 / 22577 are other items in the 667 cache.
 */

val GUIDE_MINIMAP = "The minimap in the top right corner of the game screen has various icons showing the locations of things."

fun guideQuestCompleted(
    player: Player,
    name: String,
): Boolean {
    val entry = QuestList.ENTRIES.firstOrNull { it.name == name } ?: return false
    return QuestStatus.state(player, entry.slot) == QuestStatus.State.COMPLETED
}

on_npc_option(npc = LumbridgeGuide.NPC, option = "talk-to") {
    player.queue {
        chatNpc(
            "Greetings, adventurer. I am Phileas, the Lumbridge Guide. I am here to give information " +
                "and directions to new players. You can also speak to my good friend Adventurer Jon " +
                "about Adventure Paths.",
        )
        guideMainMenu(this)
    }
}

suspend fun guideMainMenu(it: QueueTask) {
    while (true) {
        val keepTalking =
            when (
                it.options(
                    "Where can I find a quest to go on?",
                    "What monsters should I fight?",
                    "Where can I make money?",
                    "Where can I find more information?",
                    "More options...",
                )
            ) {
                1 -> guideQuestAdvice(it)
                2 -> guideMonsterAdvice(it)
                3 -> guideMoneyAdvice(it)
                4 -> guideMoreInformation(it)
                5 -> guideMoreOptions(it)
                else -> false
            }
        if (!keepTalking) return
    }
}

/** Returns true when the player wants to keep talking. */
suspend fun guideAnythingElse(it: QueueTask): Boolean {
    it.chatNpc("Is there anything else you need help with?")
    val more = it.options("Yes please.", "No thank you.") == 1
    it.chatPlayer(if (more) "Yes please." else "No thank you.")
    return more
}

suspend fun guideSomethingElse(it: QueueTask): Boolean {
    it.chatPlayer("I'd like to know about something else.")
    it.chatNpc("Well, what would you like to know?")
    return true
}

suspend fun guideQuestAdvice(it: QueueTask): Boolean {
    it.chatPlayer("Where can I find a quest to go on?")
    val suggestion = LumbridgeGuide.suggestion { name -> guideQuestCompleted(it.player, name) }
    if (suggestion == null) {
        it.chatNpc(
            "I'm afraid I can't think of any more quests for you. Don't worry though, there'll be " +
                "plenty more out there. You'll just need to find them.",
            facialExpression = FacialExpression.CONFUSED,
        )
    } else {
        it.chatNpc(suggestion)
    }
    it.itemMessageBox(
        "The minimap in the top right corner of the screen has various icons to show different " +
            "points of interest. Look for the icon to the left to find quest start points.",
        LumbridgeGuide.QUEST_ICON,
    )
    return guideAnythingElse(it)
}

suspend fun guideMonsterAdvice(it: QueueTask): Boolean {
    it.chatPlayer("What monsters should I fight?")
    if (it.player.combatLevel >= LumbridgeGuide.SELF_SUFFICIENT_COMBAT) {
        it.chatNpc(
            "You're strong enough to work out what monsters to fight for yourself now, but the " +
                "combat tutors might help you with any questions you have about the skills; they're " +
                "just over there to the south of the general store.",
        )
        it.messageBox("$GUIDE_MINIMAP This icon shows where Combat tutors are.")
        return true
    }
    it.chatNpc(
        "There's lots of beasts to fight in the woods around here, especially to the west. There " +
            "are certainly some goblins and spiders that are pests and could do with being cleared " +
            "out. There's also a chicken farm or two up the road for some fairly easy pickings. " +
            "Non-player characters usually appear as yellow dots on your minimap, although there " +
            "are some that you won't be able to fight, such as myself. A monster's combat level is " +
            "shown next to their 'Attack' option. If that level is coloured green it means the " +
            "monster is weaker than you. If it is red, it means that the monster is tougher than you.",
    )
    it.chatNpc(
        "Remember, you will do better if you have better armour and weapons and it's always worth " +
            "carrying a bit of food to heal yourself.",
    )
    while (true) {
        when (
            it.options(
                "Where can I get food to heal myself?",
                "Where can I get better armour and weapons?",
                "Can I kill other players?",
                "Okay, thanks, I will go and kill things.",
            )
        ) {
            1 -> if (!guideFoodAdvice(it)) return false
            2 -> if (!guideWeaponAdvice(it)) return false
            3 -> {
                it.chatPlayer("Can I kill other players?")
                it.chatNpc(
                    "Well, you can go to the Wilderness. That is the area for killing other players. " +
                        "Just keep heading north and eventually you will be bound to reach it. Be very " +
                        "careful, though. Player-killing is not for the unprepared.",
                )
                it.chatNpc(
                    "I'd suggest that you leave any items you don't want to lose in the bank and take a " +
                        "good supply of food with you.",
                )
                return guideAnythingElse(it)
            }
            4 -> {
                it.chatPlayer("Okay, thanks, I will go and kill things.")
                return false
            }
            else -> return false
        }
    }
}

suspend fun guideFoodAdvice(it: QueueTask): Boolean {
    it.chatPlayer("Where can I get food to heal myself?")
    it.chatNpc(
        "There are many different foods in the game such as cabbage, fish, meat and many more. " +
            "Which do you wish to hear about?",
    )
    while (true) {
        when (
            it.options(
                "How do I get cabbages?",
                "How do I fish?",
                "Where can I find meat?",
                "I'd like to know about something else.",
            )
        ) {
            1 -> {
                it.chatPlayer("How do I get cabbages?")
                it.chatNpc(
                    "There is a field a little distance to the north of here packed full of cabbages " +
                        "which are there for the picking.",
                )
                it.chatNpc("You could also farm your own cabbages; there's a Farming patch just south of Falador.")
            }
            2 -> guideFishingAdvice(it)
            3 -> {
                it.chatPlayer("Where can I find meat?")
                it.chatNpc(
                    "I suggest you go and kill some chickens. The roads on either side of this river " +
                        "eventually go past a chicken farm. When you have killed some chickens, cook " +
                        "them. You could either make a fire or use a range.",
                )
                it.chatNpc(
                    "There is a range at the southern end in this town and a Cooking tutor in south " +
                        "Lumbridge near Bob's Brilliant Axes shop.",
                )
                it.itemMessageBox("$GUIDE_MINIMAP This icon to the left shows where Cooking ranges are.", LumbridgeGuide.RANGE_ICON)
            }
            4 -> return guideSomethingElse(it)
            else -> return false
        }
        if (!guideAnythingElse(it)) return false
    }
}

suspend fun guideFishingAdvice(it: QueueTask) {
    it.chatPlayer("How do I fish?")
    if (it.player.getSkills().getMaxLevel(Skills.FISHING) >= LumbridgeGuide.EXPERIENCED_LEVEL) {
        it.chatNpc(
            "I am confused. You are already an experienced fisher. You should know the answer to " +
                "that already.",
            facialExpression = FacialExpression.CONFUSED,
        )
        return
    }
    it.chatNpc(
        "Fishing spots require different levels and equipment to use. To start Fishing, you'll want " +
            "to talk to the Fishing tutor who can be found in the swamps south of here. He will also " +
            "give you a small fishing net if you don't own one already.",
    )
    it.itemMessageBox("$GUIDE_MINIMAP This icon to the left shows where Fishing spots are.", LumbridgeGuide.FISHING_ICON)
    it.itemMessageBox(
        "You will need some Fishing equipment. At the Fishing spots to the south you can only use a " +
            "small fishing net.",
        LumbridgeGuide.SMALL_NET,
    )
    it.chatPlayer("Where could I find one of those?")
    it.chatNpc(
        "You can get them from a Fishing shop or our Fishing Tutor south of here in the swamp. " +
            "There is a Fishing shop in Port Sarim; you can find it on the world map. Port Sarim is " +
            "some way to the west of here, beyond the village of Draynor.",
    )
}

suspend fun guideWeaponAdvice(it: QueueTask): Boolean {
    it.chatPlayer("Where can I get better armour and weapons?")
    it.chatNpc("Well, you can make them, buy them or talk to the combat tutors just west of here.")
    while (true) {
        when (
            it.options(
                "How do I make a weapon?",
                "Where can I buy a weapon?",
                "Could I get a staff like yours?",
                "I'd like to know about something else.",
            )
        ) {
            1 -> guideSmithingAdvice(it)
            2 -> {
                it.chatPlayer("Where can I buy a weapon?")
                it.chatNpc(
                    "You can get a weapon free from the combat tutors if they think you need it. " +
                        "Failing that, the nearest shop that would sell you something of that nature is " +
                        "Bob's Brilliant Axes in this very town. If you want a bigger choice I suggest " +
                        "you head to one of the big cities. If you follow the road east over the bridge " +
                        "and then head north you will eventually reach Varrock, where you can buy all " +
                        "manner of things. You can use the world map to help you find your way.",
                )
            }
            3 -> {
                it.chatPlayer("Could I get a staff like yours?")
                it.chatNpc(
                    "There is no other staff like this in all the land. It's a very important staff. It " +
                        "shows who holds the job as the Lumbridge Guide, and that's me.",
                )
            }
            4 -> return guideSomethingElse(it)
            else -> return false
        }
        if (!guideAnythingElse(it)) return false
    }
}

suspend fun guideSmithingAdvice(it: QueueTask) {
    it.chatPlayer("How do I make a weapon?")
    if (it.player.getSkills().getMaxLevel(Skills.SMITHING) >= LumbridgeGuide.EXPERIENCED_LEVEL) {
        it.chatNpc("You already have a reasonable Smithing level, so I think you know that already.")
        return
    }
    it.chatNpc(
        "The Smithing skill allows you to make armour and weapons. Talk to the boy who smelts metal " +
            "in the furnace, I'm sure he can help.",
    )
    it.chatPlayer("Where can I smith?")
    it.chatNpc(
        "You will find a helpful Smithing tutor in the west of Varrock - that's north of here. " +
            "Follow the path across the river and head north.",
    )
    it.messageBox("Look for the Smithing tutor icon in the west of Varrock.")
    it.itemMessageBox("$GUIDE_MINIMAP This icon to the left shows where Mining sites are.", LumbridgeGuide.MINING_ICON)
    it.chatNpc(
        "I suggest you go and mine some ore; find the Mining symbol - with the guide symbol near it " +
            "- in the swamp south of here. The Mining guide there can teach you how to mine ore.",
    )
}

suspend fun guideMoneyAdvice(it: QueueTask): Boolean {
    it.chatPlayer("Where can I make money?")
    it.chatNpc(
        "There are many ways to make money in the game. I would suggest either killing monsters or " +
            "doing a trade skill such as Smithing or Fishing.",
    )
    it.chatNpc(
        "Please don't try to get money by begging off other players. It will make you unpopular. " +
            "Nobody likes a beggar. It is very irritating to have other players asking for your " +
            "hard-earned cash.",
    )
    when (it.options("Where can I smith?", "How do I fish?", "What monsters should I fight?")) {
        1 -> guideSmithingAdvice(it)
        2 -> guideFishingAdvice(it)
        3 -> return guideMonsterAdvice(it)
        else -> return false
    }
    return guideAnythingElse(it)
}

suspend fun guideMoreInformation(it: QueueTask): Boolean {
    it.chatPlayer("Where can I find more information?")
    it.chatNpc(
        "What you'll want is the OSRS Wiki! There's information and guides on almost everything, all " +
            "easily searched and it's even written and maintained by players.",
    )
    return guideAnythingElse(it)
}

suspend fun guideMoreOptions(it: QueueTask): Boolean =
    when (it.options("Tell me more about security.", "Where can I find a bank?", "I don't need any help.", "Previous options...")) {
        1 -> guideSecurity(it)
        2 -> {
            it.chatPlayer("Where can I find a bank?")
            it.chatNpc("You'll find a bank upstairs in Lumbridge Castle - go right to the top.")
            it.itemMessageBox("$GUIDE_MINIMAP This icon to the left shows where banks are.", LumbridgeGuide.BANK_ICON)
            guideAnythingElse(it)
        }
        3 -> {
            it.chatPlayer("No, I can find things myself thank you.")
            false
        }
        4 -> true
        else -> false
    }

suspend fun guideSecurity(it: QueueTask): Boolean {
    it.chatPlayer("I'd like to know more about security.")
    it.chatNpc(
        "First I must warn you to take every precaution to keep your password and PIN " +
            "secure. The most important thing to remember is to never give your password to, or " +
            "share your account with, anyone.",
    )
    it.chatNpc(
        "I can also tell you about password security, avoiding item scamming and in-game " +
            "moderation. I can also tell you about a place called the Stronghold of Security, where " +
            "you can learn more about account security and have a bit of an adventure at the same " +
            "time.",
    )
    while (true) {
        when (
            it.options(
                "I'd like to know about password security.",
                "I'd like to know more about avoiding item scamming.",
                "I'd like to know more about in-game moderation.",
                "I'd like to know about the Stronghold of Security.",
                "I'd like to know about something else.",
            )
        ) {
            1 -> guidePasswordSecurity(it)
            2 -> guideItemScamming(it)
            3 -> guideModeration(it)
            4 -> guideStrongholdOfSecurity(it)
            5 -> return guideSomethingElse(it)
            else -> return false
        }
        if (!guideAnythingElse(it)) return false
    }
}

suspend fun guidePasswordSecurity(it: QueueTask) {
    it.chatPlayer("I'd like to know about password security.")
    it.chatNpc(
        "Well, the first thing to remember with password security, which I can't stress enough, is " +
            "to never tell your password, bank PIN or authenticator details to anyone, not even if " +
            "they claim to be staff. Real staff will NEVER ask for your password. " +
            "Sharing your account is a very bad idea, even if you think that you know and trust the " +
            "person you are sharing with. Players have lost items and even their account this way. " +
            "Sharing accounts is also against the rules.",
    )
    it.chatPlayer("Is there anything else to be aware of?")
    it.chatNpc(
        "Yes, also be careful where you enter your password. Be aware that fake websites exist. " +
            "These are sites that claim to give things such as item/stat upgrades, free items, beta " +
            "testing and moderator applications. We do not offer any of these services.",
    )
    it.chatNpc(
        "Also be aware of trojans and keyloggers. These nasty programs can send everything you type " +
            "into your device back to the computers of malicious people, so you can lose more than " +
            "just your password in this way. To avoid getting these on your " +
            "device, be very wary of what you download, especially when it comes to downloading " +
            "third party software. Also be very wary of email attachments and instant messenger " +
            "file transfers, which can contain such things.",
    )
    it.chatNpc(
        "Finally, remember the game doesn't censor your password or bank PIN when you type them; " +
            "anyone who tells you otherwise is probably trying to steal your character or items.",
    )
}

suspend fun guideItemScamming(it: QueueTask) {
    it.chatPlayer("I'd like to know more about avoiding item scamming.")
    it.chatNpc(
        "There are many nice and helpful players out there; unfortunately, as in real " +
            "life, there are some who aren't so honest. Some people may try to trick you out of your " +
            "items. Try not to fall for this as our policy is to never return lost items to " +
            "players that have been scammed. Doing so just encourages users to claim they lost items " +
            "they never had to gain an unfair advantage. However, people carrying out such scams " +
            "will get banned as it is against the rules.",
    )
    it.chatNpc(
        "When trading, you have a second trade confirmation screen. Always double check that you " +
            "are getting the items you expect on this page as some people may try and change what " +
            "they are trading at the last minute on the first trade screen. Remember when you have " +
            "clicked accept on the second trade screen, the trade is not reversible.",
    )
    it.chatNpc(
        "Try and find out from someone else what an item is before spending a lot of money on it. " +
            "Not all merchants are honest about the rarity or the uses of their wares. For example, " +
            "some people try to pass off spinach rolls as rare when in fact they're as common as " +
            "cabbages!",
    )
    it.chatNpc(
        "Be wary of people offering to improve your items. For example, some people will claim they " +
            "can add a trim to your armour or upgrade your sword to a more powerful one. This is not " +
            "possible and they are trying to steal your hard-earned equipment.",
    )
}

suspend fun guideModeration(it: QueueTask) {
    it.chatPlayer("I'd like to know more about in-game moderation.")
    it.chatNpc(
        "You will, from time to time, see moderator characters in game. Remember: a real staff " +
            "member will never ask for your password or any other personal information. Staff can " +
            "be identified by a crown next to their name. They help keep in-game behaviour in line " +
            "with the rules.",
    )
    it.chatPlayer("How do I become a player moderator?")
    it.chatNpc(
        "The only way to become a player moderator is to know and play by the rules. Report those " +
            "who break the rules, help players who need it and one day you might be asked to become " +
            "a moderator.",
    )
}

suspend fun guideStrongholdOfSecurity(it: QueueTask) {
    it.chatPlayer("I'd like to know about the Stronghold of Security.")
    it.chatNpc(
        "An exciting new discovery has been made in the Barbarian Village. Soon after they started " +
            "mining in the middle of the village, one of the miners got caught in a cave.",
    )
    it.chatPlayer("Sounds painful, did he fall on his head?")
    it.chatNpc("No, but it turned out that he had discovered a place unlike any other.")
    it.chatPlayer("How so?")
    it.chatNpc(
        "Well an explorer went to look down there, it's full of new and exciting creatures and " +
            "other surprises on top of that. It turns out this place can also help you to secure " +
            "your account more effectively.",
    )
    it.chatPlayer("Wow, that sounds good. Where can I find the explorer to learn more?")
    it.chatNpc(
        "Sadly the explorer went missing and has not been found. However, here is some information " +
            "to get you started on securing your account. You can find the Barbarian Village north " +
            "of Falador and west of Varrock.",
    )
    val player = it.player
    if (!player.inventory.contains(LumbridgeGuide.SECURITY_BOOK) && !player.bank.contains(LumbridgeGuide.SECURITY_BOOK) && !player.inventory.isFull) {
        player.inventory.add(LumbridgeGuide.SECURITY_BOOK)
        it.itemMessageBox("The guide hands you a book.", LumbridgeGuide.SECURITY_BOOK)
    }
}
