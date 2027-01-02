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

    data class Reward(val title: String, val text: String = TODO, val icon: Int = Ui.ICON_EMPTY, val picture: Int = Ui.PICTURE_EMPTY) {
        /** With the pictures of reward [i] in the cache ([Ui.FIRST_ART]). */
        fun withArt(i: Int) = copy(icon = Ui.FIRST_ART + 2 * i, picture = Ui.FIRST_ART + 2 * i + 1)
    }

    /** BARROWS-PETS-2512; for 78 Legendary since 2026-12-26 (TIERS-2612). */
    private val BARROWS_PETS =
        Reward(
            "Legendary: Barrows pets",
            "The six Barrows brothers follow you and fight at your side. Each has his own set effect. " +
                "Get them from Perdu at the Grand Exchange.",
        )

    /** What the owner fixed for the two tiers on 2026-12-26; the rest (kill effect) follows later. */
    val REWARDS: List<Reward> =
        listOf(
            Reward("Member: two pets", "Pet goblin and Pet sheep follow you wherever you go. Get them from Perdu at the Grand Exchange."),
            Reward(
                "Member: burden trinkets",
                "All five burden trinkets. Bind one to a pet and it carries ${gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets.Tier.values().map { it.slots }.let { "${it.dropLast(1).joinToString(", ")} or ${it.last()}" }} items for you. Binding one takes level ${gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets.Tier.values().map { it.summoningLevel }.let { "${it.dropLast(1).joinToString(", ")} or ${it.last()}" }} Summoning. Get them from Perdu at the Grand Exchange.",
            ),
            Reward(
                "Member: crown and bank",
                "A white crown before your name in every chat, 800 bank spaces instead of 516, and sixteen skin colours that only members can wear. Choose yours with the character customization on the Account Management tab.",
            ),
            BARROWS_PETS,
            Reward("Legendary: 900 tokens", "Every month 900 tokens for the 78 Store, and an ice blue crown before your name in every chat. A 78 Legendary Member also gets everything a 78 Member gets."),
        ).mapIndexed { i, reward -> reward.withArt(i) }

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
    fun upgrade(player: Player) = AccountManagement.link(player, "78 Legacy Store", AccountManagement.STORE)
}
