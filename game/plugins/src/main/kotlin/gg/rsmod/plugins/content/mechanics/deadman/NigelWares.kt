package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.model.attr.PointBalance
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.items.osrs.CrystalColours
import gg.rsmod.plugins.content.items.osrs.FunnyGear
import gg.rsmod.plugins.content.items.osrs.OsrsBootsCapes
import gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades
import gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons as M
import gg.rsmod.plugins.content.items.osrs.SlayerHelmColours
import gg.rsmod.plugins.content.mechanics.deadman.items.DmmItems
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.mechanics.store.UsefulItems
import gg.rsmod.plugins.content.mechanics.prayer.PrayerScrolls

/**
 * SPELER-20261210-9/06 (owner 13-12: 'Winkel bij Nigel' + '5.000 punten'): the Deadeye and Mystic Vigour prayer scrolls. OSRS gets them
 * from the Royal Titans, which this server does not have.
 * 07 (owner 13-12: 'Nigel, 500.000 coins'): a crystal of an elven clan, the OSRS price of Prifddinas. All or nothing, in the order of [SigilStore.buy].
 */
object NigelWares {
    const val SCROLL_PRICE = 5_000
    const val CRYSTAL_PRICE = 500_000
    private val POINTS = StoreCatalogue.Currency.DEADMAN.attr

    enum class Result { OK, ALREADY_LEARNED, NOT_ENOUGH, NO_SPACE, NO_HELMET, NO_ITEM }

