package gg.rsmod.plugins.content.activity.duel_arena

import gg.rsmod.game.model.attr.ANTIFIRE_POTION_CHARGES_ATTR
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.DISRUPTION_SHIELD_ATTR
import gg.rsmod.game.model.attr.DRAGONFIRE_IMMUNITY_ATTR
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER
import gg.rsmod.game.model.timer.ANTIFIRE_TIMER
import gg.rsmod.game.model.timer.SUPER_ANTIFIRE_TIMER
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.restorePrayer
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.items.potion.BrewPotions
import gg.rsmod.plugins.content.items.potion.DivinePotions
import gg.rsmod.plugins.content.items.potion.StaminaPotions
import gg.rsmod.plugins.content.mechanics.combatresponse.Vengeance
import gg.rsmod.plugins.content.mechanics.poison.Poison
import gg.rsmod.plugins.content.mechanics.poison.Venom
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.Prayers

/**
 * DUELARENA-CONTROLE/01: both duelists start equal and leave as they came. Kronos and Near-Reality `Duel.java` restore both fighters at
 * the start and at the end (stats, hitpoints, prayer, run, special 100%, poison, Vengeance off); OSRS Wiki "Duel Arena": boosts and
 * antifire are reset at the start, wounds, poison and stat drains are gone afterwards. Without it a potion, prayer or Vengeance
 * from the lobby stayed on in a duel that forbids them.
 */
object DuelRestore {
    private val SPECIAL_BEFORE = AttributeKey<Int>()

    fun atStart(player: Player) {
        stopFighting(player)
        player.attr[SPECIAL_BEFORE] = AttackTab.getEnergy(player)
        if (Vengeance.isActive(player)) player.message("Your Vengeance has been cleared!")
        restore(player)
        AttackTab.setEnergy(player, 100)
    }

    /** The special energy goes back to what it was before the duel: a friendly duel is no free special refill (owner: no special from the pool). */
    fun atEnd(player: Player) {
        val special = player.attr[SPECIAL_BEFORE] ?: return
        player.attr.remove(SPECIAL_BEFORE)
        stopFighting(player)
        AttackTab.setEnergy(player, special.coerceIn(0, 100))
        if (!player.isDead()) restore(player)
    }

    /** Fist of Guthix: "all stats are restored" when the roles swap. The special energy from before the match stays remembered. */
    fun betweenRounds(player: Player) {
        stopFighting(player)
        AttackTab.setEnergy(player, 100)
        if (!player.isDead()) restore(player)
    }

    /**
     * Played on 22-12: after a forfeit the loser went on hitting the winner in the lobby, which is no arena - real damage and a skull.
     * The fight and every hit still in the air end with the duel.
     */
    internal fun stopFighting(player: Player) {
        Combat.reset(player)
        player.clearHits()
        player.timers.remove(ACTIVE_COMBAT_TIMER)
    }

    private fun restore(player: Player) {
        Prayers.deactivateAll(player)
        AncientCurses.deactivateAllCurses(player)
        clearEffects(player)
        player.skills.restoreAll()
        player.setCurrentLifepoints(player.getMaximumLifepoints())
        player.restorePrayer(9999)
        player.runEnergy = 100.0
        Poison.cure(player)
        Venom.cure(player, immunityTicks = 0, announce = false)
    }

    /** Everything a potion or spell leaves running on a player. Skull, Tele Block and item cooldowns are not touched. */
    internal fun clearEffects(player: Player) {
        Vengeance.clear(player)
        player.attr.remove(DISRUPTION_SHIELD_ATTR)
        (DivinePotions.TIMERS.values + TIMERS).forEach { player.timers.remove(it) }
        ATTRS.forEach { player.attr.remove(it) }
    }

    private val TIMERS =
        listOf(
            ANTIFIRE_TIMER, SUPER_ANTIFIRE_TIMER, StaminaPotions.STAMINA_TIMER,
            BrewPotions.MENAPHITE_TIMER, BrewPotions.PRAYER_REGEN_TIMER, BrewPotions.GOADING_TIMER,
        )

    private val ATTRS =
        listOf<AttributeKey<*>>(
            ANTIFIRE_POTION_CHARGES_ATTR, DRAGONFIRE_IMMUNITY_ATTR,
            BrewPotions.MENAPHITE_LEFT, BrewPotions.PRAYER_REGEN_LEFT, BrewPotions.GOADING_LEFT,
        )
}
