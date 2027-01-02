package gg.rsmod.plugins.content.skills.runecrafting

import gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilSkilling
import gg.rsmod.plugins.content.scrolls.TreasureTrailSherlock as ClueTasks

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Graphic
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.skills.summoning.BeastOfBurden
import kotlin.math.min

/**
 * @author Triston Plummer ("Dread")
 *
 * Handles the action of crafting runes at an altar
 */
object RunecraftAction {

    /**
     * The number of ticks between playing the animation, and receiving the runes
     */
    private const val RUNECRAFT_WAIT_CYCLE = 3

    /**
     * The graphic played when crafting a rune
     */
    private val RUNECRAFT_GRAPHIC = Graphic(Gfx.CRAFT_RUNES, 100)

    /**
     * The sound effect played when crafting a const
     */
    private const val RUNECRAFT_SOUND = 2710

    /**
     * Handles the pre-crafting action (the animation, graphics, and lock)
     *
     * @param it    The queued action task
     */
    private suspend fun preCraft(it: QueueTask) {
        val player = it.player

        player.lock()

        player.animate(Anims.CRAFT_RUNES)
        player.graphic(RUNECRAFT_GRAPHIC)
        player.playSound(RUNECRAFT_SOUND)

        it.wait(RUNECRAFT_WAIT_CYCLE)

        player.unlock()
    }

    /** The Ourania Altar: the same pose, then [OuraniaAltar.craft]. */
    suspend fun craftOurania(it: QueueTask) {
        preCraft(it)
        OuraniaAltar.craft(it.player)
    }

    /**
     * Handles the crafting of a combination rune
     *
     * @param it    The queued action task
     * @param combo The combination rune to craft
     */
    suspend fun craftCombination(
        it: QueueTask,
        combo: CombinationRune,
    ) {
        val player = it.player
        val world = player.world

        if (!canCraftCombo(it, combo)) {
            return
        }

        preCraft(it)

        val inventory = player.inventory
        var count = min(inventory.getItemCount(Items.PURE_ESSENCE), inventory.getItemCount(combo.rune))
        if (count <= 0) return

        // Lunar Magic Imbue: no talisman is needed (or consumed) while the charge is active.
        val imbued = player.attr[gg.rsmod.game.model.attr.MAGIC_IMBUE_ATTR] == true
        val removeTalismanTrans = if (imbued) null else inventory.remove(combo.talisman)

        if (imbued || removeTalismanTrans!!.hasSucceeded()) {
            val removeEssTrans = inventory.remove(item = Items.PURE_ESSENCE, amount = count)
            val removeRuneTrans = inventory.remove(item = combo.rune, amount = removeEssTrans.completed)

            if (removeRuneTrans.hasSucceeded()) {
                // OSRS Wiki "Mist rune" et al.: "Combinations have a 50% success rate (or 100%, if the player is wearing a binding
                // necklace)" per essence; "Binding necklace": "It has 16 uses (one use is one click on an altar)", charges stored per
                // player. (Previously a uniform 1..count roll, never zero, and the necklace never used a charge.)
                val binding = player.hasEquipped(EquipmentType.AMULET, Items.BINDING_NECKLACE)
                val runeCount = if (binding) count else combinationSuccesses(count) { world.random(1) == 0 }
                if (binding) BindingNecklace.useCharge(player)
                if (runeCount > 0) inventory.add(item = combo.id, amount = SigilSkilling.runecraftYield(player, runeCount))
                player.filterableMessage(boundMessage(combo.id, player, partly = runeCount < count))
                // SOURCE_GAP (unchanged): experience stays per essence bound.
                player.addXp(Skills.RUNECRAFTING, count * combo.xp)
                // Combination runes are crafted at an elemental altar: the rift guardian takes that altar's colour.
                gg.rsmod.plugins.content.skills.summoning.SkillingPets.runecraft(player, combo.altar.rune, count)
                gg.rsmod.plugins.content.items.SkillOutfits.runecrafted(player, count)
                gg.rsmod.plugins.content.skills.summoning.PetMorphs.onRunecraft(player, combo.altar.rune)
            }
        }
    }

    /** The chat line after binding: Void Runecrafting.kt, the same words as RuneScape. */
    private fun boundMessage(rune: Int, player: Player, partly: Boolean = false): String {
        val runes = player.world.definitions.get(ItemDef::class.java, rune).name.lowercase() + "s"
        return if (partly) "You partially succeed to bind the temple's power into $runes." else "You bind the temple's power into $runes."
    }

    /** Successful combination runes from [essence] independent 50 % rolls. */
    fun combinationSuccesses(
        essence: Int,
        succeeds: () -> Boolean,
    ): Int = (0 until essence).count { succeeds() }

