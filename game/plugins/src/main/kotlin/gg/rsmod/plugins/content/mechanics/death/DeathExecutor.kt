package gg.rsmod.plugins.content.mechanics.death

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.DEATH_LOOT_RESOLVED_ATTR
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.service.log.LoggerService
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.refreshBonuses

/**
 * Mutates player/world state to carry out an already-computed
 * [DeathResolutionResult]: removes lost item stacks from inventory/equipment
 * exactly once, then either spawns them as killer-owned ground loot
 * ([DeathContext.WILDERNESS_PVP]) or puts them in the victim's gravestone
 * ([Gravestone.deposit], [DeathContext.PVM_SAFE]).
 *
 * Performs no ranking/selection logic of its own - `DeathResolver` computes
 * the full outcome first, and this object only carries out the removal and
 * transfer that outcome implies. This split, plus the guard below, means the
 * inventory is never partially mutated before the full result is known.
 */
object DeathExecutor {
    /**
     * What a PvP death hands out beside the lost slots. [lost] are the victim's own stacks and lose the same fifth ([afterLoss]);
     * [compensation] are coins the server pays for a broken or lost item or a fee, no stack of the victim, so they stay whole.
     */
    data class ExtraPvpLoot(val lost: List<Item> = emptyList(), val compensation: List<Item> = emptyList()) {
        companion object {
            /** [converted] mixes both: its coins are payments, the rest came out of an item (pouch runes, darts, scales, ether, scrolls). */
            fun of(lost: List<Item>, converted: List<Item>, fees: List<Item> = emptyList()): ExtraPvpLoot {
                val (coins, stacks) = converted.partition { it.id == Items.COINS_995 }
                return ExtraPvpLoot(lost = lost + stacks, compensation = coins + fees)
            }
        }
    }

