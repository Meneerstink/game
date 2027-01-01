package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ChatMessageType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.message

/**
 * Pouches and scrolls made at an obelisk (interfaces 672 and 666).
 *
 * Audit 25-12: the amount was worked out before the "Infuse X" prompt and never again, and the materials were taken without a check, so
 * what the player dropped or banked in the meantime still became pouches. The level was not checked at all.
 */
object SummoningInfusing {
    /** 2009scape SummoningCreator: Sounds.CRAFT_POUCH_4164, for pouches and scrolls. */
    const val INFUSE_SOUND = 4164

    /** Makes up to [amount] pouches from what the player holds now; returns how many. */
    fun infuse(player: Player, amount: Int, data: SummoningPouchData): Int {
        if (!hasLevel(player, data.level)) return 0
        val made = minOf(amount, max(player, data))
        if (made < 1) return 0
        if (player.interfaces.isVisible(672)) player.closeInterface(672)

        player.inventory.remove(data.charm, made)
        player.inventory.remove(Items.SPIRIT_SHARDS, made * data.shards)
        player.inventory.remove(Items.POUCH, made)
        data.tertiaries.forEach { player.inventory.remove(it, made) }

        val name = data.name.lowercase().replace("_", " ")
        repeat(made) { player.message("You infuse a $name pouch.", ChatMessageType.FILTERED) }
        player.addXp(Skills.SUMMONING, made * data.creationExperience)
        player.inventory.add(data.pouch, made)
        player.animate(Anims.SUMMONING_INFUSE)
        FamiliarAudio.play(player, INFUSE_SOUND)
        return made
    }

    /** Turns up to [amount] pouches into ten scrolls each; returns how many pouches were used. */
    fun infuse(player: Player, amount: Int, data: SummoningScrollData): Int {
        if (!hasLevel(player, data.level)) return 0
        val wanted = minOf(amount, max(player, data))
        if (wanted < 1) return 0
        if (player.interfaces.isVisible(666)) player.closeInterface(666)

        var used = 0
        for (pouch in data.pouches) {
            if (used < wanted) used += player.inventory.remove(pouch, wanted - used).completed
        }
        if (used < 1) return 0
        player.addXp(Skills.SUMMONING, used * data.creationExperience)
        player.inventory.add(data.scroll, used * 10)
        player.animate(Anims.SUMMONING_INFUSE)
        FamiliarAudio.play(player, INFUSE_SOUND)
        return used
    }

    /** How many pouches the materials in the backpack are good for. */
    fun max(player: Player, data: SummoningPouchData): Int =
        if (!data.craftable) 0 else minOf(
            player.inventory.getItemCount(data.charm),
            data.tertiaries.minOfOrNull { player.inventory.getItemCount(it) } ?: Int.MAX_VALUE,
            minOf(player.inventory.getItemCount(Items.SPIRIT_SHARDS) / data.shards, player.inventory.getItemCount(Items.POUCH)),
        )

    fun max(player: Player, data: SummoningScrollData): Int = data.pouches.sumOf { player.inventory.getItemCount(it) }

    private fun hasLevel(player: Player, level: Int): Boolean {
        if (player.skills.getMaxLevel(Skills.SUMMONING) >= level) return true
        player.message("You need a Summoning level of $level to make this.") // CUSTOM wording
        return false
    }
}
