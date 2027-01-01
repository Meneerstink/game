package gg.rsmod.plugins.content.mechanics.death

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.content.mechanics.pvp.LootKeys
import gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem

/**
 * The death rules shared by the real death (`death.plugin.kts`), the Items Kept on Death preview ([ItemsKeptOnDeath]) and
 * the risk skull ([gg.rsmod.plugins.content.mechanics.pvp.RiskSkull]), so none of them can predict something the death does
 * not do. Owner decisions 2026-09-26:
 *
 *  - N503 D1/D2 (owner 2026-11-01, OSRS Deadman; replaces "Protect Item keeps 1"): killed by a monster you keep your
 *    [PVM_UNSKULLED_KEEP] most valuable items while unskulled and none while skulled; a PvP death keeps none. Protect Item keeps
 *    nothing (it cannot be switched on, ProtectItemDisabled).
 *  - The kept items are the most valuable ones: tradeables by Grand Exchange guide price, untradeables by their repair price
 *    ([RepairPrices], [rankValue]).
 *  - Loot keys and emblems are never kept ([alwaysLost]). (N424: the looting bag is out of the game.)
 *  - Emblems ([isEmblem]; owner 2026-10-24, N354/N359): Protect Item never saves one; a player who kills you takes it, every
 *    other death (a monster, a guard, a PvP death without a player killer) destroys it - never a gravestone or ground item.
 */
object DeathRules {
    /** N503 D2: an unskulled player killed by a monster keeps this many items (OSRS "Items Kept on Death"). */
    const val PVM_UNSKULLED_KEEP = 3

    /** The one keep count (N503 D2): 3 on an unskulled monster death, 0 skulled, 0 on every PvP death. */
    fun keepCount(
        context: DeathContext,
        skulled: Boolean,
    ): Int = if (context == DeathContext.PVM_SAFE && !skulled) PVM_UNSKULLED_KEEP else 0

    /**
     * PROJECT48 S65 Sigil of the Guardian Angel (owner 22-11, choice B; the wiki effect is a Bank Key, which this server does not
     * have): a player-caused death keeps 1 extra item, the most valuable one. The sigil is consumed by that death (death.plugin.kts,
     * [gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.consume]). Every caller of [DeathResolver.resolve] sees it, so the
     * Items Kept on Death screen and the risk skull predict the same keep as the death.
     */
    fun guardianAngelKeep(
        victim: Player,
        context: DeathContext,
    ): Int =
        if (context == DeathContext.WILDERNESS_PVP &&
            gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.effective(victim, gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil.THE_GUARDIAN_ANGEL)
        ) 1 else 0

    /**
     * OSRS: an untradeable breaks "if the death occurred at level 20 Wilderness and below" and is destroyed / mangled "above
     * level 20" (OSRS Wiki "Trouver parchment"). Deadman dangerous areas outside the Wilderness are level 0.
     */
    const val DEEP_WILDERNESS_ABOVE = 20

    fun deepWilderness(level: Int): Boolean = level > DEEP_WILDERNESS_ABOVE

    fun deepWilderness(tile: Tile): Boolean = deepWilderness(tile.getWildernessLevel())

