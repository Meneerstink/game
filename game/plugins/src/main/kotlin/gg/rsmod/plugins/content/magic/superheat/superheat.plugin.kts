package gg.rsmod.plugins.content.magic.superheat

import gg.rsmod.plugins.content.magic.MagicSpells
import gg.rsmod.plugins.content.magic.SpellbookData

/**
 * @author Harley <https://github.com/harleygilpin>
 */

val SUPERHEAT_TIMER = TimerKey()

// superheat
on_spell_on_item(fromInterface = 192, fromComponent = 50) {
    if (gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(player, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.UTILITY_SPELL)) return@on_spell_on_item
    player.queue(TaskPriority.STRONG) {
        val data = MagicSpells.getMetadata(spellId = SpellbookData.SUPERHEAT_ITEM.uniqueId) ?: return@queue
        // An Explorer's ring 4 pays the cast only when the runes are missing (as with its alchemy casts).
        if (MagicSpells.castProblem(player, data.lvl, data.runes) != null && player.skills.getCurrentLevel(Skills.MAGIC) >= data.lvl &&
            gg.rsmod.plugins.content.diaries.DiaryItems.explorerHeatCovers(player)
        ) {
            if (performSuperheat(player)) {
                gg.rsmod.plugins.content.diaries.DiaryItems.useExplorerHeat(player)
                player.message("Your ring has ${gg.rsmod.plugins.content.diaries.DiaryItems.explorerHeatLeft(player)} free superheat casts left today.")
            }
            return@queue
        }
        if (MagicSpells.canCast(player, data.lvl, data.runes)) {
            if (performSuperheat(player)) {
                MagicSpells.removeRunes(player, data.runes, data.sprite)
            }
        }
    }
}

/**
 * The duration of the superheat timer, in ticks.
 */
private val SUPERHEAT_TIMER_DURATION = 2

/**
 * Performs Superheat on the item the player is interacting with, smelt ore without a furnace.
 *
 * @param player The player performing superheat item spell.
 * @return true if the superheat was successful, false otherwise.
 */

fun performSuperheat(player: Player): Boolean {
    if (player.timers.has(SUPERHEAT_TIMER) && player.timers[SUPERHEAT_TIMER] > 0) {
        return false
    }

    data class SuperheatRequirements(
        val barId: Int?,
        val requiredCoal: Int,
        val requiredOtherOre: Int?,
        val level: Int?,
    )

    val item = player.getInteractingItem()
    val itemDef = world.definitions.get(ItemDef::class.java, item.id)

    if (itemDef.noted) {
        player.message("You cannot cast Superheat on noted items.")
        return false
    }

    val unnoted = item.toUnnoted(world.definitions)

    val requirements =
        when (unnoted.id) {
            Items.COPPER_ORE -> SuperheatRequirements(Items.BRONZE_BAR, 0, Items.TIN_ORE, 1)
            Items.TIN_ORE -> SuperheatRequirements(Items.BRONZE_BAR, 0, Items.COPPER_ORE, 1)
            Items.IRON_ORE -> {
                // HERC-SUPERHEAT-STAAL-1812 (Kronos SuperheatItem.java:46): steel only from Smithing 30 with coal, then 2 coal.
                if (Superheat.ironMakesSteel(player.skills.getCurrentLevel(Skills.SMITHING), gg.rsmod.plugins.content.skills.mining.MiningBags.coalAvailable(player))) {
                    SuperheatRequirements(Items.STEEL_BAR, 2, null, Superheat.STEEL_LEVEL)
                } else {
                    SuperheatRequirements(Items.IRON_BAR, 0, null, 15)
                }
            }
            Items.GOLD_ORE -> SuperheatRequirements(Items.GOLD_BAR, 0, null, 40)
            Items.SILVER_ORE -> SuperheatRequirements(Items.SILVER_BAR, 0, null, 20)
            Items.MITHRIL_ORE -> SuperheatRequirements(Items.MITHRIL_BAR, 4, null, 50)
            Items.ADAMANTITE_ORE -> SuperheatRequirements(Items.ADAMANT_BAR, 6, null, 70)
            gg.rsmod.plugins.content.areas.kourend.KourendItems.LOVAKITE_ORE ->
                SuperheatRequirements(gg.rsmod.plugins.content.areas.kourend.KourendItems.LOVAKITE_BAR, 2, null, 45)
            Items.RUNITE_ORE -> SuperheatRequirements(Items.RUNE_BAR, 8, null, 85)
            else -> SuperheatRequirements(null, 0, null, 1)
        }

    if (unnoted.id == Items.COAL) {
        player.message(Superheat.COAL_MESSAGE)
        return false
    }

    if (requirements.barId == null) {
        player.message("You need to cast superheat item on ore.")
        player.playSound(Sfx.SUPERHEAT_FAIL)
        return false
    }

    if (unnoted.id == 2892) {
        player.message("Even this spell is not hot enough to heat this item")
        player.playSound(Sfx.SUPERHEAT_FAIL)
        return false
    }

    if (requirements.requiredOtherOre != null && player.inventory.getItemCount(requirements.requiredOtherOre) < 1) {
        player.message(
            "You need ${world.definitions.get(
                ItemDef::class.java,
                requirements.requiredOtherOre,
            ).name.lowercase()} to superheat this item!",
        )
        return false
    }

    if (requirements.requiredCoal > 0 && gg.rsmod.plugins.content.skills.mining.MiningBags.coalAvailable(player) < requirements.requiredCoal) {
        player.message("You don't have enough coal to superheat that ore.")
        return false
    }

    if (requirements.level != null && player.skills.getCurrentLevel(Skills.SMITHING) < requirements.level) {
        player.message("You need a Smithing level of ${requirements.level} to superheat this item!")
        return false
    }

    val magicExperience = 53.0

    player.timers[SUPERHEAT_TIMER] = SUPERHEAT_TIMER_DURATION
    player.focusTab(Tabs.SPELLBOOK)
    player.animate(Anims.SUPERHEAT_ORE)
    player.graphic(Gfx.SUPERHEAT_ORE, 100)
    if (player.inventory.remove(Item(item.id, 1)).hasSucceeded()) {
        if (requirements.requiredCoal > 0) {
            gg.rsmod.plugins.content.skills.mining.MiningBags.takeCoal(player, requirements.requiredCoal)
        }
        if (requirements.requiredOtherOre != null) {
            player.inventory.remove(Item(requirements.requiredOtherOre, 1))
        }
        player.inventory.add(Item(requirements.barId, 1))
        player.addXp(Skills.MAGIC, magicExperience, checkBrawlingGloves = true)

        val goldsmith = gg.rsmod.plugins.content.skills.SkillcapePerks.worn(player, gg.rsmod.plugins.content.skills.Skillcapes.SMITHING)
        val smithingExperience = Superheat.smithingXp(requirements.barId, goldsmith)
        player.addXp(Skills.SMITHING, smithingExperience)
    }
    return true
}
