package gg.rsmod.plugins.content.magic.alchemy

import gg.rsmod.plugins.content.magic.MagicSpells
import gg.rsmod.plugins.content.magic.SpellbookData

/**
 * @author Alycia <https://github.com/alycii>
 */

val ALCH_TIMER = TimerKey()

// Low alchemy
on_spell_on_item(fromInterface = 192, fromComponent = 38) {
    if (gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(player, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.UTILITY_SPELL)) return@on_spell_on_item
    player.queue(TaskPriority.STRONG) {
        if (Alchemy.refuseEmblem(player, player.getInteractingItem())) return@queue
        val data = MagicSpells.getMetadata(spellId = SpellbookData.LOW_ALCHEMY.uniqueId) ?: return@queue
        // DIARIES-OSRS: an Explorer's ring pays the cast only when the runes are missing (runes first, OSRS Wiki), no Magic xp.
        if (MagicSpells.castProblem(player, data.lvl, data.runes) != null && player.skills.getCurrentLevel(Skills.MAGIC) >= data.lvl &&
            gg.rsmod.plugins.content.diaries.DiaryItems.explorerAlchCovers(player, high = false)
        ) {
            if (!confirmValuableAlchemy(this, player, highAlchemy = false)) return@queue
            if (performAlchemy(player, highAlchemy = false, grantXp = false)) {
                gg.rsmod.plugins.content.diaries.DiaryItems.useExplorerAlch(player)
                player.message("Your ring has ${gg.rsmod.plugins.content.diaries.DiaryItems.explorerAlchLeft(player)} free alchemy casts left today.")
            }
            return@queue
        }
        if (MagicSpells.canCast(player, data.lvl, data.runes)) {
            if (!confirmValuableAlchemy(this, player, highAlchemy = false)) return@queue
            if (performAlchemy(player, highAlchemy = false)) {
                MagicSpells.removeRunes(player, data.runes, data.sprite)
            }
        }
    }
}

// High alchemy
on_spell_on_item(fromInterface = 192, fromComponent = 59) {
    if (gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(player, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.UTILITY_SPELL)) return@on_spell_on_item
    player.queue(TaskPriority.STRONG) {
        if (Alchemy.refuseEmblem(player, player.getInteractingItem())) return@queue
        val data = MagicSpells.getMetadata(spellId = SpellbookData.HIGH_ALCHEMY.uniqueId) ?: return@queue
        // DIARIES-OSRS: an Explorer's ring pays the cast only when the runes are missing (runes first, OSRS Wiki), no Magic xp.
        if (MagicSpells.castProblem(player, data.lvl, data.runes) != null && player.skills.getCurrentLevel(Skills.MAGIC) >= data.lvl &&
            gg.rsmod.plugins.content.diaries.DiaryItems.explorerAlchCovers(player, high = true)
        ) {
            if (!confirmValuableAlchemy(this, player, highAlchemy = true)) return@queue
            if (performAlchemy(player, highAlchemy = true, grantXp = false)) {
                gg.rsmod.plugins.content.diaries.DiaryItems.useExplorerAlch(player)
                player.message("Your ring has ${gg.rsmod.plugins.content.diaries.DiaryItems.explorerAlchLeft(player)} free alchemy casts left today.")
            }
            return@queue
        }
        if (MagicSpells.canCast(player, data.lvl, data.runes)) {
            if (!confirmValuableAlchemy(this, player, highAlchemy = true)) return@queue
            if (performAlchemy(player, highAlchemy = true)) {
                MagicSpells.removeRunes(player, data.runes, data.sprite)
            }
        }
    }
}

/** Owner 2026-09-18: alching any item whose Grand Exchange guide price is above the threshold asks for confirmation first;
 *  the threshold (default 50,000) is All Settings 66 since 11-12 (AllSettings.alchWarningValue). */

/** Shows the OSRS-style chatbox warning for a valuable item; true when the cast may proceed. SPELER-20270102-23 (owner: "laat de
 *  verkeerde value zien"): it named the Grand Exchange price alone, which reads as what the spell pays; now it says both. */
