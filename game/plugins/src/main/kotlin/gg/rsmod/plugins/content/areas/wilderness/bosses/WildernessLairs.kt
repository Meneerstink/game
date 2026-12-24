package gg.rsmod.plugins.content.areas.wilderness.bosses

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.SLAYER_ASSIGNMENT
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.skills.slayer.Krystilia

/**
 * N522 bundle 4a: the OSRS Wilderness boss lairs and the Escape Caves (OsrsRegionImportTool batch silk-chasm).
 *
 * The fee - OSRS Wiki "Web Chasm" / "Escape Caves" / "Silk Chasm": "Entering the boss lairs or the entrances to the Escape Caves requires
 * players to pay a fee of 50,000 coins; this fee does not need to be brought along in the inventory, and can be deducted from the bank.
 * This fee is shared across Callisto's Den, Hunter's End, the Skeletal Tomb, Vet'ion's Rest, the Silk Chasm, the Web Chasm and the
 * Escape Caves. The fee does not need to be paid again, unless the player dies to another player without having left the Wilderness since
 * their most recent visit to a boss lair or the Escape Caves. If this happens, the fee is dropped as loot for the killer" and "Players
 * can decrease the fee by killing the six bosses; each kill in which the player deals the most damage to it reduces the fee by 10,000".
 * The prompt, its options and messages: Near Reality WildernessBossEntrance.java (the OSRS wording is in no source). The Wilderness
 * Diary requirement (DIARIES-OSRS decision 4): medium for the multi-combat lairs, hard for the singles-plus lairs
 * (Jagex 28 January 2026). An active boss task bypasses the diary requirement (Jagex 11 February 2026 for singles-plus).
 * The Escape Caves from the surface need only the fee.
 *
 * The ways: OSRS map placements (openrs2 2499) - the Silk Chasm entrance 47077 (3321,3794 rot 1), the Escape Caves' four surface caves
 * 47175 (rot 0) and their exits inside (47147 3358,10244 / 47148 3336,10287 and 3382,10287 / 47149 3361,10273); the arrival tiles and
 * the three lair-exit points in the Escape Caves: Near Reality WildernessBossEntrance / WildernessBossExit. "any player who exits within
 * 10 seconds of the previous player will arrive at the same point" (OSRS Wiki "Silk Chasm"). The surface tile when leaving the Escape
 * Caves is the tile south of the 3x3 surface cave (no source gives it).
 */
object WildernessLairs {
    // OSRS Wiki, Deadman Mode (world 345), Other disabled content and restrictions.
    const val DEADMAN_PEEK_MESSAGE = "No Peeking! It's Deadman."
    const val BASE_FEE = 50_000
    const val DISCOUNT_PER_KILL = 10_000

    const val SILK_CHASM_ENTRANCE = 63103 // OSRS 47077
    const val ESCAPE_CAVE_SURFACE = 63104 // OSRS 47175
    const val SILK_CHASM_EXIT = 63018 // OSRS 47000
    const val WEB_CHASM_ENTRANCE = 63182 // OSRS 47078 (N522 bundle 4b, Spindel)
    const val WEB_CHASM_EXIT = 63116 // OSRS 47000 in the Web Chasm (1630,11527 plane 2)
    const val ESCAPE_EXIT_1 = 63089 // OSRS 47147
    const val ESCAPE_EXIT_2 = 63090 // OSRS 47148
    const val ESCAPE_EXIT_3 = 63091 // OSRS 47149

    const val ANIM_CRAWL = 2796

    val PAID = AttributeKey<Boolean>(persistenceKey = "wildy_lair_fee_paid")
    val PAID_AMOUNT = AttributeKey<Int>(persistenceKey = "wildy_lair_fee_amount")
    val NO_WARNING = AttributeKey<Boolean>(persistenceKey = "wildy_lair_fee_no_warning")
    val DISCOUNT_KILLS = AttributeKey<Int>(persistenceKey = "wildy_lair_fee_discount")

    /** Visited a lair or the Escape Caves and not left the Wilderness since (the PvP-death condition). */
    val SINCE_VISIT = AttributeKey<Boolean>(persistenceKey = "wildy_lair_since_visit")