    /**
     * OSRS-ONTBREKEND-2012 rule (owner 20-12): an OSRS item whose OSRS source this server does not have is sold at Nigel for
     * Deadman Points. SPELER-20261219-8 (owner ::bug 'hueyl coat hides improteren de range armour'): the Hueycoatl hide armour
     * (OSRS 30073/30076/30079/30082, imported as 25497-25500 with the OSRS stats and 70 Ranged / 40 Defence) is crafted in OSRS
     * from Hueycoatl hides (coif 2, body 3, chaps 2, vambraces 1) and the Hueycoatl is not on this server. Price: 1,500 points
     * per hide the OSRS recipe uses. Tradeable as in OSRS.
     * AUDIT-KEUZES-2612/3 + 4 (owner 28-12 "Volg alle 8 adviezen"): what the world gives itself now left this list - Abyssal bludgeon (Abyssal
     * Sire), Guardian boots and Granite hammer (Grotesque Guardians), Mystic (dusk) (Brimstone chest), Xerician (Kourend) - and so did the
     * Sunlight spear (taken out of OSRS). The Granite boots stay: only the Fossil Island wyverns drop them and those are not here.
     */
    enum class Gear(val item: Int, val price: Int, val named: String, val extra: Int? = null, val amount: Int = 1) {
        HUEYCOATL_HIDE_COIF(25497, 3_000, "Hueycoatl hide coif"),
        HUEYCOATL_HIDE_BODY(25498, 4_500, "Hueycoatl hide body"),
        HUEYCOATL_HIDE_CHAPS(25499, 3_000, "Hueycoatl hide chaps"),
        HUEYCOATL_HIDE_VAMBRACES(25500, 1_500, "Hueycoatl hide vambraces"),
        // OSRS-ONTBREKEND-2012/07 + 08 ([OsrsBootsCapes]): no Fossil Island wyverns, araxytes, Myths'
        // Guild, Soul Wars or music cape route here. Prices (ours, logged on the bug): by the OSRS effort of the source.
        GRANITE_BOOTS(OsrsBootsCapes.GRANITE_BOOTS, 1_000, "Granite boots"),
        ARANEA_BOOTS(OsrsBootsCapes.ARANEA_BOOTS, 3_000, "Aranea boots"),
        MYTHICAL_CAPE(OsrsBootsCapes.MYTHICAL_CAPE, 1_000, "Mythical cape"),
        SOUL_CAPE(OsrsBootsCapes.SOUL_CAPE, 2_500, "Soul cape"),
        // OSRS: Olaf sells the Music cape with its hood.
        MUSIC_CAPE(OsrsBootsCapes.MUSIC_CAPE, 2_500, "Music cape", extra = OsrsBootsCapes.MUSIC_HOOD),
        // OSRS-ONTBREKEND-2012/05 ([OsrsRaidUpgrades]): no Theatre of Blood (Justiciar) here.
        JUSTICIAR_FACEGUARD(OsrsRaidUpgrades.JUSTICIAR_FACEGUARD, 8_000, "Justiciar faceguard"),
        JUSTICIAR_CHESTGUARD(OsrsRaidUpgrades.JUSTICIAR_CHESTGUARD, 8_000, "Justiciar chestguard"),
        JUSTICIAR_LEGGUARDS(OsrsRaidUpgrades.JUSTICIAR_LEGGUARDS, 8_000, "Justiciar legguards"),
        // OSRS-ONTBREKEND-2012/03: no Doom of Mokhaiotl here - the Eye of Ayak (uncharged; charge it with runes) for 10,000.
        EYE_OF_AYAK(OsrsRaidUpgrades.EYE_OF_AYAK_UNCHARGED, 10_000, "Eye of Ayak"),
        // OSRS-ONTBREKEND-2012/01 ([gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons]): no Theatre of Blood, Gauntlet,
        // Kurask drop table, DT2 bosses, LMS or Varlamore/league content here. Prices (ours, logged on the bug):
        // by the OSRS effort of the source. Scythes come uncharged (charge with a vial of blood + blood runes); Saeldor and the halberd do not degrade here.
        SARADOMINS_BLESSED_SWORD(M.SARADOMINS_BLESSED_SWORD, 6_000, "Saradomin's blessed sword"),
        SARAS_BLESSED_SWORD_FULL(M.SARAS_BLESSED_SWORD_FULL, 6_000, "Sara's blessed sword (full)"),
        GHRAZI_RAPIER(M.GHRAZI_RAPIER, 12_000, "Ghrazi rapier"),
        HOLY_GHRAZI_RAPIER(M.HOLY_GHRAZI_RAPIER, 12_500, "Holy ghrazi rapier"),
        SCYTHE_OF_VITUR(M.SCYTHE_OF_VITUR_UNCHARGED, 20_000, "Scythe of vitur"),
        HOLY_SCYTHE_OF_VITUR(M.HOLY_SCYTHE_OF_VITUR_UNCHARGED, 20_500, "Holy scythe of vitur"),
        SANGUINE_SCYTHE_OF_VITUR(M.SANGUINE_SCYTHE_OF_VITUR_UNCHARGED, 21_000, "Sanguine scythe of vitur"),
        BLADE_OF_SAELDOR(M.BLADE_OF_SAELDOR, 8_000, "Blade of saeldor"),
        BLADE_OF_SAELDOR_C1(M.BLADE_OF_SAELDOR_C[0], 8_500, "Blade of saeldor (c)"),
        BLADE_OF_SAELDOR_C2(M.BLADE_OF_SAELDOR_C[1], 8_500, "Blade of saeldor (c) Ithell"),
        BLADE_OF_SAELDOR_C3(M.BLADE_OF_SAELDOR_C[2], 8_500, "Blade of saeldor (c) Iorwerth"),
        BLADE_OF_SAELDOR_C4(M.BLADE_OF_SAELDOR_C[3], 8_500, "Blade of saeldor (c) Trahaearn"),
        BLADE_OF_SAELDOR_C5(M.BLADE_OF_SAELDOR_C[4], 8_500, "Blade of saeldor (c) Cadarn"),
        BLADE_OF_SAELDOR_C6(M.BLADE_OF_SAELDOR_C[5], 8_500, "Blade of saeldor (c) Crwys"),
        BLADE_OF_SAELDOR_C7(M.BLADE_OF_SAELDOR_C[6], 8_500, "Blade of saeldor (c) Meilyr"),
        BLADE_OF_SAELDOR_C8(M.BLADE_OF_SAELDOR_C[7], 8_500, "Blade of saeldor (c) Amlodd"),
        ZAMORAKIAN_HASTA(M.ZAMORAKIAN_HASTA, 3_000, "Zamorakian hasta"),
        DRAGON_HASTA(M.DRAGON_HASTA, 4_000, "Dragon hasta"),
        DRAGON_HASTA_P(M.DRAGON_HASTA_P, 4_000, "Dragon hasta(p)"),
        DRAGON_HASTA_P_PLUS(M.DRAGON_HASTA_P_PLUS, 4_000, "Dragon hasta(p+)"),
        DRAGON_HASTA_P_PLUS_PLUS(M.DRAGON_HASTA_P_PLUS_PLUS, 4_000, "Dragon hasta(p++)"),
        DRAGON_HASTA_KP(M.DRAGON_HASTA_KP, 4_500, "Dragon hasta(kp)"),
        DRAGON_SWORD(M.DRAGON_SWORD, 2_500, "Dragon sword"),
        GRANITE_LONGSWORD(M.GRANITE_LONGSWORD, 1_500, "Granite longsword"),
        CRYSTAL_HALBERD(M.CRYSTAL_HALBERD, 5_000, "Crystal halberd"),
        SOULREAPER_AXE(M.SOULREAPER_AXE, 10_000, "Soulreaper axe"),
        VESTAS_BLIGHTED_LONGSWORD(M.VESTAS_BLIGHTED_LONGSWORD, 6_000, "Vesta's blighted longsword"),
        LEAF_BLADED_BATTLEAXE(M.LEAF_BLADED_BATTLEAXE, 2_000, "Leaf-bladed battleaxe"),
        ARKAN_BLADE(M.ARKAN_BLADE, 3_000, "Arkan blade"),
        EARTHBOUND_TECPATL(M.EARTHBOUND_TECPATL, 2_000, "Earthbound tecpatl"),
        INFERNAL_TECPATL(M.INFERNAL_TECPATL, 8_000, "Infernal tecpatl"),
        GLACIAL_TEMOTLI(M.GLACIAL_TEMOTLI, 2_000, "Glacial temotli"),
        SULPHUR_BLADES(M.SULPHUR_BLADES, 2_500, "Sulphur blades"),
        SUNSPEAR(M.SUNSPEAR, 6_000, "Sunspear"),
        // LIJST 24-12 point 4 ([gg.rsmod.plugins.content.skills.fishing.FishingItems]): no Fishing Trawler rewards, Tempoross or
        // crystal tool seed (Gauntlet) here. Prices (ours): by the OSRS effort of the source; the flakes come per 500.
        ANGLER_HAT(gg.rsmod.plugins.content.skills.fishing.FishingItems.ANGLER_HAT, 400, "Angler hat"),
        ANGLER_TOP(gg.rsmod.plugins.content.skills.fishing.FishingItems.ANGLER_TOP, 600, "Angler top"),
        ANGLER_WADERS(gg.rsmod.plugins.content.skills.fishing.FishingItems.ANGLER_WADERS, 500, "Angler waders"),
        ANGLER_BOOTS(gg.rsmod.plugins.content.skills.fishing.FishingItems.ANGLER_BOOTS, 300, "Angler boots"),
        FISH_BARREL(gg.rsmod.plugins.content.skills.fishing.FishingItems.FISH_BARREL, 1_500, "Fish barrel"),
        SPIRIT_FLAKES(gg.rsmod.plugins.content.skills.fishing.FishingItems.SPIRIT_FLAKES, 250, "Spirit flakes (500)", amount = 500),
        CRYSTAL_HARPOON(gg.rsmod.plugins.content.skills.fishing.FishingItems.CRYSTAL_HARPOON, 4_000, "Crystal harpoon"),
        // AUDIT-KLEIN-2312: OSRS sells the bags in the Motherlode Mine, which is not in this world. Price ours, below the fish barrel.
        COAL_BAG(gg.rsmod.plugins.content.skills.mining.MiningBags.COAL_BAG, 1_000, "Coal bag"),
        GEM_BAG(gg.rsmod.plugins.content.skills.mining.MiningBags.GEM_BAG, 1_000, "Gem bag"),
        // WENS-POTION-BARREL-2412: OSRS sells it for Mastering Mixology resin, which this world does not have. Price ours.
        CHUGGING_BARREL(gg.rsmod.plugins.content.items.potion.ChuggingBarrel.LOOSE, 5_000, "Chugging barrel"),
        // HANDIG-0101 (owner 2027-01-01): both at Nigel, the crystals one at a time; prices are proposals. The ring comes with its five charges.
        RING_OF_WEALTH_I(DmmItems.RING_OF_WEALTH_I_CHARGED.first(), UsefulItems.RING_OF_WEALTH_I, "Ring of wealth (i)"),
        ESCAPE_CRYSTAL(DmmItems.ESCAPE_CRYSTAL, UsefulItems.ESCAPE_CRYSTAL, "Escape crystal"),
        FIGHTER_TORSO(Items.FIGHTER_TORSO, UsefulItems.FIGHTER_TORSO, "Fighter torso"),
        FIGHTER_HAT(Items.FIGHTER_HAT, UsefulItems.PENANCE_HAT, "Fighter hat"),
        RANGER_HAT(Items.RANGER_HAT, UsefulItems.PENANCE_HAT, "Ranger hat"),
        RUNNER_HAT(Items.RUNNER_HAT, UsefulItems.PENANCE_HAT, "Runner hat"),
        HEALER_HAT(Items.HEALER_HAT, UsefulItems.PENANCE_HAT, "Healer hat"),
        RUNNER_BOOTS(Items.RUNNER_BOOTS, UsefulItems.RUNNER_BOOTS, "Runner boots"),
    }

