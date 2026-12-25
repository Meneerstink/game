package gg.rsmod.plugins.content.activity.tempoross

import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction
import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency
import gg.rsmod.plugins.content.mechanics.shops.ItemCurrency
import gg.rsmod.plugins.content.skills.fishing.FishingItems

// Tempoross and the Ruins of Unkah. The fight is in TemporossFight.kt, the rest beside it; ids are OSRS ids through BossIds.

val TEMPOROSS_TICK = TimerKey()

fun fight(player: Player): TemporossFight? = Tempoross.coveOf(player)?.fight

/** The npc as he stands there now: the captains and the pools take another form without becoming another npc. */
fun talk(player: Player, key: String) = UnkahTalk.start(player, key, player.getInteractingNpc().getTransform(player))

fun npcOption(osrsNpc: Int, option: String, logic: Plugin.() -> Unit) = BossIds.npc(osrsNpc)?.let { on_npc_option(it, option, logic = logic) }

fun locOption(osrsLoc: Int, option: String, from: Int = -1, logic: Plugin.() -> Unit) =
    BossIds.loc(osrsLoc)?.let { on_obj_option(it, option, lineOfSightDistance = from, logic = logic) }

if (Tempoross.ready()) {
    on_world_init {
        world.timers[TEMPOROSS_TICK] = 1
        // The storm hurts nobody, but nobody helps from outside either.
        ActivityRestrictions.register { player, action ->
            if (action == RestrictedAction.SUMMON && Tempoross.coveOf(player) != null) "You can't summon familiars here." else null
        }
    }

    on_timer(TEMPOROSS_TICK) {
        world.timers[TEMPOROSS_TICK] = 1
        Tempoross.tick(world)
    }

    on_login { Tempoross.login(player) }

    on_logout { Tempoross.logout(player) }

    // ---- the Ruins of Unkah ----

    val people = listOf(
        10584 to (3133 to 2842), 10583 to (3153 to 2840), 10611 to (3149 to 2843), 10605 to (3153 to 2831), 10604 to (3138 to 2841),
        10613 to (3169 to 2838), 10614 to (3161 to 2839), 10615 to (3167 to 2852), 10616 to (3162 to 2843), 10617 to (3155 to 2819),
        10618 to (3159 to 2847), 10612 to (3160 to 2850), 10606 to (3173 to 2856), 10607 to (3171 to 2831), 10608 to (3174 to 2846),
        10609 to (3176 to 2831), 10610 to (3271 to 3144),
    )
    for ((npc, at) in people) BossIds.npc(npc)?.let { spawn_npc(npc = it, x = at.first, z = at.second, walkRadius = 0, direction = Direction.SOUTH) }
    BossIds.loc(TemporossRewards.POOL)?.let { spawn_obj(obj = it, x = 3150, z = 2832, type = 10, rot = 1) }

    npcOption(TemporossLobby.PUDI, "talk-to") { talk(player, if (player.attr[Tempoross.MET_PUDI] == true) "pudi.again" else "pudi.first") }
    for ((npc, key) in listOf(10584 to "dudi", 10611 to "nathwood", 10610 to "sathwood", 10613 to "gita", 10618 to "ishmael", 10612 to "retired", 10605 to "pool")) {
        npcOption(npc, "talk-to") { talk(player, key) }
    }
    for ((npc, name) in listOf(10604 to "sailor", 10614 to "taiman", 10615 to "koanee", 10616 to "timallus", 10617 to "lauretta")) {
        npcOption(npc, "talk-to") { UnkahTalk.startMet(player, name, player.getInteractingNpc().id) }
    }
    for (angler in 10606..10609) npcOption(angler, "talk-to") { talk(player, "angler") }

    npcOption(10610, "ferry") { TemporossLobby.toUnkah(player) }
    npcOption(10611, "ferry") { TemporossLobby.toAlKharid(player) }
    npcOption(10612, "exchange") { player.queue { with(TemporossRewards) { exchange() } } }
    npcOption(10605, "take-net") { TemporossRewards.takeNet(player) }
    npcOption(10605, "trade") { player.openShop(UnkahTalk.FLAKES_SHOP) }
    npcOption(10618, "trade") { player.openShop(UnkahTalk.FISH_SHOP) }

    locOption(TemporossLobby.FERRY, "board") {
        if (player.tile in TemporossLobby.ZONE) TemporossLobby.toAlKharid(player) else TemporossLobby.toUnkah(player)
    }
    // It hangs from the ship, one tile of water away from the dock.
    locOption(TemporossLobby.LADDER, "climb", from = 2) { TemporossLobby.climb(player, announce = true) }
    locOption(TemporossLobby.LADDER, "quick-climb", from = 2) { TemporossLobby.climb(player, announce = false) }
    locOption(TemporossLobby.LADDER, "solo-start", from = 2) { TemporossLobby.soloStart(player) }
    locOption(41314, "view") { Tempoross.stats(player) }

    locOption(TemporossRewards.POOL, "net") { TemporossRewards.search(player, player.getInteractingGameObj(), 1) }
    locOption(TemporossRewards.POOL, "big-search") { TemporossRewards.search(player, player.getInteractingGameObj(), 5) }
    locOption(TemporossRewards.POOL, "check") { TemporossRewards.check(player) }

    on_item_option(Tempoross.CASKET, "open") { TemporossRewards.openCasket(player, player.getInteractingItemSlot()) }

    // Three pumps; their options differ, their work does not.
    listOfNotNull(BossIds.loc(41000)?.let { it to "use" }, BossIds.loc(41004)?.let { it to "fill-bucket" }, 73749 to "use").forEach { (pump, option) ->
        on_obj_option(pump, option) { TemporossStations.pump(player, player.getInteractingGameObj()) }
        on_item_on_obj(obj = pump, item = Items.BUCKET) { TemporossStations.pump(player, player.getInteractingGameObj()) }
    }

    // ---- the cove ----

    for (supply in TemporossStations.SUPPLIES) {
        locOption(supply.loc, "take") { TemporossStations.take(player, supply, 1) }
        if (supply.item == Items.BUCKET) {
            locOption(supply.loc, "take-5") { TemporossStations.take(player, supply, 5) }
            locOption(supply.loc, "take-10") { TemporossStations.take(player, supply, 10) }
            locOption(supply.loc, "take-x") { TemporossStations.takeSome(player, supply) }
        }
    }

    for (spot in listOf(TemporossStations.SPOT_NORTH, TemporossStations.SPOT_SOUTH, TemporossStations.SPOT_JUMPING)) {
        npcOption(spot, "harpoon") { fight(player)?.stations?.fish(player, player.getInteractingNpc()) }
    }
    // A click on an npc that took another form arrives under the id it was spawned with, here the closed pool: that one has no option of its own.
    BossIds.npc(TemporossStations.POOL_INACTIVE)?.let { pool -> on_npc_option(pool, 1) { fight(player)?.stations?.fishPool(player, player.getInteractingNpc()) } }

    for (crate in TemporossStations.CRATES) {
        npcOption(crate.npc, "fill") { fight(player)?.stations?.load(player, player.getInteractingNpc()) }
        npcOption(crate.npc, "check-ammo") { fight(player)?.stations?.checkAmmo(player, player.getInteractingNpc()) }
        Tempoross.FISH.forEach { fish -> BossIds.npc(crate.npc)?.let { on_item_on_npc(item = fish, npc = it) { fight(player)?.stations?.load(player, player.getInteractingNpc()) } } }
    }

    locOption(TemporossStations.SHRINE, "cook-at") { fight(player)?.stations?.cook(player, player.getInteractingGameObj()) }
    BossIds.loc(TemporossStations.SHRINE)?.let { shrine -> on_item_on_obj(obj = shrine, item = Tempoross.RAW) { fight(player)?.stations?.cook(player, player.getInteractingGameObj()) } }

    for (whole in TemporossStations.TETHERS.map { it.whole }.distinct()) locOption(whole, "tether") { fight(player)?.stations?.tether(player, player.getInteractingGameObj()) }
    for (broken in TemporossStations.TETHERS.map { it.broken }) locOption(broken, "repair") { fight(player)?.stations?.repair(player, player.getInteractingGameObj()) }

    npcOption(TemporossFight.FIRE, "douse") { douse(player) }
    BossIds.npc(TemporossFight.FIRE)?.let { on_item_on_npc(item = Items.BUCKET_OF_WATER, npc = it) { douse(player) } }

    // The captains and mates: Forfeit during the fight, Leave after a win.
    for ((npc, won, key) in listOf(Triple(10585, 10586, "pudi"), Triple(10587, 10588, "dudi"), Triple(10593, 10595, "deri"), Triple(10596, 10597, "peri"))) {
        npcOption(npc, "talk-to") { talk(player, if (fight(player)?.won == true) "$key.coveWon" else "$key.cove") }
        npcOption(won, "talk-to") { talk(player, "$key.coveWon") }
        npcOption(npc, "forfeit") { leaveCove(player) }
        npcOption(won, "leave") { leaveCove(player) }
    }
}