    /**
     * @return
     * `true` if this call actually performed the loot/recovery transfer,
     * `false` if it was a no-op because [result]'s victim already had loot
     * resolved for this death (see [gg.rsmod.game.model.attr.DEATH_LOOT_RESOLVED_ATTR]).
     * This guard exists in addition to the death-flow's own re-entrancy
     * guard ([gg.rsmod.game.model.attr.DEATH_FLAG] in
     * [gg.rsmod.game.action.PlayerDeathAction]) so that repeated calls to
     * this function - for whatever reason - can never generate ground loot
     * or recovery state twice for the same death.
     */
    /**
     * @param graveTile
     * Where a PvM death's gravestone appears: the death tile, or outside the instance the player died in (OSRS "In
     * instanced areas, the Gravestone will aim to appear outside the instance where its owner can loot it").
     */
    fun execute(
        world: World,
        result: DeathResolutionResult,
        logger: LoggerService? = null,
        extraPvpLoot: () -> ExtraPvpLoot = { ExtraPvpLoot() },
        graveTile: Tile = result.victim.tile,
        extraPvmItems: () -> List<Item> = { emptyList() },
    ): Boolean {
        val victim = result.victim
        if (victim.attr[DEATH_LOOT_RESOLVED_ATTR] == true) {
            return false
        }
        victim.attr[DEATH_LOOT_RESOLVED_ATTR] = true

        // N424 (owner 2026-10-29): the looting bag is out of the game - no bag contents take part in a death any more.

        // Audit X-03: every lost stack is always removed, PvM included. What fits neither the gravestone
        // nor Death's Office is dropped as the victim's own ground item at [graveTile] (see
        // createGravestone) - it never stays with the player, which made a full container a free
        // insurance against every later PvM death.
        // RCV-012 decision 3b: loot keys never go to the gravestone - "If a player dies a PvM death with loot keys in the inventory,
        // they are removed instead" - and on a PvP death LootKeys decides where they go.
        val lostKeys = result.itemRisk.lost.filter { gg.rsmod.plugins.content.mechanics.pvp.LootKeys.isKey(it.item.id) }
        val toRemove =
            when (result.context) {
                DeathContext.WILDERNESS_PVP -> result.itemRisk.lost
                DeathContext.PVM_SAFE -> result.itemRisk.lost
            }

        val removed = mutableListOf<DeathSlotItem>()
        var removedEquipment = false
        // Deadman emblems actually taken from the victim by this death (only these may reach the killer - no dupes).
        val removedEmblemTiers = mutableListOf<Int>()
        for (slotItem in toRemove) {
            val container =
                when (slotItem.source) {
                    DeathContainerSource.INVENTORY -> victim.inventory
                    DeathContainerSource.EQUIPMENT -> victim.equipment
                }
            // Defends against acting on a stale slot if something else
            // mutated the container between resolve() and execute() - only
            // remove from the slot if it still holds the exact stack we resolved.
            // Owner 2026-09-18: a stack can be partially kept (3 of 1,000 coins), so remove the
            // lost AMOUNT and leave the kept remainder in place rather than clearing the slot.
            val current = container[slotItem.slot]
            if (current?.id == slotItem.item.id) {
                val amount = minOf(current.amount, slotItem.item.amount)
                removed += slotItem.copy(item = Item(current, amount))
                container[slotItem.slot] =
                    if (current.amount > slotItem.item.amount) Item(current, current.amount - slotItem.item.amount) else null
                if (slotItem.source == DeathContainerSource.EQUIPMENT) {
                    removedEquipment = true
                }
                val emblemTier = gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem.tierOf(slotItem.item.id)
                if (emblemTier > 0) removedEmblemTiers += emblemTier
            }
        }
        if (removedEquipment) {
            victim.refreshBonuses()
        }

        logger?.logPlayerDeath(
            player = victim,
            killer = result.killer,
            context = result.context.name,
            protectedItemCount = result.itemRisk.protectedItemCount,
            lostItemCount = toRemove.size,
        )

        if (result.context == DeathContext.WILDERNESS_PVP && result.killer != null) {
            gg.rsmod.plugins.content.mechanics.pvp.Killstreaks.onWildernessKill(result.killer, victim)
            // Audit D-06/D-08: kill grace, killstreak and Deadman points are granted by
            // DeadmanEmblem.onPvpDeath (below) with the kill's ValidPkKill verdict - only a valid,
            // single-combat kill earns them, so an alt feeding kills no longer buys 60 s of immunity.
        }

        when (result.context) {
            // Owner 2026-09-18 (#6): the lost stacks AND every converted killer-bound item (broken-item
            // repair coins, uncharged staves, quiver ammo, ornament kits ...) are handed to the loot-key
            // plan in ONE call, so a kill produces a loot key or ground loot - never both, unless the
            // killer already holds the maximum number of keys.
            DeathContext.WILDERNESS_PVP -> {
                val extra = extraPvpLoot()
                val extraLost = extra.lost.filterNot { DeathRules.destroyInWilderness(victim, it.id) }
                val compensation = extra.compensation.filterNot { DeathRules.destroyInWilderness(victim, it.id) }
                // Deadman emblems never become loot-key or ground loot: DeadmanEmblem hands them to the killer. Without a player
                // killer (a guard, a monster in a dangerous zone) the Archaic emblem is destroyed too (N359), never ground loot.
                if (result.killer == null) destroyEmblems(victim, toRemove.filter { DeathRules.isEmblem(it.item.id) && !gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem.isEmblem(it.item.id) })
                val loot =
                    removed.filterNot {
                        gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem.isEmblem(it.item.id) || (result.killer == null && DeathRules.isEmblem(it.item.id)) ||
                            DeathRules.destroyInWilderness(victim, it.item.id)
                    }
                val keys = gg.rsmod.plugins.content.mechanics.pvp.LootKeys
                // The real value the killer takes (emblem excluded): lost stacks, converted loot and the loot stored behind
                // the victim's lost keys. Read before the key plan clears them.
                val keyLoot = loot.filter { keys.isKey(it.item.id) }.flatMap { keys.slotItems(victim, keys.keyIndex(it.item.id)) }
                val stacks = loot.filterNot { keys.isKey(it.item.id) }.map { it.item }
                val risk = gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem.riskValue(world, stacks + extraLost + compensation + keyLoot)
                gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem.onPvpDeath(world, victim, result.killer, removedEmblemTiers, risk)
                spawnPvpLoot(world, result, loot.map { it.item } + extraLost, compensation, logger)
            }
            DeathContext.PVM_SAFE -> {
                gg.rsmod.plugins.content.mechanics.pvp.LootKeys.removeKeys(victim, lostKeys.map { it.item.id })
                // N359 (owner 2026-10-24): an emblem is destroyed on a death that is not a PvP kill - no gravestone.
                val lostEmblems = toRemove.filter { DeathRules.isEmblem(it.item.id) }.toSet()
                destroyEmblems(victim, lostEmblems.toList())
                val recoverable = (toRemove - lostKeys.toSet() - lostEmblems).filterNot { DeathRules.destroyInWilderness(victim, it.item.id) }
                // Owner 2026-09-26: beast-of-burden cargo (and anything else the caller detaches) joins the same gravestone.
                val extra = extraPvmItems().filterNot { DeathRules.destroyInWilderness(victim, it.id) }
                val bossRetrieval = gg.rsmod.plugins.content.bosses.BossFights.of(victim)?.takeIf { gg.rsmod.plugins.content.bosses.BossFights.inArena(victim) }?.retrieval
                    ?: gg.rsmod.plugins.content.areas.kourend.karuulm.AlchemicalHydra.retrieval(victim)
                if (recoverable.isNotEmpty() || extra.isNotEmpty()) {
                    if (gg.rsmod.plugins.content.areas.watson.MimicEncounter.inArena(victim)) {
                        gg.rsmod.plugins.content.areas.watson.MimicRecovery.store(victim, recoverable.map { Item(it.item) } + extra)
                        // SPELER-20261205-5 (owner 05-12 'geen death chest'): say where the items went (OSRS casket warning text).
                        victim.message(gg.rsmod.plugins.content.areas.watson.MimicRecovery.WHERE_MESSAGE)
                    } else if (bossRetrieval != null) {
                        gg.rsmod.plugins.content.bosses.BossRetrieval.store(victim, bossRetrieval, recoverable.map { Item(it.item) } + extra)
                        victim.message(bossRetrieval.message)
                    } else createGravestone(victim, recoverable, logger, extra, graveTile)
                }
            }
        }
        // N246 (owner 2026-10-23): the kept items close up at the top of the inventory in their old order - the lost stacks left
        // gaps and a broken worn item landed in the first free slot, so the kept items stood scattered after the respawn.
        victim.inventory.shift()
        // SPELER-20261224-34 (owner 24-12: 'doodgaan bij zulrah liet items aan terwijl ze na de inventry moesten'): as in OSRS the
        // worn items a death lets you keep are in the inventory after the respawn. Only a death that took something does this; what
        // does not fit (or may not be taken off) stays worn - nothing is ever dropped or lost by this step.
        if (toRemove.isNotEmpty()) keptWornToInventory(victim)
        return true
    }