    /** Entered the Escape Caves from the surface: the prayer drain (cleared when leaving them). */
    val ESCAPE_DRAIN_TICKS = AttributeKey<Int>(persistenceKey = "escape_cave_surface_drain_ticks")
    /** All arrivals, including lair exits and login. Persisted so reconnecting inside cannot reset residence. */
    val ESCAPE_STAY_TICKS = AttributeKey<Int>(persistenceKey = "escape_cave_stay_ticks")
    const val ESCAPE_DWELL_GRACE_TICKS = 50 // Wiki says approximately 30 seconds; exact OSRS rate remains unmeasured (V4).

    data class Placed(val id: Int, val tile: Tile, val rot: Int)

    /**
     * The Escape Caves are open (2026-11-04). They were closed from 2026-11-02 because the screen went black inside; the cause was the
     * camera, not the map: a low camera hangs behind the 4-tile-high void walls of the narrow passages. The client now keeps the
     * camera up there (RspsCamera.areaMinPitch, client f3009f8c). False again = lair exits to the surface, no surface caves.
     */
    const val ESCAPE_CAVES_OPEN = true

    /**
     * The Escape Caves poison spider spawns (OSRS Wiki spawn list, OpenRune 2021-spawns.csv "Poison spider (Escape Caves)").
     * WILDY-BAZEN-1512/09: the Wiki tile 3381,10265 is the tile of rock loc 63095 (OSRS 47158, opcode 27 blockwalk). OSRS only
     * checks the tile a step goes TO, so its spider walks off and "pursues players"; our CollisionManager also checks the tile it
     * leaves, so the spider stood still. That one spider starts 1 tile east (3382,10265, free) instead.
     */
    val ESCAPE_CAVE_SPIDER_SPAWNS: List<Pair<Int, Int>> =
        listOf(
            3335 to 10264, 3336 to 10277, 3338 to 10282, 3339 to 10258, 3347 to 10251, 3349 to 10265, 3357 to 10248, 3357 to 10294,
            3358 to 10277, 3360 to 10286, 3365 to 10267, 3368 to 10248, 3369 to 10293, 3373 to 10262, 3375 to 10289, 3380 to 10261,
            3382 to 10265, 3382 to 10278,
        )

    /**
     * The Web Chasm entrance at its OSRS place 3183,3744 (rot 1, OSRS map square 12602). Until 2026-11-04 the rev-667 volcano made
     * 3176-3190 x 3735-3752 unwalkable and it stood at 3193,3744; the volcano is gone (OsrsRegionImportTool 'wilderness-volcano').
     */
    val WEB_CHASM_ENTRANCE_TILE = Tile(3183, 3744)

    val ESCAPE_SURFACE =
        listOf(
            Placed(ESCAPE_CAVE_SURFACE, Tile(3282, 3774), 0),
            Placed(ESCAPE_CAVE_SURFACE, Tile(3284, 3807), 0),
            Placed(ESCAPE_CAVE_SURFACE, Tile(3320, 3830), 0),
            Placed(ESCAPE_CAVE_SURFACE, Tile(3260, 3832), 0),
        )

    // ------------------------------------------------------------ the four other lairs (owner 2026-11-04 17:0x)
    // OsrsRegionImportTool 'wildy-lairs' (tx-20261104-165825): Callisto's Den 13473, Vet'ion's Rest 13215, Hunter's End 7092,
    // Skeletal Tomb 7604. Entrances, arrivals and exits: OSRS cache 2686 placements + Near Reality WildernessBossEntrance / Exit
    // (N522-WILDERNESS-ONDERZOEK-2 1b.2). The big lairs (Callisto, Vet'ion, like Venenatis) leave into the Escape Caves, the small ones
    // (Artio, Calvar'ion, like Spindel) back to the surface.
    const val CALLISTO_DEN_ENTRANCE = 63557 // OSRS 47140 "Cave Entrance"
    const val VETION_REST_ENTRANCE = 63558 // OSRS 46995 "Crevice" (Jump-Down)
    const val HUNTERS_END_ENTRANCE = 63559 // OSRS 47141 "Cave Entrance"
    const val SKELETAL_TOMB_ENTRANCE = 63397 // OSRS 46996 "Memorial" (map-placed by 'wilderness-volcano', 3180,3683)
    const val DEN_EXIT = 63538 // OSRS 47122 "Cave" (Callisto's Den and Hunter's End)
    const val REST_EXIT = 63442 // OSRS 46925 "Cave" (Vet'ion's Rest and Skeletal Tomb)

