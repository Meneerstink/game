package gg.rsmod.plugins.content.mechanics.death

import gg.rsmod.game.model.attr.KILLER_ATTR
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.service.log.LoggerService
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.persistNow

/**
 * Wires the shared death-resolution model ([DeathResolver] /
 * [DeathItemRiskCalculator]) and execution layer ([DeathExecutor]) into the
 * existing [gg.rsmod.game.action.PlayerDeathAction] pre-death hook. A PvM death's lost
 * items go to the victim's gravestone ([Gravestone]); Death's Office, the coffer and the
 * gravestone screens live in `deaths_office.plugin.kts`.
 *
 * Owner 2026-09-26 rules: [DeathRules] (keep 1 with Protect Item), [UntradeableDeathProtection] (level-20 rule, Trouver
 * broken/mangled, rune pouch) and a free gravestone for everything lost on a PvM death.
 */
on_player_pre_death {
    val victim = player
    try {
        resolveDeath(victim)
    } finally {
        // Audit X-01: the familiar is despawned here, AFTER a PvP death handed its cargo to the killer
        // (a separate pre-death hook in familiar.plugin.kts had no defined order relative to this one).
        // A safe minigame death costs nothing: cargo still in the familiar is rescued fee-free.
        gg.rsmod.plugins.content.skills.summoning.Familiar.ownerDeath(victim, safeDeath = SafeDeath.isSafe(victim))
    }
}