on_command("tempoross", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    val number = args.getOrNull(1)?.toIntOrNull()
    val fight = fight(player)
    when (args.getOrNull(0)) {
        "permits" -> player.attr[Tempoross.PERMITS] = (number ?: 1).coerceIn(0, Tempoross.MAX_PERMITS)
        "energy" -> fight?.damageEnergy(number ?: fight.energy)
        "essence" -> fight?.damageEssence(number ?: fight.essence)
        "points" -> fight?.addPoints(player, number ?: 2000)
        "wave" -> fight?.wave()
        "lightning" -> fight?.lightning()
        "torrent" -> fight?.torrent()
        "storm" -> fight?.raiseStorm(number ?: 300)
        else -> player.message("::tempoross permits|energy|essence|points|wave|lightning|torrent|storm [number]")
    }
    fight?.let { player.message("Tempoross: ${it.phase}, tick ${it.ticks}, energy ${it.energy}/${it.maxEnergy}, essence ${it.essence}/${it.maxEssence}, storm ${it.storm}, fires ${it.fires.size}") }
}

fun douse(player: Player) {
    Tempoross.untether(player)
    fight(player)?.douse(player, player.getInteractingNpc())
}

fun leaveCove(player: Player) {
    val fight = fight(player) ?: return
    if (fight.won == true) return fight.sendHome(player)
    player.queue {
        messageBox("You will receive no reward if you leave now.")
        if (options("Yes, I really want to leave.", "No, I don't want to leave.", title = "Leave the fight?") == 1) fight(player)?.sendHome(player)
    }
}

