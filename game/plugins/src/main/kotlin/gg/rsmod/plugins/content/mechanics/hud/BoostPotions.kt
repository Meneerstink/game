package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.plugins.api.Skills

/**
 * BOOST-SUPERCOMBAT-ICOON + BOOST-INFO-POTIONS (owner 1-1: "ik heb super combat gedronken zie t icoontje niet van boost information ... check alle
 * potions"): RuneLite's Boosts Information only has the skills. Which potion raised which skill goes to the client as `bpot|<item>:<skill mask>;...`;
 * it draws the potion while one of those skills is still boosted.
 */
object BoostPotions {
    /** Not boosts for the plugin (RspsHudBoosts on the client): hitpoints, prayer and summoning points, Dungeoneering. */
    private val OTHER = setOf(Skills.CONSTITUTION, Skills.PRAYER, Skills.SUMMONING, Skills.DUNGEONEERING)
    private const val SKILLS = 25
    private val SHOWN = (0 until SKILLS).filter { it !in OTHER }

    /** Per skill the potion that raised it last, 0 = none. */
    private val SOURCE = AttributeKey<IntArray>()
    private val SENT = AttributeKey<String>()

    fun levels(player: Player): IntArray = IntArray(SKILLS) { player.skills.getCurrentLevel(it) }

    private fun boosted(player: Player, skill: Int) = player.skills.getCurrentLevel(skill) > player.skills.getMaxLevel(skill)

    /** [item] was drunk; [before] = the levels just before it. */
    fun drank(
        player: Player,
        item: Int,
        before: IntArray,
    ) {
        val raised = SHOWN.filter { player.skills.getCurrentLevel(it) > before[it] && boosted(player, it) }
        if (raised.isEmpty()) return
        val source = player.attr[SOURCE] ?: IntArray(SKILLS).also { player.attr[SOURCE] = it }
        raised.forEach { source[it] = item }
    }

    fun payload(player: Player): String {
        val source = player.attr[SOURCE] ?: return "bpot|"
        val masks = LinkedHashMap<Int, Int>()
        for (skill in SHOWN) {
            if (source[skill] == 0) continue
            if (boosted(player, skill)) masks.merge(source[skill], 1 shl skill, Int::or) else source[skill] = 0
        }
        return "bpot|" + masks.entries.joinToString(";") { "${it.key}:${it.value}" }
    }

    fun sync(player: Player) {
        val now = payload(player)
        if (now == (player.attr[SENT] ?: "bpot|")) return
        player.attr[SENT] = now
        ClientHud.send(player, now)
    }

    /** A login: the client starts empty. */
    fun reset(player: Player) {
        player.attr.remove(SENT)
    }
}