fun resolveDeath(victim: Player) {
    // A Deadman 7-second countdown (logout, teleport, a Death's Domain entrance) never completes during the death animation:
    // combat hits already cancel it, and poison, venom or scenery damage cancel it here.
    if (gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction.isActive(victim)) {
        gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction.cancel(victim, "Your action was cancelled.")
    }
    // Audit X-02: items "checked" on the price checker leave the inventory; put them back first so they
    // take part in the death like every other carried item.
    gg.rsmod.plugins.content.inter.pricecheck.PriceChecker.close(victim)
    gg.rsmod.plugins.content.activity.party_room.PartyRoom.close(victim)
    // RUNELITE-PLUGINS-12/10 PvP Performance Tracker: every death ends the fight (lost for the victim, won for the player who
    // killed it) - also a safe-minigame death and an alt/staff kill that earns nothing (the tracker measures the fight, not loot).
    gg.rsmod.plugins.content.mechanics.hud.PvpPerformance.died(victim, DeathResolver.resolveKiller(victim))
    if (SafeDeath.isSafe(victim)) {
        // Safe minigame death: no item loss, no recovery, no killer compensation. A live casino round is settled and
        // paid like any other ending of the round (bug search 2026-10-02, see casinoCoins below).
        val casino = gg.rsmod.plugins.content.activity.casino.Casino.settleForDeath(victim)
        if (casino > 0) gg.rsmod.plugins.content.activity.casino.CasinoWallet.deposit(victim, casino)
        return
    }
    val world = victim.world
    // OSRS Item Retrieval Service: another unsafe death permanently loses the old deathbank.
    gg.rsmod.plugins.content.areas.watson.MimicRecovery.clear(victim)
    gg.rsmod.plugins.content.bosses.BossRetrieval.clear(victim)
    gg.rsmod.plugins.content.areas.watson.MimicEncounter.settleDeath(victim)
    // DamageMap normally contains the player (including familiar damage credited to its owner).
    // If an NPC/environmental hit lands after a live PvP hit, use the shared aggressor window so
    // the death remains player-caused instead of silently falling back to PvM recovery.
    // Audit X-04: a killer who is no longer online is never credited (DeathResolver.resolveKiller).
    val playerKiller = DeathResolver.resolveKiller(victim)
    // N513 / N503 D10 (owner 2026-11-01): killed by your own alt (same address) or with a staff account involved, nothing goes to the
    // killer: the death is handled as a monster death - your items go to your own gravestone (the 3-item rule applies), nothing breaks.
    val abuseKill = playerKiller != null && gg.rsmod.plugins.content.mechanics.pvp.ValidPkKill.abuseKill(playerKiller, victim)
    if (abuseKill) {
        playerKiller!!.message("<col=ef1020>This kill gives you nothing: both accounts play from the same address, or a staff account was involved.")
        gg.rsmod.plugins.content.mechanics.pvp.emblem.EmblemLog.write("ABUSE_KILL", victim, "killer" to playerKiller.username, "victim" to victim.username, "rule" to "items to the victim's gravestone")
        // AC/01: an alt kill (same IP/PC) or a staff-involved kill is flagged for the moderators too.
        gg.rsmod.game.service.world.StaffAlerts.world.suspiciousKill(world, playerKiller.username, victim.username, "ABUSE_KILL", "same address or staff account")
    }
    val killer = if (abuseKill) null else playerKiller
    // Audit D-06: kill grace is granted once, by DeathExecutor, for a resolved PvP death only.

    val logger = world.getService(LoggerService::class.java, searchSubclasses = true)

    // Audit D-09: a skulled player killed by a city guard is not rescued by Death's Domain - the items are
    // at risk exactly like a PvP death without a player killer (public ground loot).
    val killedBySkulledGuard =
        killer == null && gg.rsmod.plugins.content.mechanics.pvp.PvpSkull.isSkulled(victim) &&
            (victim.attr[KILLER_ATTR]?.get() as? gg.rsmod.game.model.entity.Npc)
                ?.let { gg.rsmod.plugins.content.mechanics.pvp.CityGuards.isGuard(it) } == true
    val contextOverride = if (gg.rsmod.plugins.content.areas.watson.MimicEncounter.inArena(victim)) DeathContext.PVM_SAFE
        // A death in the finale is a PvP death, also in the fog: everything falls where he died.
        else if (killedBySkulledGuard || gg.rsmod.plugins.content.activity.deadman_finale.DeadmanFinale.isPlaying(victim)) DeathContext.WILDERNESS_PVP else if (abuseKill) DeathContext.PVM_SAFE else null

    val pvpDeath = (contextOverride ?: DeathResolver.resolveContext(victim, killer)) == DeathContext.WILDERNESS_PVP
    // Everything the victim carried before the death takes it counts as earned for Perdu's Lost Property.
    PerduLostProperty.observe(victim)
    PvpDeathBreakables.crumbleUsedAmulets(victim)
    // SALVE-EI-DOOD 06: a PvM death takes the Ring of wealth (i) imbue too - 50,000 coins to the gravestone (only once per death).
    val wealthImbueCoins =
        if (!pvpDeath && victim.attr[gg.rsmod.game.model.attr.DEATH_LOOT_RESOLVED_ATTR] != true) PvpDeathBreakables.stripWealthImbuePvm(victim) else 0
    // PROJECT48 S65: the Guardian Angel's extra kept item is part of the resolution below; the sigil is consumed once the death ran.
    val guardianAngel = pvpDeath &&
        gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.effective(victim, gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil.THE_GUARDIAN_ANGEL)
    // DOOD-HOUDEN-WENS/12+16 (owner 06-12): every carried sigil is lost - the attuned ones become plain sigils first (attunement ends),
    // so the killer or the gravestone gets an ordinary sigil. The Guardian Angel's extra keep was read above, before it ended.
    val droppedSigils = gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.dropCarriedAttunements(victim)
    // Owner 2026-09-26: Protect Item keeps 1 item (skull irrelevant), ranked by guide price / untradeable repair price.
    val resolved =
        DeathResolver.resolve(
            victim = victim,
            killer = killer,
            valueProvider = DeathRules.rankValue(world),
            contextOverride = contextOverride,
            guardianKeep = if (guardianAngel) 1 else 0,
        )
    // The OSRS level-20 rule reads the death tile (the same tile the Items Kept on Death screen and the risk skull read).
    val deepWilderness = pvpDeath && DeathRules.deepWilderness(victim.tile)
    val (stripped, droppedLostAmmo) = QuiverDeathRules.stripLost(gg.rsmod.plugins.content.items.osrs.AbyssalTentacle.degradeLost(resolved))
    val (afterConversions, converting) = PvpDeathBreakables.split(stripped)
    val (result, untradeables) = UntradeableDeathProtection.splitPvp(world.definitions, afterConversions, deepWilderness)
    // OSRS: "In instanced areas, the Gravestone will aim to appear outside the instance where its owner can loot it."
    val graveTile = GraveLocations.graveTile(victim)
    // N522 (OSRS Revenant Caves): a death inside the caves, or a player kill anywhere in the Wilderness, costs the paid entrance fee;
    // a player killer gets the 100,000 coins as loot (OSRS Wiki "Revenant Caves").
    val revenantFeeCoins = gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveFee.onDeath(victim, if (pvpDeath) killer else null) +
        // N522 bundle 4a: the Wilderness boss lair fee - lost to a player kill before leaving the Wilderness, dropped for the killer.
        gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessLairs.onDeath(victim, if (pvpDeath) killer else null)
    val executed =
        DeathExecutor.execute(
            world = world,
            result = result,
            logger = logger,
            graveTile = graveTile,
            // Owner 2026-09-18 (#6): converted killer loot (repair coins, uncharged staves, ornament kits, quiver ammo, rune
            // pouch runes) joins the lost stacks in the SAME loot-key plan instead of being spawned beside the key. Without a
            // player killer (a skulled player killed by a guard) it all becomes public ground loot like the rest.
            extraPvpLoot = {
                val converted = mutableListOf<Item>()
                // Audit X-01 / owner 2026-10-31 23:4x: what the familiar or the upgraded pet that is out carries is the killer's
                // (unprotected PvP loot) - taken first, before the pet itself leaves for the gravestone below.
                val cargo = gg.rsmod.plugins.content.skills.summoning.BeastOfBurden.takeAllCargo(victim)
                // Owner Q14=A (2026-10-06): a conversion's victim share (Menaphite ornament kit, the full slayer helmet's imbue
                // parts) goes to the victim's gravestone; imbue point refunds are credited inside execute. N503 D13/D14: so do
                // the carried pets, burden trinkets and kits, and the pet that is out.
                val toGrave = mutableListOf<Item>()
                PvpDeathBreakables.execute(world, result, converting, toGrave = { toGrave += it }) { converted += it }
                // DOOD-HOUDEN-WENS/07: the pet that is out and a converted item's ornament kit stay with the victim (inventory, else
                // bank); only the other victim shares (imbue parts, ...) still go to the gravestone.
                gg.rsmod.plugins.content.skills.summoning.Pets.takeFollowerForDeath(victim)?.let { toGrave += it }
                val (keptShares, graveShares) = toGrave.partition { DeathRules.alwaysKept(it.id) }
                DeathExecutor.graveForPvpVictim(victim, graveShares + keptShares.filterNot { DeathExecutor.keepWithVictim(victim, it) }, graveTile, logger)
                converted += UntradeableDeathProtection.execute(victim, untradeables)
                if (resolved.itemRisk.lost.any { it.item.id == gg.rsmod.plugins.content.activity.tempoross.Tempoross.TACKLE_BOX }) {
                    converted += gg.rsmod.plugins.content.skills.fishing.TackleBox.lostToKiller(victim)
                }
                val droppedProtectedAmmo = QuiverDeathRules.stripProtected(victim, result)
                converted += PvpDeathBreakables.stripProtectedEther(victim, result)
                converted += droppedProtectedAmmo
                // Audit X-01: a beast of burden's cargo is unprotected PvP loot, not a free Death's Domain batch (taken above).
                DeathExecutor.ExtraPvpLoot.of(
                    lost = droppedLostAmmo + cargo + casinoCoins(victim),
                    converted = converted,
                    fees = revenantFeeCoins,
                )
            },
            // Owner 2026-09-26: on a PvM death the beast of burden's cargo goes to the gravestone with everything else - taken
            // here, before the gravestone is filled, not afterwards by the familiar's despawn. N503 D17: an upgraded pet keeps what
            // it carries (its own pack); D13: the pet itself goes to the gravestone.
            extraPvmItems = {
                // DOOD-HOUDEN-WENS/09+13 (owner 06-12 klik 'Op de grond'): what a beast of burden or an upgraded pet carries is lost on a
                // monster death too - on the ground at the gravestone tile, the victim's for 1 minute, then everyone's (OSRS
                // Annihilation "drop to the floor and become visible to everyone after 1 minute"). Replaces N503 D17 for deaths.
                val bob = gg.rsmod.plugins.content.skills.summoning.BeastOfBurden
                bob.takeAllCargo(victim).filterNot { DeathRules.destroyInWilderness(victim, it.id) }
                    .forEach { world.spawn(PvpLootTimes.groundItem(Item(it), graveTile, victim)) }
                // DOOD-HOUDEN-WENS/07: the pet itself is always kept (inventory, else bank, else the gravestone).
                val pet = gg.rsmod.plugins.content.skills.summoning.Pets.takeFollowerForDeath(victim)?.takeUnless { DeathExecutor.keepWithVictim(victim, it) }
                casinoCoins(victim) + listOfNotNull(pet) +
                    listOfNotNull(wealthImbueCoins.takeIf { it > 0 }?.let { Item(gg.rsmod.plugins.api.cfg.Items.COINS_995, it) })
            },
        )
    if (executed && pvpDeath && killer != null) {
        // N517 / N503 D9 (owner 2026-11-01): a player killer (not an alt or staff, not a guard) - the victim gets a Deadman chest
        // (78,000 coins + a Deadman's skull), at most one an hour (PvpRespawnChest).
        gg.rsmod.plugins.content.starter.PvpRespawnChest.grant(victim)
    }
    // DOOD-HOUDEN-WENS/16 (owner 06-12 'Sigil gaat ook weg'): a carried Guardian Angel was lost with the other carried sigils above; one
    // attuned from the bank is used up here (Sigils.consume).
    val guardian = gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil.THE_GUARDIAN_ANGEL
    if (executed && guardianAngel &&
        (guardian in droppedSigils || gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.consume(victim, guardian))
    ) {
        gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilFx.guardianAngel(victim)
        victim.message("<col=ef1020>Your Sigil of the Guardian Angel is lost. It saved one more of your items.")
    }
    if (executed && droppedSigils.isNotEmpty()) {
        victim.message("<col=ef1020>Your attunement to " + droppedSigils.joinToString(", ") { it.label } + " has ended: the sigil was lost with your items.")
    }
    if (executed) {
        // Audit X-05: persist the transfer at once, like trades do - a crash before the next autosave
        // would otherwise give the victim everything back while the killer keeps the loot.
        victim.persistNow()
        killer?.persistNow()
    }
}

