package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.ShortQuest

private val GOBLIN_VILLAGE = Tile(2957, 3512, 0)
private const val BENTNOZE = Npcs.GENERAL_BENTNOZE_4493
private const val WARTFACE = Npcs.GENERAL_WARTFACE_4494

/**
 * QUESTS-VOLLEDIG/04. Ports the 2009scape GoblinDiplomacy journal and GDiplomacyCutscene hand-ins.
 * Donor stages 10/20/30/100 map to the 667 progress varbit's 1/2/3/6.
 */
object GoblinDiplomacy : ShortQuest(
    name = "Goblin Diplomacy",
    startPoint = "Speak to General Bentnoze or General Wartface in Goblin Village.",
    rewards = "5 Quest Points, 200 Crafting XP, a gold bar.",
    pointReward = 5,
    questId = Varbits.GOBLIN_DIPLOMACY_PROGRESS,
    slot = 6,
    completedValue = 6,
    usesVarbits = true,
    startNpc = BENTNOZE,
    startNpcName = "General Bentnoze",
    startPlace = "Goblin Village",
    startLocation = GOBLIN_VILLAGE,
) {
    override val reward = QuestReward(
        icon = Items.GOBLIN_MAIL,
        xp = listOf(Skills.CRAFTING to 200.0),
        items = listOf(Items.GOLD_BAR to 1),
        lines = listOf("200 Crafting XP", "A gold bar"),
    )

    private val searchedCrates = AttributeKey<Int>(persistenceKey = "goblin_diplomacy_crates")
    private val mailByStage = listOf(Items.ORANGE_GOBLIN_MAIL, Items.BLUE_GOBLIN_MAIL, Items.GOBLIN_MAIL)

    override fun matchesNpc(expected: Int, actual: Int): Boolean =
        expected == BENTNOZE && (actual == BENTNOZE || actual == WARTFACE)

    fun migrate(player: Player) {
        val oldStage = player.attr[stepKey] ?: return
        if (stage(player) == 0 && oldStage > 0) {
            // The old first two steps preceded the combined orange/blue hand-in.
            setStage(player, if (oldStage >= 3) 3 else 1)
        }
        player.attr.remove(stepKey)
    }

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc("The goblin race is on the brink of civil war!", npc = BENTNOZE)
        chatNpc("He wants orange armour. I want another colour.", npc = WARTFACE)
        if (options("I'll help you settle this.", "Not right now.", title = "Start Goblin Diplomacy?") != 1) return false
        chatNpc("Find some goblin mail in the village crates.", npc = BENTNOZE)
        chatNpc("Aggie in Draynor Village dyes things for a living.", npc = WARTFACE)
        return true
    }

    override val steps = listOf(
        mailStep(1, "Dye goblin mail orange and show the generals.", "The generals refused the orange goblin mail.") {
            chatNpc("Orange? That is NOT the colour I wanted!", npc = BENTNOZE)
            chatNpc("Orange and green look terrible together.", npc = WARTFACE)
            chatNpc("Bring us blue armour next.", npc = BENTNOZE)
        },
        mailStep(2, "Dye goblin mail blue and show the generals.", "The generals refused the blue goblin mail.") {
            chatNpc("Blue is no better. Bah!", npc = WARTFACE)
            chatPlayer("Then what about the plain goblin mail?")
            chatNpc("Bring us brown armour next.", npc = BENTNOZE)
        },
        mailStep(3, "Show the generals an undyed brown goblin mail.", "Both generals agreed to wear the plain brown mail.") {
            chatNpc("Brown, the colour we always wore. I like it!", npc = BENTNOZE)
            chatNpc("Brown armour it is, then.", npc = WARTFACE)
            chatNpc("The war is over. You have the goblins' thanks.", "Take this gold bar, human.", npc = BENTNOZE)
        },
    )

    private fun mailStep(
        stage: Int,
        journal: String,
        done: String,
        verdict: suspend QueueTask.() -> Unit,
    ) = QuestStep(
        npc = BENTNOZE,
        journal = listOf(journal, "Search village crates for goblin mail.", "Aggie in Draynor Village can make dyes."),
        done = listOf(done),
        place = "Goblin Village",
        location = GOBLIN_VILLAGE,
        talk = {
            val item = mailByStage[stage - 1]
            if (!player.inventory.contains(item)) {
                chatNpc(journal, wrap = true)
                false
            } else {
                verdict()
                takeMail(player, stage)
            }
        },
    )

    internal fun takeMail(player: Player, expectedStage: Int): Boolean {
        if (stage(player) != expectedStage) return false
        val item = mailByStage.getOrNull(expectedStage - 1) ?: return false
        return player.inventory.remove(item, 1).hasSucceeded()
    }

    fun searchCrate(player: Player, crate: Int) {
        val bit = 1 shl crate
        val previous = player.attr[searchedCrates] ?: 0
        if (previous and bit != 0) {
            player.message("You search the crate but find nothing.")
        } else if (player.inventory.add(Items.GOBLIN_MAIL, 1).hasSucceeded()) {
            player.attr[searchedCrates] = previous or bit
            player.message("You find some goblin armour.")
        } else {
            player.message("You need a free inventory slot.")
        }
    }

    fun mixOrangeDye(player: Player) = mix(player, Items.RED_DYE, Items.YELLOW_DYE, Items.ORANGE_DYE)

    fun dyeOrangeMail(player: Player) = mix(player, Items.GOBLIN_MAIL, Items.ORANGE_DYE, Items.ORANGE_GOBLIN_MAIL)

    fun dyeBlueMail(player: Player) = mix(player, Items.GOBLIN_MAIL, Items.BLUE_DYE, Items.BLUE_GOBLIN_MAIL)

    private fun mix(player: Player, first: Int, second: Int, result: Int) {
        val inventory = player.inventory
        if (!inventory.contains(first) || !inventory.contains(second)) return
        inventory.remove(first, 1)
        inventory.remove(second, 1)
        inventory.add(result, 1)
    }
}