    /** Moves every worn item into the inventory (a move: same id, amount and attributes), slot by slot while there is room. */
    private fun keptWornToInventory(victim: Player) {
        var moved = false
        for (slot in 0 until victim.equipment.capacity) {
            val item = victim.equipment[slot] ?: continue
            if (!victim.world.plugins.canUnequipSlot(victim, slot)) continue
            val addition = victim.inventory.add(item.id, item.amount, assureFullInsertion = true, applyCreationRedirect = false)
            if (addition.hasFailed()) continue
            addition.items.firstOrNull()?.item?.copyAttr(item)
            victim.equipment[slot] = null
            gg.rsmod.game.action.EquipAction.onItemUnequip(victim, item.id, slot)
            moved = true
        }
        if (moved) victim.refreshBonuses()
    }

    /** Emblems taken by a death that is not a PvP kill crumble (N359); a Deadman emblem's end is logged like a destroy. */
    private fun destroyEmblems(
        victim: Player,
        emblems: List<DeathSlotItem>,
    ) {
        val deadman = gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem
        emblems.forEach { slot ->
            val tier = deadman.tierOf(slot.item.id)
            if (tier > 0) {
                victim.message("<col=ef1020>Your tier $tier Deadman emblem crumbles to dust.")
                deadman.destroyed(victim, tier, "lost on a death that was not a PvP kill")
            } else {
                val name = victim.world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, slot.item.id)?.name ?: "emblem"
                victim.message("<col=ef1020>Your $name crumbles to dust.")
            }
        }
    }

    /**
     * Owner 30-12: "de killer krijgt 80 procent, 20 procent verdwijnt". One fifth of a lost stack, rounded down, is gone for good (1 to
     * 4 pieces go to the killer whole). Emblems, loot keys, blood money and items that do not stack are left as they are.
     */
    internal fun afterLoss(world: World, item: Item): Item =
        if (item.amount < 5 || DeathRules.isEmblem(item.id) ||
            gg.rsmod.plugins.content.mechanics.pvp.LootKeys.isKey(item.id) ||
            item.id == Items.DMM2_BLOOD_MONEY_OSRS_13307 || !DeathStorage.stackable(world.definitions, item.id)
        ) {
            item
        } else {
            Item(item, item.amount - (item.amount.toLong() * 20 / 100).toInt())
        }

    private fun spawnPvpLoot(
        world: World,
        result: DeathResolutionResult,
        lost: List<Item>,
        compensation: List<Item>,
        logger: LoggerService?,
    ) {
        val victim = result.victim
        val loot = if (result.killer == null) lost else lost.map { afterLoss(world, it) }
        val lostItems = loot + compensation
        if (lostItems.isEmpty()) return
        // No gravestone and no GP printing for Wilderness/PvP deaths - the
        // ground loot itself is the entire PK reward, unless loot keys take it (RCV-012 decision 3b).
        val groundItems = gg.rsmod.plugins.content.mechanics.pvp.LootKeys.onWildernessPvpDeath(world, victim, result.killer, lostItems)
        // Audit X-12: ground loot appears when the death animation has played (OSRS), not before it. Since 2026-10-04 this runs
        // after the animation (PlayerDeathAction, Void PlayerDeath dropItems after delay(5)), so it spawns at once; the old
        // 5-tick wait for the animation came on top and the loot appeared after the victim had respawned (conform deadman guards).
        if (groundItems.isNotEmpty()) {
            val tile = victim.tile
            val owner = result.killer
            // N503 (D5/D7/D8): 1 minute for the killer, then Wilderness 4 / elsewhere 60 minutes; without a killer public at once.
            groundItems.forEach { item -> world.spawn(PvpLootTimes.groundItem(Item(item), tile, owner)) }
            // RuneLite Loot Tracker (PlayerLootReceived): the PK loot that appeared for the killer, one event per kill.
            owner?.let { gg.rsmod.plugins.content.mechanics.hud.LootTracker.playerKill(it, victim.username, groundItems.map { Item(it) }) }
        }
        logger?.logDeathLootTransfer(victim, result.killer, lostItems)
    }

    /** The last PvM death's gravestone outcome, read by the respawn hook for the OSRS chat messages. Not persisted. */
    val LAST_DEPOSIT = AttributeKey<GraveDeposit>()

    /**
     * Owner Q14=A (2026-10-06): what an unprotected PvP death leaves to the VICTIM's gravestone (OSRS Wiki "Elidinis' ward (or)":
     * "the Menaphite ornament kit will be placed in their gravestone"; [PvpDeathBreakables.VICTIM_GRAVE]) goes through the same
     * gravestone route as a PvM death, so the grave appears after the respawn and Death's Office takes the overflow.
     */
    /**
     * DOOD-HOUDEN-WENS/07: an always-kept item that left the player during the death (the pet that was out, a converted item's ornament
     * kit) goes back to the inventory, else the bank. False when neither has room (the caller then uses the gravestone).
     */
    fun keepWithVictim(
        victim: Player,
        item: Item,
    ): Boolean {
        if (victim.inventory.add(Item(item)).hasSucceeded()) return true
        return victim.bank.add(Item(item)).hasSucceeded()
    }

    fun graveForPvpVictim(
        victim: Player,
        items: List<Item>,
        graveTile: Tile,
        logger: LoggerService? = null,
    ) {
        if (items.isEmpty()) return
        createGravestone(victim, emptyList(), logger, items, graveTile)
    }

    private fun createGravestone(
        victim: Player,
        lost: List<DeathSlotItem>,
        logger: LoggerService?,
        extra: List<Item>,
        graveTile: Tile,
    ) {
        // Audit X-06/X-07: attributes (rune pouch runes, charges, quiver ammo) are kept. Nothing is dropped silently: a
        // stack that fits neither the gravestone nor Death's Office lands as the victim's own ground item.
        val items = lost.map { it.item } + extra
        // OSRS: "Existing gravestones will now only move to the new death location if the location is in 20+ Wilderness."
        val deposit = Gravestone.deposit(victim, items, graveTile, moveExisting = graveTile.getWildernessLevel() >= 20)
        // OSRS message order on a repeat death: this line, "Oh dear, you are dead!", then "... added to your previous gravestone."
        if (deposit.movedFromOldGrave) victim.message("Some items have been moved to Death's Office from your gravestone.")
        if (deposit.overflow.isNotEmpty()) {
            // At the grave tile, not the death tile: a private room is cleared after the death, with everything on its floor.
            deposit.overflow.forEach { victim.world.spawn(GroundItem(it, graveTile, victim)) }
            val where = if (graveTile.sameAs(victim.tile)) "where you died" else "on the ground outside"
            victim.message("Your gravestone and Death's Office are full: some of your items were left $where.")
        }
        victim.attr[LAST_DEPOSIT] = deposit
        logger?.logDeathRecoveryCreated(
            player = victim,
            itemCount = items.size,
            expiresAtMs = System.currentTimeMillis() + Gravestone.ticksLeft(victim) * 600L,
            // Owner 2026-09-26: taking items from the gravestone is free.
            reclaimFee = 0,
        )
    }
}
