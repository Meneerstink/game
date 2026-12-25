package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.MemberBenefitsInterfaceTool as Ui
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentSprite
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setInterfaceEvents

/**
 * MEMBER-BENEFITS-2312 (owner 23-12): '78 Member Benefits', the OSRS 'Membership Benefits' window (OSRS interface 275, see
 * [Ui]), opened with 'View Benefits' on the Account Management tab.
 *
 * The owner fills in [REWARDS] himself: title, text and optionally an icon (42x33) and picture (210x160) sprite. A reward without a
 * picture shows the empty frame with 'Picture of the reward'.
 */
object MemberBenefits {
    private const val TODO = "The text about this reward goes here: what a 78 Member gets and how it works in the game."

    data class Reward(val title: String, val text: String = TODO, val icon: Int = Ui.ICON_EMPTY, val picture: Int = Ui.PICTURE_EMPTY)

    /** BARROWS-PETS-2512 (owner 2026-12-25: "78 members donator"): the first reward he named. */
    private val BARROWS_PETS =
        Reward(
            "Barrows pets",
            "Lil' Ahrim, Dharok, Guthan, Karil, Torag and Verac follow you and fight monsters at your side. Each has his own set effect. " +
                "Get them from Perdu at the Grand Exchange.",
        )

    val REWARDS: List<Reward> = listOf(BARROWS_PETS) + (2..Ui.REWARDS).map { Reward("Reward $it") }

    private const val EVENTS_OP1 = 0x2

    fun inCache(player: Player): Boolean =
        runCatching { player.world.filestore.index(3).archive(Ui.INTERFACE_ID)?.fileIds()?.size ?: 0 }.getOrDefault(0) >= Ui.COMPONENT_COUNT

    fun open(player: Player) {
        if (!inCache(player)) return AccountManagement.comingSoon(player, "78 Member Benefits")
        player.openInterface(Ui.INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)
        REWARDS.forEachIndexed { i, reward ->
            player.setComponentText(Ui.INTERFACE_ID, Ui.rowTitle(i), reward.title)
            player.setComponentSprite(Ui.INTERFACE_ID, Ui.rowIcon(i), reward.icon)
        }
        (REWARDS.indices.map(Ui::row) + listOf(Ui.CLOSE, Ui.DETAIL_CLOSE, Ui.UPGRADE)).forEach {
            player.setInterfaceEvents(Ui.INTERFACE_ID, it, -1..-1, EVENTS_OP1)
        }
    }

    /** OSRS script 2563: the clicked row fills the list area with its own page. */
    fun view(
        player: Player,
        row: Int,
    ) {
        val reward = REWARDS.getOrNull(row) ?: return
        player.setComponentText(Ui.INTERFACE_ID, Ui.DETAIL_TITLE, reward.title)
        player.setComponentText(Ui.INTERFACE_ID, Ui.DETAIL_TEXT, reward.text)
        player.setComponentSprite(Ui.INTERFACE_ID, Ui.DETAIL_ICON, reward.icon)
        player.setComponentSprite(Ui.INTERFACE_ID, Ui.DETAIL_PICTURE, reward.picture)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.DETAIL_PICTURE_TEXT, reward.picture != Ui.PICTURE_EMPTY)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.LIST, true)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.DETAIL, false)
    }

    /** The '-' of an opened row: back to the list. */
    fun back(player: Player) {
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.DETAIL, true)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.LIST, false)
    }

    fun close(player: Player) = player.closeInterface(Ui.INTERFACE_ID)

    /** What this button does and what 78 Member costs is the owner's choice (open on 23-12). */
    fun upgrade(player: Player) = AccountManagement.comingSoon(player, "78 Member")
}