suspend fun confirmValuableAlchemy(task: QueueTask, player: Player, highAlchemy: Boolean): Boolean {
    val unnoted = player.getInteractingItem().toUnnoted(world.definitions)
    val value = gg.rsmod.plugins.content.mechanics.death.GuidePriceValueProvider(world).getValue(unnoted.id)
    if (value <= gg.rsmod.plugins.content.inter.gameframe.AllSettings.alchWarningValue(player)) return true
    val name = world.definitions.get(ItemDef::class.java, unnoted.id).name
    return task.confirmWarning(Alchemy.warning(name, calculateCoinAmount(unnoted, highAlchemy), value))
}

/**
 * The duration of the alchemy timer, in ticks.
 */
private val ALCH_TIMER_DURATION = 5

/**
 * Performs a high or low alchemy on the item the player is interacting with, and adds coins and experience
 * to the player's inventory if successful.
 *
 * @param player The player performing the alchemy.
 * @param highAlchemy Whether to perform a high alchemy. If false, a low alchemy will be performed.
 * @return true if the alchemy was successful, false otherwise.
 */
fun performAlchemy(
    player: Player,
    highAlchemy: Boolean,
    grantXp: Boolean = true,
): Boolean {
    if (player.timers.has(ALCH_TIMER) && player.timers[ALCH_TIMER] > 0) {
        return false
    }

    val item = player.getInteractingItem()

    val unnoted = item.toUnnoted(world.definitions)

    if (unnoted.id == Items.COINS_995) {
        player.message("You can't cast this spell on an object made of gold.")
        return false
    }
    if (!world.definitions.get(ItemDef::class.java, unnoted.id).tradeable) {
        player.message("You can't cast this spell on an object like that.")
        return false
    }
    if (player.inventory.requiresFreeSlotToAdd(Items.COINS_995) && player.inventory.freeSlotCount < 1) {
        player.message("Not enough space in your inventory!")
        return false
    }

    val hasStaff = player.hasWeaponType(WeaponType.STAFF, WeaponType.BLADED_STAFF)
    val (animation, graphic) =
        when {
            hasStaff -> Anims.SPELL_ALCH_WITH_STAFF to Gfx.ALCHEMY_WTIH_STAFF
            else -> Anims.SPELL_ALCH to Gfx.ALCHEMY
        }
    val coinAmount = calculateCoinAmount(unnoted, highAlchemy)
    val experience = calculateExperience(highAlchemy)

    player.timers[ALCH_TIMER] = ALCH_TIMER_DURATION
    player.focusTab(Tabs.SPELLBOOK)
    player.animate(animation)
    player.graphic(graphic)
    if (player.inventory.remove(Item(item.id, 1)).hasSucceeded()) {
        player.inventory.add(Item(Items.COINS_995, coinAmount))
        if (grantXp) player.addXp(Skills.MAGIC, experience, checkBrawlingGloves = true)
        gg.rsmod.plugins.content.diaries.Diaries.event(player, if (highAlchemy) "spell:high level alchemy" else "spell:low level alchemy")
    }
    return true
}

/**
 * Calculates the amount of coins to add to the player's inventory for a high or low alchemy on the given item.
 *
 * @param item The item to calculate the coin amount for.
 * @param highAlchemy Whether to calculate the coin amount for a high alchemy. If false, the coin amount for a
 * low alchemy will be calculated.
 * @return The amount of coins to add to the player's inventory.
 */
fun calculateCoinAmount(
    item: Item,
    highAlchemy: Boolean,
): Int {
    return Alchemy.coins(world.definitions.get(ItemDef::class.java, item.id), highAlchemy, gg.rsmod.plugins.content.mechanics.exchange.GePrice.unit(world, item.id))
}

/**
 * Calculates the amount of experience to add to the player's Magic skill for a high or low alchemy.
 *
 * @param highAlchemy Whether to calculate the experience for a high alchemy. If false, the experience for a
 * low alchemy will be calculated.
 * @return The amount of experience to add to the player's Magic skill.
 */
fun calculateExperience(highAlchemy: Boolean): Double {
    return if (highAlchemy) 65.0 else 31.0
}
