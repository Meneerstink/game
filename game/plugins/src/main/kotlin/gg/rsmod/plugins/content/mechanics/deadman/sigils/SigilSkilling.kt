package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.game.model.entity.zoneTile
import gg.rsmod.plugins.api.ext.getEquipment
import gg.rsmod.game.model.container.ItemTransaction
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.filterableMessage

object SigilSkilling {
    /** Each resource can expected one extra. Enhanced Harvest takes precedence over Forager. */
    fun multiplier(player: Player): Int =
        when {
            Sigils.effective(player, Sigil.ENHANCED_HARVEST) -> if (player.world.randomDouble() < SigilBalance.ENHANCED_HARVEST_CHANCE) 2 else 1
            Sigils.effective(player, Sigil.THE_FORAGER) -> if (player.world.randomDouble() < SigilBalance.FORAGER_CHANCE) 2 else 1
            else -> 1
        }

    /**
     * S59 Woodcraft: the planks of a chopped log (price per plank in coins: the whole price of the sawmill since 2026-12-30), or the log itself without the sigil / the coins / with an
     * infernal axe / in a guarded area ("Does not work in guarded areas or with the infernal axe").
     */
    private val PLANKS: Map<Int, Pair<Int, Int>> =
        mapOf(
            gg.rsmod.plugins.api.cfg.Items.LOGS to (gg.rsmod.plugins.api.cfg.Items.PLANK to 100),
            gg.rsmod.plugins.api.cfg.Items.OAK_LOGS to (gg.rsmod.plugins.api.cfg.Items.OAK_PLANK to 250),
            gg.rsmod.plugins.api.cfg.Items.TEAK_LOGS to (gg.rsmod.plugins.api.cfg.Items.TEAK_PLANK to 500),
            gg.rsmod.plugins.api.cfg.Items.MAHOGANY_LOGS to (gg.rsmod.plugins.api.cfg.Items.MAHOGANY_PLANK to 1500),
        )