    /**
     * Handles the action of crafting a rune from essence
     *
     * @param it    The queued task instance
     * @param rune  The rune being crafted
     */
    suspend fun craftRune(
        it: QueueTask,
        rune: Rune,
    ) {
        val player = it.player

        if (!canCraftRune(it, rune)) {
            return
        }

        preCraft(it)

        val inventory = player.inventory
        val essence = inventory.filterNotNull().firstOrNull { it.id in rune.essence }?.id
        val carried = if (essence != null) inventory.remove(item = essence, amount = inventory.getItemCount(essence)).completed else 0
        // Owner 2026-12-26 "ja bouw alle 5": an abyssal familiar's essence is crafted along (Darkan takeFamiliarEssence).
        val essAmount = carried + BeastOfBurden.takeEssence(player, rune.essence.toList())

        val count = SigilSkilling.runecraftYield(
            player,
            rune.getAmount(player.skills.getCurrentLevel(Skills.RUNECRAFTING), player, essAmount),
        )

        if (essAmount > 0) {
            val made = player.inventory.add(rune.id, count)
            player.filterableMessage(boundMessage(rune.id, player))
            if (made.hasSucceeded() && rune == Rune.BLOOD) BloodEssence.grantBonus(player, essAmount)
            if (made.hasSucceeded() && rune == Rune.NATURE) ClueTasks.succeeded(player, ClueTasks.Action.NATURE_RUNE)
            player.addXp(Skills.RUNECRAFTING, rune.xp * essAmount)
            gg.rsmod.plugins.content.activity.fist_of_guthix.FogGloves.runecrafted(player, rune.id, rune.xp, essAmount)
            // OSRS Wiki Rift guardian: the pet rolls per essence, in the altar's colour; a following rift guardian takes that colour.
            gg.rsmod.plugins.content.skills.summoning.SkillingPets.runecraft(player, rune, essAmount)
            gg.rsmod.plugins.content.items.SkillOutfits.runecrafted(player, essAmount)
            gg.rsmod.plugins.content.skills.summoning.PetMorphs.onRunecraft(player, rune)
        }
    }

    /**
     * Checks if a player can craft a specified rune
     *
     * @param it    The queued task instance
     * @param rune  The rune being crafted
     */
    private suspend fun canCraftRune(
        it: QueueTask,
        rune: Rune,
    ): Boolean {
        val player = it.player
        val def = player.world.definitions.get(ItemDef::class.java, rune.id)

        if (player.skills.getCurrentLevel(Skills.RUNECRAFTING) < rune.level) {
            it.messageBox(
                "You need a ${Skills.getSkillName(
                    player.world,
                    Skills.RUNECRAFTING,
                )} level of at least ${rune.level} to craft ${def.name.lowercase()}s.",
            )
            return false
        }

        val essence = rune.essence
        val essenceDef = player.world.definitions.get(ItemDef::class.java, essence.first())

        if (!player.inventory.filter { it != null && essence.contains(it.id) }.any()) {
            if (BeastOfBurden.essenceHeld(player, essence.toList()) == 0) {
                it.messageBox("You do not have any ${essenceDef.name.lowercase()} to bind.")
                return false
            }
            // Only the familiar carries essence: no slot comes free, so the runes need one.
            if (player.inventory.isFull && !player.inventory.contains(rune.id)) {
                player.message("You don't have enough inventory space.")
                return false
            }
        }

        return true
    }

    /**
     * Checks if a player can craft a combination rune
     *
     * @param it    The queued action task
     * @param combo The combination rune to craft
     */
    private suspend fun canCraftCombo(
        it: QueueTask,
        combo: CombinationRune,
    ): Boolean {
        val player = it.player

        val comboName =
            player.world.definitions
                .get(ItemDef::class.java, combo.id)
                .name
                .lowercase()
        val runeName =
            player.world.definitions
                .get(ItemDef::class.java, combo.rune)
                .name
                .lowercase()
        val talismanName =
            player.world.definitions
                .get(ItemDef::class.java, combo.talisman)
                .name
                .lowercase()

        if (player.skills.getCurrentLevel(Skills.RUNECRAFTING) < combo.level) {
            it.messageBox(
                "You need a ${Skills.getSkillName(
                    player.world,
                    Skills.RUNECRAFTING,
                )} level of at least ${combo.level} to craft ${comboName}s.",
            )
            return false
        }

        if (!player.inventory.contains(Items.PURE_ESSENCE)) {
            player.message("You need pure essence to bind ${comboName}s.")
            return false
        }

        if (!player.inventory.contains(combo.rune)) {
            player.message("You need ${runeName}s to bind ${comboName}s.")
            return false
        }

        if (player.attr[gg.rsmod.game.model.attr.MAGIC_IMBUE_ATTR] != true && !player.inventory.contains(combo.talisman)) {
            player.message("You need a $talismanName to bind ${comboName}s.")
            return false
        }

        return true
    }
}
