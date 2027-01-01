package gg.rsmod.plugins.content.items

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.social.FriendsChat
import gg.rsmod.plugins.api.ChatMessageType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.util.Misc

/**
 * HANDIG-0101 (owner 2027-01-01: "eerst werkend maken"): the 667 Dice bag. "Choose-dice" turns the bag into the chosen die, which rolls for its
 * holder alone or for his Friends Chat channel; "Put-away" turns it back into the bag. Texts, animation and graphics: Darkan and Novite 667
 * `Dicing`. Theirs rolls the two six-sided dice as one number from 1 to 12; two real dice give 2 to 12. The die stays in the backpack while it
 * rolls, so nothing can be lost in between.
 */
object DiceBag {
    const val ROLL_ANIMATION = 11900
    const val ROLL_TICKS = 2
    private val ROLLING_UNTIL = AttributeKey<Int>()

    enum class Die(val item: Int, val graphic: Int, val dice: Int, val sides: Int, val named: String, val onText: String) {
        FOUR(15100, 2069, 1, 4, "Die (4 sides)", "a four-sided die"),
        SIX(15086, 2072, 1, 6, "Die (6 sides)", "a six-sided die"),
        EIGHT(15090, 2071, 1, 8, "Die (8 sides)", "an eight-sided die"),
        TEN(15092, 2070, 1, 10, "Die (10 sides)", "a ten-sided die"),
        TWELVE(15094, 2073, 1, 12, "Die (12 sides)", "a twelve-sided die"),
        TWENTY(15096, 2068, 1, 20, "Die (20 sides)", "a twenty-sided die"),
        TWO_SIX(15088, 2074, 2, 6, "Dice (2, 6 sides)", "two six-sided dice"),
        HUNDRED(15098, 2075, 1, 100, "Dice (up to 100)", "the percentile dice"),
        ;

        fun roll(world: World): Int = (1..dice).sumOf { world.random(1..sides) }
    }

    val DICE: List<Die> = Die.values().toList()

    fun of(item: Int): Die? = DICE.firstOrNull { it.item == item }

    /** Swaps the bag or die [from] in [slot] for [to]. */
    fun swap(
        player: Player,
        slot: Int,
        from: Int,
        to: Int,
    ): Boolean {
        if (player.inventory[slot]?.id != from || (from != Items.DICE_BAG && of(from) == null)) return false
        player.inventory[slot] = Item(to)
        return true
    }

    /** True when a new roll may start; it blocks the next one until this one has landed. */
    fun start(player: Player): Boolean {
        val now = player.world.currentCycle
        if (now < (player.attr[ROLLING_UNTIL] ?: 0)) return false
        player.attr[ROLLING_UNTIL] = now + ROLL_TICKS
        return true
    }

    fun privateText(
        die: Die,
        rolled: Int,
    ) = "You rolled <col=db3535>$rolled</col> on ${die.onText}."

    fun friendsText(
        name: String,
        die: Die,
        rolled: Int,
    ) = "Friends Chat channel-mate <col=db3535>$name</col> rolled <col=db3535>$rolled</col> on ${die.onText}."

    fun inChannel(player: Player): Boolean = player.world.friendsChat.channelOf(player) != null

    /** Tells everybody in the roller's channel, himself included, what came up. */
    fun tellFriends(
        player: Player,
        die: Die,
        rolled: Int,
    ) {
        val channel = player.world.friendsChat.channelOf(player) ?: return
        val text = friendsText(Misc.formatForDisplay(player.username), die, rolled)
        player.world.friendsChat.eachMember(channel.members(), "dice roll") { it.message(text, ChatMessageType.FRIENDS_CHAT_NOTIFICATION) }
    }
}