// Harpoonfish never leave the cove (Wiki); dropped ones would.
Tempoross.FISH.forEach { fish ->
    can_drop_item(fish) {
        player.message("You put the fish back into the sea.")
        player.inventory.remove(fish)
        false
    }
}

// ---- the shops (OSRS Wiki, read 25-12) ----

create_shop(UnkahTalk.FLAKES_SHOP, purchasePolicy = PurchasePolicy.BUY_NONE, currency = ItemCurrency(FishingItems.SPIRIT_FLAKES, "spirit flake", "spirit flakes"), stockType = StockType.INFINITE, containsSamples = false) {
    items[0] = ShopItem(FishingItems.FISH_BARREL, amount = 10, sellPrice = 6000)
    items[1] = ShopItem(Tempoross.TACKLE_BOX, amount = 10, sellPrice = 6000)
}

create_shop(UnkahTalk.FISH_SHOP, purchasePolicy = PurchasePolicy.BUY_STOCK, currency = CoinCurrency(), containsSamples = false) {
    val stock = listOf(
        Items.SMALL_FISHING_NET to 5, Items.FISHING_ROD to 5, Items.FLY_FISHING_ROD to 5, Items.HARPOON to 2, Items.LOBSTER_POT to 2,
        Items.FISHING_BAIT to 1500, Items.FEATHER to 1000, Items.RAW_SHRIMPS to 0, Items.RAW_SARDINE to 200, Items.RAW_HERRING to 0,
        Items.RAW_ANCHOVIES to 0, Items.RAW_TROUT to 0, Items.RAW_PIKE to 0, Items.RAW_SALMON to 0, Items.RAW_TUNA to 0,
        Items.RAW_LOBSTER to 0, Items.RAW_SWORDFISH to 0,
    )
    stock.forEachIndexed { i, (item, amount) -> items[i] = ShopItem(item, amount = amount) }
}