    private fun woodcraft(
        player: Player,
        log: Int,
        amount: Int,
    ): Int {
        val plank = PLANKS[log] ?: return log
        if (!Sigils.effective(player, Sigil.WOODCRAFT)) return log
        if (!gg.rsmod.plugins.content.mechanics.pvp.AreaState.isDangerous(player.zoneTile())) return log
        val weapon = player.getEquipment(gg.rsmod.plugins.api.EquipmentType.WEAPON)?.id
        if (weapon != null && player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, weapon).name.lowercase().contains("infernal axe")) return log
        // "Requires 100 gp per regular plank ...": the price is paid for EVERY plank of this chop (a harvest sigil can give 2).
        val price = plank.second * amount.coerceAtLeast(1)
        if (player.inventory.getItemCount(gg.rsmod.plugins.api.cfg.Items.COINS_995) < price ||
            !player.inventory.remove(gg.rsmod.plugins.api.cfg.Items.COINS_995, price, assureFullRemoval = true).hasSucceeded()
        ) {
            player.filterableMessage("You need $price coins in your inventory for your sigil to turn the log into a plank.")
            return log
        }
        return plank.first
    }

    /**
     * S32 Infernal Chef (a caught fish is cooked at once: Cooking XP, with the level for it, never burnt) and S33 Infernal Smith (a mined ore that
     * needs no second ore becomes its bar at once: Smithing XP) - each a 10% chance.
     */
    private fun infernal(
        player: Player,
        item: Int,
    ): Int {
        if (Sigils.effective(player, Sigil.THE_INFERNAL_CHEF)) {
            val fish = gg.rsmod.plugins.content.skills.cooking.CookingData.values.firstOrNull { it.raw == item }
            if (fish != null && player.skills.getCurrentLevel(gg.rsmod.plugins.api.Skills.COOKING) >= fish.levelRequirement &&
                player.world.randomDouble() < SigilBalance.INFERNAL_CHEF_CHANCE
            ) {
                player.addXp(gg.rsmod.plugins.api.Skills.COOKING, fish.experience)
                return fish.cooked
            }
        }
        if (Sigils.effective(player, Sigil.THE_INFERNAL_SMITH)) {
            val bar =
                gg.rsmod.plugins.content.skills.smithing.data.SmeltingData.values
                    .firstOrNull { it.primaryOre == item && it.secondaryCount == 0 }
            if (bar != null && player.skills.getCurrentLevel(gg.rsmod.plugins.api.Skills.SMITHING) >= bar.levelRequired &&
                player.world.randomDouble() < SigilBalance.INFERNAL_SMITH_CHANCE
            ) {
                player.addXp(gg.rsmod.plugins.api.Skills.SMITHING, bar.experience)
                return bar.product
            }
        }
        return item
    }

    fun hoardingReward(player: Player, amount: Int): Int =
        if (amount > 0 && Sigils.effective(player, Sigil.HOARDING)) rolled(player, amount * SigilBalance.HOARDING_FACTOR) else amount

    /** [expected] as a whole number that is exactly it on average: what is behind the comma is the chance of one more. */
    private fun rolled(player: Player, expected: Double): Int {
        val whole = Math.floor(expected + 1e-9).toInt()
        return whole + if (expected - whole > 1e-9 && player.world.randomDouble() < expected - whole) 1 else 0
    }

    /** On average exactly [SigilBalance.ABYSS_YIELD] times as many. */
    fun runecraftYield(player: Player, amount: Int): Int {
        if (amount <= 0 || !Sigils.effective(player, Sigil.THE_ABYSS)) return amount
        return rolled(player, amount * SigilBalance.ABYSS_YIELD)
    }

    /** Give the gathered resource with any harvest bonus or conversion. */
    fun give(
        player: Player,
        gathered: Int,
        amount: Int = 1,
    ): ItemTransaction {
        if (player.attuned().isEmpty()) return gg.rsmod.plugins.content.mechanics.deadman.items.Sacks.add(player, gathered, amount)
        val total = (0 until amount).sumOf { multiplier(player) }
        val itemId = infernal(player, woodcraft(player, gathered, total))
        return gg.rsmod.plugins.content.mechanics.deadman.items.Sacks.add(player, itemId, total)
    }

    /** S42 Litheness: every 10 ticks of running, half the Agility level as Agility XP; none inside a safe zone. */
    val LITHENESS_TIMER = gg.rsmod.game.model.timer.TimerKey()
    const val LITHENESS_TICKS = 10

    fun lithenessTick(player: Player) {
        player.timers[LITHENESS_TIMER] = LITHENESS_TICKS
        if (!Sigils.effective(player, Sigil.LITHENESS)) return
        val moving = player.world.currentCycle - player.lastStepCycle <= 2
        if (!moving || !player.isRunning() || gg.rsmod.plugins.content.mechanics.death.SafeDeath.isSafe(player)) return
        player.addXp(gg.rsmod.plugins.api.Skills.AGILITY, SigilBalance.LITHENESS_XP * player.skills.getMaxLevel(gg.rsmod.plugins.api.Skills.AGILITY))
    }

    private fun Player.attuned() = Sigils.attuned(this)
}

/** S12 Sigil of the Eternal Jeweller: teleporting with charged jewellery has a 25% chance to preserve a charge (the used item is kept as it is). */
object SigilJeweller {
    fun keep(
        player: Player,
        usedId: Int,
        replacement: Int,
    ): Int {
        if (usedId == replacement || !Sigils.effective(player, Sigil.THE_ETERNAL_JEWELLER) || player.world.randomDouble() >= SigilBalance.JEWELLER_CHANCE) return replacement
        // The charge is kept: the sigil's own icon (SigilFx).
        if (usedId != replacement) SigilFx.proc(player, Sigil.THE_ETERNAL_JEWELLER)
        return usedId
    }
}
