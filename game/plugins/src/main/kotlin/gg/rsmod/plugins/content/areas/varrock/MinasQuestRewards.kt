package gg.rsmod.plugins.content.areas.varrock

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.getVarp
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.quests.QuestStatus

/** Quest reports from the OSRS Historian Minas transcript and Kudos table, limited to playable quests. */
object MinasQuestRewards {
    private val reported = AttributeKey<Int>(persistenceKey = "museum_minas_quest_reports")

    // The bit numbers are part of the player save format.
    enum class Report(val bit: Int, val questName: String, val story: String, val display: Int, val lamp: Int? = null) {
        SHIELD_OF_ARRAV(0, "Shield of Arrav", "A friend helped me recover both halves of the Shield of Arrav.", 24, Items.ANTIQUE_LAMP_11186),
        RUNE_MYSTERIES(1, "Rune Mysteries", "I helped the wizards rediscover the Rune Essence Mine.", 21),
        MERLINS_CRYSTAL(2, "Merlin's Crystal", "I used Excalibur to free Merlin from his crystal.", 9, Items.ANTIQUE_LAMP_11187),
        THE_GRAND_TREE(3, "The Grand Tree", "I stopped Glough from poisoning the gnomes' Grand Tree.", 10),
        PRIEST_IN_PERIL(4, "Priest in Peril", "I learnt how Saradomin blessed the River Salve to protect Misthalin.", 23),
        IN_AID_OF_THE_MYREQUE(5, "In Aid of the Myreque", "The seven priests were warriors who drove back the creatures of Morytania.", 23),
        A_TAIL_OF_TWO_CATS(6, "A Tail of Two Cats", "I found out that Bob the Cat used to be Robert the Strong.", 20),
        TEMPLE_OF_IKOV(7, "Temple of Ikov", "I saw the Staff of Armadyl in the Temple of Ikov. I can describe it.", 28),
        HAZEEL_CULT(8, "Hazeel Cult", "I discovered how the Carnillean family came to build Ardougne.", 7),
    }

    enum class Claim { UNAVAILABLE, INVENTORY_FULL, AWARDED }

    fun available(player: Player, report: Report): Boolean =
        (player.attr[reported] ?: 0) and (1 shl report.bit) == 0 &&
            QuestStatus.isCompleted(player, report.questName)

    /** Recheck after dialogue. The item, persisted report and kudos change in the same game tick. */
    fun claim(player: Player, report: Report): Claim {
        if (!available(player, report)) return Claim.UNAVAILABLE
        val lamp = report.lamp
        if (lamp != null && !player.inventory.add(lamp).hasSucceeded()) return Claim.INVENTORY_FULL
        player.attr[reported] = (player.attr[reported] ?: 0) or (1 shl report.bit)
        player.setVarp(VarrockMuseum.KUDOS_VARP, player.getVarp(VarrockMuseum.KUDOS_VARP) + 5)
        player.playSound(Sfx.VM_GAIN_KUDOS)
        return Claim.AWARDED
    }
}