    /** A lair: its entrance loc, arrival, exit (loc + tile), where the exit leads (null = the Escape Caves), its area and boss ids. */
    data class Lair(
        val name: String,
        val entrance: Int,
        val arrival: Tile,
        val exitLoc: Int,
        val exitTile: Tile,
        val surfaceExit: Tile?,
        val x: IntRange,
        val z: IntRange,
        val height: Int,
        val bosses: List<Int>,
    ) {
        fun contains(t: Tile): Boolean = t.height == height && t.x in x && t.z in z
    }

    val LAIRS =
        listOf(
            Lair("Callisto's Den", CALLISTO_DEN_ENTRANCE, Tile(3359, 10334, 0), DEN_EXIT, Tile(3358, 10315, 0), null,
                3341..3377, 10309..10347, 0, listOf(OldWildernessBosses.CALLISTO)),
            // Near Reality lands the player on the boss's own tile (3295,10202 for Vet'ion and 1887,11546 for Calvar'ion); OSRS players
            // walk through npcs, here the 3x3 boss holds them (owner 2026-11-04 'je staat stuck op een tile'). The landing is the
            // tile straight south of the boss, in the same room (no source gives the exact tile).
            Lair("Vet'ion's Rest", VETION_REST_ENTRANCE, Tile(3295, 10199, 1), REST_EXIT, Tile(3294, 10190, 1), null,
                3285..3305, 10189..10216, 1, listOf(OldWildernessBosses.VETION, OldWildernessBosses.VETION_REBORN)),
            Lair("Hunter's End", HUNTERS_END_ENTRANCE, Tile(1759, 11550, 0), DEN_EXIT, Tile(1758, 11531, 0), Tile(3115, 3675, 0),
                1739..1777, 11525..11562, 0, listOf(ArtioCombat.NPC)),
            Lair("Skeletal Tomb", SKELETAL_TOMB_ENTRANCE, Tile(1887, 11543, 1), REST_EXIT, Tile(1886, 11534, 1), Tile(3180, 3682, 0),
                1877..1898, 11533..11560, 1, listOf(CalvarionCombat.NORMAL, CalvarionCombat.ENRAGED)),
        )

    fun lairByEntrance(id: Int): Lair? = LAIRS.firstOrNull { it.entrance == id }

    fun lairByExit(id: Int, tile: Tile): Lair? = LAIRS.firstOrNull { it.exitLoc == id && it.exitTile.x == tile.x && it.exitTile.z == tile.z && it.exitTile.height == tile.height }

    val SURFACE =
        listOf(Placed(SILK_CHASM_ENTRANCE, Tile(3321, 3794), 1), Placed(WEB_CHASM_ENTRANCE, WEB_CHASM_ENTRANCE_TILE, 1)) +
            listOf(
                Placed(CALLISTO_DEN_ENTRANCE, Tile(3291, 3849), 3),
                Placed(VETION_REST_ENTRANCE, Tile(3221, 3787), 1),
                Placed(HUNTERS_END_ENTRANCE, Tile(3115, 3676), 0),
            ) +
            (if (ESCAPE_CAVES_OPEN) ESCAPE_SURFACE else emptyList())

    /** The Web Chasm's own exit back to the surface, in front of the entrance (donor Near Reality: 3182,3746). */
    val WEB_CHASM_SURFACE_EXIT = Tile(3182, 3746)

    /** While the Escape Caves are closed: the Silk Chasm exit puts the player on the entrance's approach side (OSRS: west of it). */
    val SILK_CHASM_SURFACE_EXIT = Tile(3319, 3795)

    /** Lair entrance -> arrival inside the lair. */
    val LAIR_ARRIVAL = mapOf(SILK_CHASM_ENTRANCE to Tile(3424, 10212, 2), WEB_CHASM_ENTRANCE to Tile(1632, 11556, 2))

    /** Surface cave (by its tile) -> arrival in the Escape Caves, and the exit inside that leads back to it. */
    data class EscapeRoute(val surface: Tile, val arrival: Tile, val exitTile: Tile)