    /**
     * OSRS-ONTBREKEND-2012/03+04: upgrades the first matching base item in the inventory in place ([OsrsRaidUpgrades.Upgrade]; a
     * charged Sanguinesti staff keeps its charges).
     */
    fun upgrade(
        player: Player,
        upgrade: OsrsRaidUpgrades.Upgrade,
    ): Result {
        val slot = (0 until player.inventory.capacity).firstOrNull { (player.inventory[it]?.id ?: -1) in upgrade.accepted } ?: return Result.NO_ITEM
        val held = player.inventory[slot] ?: return Result.NO_ITEM
        val target = upgrade.resultFor(held.id) ?: return Result.NO_ITEM
        if (!PointBalance.take(player.attr, POINTS, upgrade.price)) return Result.NOT_ENOUGH
        player.inventory[slot] = Item(target, 1).copyAttr(held)
        player.persistNow()
        return Result.OK
    }

    fun buyGear(
        player: Player,
        gear: Gear,
    ): Result {
        if (NigelRewardStore.balance(player) < gear.price) return Result.NOT_ENOUGH
        val inventory = ItemContainer(player.inventory)
        if (!DeadmanInventory.add(inventory, Item(gear.item, gear.amount))) return Result.NO_SPACE
        gear.extra?.let { if (!DeadmanInventory.add(inventory, Item(it))) return Result.NO_SPACE }
        if (!PointBalance.take(player.attr, POINTS, gear.price)) return Result.NOT_ENOUGH
        DeadmanInventory.publish(inventory, player.inventory)
        player.persistNow()
        return Result.OK
    }

