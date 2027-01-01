package gg.rsmod.plugins.content.items.potion

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.FOOD_DELAY
import gg.rsmod.game.model.timer.POTION_DELAY
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.getInteractingItemSlot
import gg.rsmod.plugins.api.ext.hasEquipped
import gg.rsmod.plugins.api.ext.heal
import gg.rsmod.plugins.api.ext.playSound

/**
 * @author Tom <rspsmods@gmail.com>
 */
object Potions {
    private const val TICK_DELAY = 3

    internal fun canDrink(player: Player): Boolean = !player.timers.has(POTION_DELAY)

    /** True when a rule here, or the potion itself, refuses this drink (it says so); the potion delay is checked apart. */
    internal fun refuses(player: Player, potion: Potion): Boolean =
        gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(
            player, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.DRINK,
        ) ||
            (potion.heals && gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(
                player, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.EAT,
            )) ||
            (potion.heals && gg.rsmod.plugins.content.activity.toa.ToaConsumables.refusesHealingDrink(player)) ||
            !potion.potionType.canDrink(player)

    /** What one dose does; also used by the Chugging barrel ([ChuggingBarrel]). The mix heal is the caller's. */
    internal fun effect(player: Player, potion: Potion) {
        // Owner live report 2026-09-17c ("super combat if u drink it doesnt give stats"): the path reads correct, so the levels around
        // the effect are traced - the next live sip shows whether the boost is applied and something undoes it, or it never applies.
        val combat = intArrayOf(0, 1, 2, 4, 6)
        val before = combat.map { player.skills.getCurrentLevel(it) }
        val levels = gg.rsmod.plugins.content.mechanics.hud.BoostPotions.levels(player)
        try {
            potion.potionType.apply(player)
            SkillPotions.shareMix(player, potion.potionType)
            gg.rsmod.plugins.content.mechanics.hud.BoostPotions.drank(player, potion.item, levels)
        } finally {
            // Audit C-01: the dose is already consumed, so the delays must hold even when an effect throws;
            // otherwise a failing effect allowed several drinks in the same tick.
            player.timers[POTION_DELAY] = TICK_DELAY
            player.timers[FOOD_DELAY] = TICK_DELAY
        }
        gg.rsmod.game.model.AvTrace.log {
            "potion drink item=${potion.item} type=${potion.potionType} att/def/str/rng/mag before=$before after=${combat.map { player.skills.getCurrentLevel(it) }}"
        }
    }

    fun drink(
        player: Player,
        potion: Potion,
    ) {
        drinkAt(player, potion, player.getInteractingItemSlot())
    }

    /** Same potion path for non-inventory controls such as the HP orb's Cure option. */
    fun drinkAt(
        player: Player,
        potion: Potion,
        slot: Int,
    ) {
        // A stale click must not remove the same id from another slot (ItemContainer.remove scans forward).
        if (player.inventory[slot]?.id != potion.item) return
        if (!canDrink(player) || refuses(player, potion)) return
        if (player.inventory.remove(item = potion.item, beginSlot = slot).hasSucceeded()) {
            // PROJECT48 S16 Potion Master: a saved dose stays in the vial.
            if (gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilConsumables.keepsPotionDose(player)) {
                player.inventory.add(item = potion.item, beginSlot = slot)
            } else if (potion.replacement == Items.VIAL &&
                gg.rsmod.plugins.content.inter.gameframe.AllSettings.smashVials(player)
            ) {
                // OSRS All Settings 380 "Automatically smash empty vials": the empty vial is destroyed.
                player.filterableMessage("You quickly smash the empty vial using the trick a Barbarian taught you.")
            } else if (potion.replacement != -1) {
                player.inventory.add(item = potion.replacement, beginSlot = slot)
            }
            val anim =
                if (player.hasEquipped(
                        EquipmentType.WEAPON,
                        Items.SLED,
                    )
                ) {
                    Anims.EAT_FOOD_ON_SLED
                } else {
                    Anims.EAT_FOOD
                }
            player.animate(anim)
            player.playSound(Sfx.LIQUID)
            effect(player, potion)
            // 667 barbarian mixes: the base potion's effect, then the mix heal and the OSRS mix message (BarbarianMixes).
            if (potion.mixHeal > 0) {
                player.heal(potion.mixHeal)
                player.filterableMessage(BarbarianMixes.MESSAGE)
                return
            }
            val potionName =
                player.world.definitions
                    .get(ItemDef::class.java, potion.item)
                    .name
            // OSRS-imported potions are named without a space before the dose ("Super combat potion(4)").
            var message = "You drink some of your ${potionName.replace(Regex(" ?\\(([1234])\\)$"), "").lowercase()}."
            if (potion.potionType.message.isNotEmpty()) {
                message = potion.potionType.message
                player.filterableMessage(message)
                return
            }
            player.filterableMessage(message)
            if (potion.replacement == Items.VIAL || potion.replacement == Items.BEER_GLASS) {
                player.filterableMessage("You have finished your potion.")
            } else {
                val num = potionName.substringAfter("(").substringBefore(")").toInt() - 1
                // OSRS: "You have 1 dose of potion left." / "You have 2 doses of potion left." (it said "1 doses").
                val dosesLeftMessage = if (num == 1) "You have 1 dose of potion left." else "You have $num doses of potion left."
                player.filterableMessage(dosesLeftMessage)
            }
        }
    }
}