    val ESCAPE_ROUTES =
        listOf(
            EscapeRoute(Tile(3282, 3774), Tile(3359, 10246), Tile(3358, 10244)),
            EscapeRoute(Tile(3284, 3807), Tile(3360, 10273), Tile(3361, 10273)),
            EscapeRoute(Tile(3320, 3830), Tile(3381, 10286), Tile(3382, 10287)),
            EscapeRoute(Tile(3260, 3832), Tile(3338, 10286), Tile(3336, 10287)),
        )

    /** Where a lair exit puts the player in the Escape Caves. */
    val LAIR_EXIT_POINTS = listOf(Tile(3360, 10295), Tile(3341, 10255), Tile(3376, 10255))

    /** Per lair (its exit loc id): the cycle and point of the latest exit - "the previous player" leaving the SAME lair. */
    private val lastExit = HashMap<Int, Pair<Int, Tile>>()

    /** The Escape Caves, OSRS square 13472 (Near Reality EscapeCavesArea 3327-3392 x 10241-10303). */
    fun inEscapeCaves(tile: Tile): Boolean = tile.height == 0 && tile.x in 3327..3392 && tile.z in 10241..10303

    fun surfaceRoute(tile: Tile): EscapeRoute? = ESCAPE_ROUTES.firstOrNull { it.surface.x == tile.x && it.surface.z == tile.z }

    fun exitRoute(tile: Tile): EscapeRoute? = ESCAPE_ROUTES.firstOrNull { it.exitTile.x == tile.x && it.exitTile.z == tile.z }

    /** The surface tile south of the 3x3 surface cave. */
    fun surfaceLanding(route: EscapeRoute): Tile = Tile(route.surface.x + 1, route.surface.z - 1)

    fun fee(player: Player): Int = (BASE_FEE - DISCOUNT_PER_KILL * (player.attr[DISCOUNT_KILLS] ?: 0)).coerceAtLeast(0)

    fun paid(player: Player): Boolean = player.attr[PAID] == true

    /** "each kill in which the player deals the most damage to it reduces the fee by 10,000 coins". */
    fun onTopDamageKill(player: Player) {
        player.attr[DISCOUNT_KILLS] = ((player.attr[DISCOUNT_KILLS] ?: 0) + 1).coerceAtMost(BASE_FEE / DISCOUNT_PER_KILL)
    }

    fun onCompletedKill(player: Player, npcId: Int) {
        val reward = OldWildernessBosses.rewardNpc(npcId) ?: return
        if (reward in setOf(OldWildernessBosses.CALLISTO, OldWildernessBosses.VETION, ArtioCombat.NPC,
                CalvarionCombat.NORMAL, VenenatisCombat.NPC, VenenatisCombat.SPINDEL)) onTopDamageKill(player)
    }

    fun peekKillCount(player: Player, lair: Lair): Int =
        gg.rsmod.plugins.content.quests.tab.KillCounts.ofNpcs(player, lair.bosses.toIntArray())

    fun available(player: Player): Long =
        player.inventory.getItemCount(Items.COINS_995).toLong() + player.bank.getItemCount(Items.COINS_995)

    /** Inventory first, else the bank (donor), nothing taken unless all of it can be paid. */
    fun pay(player: Player): Boolean {
        val cost = fee(player)
        if (available(player) < cost) return false
        val fromInventory = minOf(cost, player.inventory.getItemCount(Items.COINS_995))
        if (fromInventory > 0) player.inventory.remove(Item(Items.COINS_995, fromInventory), assureFullRemoval = true)
        val left = cost - fromInventory
        if (left > 0) {
            player.bank.remove(Item(Items.COINS_995, left), assureFullRemoval = true)
            player.message("<col=ef1020>You enter the cave and $cost coins are taken from your bank to pay the entry fee.</col>")
        }
        player.attr[PAID] = true
        player.attr[PAID_AMOUNT] = cost
        player.attr[DISCOUNT_KILLS] = 0
        return true
    }

    /** The lair's boss task (Krystilia groups Artio with Callisto, Spindel with Venenatis, Calvar'ion with Vet'ion). */
    private data class BossAccess(val diaryTier: Diaries.Tier, val task: SlayerAssignment)