    /** GRAPPIG-2912: a whole costume of [FunnyGear] at once, or nothing. */
    fun buyCostume(
        player: Player,
        costume: FunnyGear.Costume,
    ): Result {
        if (costume.items.isEmpty()) return Result.NO_ITEM
        if (NigelRewardStore.balance(player) < costume.price) return Result.NOT_ENOUGH
        val inventory = ItemContainer(player.inventory)
        if (!costume.items.all { DeadmanInventory.add(inventory, Item(it)) }) return Result.NO_SPACE
        if (!PointBalance.take(player.attr, POINTS, costume.price)) return Result.NOT_ENOUGH
        DeadmanInventory.publish(inventory, player.inventory)
        player.persistNow()
        return Result.OK
    }

    /** OSRS-ONTBREKEND-2012/09: the Slayer helmet colours whose OSRS source this server lacks ([SlayerHelmColours.Colour.nigelPrice]). */
    val HELM_COLOURS: List<SlayerHelmColours.Colour> = SlayerHelmColours.Colour.values().filter { it.head == null && it.nigelPrice > 0 }

    /** Recolours the first Slayer helmet or Slayer helmet (i) in the inventory in place (imbue kept) for Deadman Points. */
    fun recolourHelm(
        player: Player,
        colour: SlayerHelmColours.Colour,
    ): Result {
        if (colour !in HELM_COLOURS) return Result.NO_HELMET
        val slot = (0 until player.inventory.capacity).firstOrNull { (player.inventory[it]?.id ?: -1) in SlayerHelmColours.BASES } ?: return Result.NO_HELMET
        val helm = player.inventory[slot] ?: return Result.NO_HELMET
        val target = SlayerHelmColours.coloured(helm.id, colour) ?: return Result.NO_HELMET
        if (!PointBalance.take(player.attr, POINTS, colour.nigelPrice)) return Result.NOT_ENOUGH
        player.inventory[slot] = Item(target, 1).copyAttr(helm)
        player.persistNow()
        return Result.OK
    }

    fun buyScroll(
        player: Player,
        scroll: PrayerScrolls.Upgrade,
    ): Result {
        if (scroll.learned(player)) return Result.ALREADY_LEARNED
        if (NigelRewardStore.balance(player) < SCROLL_PRICE) return Result.NOT_ENOUGH
        val inventory = ItemContainer(player.inventory)
        if (!DeadmanInventory.add(inventory, Item(scroll.scroll))) return Result.NO_SPACE
        if (!PointBalance.take(player.attr, POINTS, SCROLL_PRICE)) return Result.NOT_ENOUGH
        DeadmanInventory.publish(inventory, player.inventory)
        player.persistNow()
        return Result.OK
    }

    /** The coins come from the inventory; paying the last of them frees the slot the crystal goes in. */
    fun buyCrystal(
        player: Player,
        clan: CrystalColours.Clan,
    ): Result {
        val inventory = ItemContainer(player.inventory)
        if (!inventory.remove(Items.COINS_995, CRYSTAL_PRICE, assureFullRemoval = true).hasSucceeded()) return Result.NOT_ENOUGH
        if (!DeadmanInventory.add(inventory, Item(clan.crystal))) return Result.NO_SPACE
        DeadmanInventory.publish(inventory, player.inventory)
        player.persistNow()
        return Result.OK
    }
}