    /** Owner V6b, OSRS 8 January 2025: these consumables disappear on Wilderness PvM and PvP deaths. */
    fun destroyInWilderness(player: Player, itemId: Int): Boolean {
        if (player.tile.getWildernessLevel() <= 0) return false
        val definitions = player.world.definitions
        val def = definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, itemId)
        val plain = if (def?.noted == true) def.noteLinkId else itemId
        // N415 (Wiki Mage Arena II / Enchanted symbol): the remains are always lost on death and the symbol is replaced free at
        // Kolodion - both only exist in the Wilderness part of the miniquest.
        if (gg.rsmod.plugins.content.areas.wilderness.MageArenaII.isRemains(plain) ||
            plain == gg.rsmod.plugins.content.areas.wilderness.MageArenaII.assets.symbol) return true
        return plain == gg.rsmod.plugins.api.cfg.Items.PHOENIX_NECKLACE || LootKeys.isFoodOrPotion(definitions, plain)
    }

    // N522 nachtrun deel 3: Larran's key "always dropped on player death" (OSRS Wiki) - to the killer in PvP, the grave in PvM.
    // DOOD-HOUDEN-WENS/12 (owner 06-12 'als die in je inventory is dus je hebt em bij je verlies je em altijd'): every carried sigil,
    // attuned or not, is lost on every unsafe death and never takes a kept place; the death un-attunes it first
    // (Sigils.dropCarriedAttunements), so the killer or the gravestone gets a plain sigil. Sigils in the bank are safe.
    // HERC-DOODREGELS-ZENYTE: OSRS Wiki "Bracelet of ethereum": "It is always lost on death, and any ether stored within it will be
    // dropped as well" (Zenyte BraceletOfEthereumItemAction.kt: setAlwaysLostOnDeath for the charged and the uncharged bracelet).
    fun alwaysLost(itemId: Int): Boolean = LootKeys.isKey(itemId) || isEmblem(itemId) ||
        gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.isSigilItem(itemId) ||
        itemId == gg.rsmod.plugins.content.skills.slayer.LarransChests.KEY ||
        itemId == gg.rsmod.plugins.api.cfg.Items.BRACELET_OF_ETHEREUM || itemId == gg.rsmod.plugins.api.cfg.Items.BRACELET_OF_ETHEREUM_UNCHARGED

    /**
     * DOOD-HOUDEN-WENS/07+08 (owner 06-12 'ornament kits en pets hou je zoiezo', klik 'Altijd houden'; replaces N503 D13/D14 "to the
     * gravestone"): pets, burden trinkets, ornament kits and the Deadman's skull (OSRS Annihilation: "Most items on the player except
     * the Deadman's skull are lost on death") stay with the player on every death - never the killer's, never in the gravestone, and
     * they never take one of the 3 kept places.
     */
    fun alwaysKept(itemId: Int): Boolean =
        gg.rsmod.plugins.content.skills.summoning.Pets.isPetItem(itemId) ||
            gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets.isTrinket(itemId) ||
            gg.rsmod.plugins.content.items.osrs.OrnamentKitRules.isKit(itemId) ||
            // QUEST-LAMP (22-12): a quest lamp only works for its owner; a bought one costs points, so it is never lost.
            gg.rsmod.plugins.content.quests.foundation.StorylineLamps.isLamp(itemId) ||
            // STORE-INHOUD-2912 (owner 29-12, the lamps: "blijven bij dood"): what comes out of the 78 Store is bound to the account.
            itemId in gg.rsmod.plugins.content.items.store.StoreItems.ALL ||
            itemId == gg.rsmod.plugins.api.cfg.Items.DEADMANS_SKULL

    /** The Deadman emblems (tier 1-6) and the breach's Archaic emblem (tier 5). */
    fun isEmblem(itemId: Int): Boolean =
        DeadmanEmblem.isEmblem(itemId) ||
            (gg.rsmod.plugins.content.mechanics.pvp.breach.BreachIds.ARCHAIC_EMBLEM_TIER_5 > 0 && itemId == gg.rsmod.plugins.content.mechanics.pvp.breach.BreachIds.ARCHAIC_EMBLEM_TIER_5)

    /** Guide price for tradeables, repair price for untradeables - the keep-1 ranking and the risk value. */
    fun rankValue(world: World): ItemRiskValueProvider = rankValue(world.definitions, GuidePriceValueProvider(world))

    fun rankValue(
        definitions: DefinitionSet,
        guide: ItemRiskValueProvider,
    ): ItemRiskValueProvider =
        ItemRiskValueProvider { itemId ->
            val def = RepairPrices.itemDef(definitions, itemId)
            if (def != null && !def.tradeable && UntradeableDeathProtection.valuedAtRepairPrice(definitions, itemId)) {
                RepairPrices.repairPrice(definitions, itemId)
            } else {
                guide.getValue(itemId)
            }
        }

    /**
     * Everything an unprotected PvP death at [deepWilderness] would hand the killer, as items: the plain lost stacks, the
     * converted items, the untradeables' coins and runes and the loot behind carried loot keys.
     * Used by the risk skull so its colour is the value the real death gives away.
     */
    fun pvpLoss(
        player: Player,
        deepWilderness: Boolean,
        value: ItemRiskValueProvider,
    ): List<Item> {
        val definitions = player.world.definitions
        val resolved =
            DeathResolver.resolve(
                victim = player,
                killer = null,
                skulled = true,
                valueProvider = value,
                contextOverride = DeathContext.WILDERNESS_PVP,
            )
        val (stripped, lostAmmo) = QuiverDeathRules.stripLost(resolved)
        val (afterConversions, converting) = PvpDeathBreakables.split(stripped)
        val (result, untradeables) = UntradeableDeathProtection.splitPvp(definitions, afterConversions, deepWilderness)
        val loss = mutableListOf<Item>()
        result.itemRisk.lost.forEach { slot ->
            val id = slot.item.id
            when {
                LootKeys.isKey(id) -> LootKeys.slotItems(player, LootKeys.keyIndex(id)).forEach { loss += it }
                DeadmanEmblem.isEmblem(id) -> {}
                else -> loss += slot.item
            }
        }
        loss += converting.flatMap { PvpDeathBreakables.killerItems(it.item, value, player) ?: emptyList() }
        loss += lostAmmo
        loss += UntradeableDeathProtection.killerLoot(untradeables)
        // A beast of burden's cargo is unprotected PvP loot too (death.plugin.kts, BeastOfBurden.takeAllCargo).
        loss += gg.rsmod.plugins.content.skills.summoning.BeastOfBurden.activeContainer(player)?.rawItems?.filterNotNull() ?: emptyList()
        // A live casino round is settled into the killer's loot too (death.plugin.kts casinoCoins, bug search 2026-10-02).
        loss += gg.rsmod.plugins.content.activity.casino.CasinoWallet.coinStacks(gg.rsmod.plugins.content.activity.casino.Casino.riskCoins(player))
        return loss.filterNot { destroyInWilderness(player, it.id) }
    }
}