    private val bossAccess = mapOf(
        CALLISTO_DEN_ENTRANCE to BossAccess(Diaries.Tier.MEDIUM, SlayerAssignment.CALLISTO),
        VETION_REST_ENTRANCE to BossAccess(Diaries.Tier.MEDIUM, SlayerAssignment.VETION),
        SILK_CHASM_ENTRANCE to BossAccess(Diaries.Tier.MEDIUM, SlayerAssignment.VENENATIS),
        HUNTERS_END_ENTRANCE to BossAccess(Diaries.Tier.HARD, SlayerAssignment.CALLISTO),
        SKELETAL_TOMB_ENTRANCE to BossAccess(Diaries.Tier.HARD, SlayerAssignment.VETION),
        WEB_CHASM_ENTRANCE to BossAccess(Diaries.Tier.HARD, SlayerAssignment.VENENATIS),
    )

    /**
     * Owner 24-12-2026 ("Toch weghalen", after his three ::bug reports that he could not get in): this server asks no diary
     * and no boss task at the six lair entrances, only the fee. OSRS does ask it; that rule stays below as [osrsRequirementMet].
     */
    const val DIARY_GATE = false

    fun entryAllowed(player: Player, entrance: Int): Boolean = !DIARY_GATE || osrsRequirementMet(player, entrance)

    /** The OSRS rule: the lair's Wilderness Diary tier, or an active boss task for that lair's boss. */
    fun osrsRequirementMet(player: Player, entrance: Int): Boolean {
        val access = bossAccess.getValue(entrance)
        return Diaries.hasClaimed(player, Diaries.Diary.WILDERNESS, access.diaryTier) ||
            (Krystilia.active(player) && player.attr[SLAYER_ASSIGNMENT] == access.task.identifier)
    }

    /** A lair entrance or an Escape Caves surface cave: enters when paid, otherwise the donor prompt. */
    fun enter(player: Player, entrance: Int? = null, enterAction: () -> Unit) {
        // DMM-OSRS-GELIJK 25: no wilderness boss lair during PvP protection (OSRS Wiki Deadman Mode, Protection).
        if (gg.rsmod.plugins.content.mechanics.pvp.ProtectionGates.refuse(player)) return
        if (entrance != null && !entryAllowed(player, entrance)) {
            val access = bossAccess.getValue(entrance)
            player.message("You need to have completed the ${access.diaryTier.title.lowercase()} Wilderness Diary, or be on a ${access.task.identifier} boss task, to enter.")
            return
        }
        val go = {
            player.attr[SINCE_VISIT] = true
            enterAction()
        }
        if (paid(player)) return go()
        val cost = fee(player)
        if (available(player) < cost) {
            player.message("<col=ef1020>You need $cost coins in your inventory or bank to pay the entry fee.</col>")
            return
        }
        if (player.attr[NO_WARNING] == true) {
            if (pay(player)) go()
            return
        }
        player.queue {
            itemMessageBox("You need to pay a $cost coin fee to enter. This can be taken from your inventory or bank.", item = Items.COINS_995, amountOrZoom = 100) // the 100 pile fits the box (RevenantCaveFee)
            val choice = options("Yes.", "Yes, and don't ask again.", "No.", title = "Pay $cost coins to enter?")
            if (choice != 1 && choice != 2) return@queue
            if (!pay(player)) {
                player.message("<col=ef1020>You need $cost coins in your inventory or bank to pay the entry fee.</col>")
                return@queue
            }
            if (choice == 2) {
                player.attr[NO_WARNING] = true
                player.message("<col=ef1020>You will not be asked again about paying the entry fee.</col>")
            }
            go()
        }
    }

    /** "Check-Fee" (donor text). */
    fun checkFeeText(player: Player): String {
        val discount = (player.attr[DISCOUNT_KILLS] ?: 0) * DISCOUNT_PER_KILL
        return "The base entry fee for these caves is 50,000 coins, which " +
            (if (paid(player)) "you have paid." else "can be paid from your inventory or bank.") +
            " Killing wilderness bosses will reduce the fee by 10,000. You have " +
            (if (discount > 0) "a $discount" else "no") + " discount towards your next fee."
    }

    /**
     * The fee lost by a death: killed by a player without having left the Wilderness since the last lair / Escape Caves visit.
     * @return the coins for the player killer's loot. Clears the fee.
     */
    fun onDeath(victim: Player, playerKiller: Player?): List<Item> {
        if (playerKiller == null || !paid(victim) || victim.attr[SINCE_VISIT] != true) return emptyList()
        val amount = victim.attr[PAID_AMOUNT] ?: BASE_FEE
        victim.attr[PAID] = false
        victim.attr[SINCE_VISIT] = false
        return if (amount > 0) listOf(Item(Items.COINS_995, amount)) else emptyList()
    }