/**
 * Bug search 2026-10-02: a live casino round (Mines, Blackjack, a Flower Poker match being planted) holds coins outside
 * the inventory, so they were never at risk - a player about to die put them on a hand and finished it after respawning.
 * The round is settled at its current value inside the death resolution, like a beast of burden's cargo, and the coins
 * join the lost items: the killer's loot on a PvP death, the gravestone on a PvM death. Called from DeathExecutor's
 * extras, which run once per death (a second death call returns before them, so nothing is settled twice).
 */
fun casinoCoins(victim: Player): List<Item> =
    gg.rsmod.plugins.content.activity.casino.CasinoWallet.coinStacks(
        gg.rsmod.plugins.content.activity.casino.Casino.settleForDeath(victim),
    )

/*
 * Owner 2026-09-26: the old "reclaim" command is gone - like OSRS, items come back only from the gravestone or from Death
 * in Death's Office. Typing it only says where to go.
 */
on_command("reclaim") {
    player.message("Your items are in your gravestone. If it has collapsed, Death's Office has the items that can't be traded.")
}

// Owner 2026-10-24: items that broke before the OSRS "(broken)" items existed (a hidden mark) become those items at login.
on_login {
    val changed = BrokenItemMigration.migrate(player)
    if (changed > 0) player.message("$changed of your broken items now show as broken. Perdu at the Grand Exchange can repair them.")
}
