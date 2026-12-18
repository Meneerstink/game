package gg.rsmod.plugins.content.magic.lunar

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.content.magic.SpellbookData

/**
 * LUNAR-SPAM-1812 (owner 18-12: 'veel lunar spells kunnen nu gespamd worden voor misbruik'): one shared Lunar cast delay, like the
 * OSRS donor Near-Reality (Zenyte) DefaultSpell.java:33-46 - a click while 'spellDelay' runs does nothing, a successful cast sets
 * player.setLunarDelay(getDelay()). The milliseconds are each spell's getDelay() in zenyte/.../magic/spells/lunar/<Spell>.java,
 * rounded to the nearest game tick (600 ms). Spin Flax / Tan Leather / Recharge Dragonstone keep their own timer in
 * [LunarProcessingSpells], Geomancy in [Geomancy], Vengeance its 30-second cooldown.
 */
object LunarCastDelay {
    val TIMER = TimerKey("spell_lunar_cast_delay")

    val DELAY_MS: Map<String, Int> = mapOf(
        SpellbookData.BAKE_PIE to 4000,
        SpellbookData.BOOST_POTION_SHARE to 3000,
        SpellbookData.CURE_GROUP to 3500,
        SpellbookData.CURE_ME to 600,
        SpellbookData.CURE_OTHER to 3000,
        SpellbookData.CURE_PLANT to 6000,
        SpellbookData.DREAM to 3000,
        SpellbookData.ENERGY_TRANSFER to 3000,
        SpellbookData.FERTILE_SOIL to 5000,
        SpellbookData.HEAL_GROUP to 4500,
        SpellbookData.HEAL_OTHER to 3000,
        SpellbookData.HUMIDIFY to 4500,
        SpellbookData.HUNTER_KIT to 4000,
        SpellbookData.MAGIC_IMBUE to 2000,
        SpellbookData.MONSTER_EXAMINE to 5000,
        SpellbookData.MONSTER_INSPECT to 5000,
        SpellbookData.NPC_CONTACT to 6000,
        SpellbookData.PLANK_MAKE to 1800,
        SpellbookData.SPELLBOOK_SWAP to 6000,
        SpellbookData.STAT_RESTORE_POT_SHARE to 3000,
        SpellbookData.STAT_SPY to 3000,
        SpellbookData.STRING_JEWELLERY to 4000,
        SpellbookData.SUPERGLASS_MAKE to 3000,
        SpellbookData.MAKE_LEATHER to 1000,
        SpellbookData.VENGEANCE_OTHER to 4000,
    ).mapKeys { it.key.spellName }

    /** Game ticks for [spellName]; 0 = no shared delay. */
    fun ticks(spellName: String): Int = DELAY_MS[spellName]?.let { (it + 300) / 600 } ?: 0

    fun busy(player: Player): Boolean = player.timers.has(TIMER)

    fun start(player: Player, spellName: String) {
        val t = ticks(spellName)
        if (t > 0) player.timers[TIMER] = t
    }
}