    /** Every cycle (ClientHud.tick): leaving the Wilderness ends the visit; the Escape Caves drain while entered from the surface. */
    fun tick(player: Player) {
        if (player.attr[SINCE_VISIT] == true && runCatching { player.tile.getWildernessLevel() <= 0 }.getOrDefault(false)) {
            player.attr[SINCE_VISIT] = false
        }
        if (!inEscapeCaves(player.tile) || player.isDead()) {
            player.attr.remove(ESCAPE_DRAIN_TICKS, ESCAPE_STAY_TICKS)
            return
        }
        val stayed = ((player.attr[ESCAPE_STAY_TICKS] ?: 0).coerceAtLeast(0) + 1).coerceAtMost(1_000_000)
        player.attr[ESCAPE_STAY_TICKS] = stayed
        val entered = player.attr[ESCAPE_DRAIN_TICKS]?.let { (it + 1).coerceAtMost(1_000_000) }
        if (entered != null) player.attr[ESCAPE_DRAIN_TICKS] = entered
        // Surface entry and prolonged residence are two causes of the same drain, never additive.
        val ticks = maxOf(entered ?: 0, (stayed - ESCAPE_DWELL_GRACE_TICKS).coerceAtLeast(0))
        if (ticks == 0) return
        // Near Reality EscapeCavesArea: the message after the first tick, then max(1, ticks / 20) prayer every 5 ticks.
        if (ticks == 2) {
            player.message("<col=ef1020>You feel a chill down your spine as the air in the cave weakens you, the air seems to be getting thicker over time</col>")
        }
        if (ticks % 5 == 0) {
            val drainBy = maxOf(1, ticks / 20)
            player.alterPrayerPoints(-drainBy)
            // OSRS Wiki Escape Caves: "slowly losing prayer points and run energy" (no rate given) - owner 11-05: run energy at the prayer rate.
            if (player.runEnergy > 0.0) {
                player.runEnergy = (player.runEnergy - drainBy).coerceAtLeast(0.0)
                if (player.runEnergy <= 0.0) player.varps.setState(gg.rsmod.plugins.api.cfg.Varps.RUN_STATE, 0)
                player.sendRunEnergy(player.runEnergy.toInt())
            }
        }
    }

    /** The boss lair a tile is in (the four lairs, the Silk Chasm 13727 and the Web Chasm 6580), or null. */
    fun lairName(tile: Tile): String? =
        LAIRS.firstOrNull { it.contains(tile) }?.name ?: when (tile.regionId) {
            13727 -> "Silk Chasm"
            6580 -> "Web Chasm"
            else -> null
        }

    /** OSRS Wiki Silk Chasm: "Upon any player entering the lair, all players inside will be unable to teleport for 3 ticks." */
    const val ENTRY_TELEPORT_LOCK_TICKS = 3
    private val lastEntry = HashMap<String, Int>()

    fun noteEntry(dest: Tile, cycle: Int) {
        lairName(dest)?.let { lastEntry[it] = cycle }
    }

    /**
     * True while someone entered this player's lair less than 3 ticks ago. OSRS Wiki: "This delay no longer occurs after completion of the
     * hard Wilderness diary" (owner 11-05 'for everyone' was before this server had the diary; DIARIES-OSRS D6 adds the OSRS exception).
     */
    fun entryTeleportLocked(tile: Tile, cycle: Int, player: Player? = null): Boolean {
        if (player != null && gg.rsmod.plugins.content.diaries.Diaries.hasClaimed(player, gg.rsmod.plugins.content.diaries.Diaries.Diary.WILDERNESS, gg.rsmod.plugins.content.diaries.Diaries.Tier.HARD)) return false
        val lair = lairName(tile) ?: return false
        val at = lastEntry[lair] ?: return false
        return cycle - at in 0 until ENTRY_TELEPORT_LOCK_TICKS
    }

    fun crawl(player: Player, dest: Tile, message: String? = null, after: () -> Unit = {}) {
        val entering = lairName(dest) != null || (!inEscapeCaves(player.tile) && inEscapeCaves(dest))
        player.lockingQueue(lockState = LockState.FULL) {
            player.animate(ANIM_CRAWL)
            // The additional entry-animation wait was removed on OSRS on 20 September 2023.
            if (!entering) wait(2)
            player.moveTo(dest)
            noteEntry(dest, player.world.currentCycle)
            player.animate(-1)
            message?.let { player.filterableMessage(it) }
            after()
        }
    }

    /**
     * A lair exit: one of the three Escape Caves points; within 10 seconds (17 ticks) of the previous player leaving the same lair, the
     * same point (OSRS Wiki "Silk Chasm": "any player who exits within 10 seconds of the previous player will arrive at the same point").
     */
    /** Jagex 25 March 2026: logout returns outside Escape Caves. Small lairs use their own surface exit. */
    fun logoutExit(tile: Tile, cycle: Int, roll: () -> Int): Tile? {
        val lair = LAIRS.firstOrNull { it.contains(tile) }
        lair?.surfaceExit?.let { return Tile(it) }
        if (VenenatisCombat.SPINDEL_ARENA.inChasm(tile)) return Tile(WEB_CHASM_SURFACE_EXIT)
        if (lair == null && !VenenatisCombat.VENENATIS_ARENA.inChasm(tile)) return null
        // Exact OSRS logout tile is not published. Reuse a paired shaft's existing south-side safe landing.
        // Do not alter ordinary lair-exit selection or its 10-second pursuit state.
        return surfaceLanding(ESCAPE_ROUTES[Math.floorMod(roll(), ESCAPE_ROUTES.size)])
    }

    fun lairExitPoint(lair: Int, cycle: Int, roll: () -> Int): Tile {
        val last = lastExit[lair]
        val point = if (last != null && cycle - last.first < 17) last.second else LAIR_EXIT_POINTS[roll()]
        lastExit[lair] = cycle to point
        return point
    }
}

/**
 * The Escape Caves' grizzly bears and poison spiders: "the spiders in the cave use typeless ranged instead of melee and the bears use
 * typeless melee" (OSRS Wiki "Escape Caves"), max 8 each (infoboxes). No source names a projectile for the spiders: none is shown.
 */
object EscapeCaveMonsters : gg.rsmod.game.model.combat.CombatScript() {
    override val ids = intArrayOf(gg.rsmod.plugins.api.cfg.Npcs.GRIZZLY_BEAR_ESCAPE_CAVES, gg.rsmod.plugins.api.cfg.Npcs.POISON_SPIDER_ESCAPE_CAVES)

    const val MAX_HIT = 8
    const val SPIDER_POISON = 6

    override suspend fun handleSpecialCombat(it: gg.rsmod.game.model.queue.QueueTask) {
        val npc = it.npc
        val spider = npc.id == gg.rsmod.plugins.api.cfg.Npcs.POISON_SPIDER_ESCAPE_CAVES
        var target = npc.getCombatTarget() ?: return
        while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target)) {
            npc.facePawn(target)
            if (npc.moveToAttackRange(it, target, distance = if (spider) 7 else 1, projectile = spider)) {
                npc.animate(npc.combatDef.attackAnimation)
                val accuracy =
                    if (spider) gg.rsmod.plugins.content.combat.formula.RangedCombatFormula.getAccuracy(npc, target)
                    else gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula.getAccuracy(npc, target)
                val delay = if (spider) gg.rsmod.plugins.content.combat.strategy.RangedCombatStrategy.getHitDelay(npc.getFrontFacingTile(target), target.getCentreTile()) else 1
                val landed = accuracy >= npc.world.randomDouble()
                npc.dealHit(target = target, maxHit = MAX_HIT.toDouble(), landHit = landed, delay = delay, hitType = gg.rsmod.plugins.api.HitType.REGULAR_HIT)
                // "Poisonous: Yes (6)" (OSRS Wiki infobox); on a landed hit like every poisonous npc here (NpcAttacks attack.poison).
                if (spider && landed) target.poison(SPIDER_POISON)
            }
            npc.postAttackLogic(target)
            it.wait(npc.combatDef.attackSpeed)
            target = npc.getCombatTarget() ?: break
        }
        npc.resetFacePawn()
        npc.removeCombatTarget()
    }
}
