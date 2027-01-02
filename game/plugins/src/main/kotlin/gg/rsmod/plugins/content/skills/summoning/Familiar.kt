package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.MovementQueue
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.DAMAGE_CREDIT_ATTR
import gg.rsmod.game.model.attr.FAMILIAR_NPC_ID_ATTR
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.path.PathRequest
import gg.rsmod.game.model.path.strategy.BFSPathFindingStrategy
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.heal
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.getVarp
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.removeCombatTarget
import java.lang.ref.WeakReference

/**
 * R07.1/R07.2: real summon/follow/renew/dismiss for [SummoningPouchData]'s already-existing
 * full pouch roster (Spirit Wolf through Steel Titan/Pack Yak/War Tortoise) - not just
 * registrations, an actually working core mechanic every specific familiar builds on.
 *
 * Summoning points are paid in two parts, exactly as the 2011 Knowledge Base describes: an
 * initial pouch cost plus a slow drain for as long as the familiar is out ("When you summon a
 * familiar, you will notice that your Summoning level begins to fall. Like Prayer, Summoning a
 * familiar will drain your Summoning points, which can only be regained by visiting a Summoning
 * obelisk or drinking a Summoning potion." - Summoning: The Basics, archived at 2011.rs, local
 * copy `C:\RSPS\2011RS_SUMMONING_BASICS.md`). See [drainPoints] for the rate and its evidence.
 * A familiar's lifetime is an independent per-familiar timer sourced from the
 * revision-era "Summoning - Familiars" table (see [SummoningFamiliarDefinitions] and the
 * duration assertions in `SummoningLedgerTests`), ranging from the dreadfowl's 4 minutes to the
 * rune minotaur's 151. Renewing re-arms that timer from a second pouch of the same type without
 * charging Summoning points again, matching real RS "renew" behaviour.
 *
 * Following reuses the real, already-existing [MovementQueue] every pawn's normal walking goes
 * through (the same system NPCs use to wander/chase) rather than a simplified teleport-style
 * step - real collision-respecting, animated movement, not a hack.
 */
val FAMILIAR_ATTR = AttributeKey<WeakReference<Npc>>()

/** Persisted Summoning special-move energy. This is separate from Summoning points. */
val FAMILIAR_SPECIAL_POINTS_ATTR = AttributeKey<Int>(persistenceKey = "familiar_special_points")


/** Persisted online-cycle accumulator; preserves partial special regeneration through relog. */
private val FAMILIAR_SPECIAL_REGEN_CYCLES_ATTR = AttributeKey<Int>(persistenceKey = "familiar_special_regen_cycles")

/**
 * Persisted online-cycle accumulator for the lifetime Summoning-point drain. Persisted for the
 * same reason as the two accumulators around it: the familiar itself survives a logout, so its
 * drain cadence has to as well, otherwise relogging repeatedly would pay for a familiar once.
 */
private val FAMILIAR_DRAIN_CYCLES_ATTR = AttributeKey<Int>(persistenceKey = "familiar_drain_cycles")
/**
 * Persisted for the same reason as the special-regeneration accumulator above: a familiar
 * survives logout in this era, so its passive-healing cadence has to survive with it. Left
 * transient, a relog restarted the 15-second cycle from zero, which is the wrong direction of
 * the same class of bug as a resettable cooldown.
 */
private val FAMILIAR_PASSIVE_HEAL_CYCLES_ATTR = AttributeKey<Int>(persistenceKey = "familiar_passive_heal_cycles")
/**
 * R07.7: persisted (sourced - familiars survive logout in this era, the lifetime timer just
 * pauses while offline via [TimerKey.tickOffline] = false and resumes with the same time left
 * on login) rather than transient. [FAMILIAR_ATTR] itself stays transient (a live [Npc]
 * reference is meaningless across a logout/despawn) - [FAMILIAR_NPC_ID_ATTR] is the persisted
 * id [Familiar.restoreOnLogin] respawns from.
 */
val FAMILIAR_LIFETIME_TIMER = TimerKey(persistenceKey = "familiar_lifetime", tickOffline = false, resetOnDeath = false)


object Familiar {
    private val APPEARANCE_PENDING = AttributeKey<Boolean>()
    const val MAX_SPECIAL_POINTS = 60
    /** 2009Scape `Familiar.call()`, fallback source after Void/Novite contain no arrival SFX. */
    internal const val ARRIVAL_SOUND = Sfx.SUMMON_NPC

    /**
     * Void `renewSummoningPoints`: obelisk gfx 1516, then after 2 ticks player anim 8502, gfx 1517
     * and sound 4214. In the revision-667 cache (openrs2 #1473) gfx 1516 -> seq 12377 carries its
     * own sound 7579; 8502 and 1517 carry none, so 4214 is not duplicated by an attached sound.
     */
    const val RENEW_OBELISK_GRAPHIC = 1516
    const val RENEW_ANIMATION = 8502
    const val RENEW_PLAYER_GRAPHIC = 1517
    const val RENEW_SOUND = 4214
    const val RENEW_GRAPHIC_TICKS = 2
    private const val SPECIAL_REGEN_SECONDS = 30
    private const val SPECIAL_REGEN_AMOUNT = 15

    /*
     * 2026-09-06: the whole Summoning tab (662) and orb (747) are CLIENT-driven. Every field the
     * previous implementation tried to push with `IF_SETTEXT`/`IF_SETHIDE` is really rendered by
     * the cache's own cs2 off a handful of vars, so the server's only job is to keep those vars
     * accurate. Decoded from this cache with `runInterfaceHookProbeTool interface/disasm` and
     * `runVarbitDefProbeTool`; the full evidence table lives in
     * `C:\RSPS\RSPS_SUMMONING_2011_EVIDENCE.md`.
     *
     *   varp 448  -> active pouch OBJ id. 662:74 and 747:17 both list `varpTriggers=[448]`;
     *                script 751 resolves the familiar from it (`ENUM(o->n, 1320, var448)`) and
     *                names the follower from it (`OC_NAME(var448)` -> 662:54).
     *   varp 1174 -> active familiar NPC id. 662:1/747:16 `varpTriggers=[1174]`; script 751 does
     *                `OP_2201(var1174, 662:1)`, i.e. the tab's big familiar model.
     *   varp 1176 -> remaining time, as two varbits: 4534 (bits 7..31) whole minutes and 4290
     *                (bit 6) a "+30 seconds" flag. Script 752 renders exactly "M.00" / "M.30",
     *                or "---" when both are zero. This is why the real tab shows "4.00", not a
     *                free-form "4:00" string - the format is baked into the client.
     *   varp 1177 -> special-move points, 0..60. Script 756 shows/hides the 20 bar segments
     *                662:20..39 at 3 points each; tooltip script 777 prints
     *                "<var1177>/60 special move points remaining".
     *
     * Everything else on the tab follows for free once these are right: the scroll counter
     * (662:66) is computed client-side by script 769 as `INV_TOTAL(93, ENUM(o->o, 1283, var448))`,
     * and the Take-BoB button, familiar-panel and special-move icon visibility are all switched by
     * script 751 itself.
     */
    private const val POUCH_VARP = 448
    private const val FAMILIAR_NPC_VARP = 1174
    private const val SPECIAL_POINTS_VARP = 1177
    private const val TIME_MINUTES_VARBIT = 4534
    private const val TIME_HALF_MINUTE_VARBIT = 4290

    /**
     * varbit 4280 (varp 1160, bit 23) - "this account may use Summoning". `disasm 1364`, the
     * gameframe rebuild, shows the Summoning orb's entire familiar-option layer 747:8 only when
     * this is set *and* a sub-interface is mounted on gameframe slot 95; with it clear, the orb's
     * right-click menu has nothing on it but "Select left-click option", which is exactly what
     * the owner saw. Summoning here is not gated behind Wolf Whistle, so it is simply set.
     */
    private const val SUMMONING_UNLOCKED_VARBIT = 4280

    /**
     * Arms the client-side half of the Summoning HUD. Idempotent, and cheap enough to call on
     * every login: the varbit lives in a persisted varp, so this normally writes nothing.
     */
    fun unlockInterface(player: Player) {
        setVarbitIfChanged(player, SUMMONING_UNLOCKED_VARBIT, 1)
    }

    /**
     * R07.2: max Summoning points = the player's current (boosted) Summoning level, 1:1, no
     * x10 multiplier - the pre-2018-rework mechanic (sourced: 2011.rs's own "49/50" worked
     * example; runescape.wiki's own admission the x10 scaling was introduced 20 Aug 2018).
     * Mirrors [gg.rsmod.plugins.content.mechanics.prayer.Prayers]' `getMaxLevel`-driven prayer
     * point cap - same pattern, different skill.
     */
    fun maxPoints(player: Player): Int = player.skills.getMaxLevel(Skills.SUMMONING)

    /**
     * 2026-09-06 cache correction: Summoning points ARE the current level of skill 23, exactly
     * like Prayer points are the current level of skill 5 - they are not a private server-side
     * counter. Proof, decoded from this cache and recorded in `RSPS_SUMMONING_2011_EVIDENCE.md`:
     *
     *  - `disasm 755` (662:41's `onStatTransmit`, `statTriggers=[23]`) builds the tab's
     *    "32/34" cell as literally `STAT(23) + "/" + STAT_BASE(23)`.
     *  - `disasm 801` (747:5's `onStatTransmit`, `statTriggers=[23]`) builds the minimap orb's
     *    number as `STAT(23)`.
     *
     * Neither reads a varp, and neither can be driven by an `IF_SETTEXT`, because the client
     * recomputes both from the stat on every skill update. The previous implementation stored
     * points in a private `summoning_points` attribute and pushed text into 662:41 by hand, which the client
     * then overwrote from the (untouched, always-full) stat - that is why the orb and the tab
     * disagreed with the server's own idea of the player's points.
     */
    fun currentPoints(player: Player): Int = player.skills.getCurrentLevel(Skills.SUMMONING).coerceIn(0, maxPoints(player))

    fun currentSpecialPoints(player: Player): Int =
        player.attr.getOrDefault(FAMILIAR_SPECIAL_POINTS_ATTR, MAX_SPECIAL_POINTS).coerceIn(0, MAX_SPECIAL_POINTS)

    private fun setPoints(
        player: Player,
        value: Int,
    ) {
        player.skills.setCurrentLevel(Skills.SUMMONING, value.coerceIn(0, maxPoints(player)))
    }

    /** Void: "You do not have enough summoning points to do that." */
    const val NOT_ENOUGH_POINTS = "You do not have enough summoning points to do that."

    /** Pays [amount] summoning points for an ability of the familiar; tells the player and pays nothing when he is short. */
    fun spendPoints(player: Player, amount: Int): Boolean {
        val points = currentPoints(player)
        if (points < amount) {
            player.message(NOT_ENOUGH_POINTS)
            return false
        }
        setPoints(player, points - amount)
        return true
    }

    /**
     * What the blue bar over the Summoning tab shows, 0..60: with a battle pet out how far his own special is, otherwise the familiar's points.
     * It always showed the familiar's, so it stood full beside a pet (owner 2027-01-02: 'check waarom de blauwe special balk niet werkt').
     */
    internal fun specialBar(player: Player): Int {
        val pet = if (current(player) == null) Pets.current(player)?.let { BarrowsPets.fighter(it.id) } else null
        return if (pet != null && pet.special != FightingPet.Special.NONE) BarrowsPets.specialPoints(player) else currentSpecialPoints(player)
    }

    private fun setSpecialPoints(player: Player, value: Int) {
        player.attr[FAMILIAR_SPECIAL_POINTS_ATTR] = value.coerceIn(0, MAX_SPECIAL_POINTS)
        player.setVarp(SPECIAL_POINTS_VARP, specialBar(player))
    }

    /** Restores Summoning points without touching the familiar timer or special-move energy. */
    fun restorePoints(player: Player, amount: Int = maxPoints(player)) {
        setPoints(player, currentPoints(player) + amount.coerceAtLeast(0))
    }

    /** Restores the separate special-move pool (one potion dose restores 15 points). */
    fun restoreSpecialPoints(player: Player, amount: Int) {
        setSpecialPoints(player, currentSpecialPoints(player) + amount.coerceAtLeast(0))
    }

    /** Target-period special energy restoration: +15, capped at 60, every 30 online seconds. */
    private fun regenerateSpecialPoints(player: Player) {
        val interval = (SPECIAL_REGEN_SECONDS * 1_000 / player.world.gameContext.cycleTime).coerceAtLeast(1)
        val accumulated = player.attr.getOrDefault(FAMILIAR_SPECIAL_REGEN_CYCLES_ATTR, 0) + 1
        if (accumulated < interval) {
            player.attr[FAMILIAR_SPECIAL_REGEN_CYCLES_ATTR] = accumulated
            return
        }
        player.attr[FAMILIAR_SPECIAL_REGEN_CYCLES_ATTR] = accumulated % interval
        restoreSpecialPoints(player, SPECIAL_REGEN_AMOUNT)
    }

    /**
     * The lifetime Summoning-point drain (Phase 7).
     *
     * The 2011 Knowledge Base states plainly that there are two costs - "There is an initial
     * Summoning points cost to summon a familiar" *and* "Like Prayer, Summoning a familiar will
     * drain your Summoning points, which can only be regained by visiting a Summoning obelisk or
     * drinking a Summoning potion" - but Jagex never published the rate, and neither the pouch nor
     * the familiar article carries a point-cost column at all.
     *
     * The one surviving quantitative statement is runescape.wiki's Summoning-points article: a
     * familiar consumes its **required Summoning level x 10** points in total over its full
     * duration, upfront cost included (its worked example: a bunyip takes 70 on summoning and a
     * further 610 across its life, 680 = level 68 x 10). That x10 is purely the 20 August 2018
     * rescale which "separated summoning points from the Summoning skill level (with a
     * multiplication by 10)"; on this revision's 1:1 scale the same rule reads *total lifetime
     * cost = the familiar's required Summoning level*. That is also self-consistent with the era:
     * a player at exactly the level needed to summon a familiar, with full points, can sustain
     * exactly one full-duration familiar and no more, which is what the KB's "you must have
     * enough Summoning points to support this" is describing.
     *
     * So: `total = data.level`, of which [SummoningFamiliarDefinitions] `summonPoints` is taken
     * at the pouch, and the remainder is spread evenly across the familiar's own duration - one
     * point every `duration / remainder` cycles.
     *
     * Reaching zero does **not** dismiss the familiar; runescape.wiki is explicit that "the
     * familiar does not disappear when the points are depleted" and only its right-click
     * abilities stop working. [tick] therefore never expires a familiar on points.
     *
     * SOURCE_CONFLICT, recorded rather than hidden: the per-familiar upfront costs themselves are
     * a reconstruction (modern point cost / 10) - no 2011 primary source publishes them. The
     * mechanic and the total are sourced; the split between upfront and drain is not.
     */
    private fun drainPoints(
        player: Player,
        data: SummoningPouchData,
    ) {
        val drained = data.level - definition(data).summonPoints
        if (drained <= 0) {
            return
        }
        val interval = (lifetimeCycles(player, data) / drained).coerceAtLeast(1)
        val cycles = player.attr.getOrDefault(FAMILIAR_DRAIN_CYCLES_ATTR, 0) + 1
        if (cycles < interval) {
            player.attr[FAMILIAR_DRAIN_CYCLES_ATTR] = cycles
            return
        }
        player.attr[FAMILIAR_DRAIN_CYCLES_ATTR] = cycles % interval
        val points = currentPoints(player)
        if (points > 0) {
            setPoints(player, points - 1)
            // Owner 2026-12-26 (donor round, point 2): Void says this too, but there the familiar leaves; here it stays (see above).
            if (points == 1) player.message("You have run out of summoning points.")
        }
    }

    /**
     * Void Spinner and Bunyip restore 100/20 donor (x10) life points every 15 online seconds: 10 and 2 of this server's 1:1
     * lifepoints (2026-10-01: the raw 100 healed a 99-lifepoint player to full every 15 seconds).
     */
    /**
     * FOLLOWER-DETAILS-TAB/11 (sweep 11-12): a fighting familiar whose combat animations are not sourced yet (Albino rat)
     * gets no combat def in familiar.plugin.kts (NpcParams needs a death animation), so it spawned with the default 100
     * lifepoints. Give it its sourced lifepoints from the ledger (x10 scale); it still never attacks (isExecutable gate).
     */
    internal fun applySourcedLifepoints(npc: Npc) {
        val definition = SummoningCombatDefinitions.getByNpc(npc.id) ?: return
        if (definition.isExecutable || !definition.canFight || definition.hitpoints <= 0) return
        val lifepoints = (definition.hitpoints / 10).coerceAtLeast(1)
        npc.combatDef = npc.combatDef.copy(lifepoints = lifepoints)
        npc.setCurrentLifepoints(lifepoints)
    }

    private fun applyPassiveHealing(player: Player, npc: Npc) {
        val amount = when (npc.id) {
            SummoningPouchData.VOID_SPINNER.npc -> gg.rsmod.plugins.content.combat.LifepointUnits.fromLedger(100)
            SummoningPouchData.BUNYIP.npc -> gg.rsmod.plugins.content.combat.LifepointUnits.fromLedger(20)
            else -> {
                player.attr.remove(FAMILIAR_PASSIVE_HEAL_CYCLES_ATTR)
                return
            }
        }
        val interval = (15_000 / player.world.gameContext.cycleTime).coerceAtLeast(1)
        val cycles = player.attr.getOrDefault(FAMILIAR_PASSIVE_HEAL_CYCLES_ATTR, 0) + 1
        if (cycles < interval) {
            player.attr[FAMILIAR_PASSIVE_HEAL_CYCLES_ATTR] = cycles
            return
        }
        player.attr[FAMILIAR_PASSIVE_HEAL_CYCLES_ATTR] = cycles % interval
        if (player.getCurrentLifepoints() < player.getMaximumLifepoints()) {
            player.heal(amount)
            if (npc.id == SummoningPouchData.BUNYIP.npc) player.graphic(1507)
        }
    }
    /** Atomically spends special-move energy; effects must call this only after validation. */
    fun consumeSpecialPoints(player: Player, amount: Int): Boolean {
        require(amount >= 0) { "Special-move cost cannot be negative." }
        if (currentSpecialPoints(player) < amount) {
            return false
        }
        setSpecialPoints(player, currentSpecialPoints(player) - amount)
        return true
    }

    /** Target-period pouch values from the 2011 familiar roster. */
    private fun definition(data: SummoningPouchData): SummoningFamiliarDefinition =
        SummoningFamiliarDefinitions.get(data)

    /** TimerMap uses game cycles, not real milliseconds. */
    private fun lifetimeCycles(player: Player, data: SummoningPouchData): Int =
        definition(data).durationMinutes * 60_000 / player.world.gameContext.cycleTime

    /**
     * Remaining lifetime expressed the way the client expects it: whole minutes plus a separate
     * "+30 seconds" flag (script 752 renders only ".00" and ".30"). Rounded UP so a familiar with
     * any time left never reads as "---" while it is still following.
     */
    private fun remainingTimeVarbits(player: Player): Pair<Int, Int> {
        val cycles = if (player.timers.has(FAMILIAR_LIFETIME_TIMER)) player.timers[FAMILIAR_LIFETIME_TIMER] else 0
        if (cycles <= 0) return 0 to 0
        val seconds = cycles * player.world.gameContext.cycleTime / 1000
        val halfMinutes = (seconds + 29) / 30
        return (halfMinutes / 2) to (halfMinutes % 2)
    }

    /**
     * Writes the five real Summoning vars (see the constant block above). Cheap and idempotent:
     * [gg.rsmod.game.model.Varps.setState] only queues a packet when the value actually changes,
     * so this is safe to call every cycle from [tick] as well as from every lifecycle event.
     */
    fun updateHud(player: Player) {
        val npc = current(player)
        val pouch = npc?.let { active -> SummoningPouchData.values.firstOrNull { it.npc == active.id } }
        // An OSRS pet ([Pets]) is the follower when no familiar is out. Novite's rev-667 `Pet.sendMainConfigurations` /
        // `switchOrb`: varp 448 = the pet's item, varp 1174 = the pet npc - the panel names it and draws its model from those.
        val pet = if (npc == null) Pets.current(player) else null
        // [gg.rsmod.game.model.varp.VarpSet.setState] marks a varp dirty even when the value is
        // unchanged, so every write here is guarded - this runs once per cycle per online player.
        setVarpIfChanged(player, POUCH_VARP, pouch?.pouch ?: pet?.let { Pets.itemOf(player) } ?: -1)
        setVarpIfChanged(player, FAMILIAR_NPC_VARP, npc?.id ?: pet?.id ?: -1)
        val (minutes, halfMinute) = remainingTimeVarbits(player)
        setVarbitIfChanged(player, TIME_MINUTES_VARBIT, minutes)
        setVarbitIfChanged(player, TIME_HALF_MINUTE_VARBIT, halfMinute)
        setVarpIfChanged(player, SPECIAL_POINTS_VARP, specialBar(player))
        // The orb's special-move button has to offer the target types this familiar's own special
        // uses - see SummoningSpecialMoves.refreshOrbButton for why nothing targeted worked before.
        SummoningSpecialMoves.refreshOrbButton(player)
        // ...and the follower panel's special-move name/description/cost, which the client takes
        // from varcstr 204/205 and varbit 4288 rather than from the cache.
        SummoningSpecialMoves.refreshPanelText(player)
    }

    /**
     * Forces both Summoning surfaces to be redrawn from scratch on the next cycle. Used on login,
     * where the client has just been rebuilt and holds none of the hide state the server last
     * sent it. See [SummoningUi.invalidate] for why this is deferred rather than immediate.
     */
    fun redrawInterfaces(player: Player) {
        SummoningUi.invalidate(player)
    }

    private fun setVarpIfChanged(
        player: Player,
        id: Int,
        value: Int,
    ) {
        if (player.getVarp(id) != value) player.setVarp(id, value)
    }

    private fun setVarbitIfChanged(
        player: Player,
        id: Int,
        value: Int,
    ) {
        if (player.getVarbit(id) != value) player.setVarbit(id, value)
    }

    fun current(player: Player): Npc? {
        val npc = player.attr[FAMILIAR_ATTR]?.get() ?: return null
        if (!player.world.npcs.contains(npc)) {
            player.attr.remove(FAMILIAR_ATTR)
            return null
        }
        return npc
    }

    /**
     * Darkan (rev 727) `Familiar.call` -> `owner.getNearestTeleTile(size)` -> `World.findAdjacentFreeSpace`: the familiar is put on
     * one of the four sides of its owner, in random order, only where its whole body can step there from the owner's tile through
     * the collision map (`StepValidator.canTravel(size)`). The old check only asked whether each footprint tile was clipped, so a
     * 2x2/3x3 body was placed straddling a wall - every house entry is a teleport - and then slid along it (owner 2026-10-04: "a
     * big familiar walks straight through solid walls in my POH").
     *
     * A side is valid when every body tile is free, no wall runs between two body tiles ([bodyOpen]) and the body shares an edge
     * with the owner without a wall between ([gg.rsmod.game.model.path.MeleeReach]) - exactly where the follow stops. If no
     * side is free (a doorway, a dense object cluster) the owner's own tile is the last resort: a summon must always arrive.
     */
    /** Donor Darkan Familiar.java (call/summon without free space); spelling as in the donor apart from the apostrophe. */
    const val NO_SPACE_MESSAGE = "There's not enough space for your familiar to appear."

    /**
     * True when [placementTile] found no free side and fell back to the owner's own tile while the familiar's body does not fit
     * there (a size-1 familiar on the owner's tile is harmless; a bigger one would stand in walls or booths).
     */
    internal fun noSpaceFor(
        player: Player,
        tile: Tile,
        npcId: Int,
    ): Boolean {
        if (!tile.sameAs(player.tile)) return false
        val size = player.world.definitions.get(NpcDef::class.java, npcId).size.coerceAtLeast(1)
        return size > 1 && !bodyOpen(player, tile, size)
    }

    private fun npcOn(
        player: Player,
        tile: Tile,
        size: Int,
    ): Boolean {
        val own = player.attr[FAMILIAR_ATTR]?.get()
        return player.world.npcs.any { npc ->
            npc !== own && npc.tile.height == tile.height &&
                npc.tile.x < tile.x + size && tile.x < npc.tile.x + npc.getSize() &&
                npc.tile.z < tile.z + size && tile.z < npc.tile.z + npc.getSize()
        }
    }

    internal fun placementTile(
        player: Player,
        npcId: Int,
    ): Tile {
        val size = player.world.definitions.get(NpcDef::class.java, npcId).size.coerceAtLeast(1)
        val ownerSize = player.getSize().coerceAtLeast(1)
        PetFilm.markOf(player)?.takeIf { it.isWithinRadius(player.tile, 3) && bodyOpen(player, it, size) }?.let { return it }
        val sides = mutableListOf(-size to 0, ownerSize to 0, 0 to -size, 0 to ownerSize)
        sides.shuffle()
        val free =
            sides.map { (x, z) -> player.tile.transform(x, z) }.filter { candidate ->
                bodyOpen(player, candidate, size) &&
                    gg.rsmod.game.model.path.MeleeReach.bordersWithoutWall(player.world.collision, candidate, size, size, player.tile, ownerSize, ownerSize)
            }
        // Npcs don't block here, but a new player's pet arrived inside Nigel (run 2027-01-01): a side without one comes first.
        return free.firstOrNull { !npcOn(player, it, size) } ?: free.firstOrNull() ?: player.tile
    }

    /**
     * Where a follow recovery may put the familiar, decided BEFORE anything is committed (owner 2026-09-30: with walls or
     * scenery around the owner the familiar teleported again and again - blue GFX and teleport sound every cycle). Only a real
     * side of the owner ([placementTile]); its last resort (the owner's own tile) is never a recovery target. Null: nothing
     * happens at all.
     */
    internal fun recoveryPlacement(
        player: Player,
        npc: Npc,
    ): Tile? = placementTile(player, npc.id).takeUnless { it.sameAs(player.tile) }

    /** Owner tile at which the last recovery found no placement (traced once per tile; see [recover]). */
    private val RECOVERY_BLOCKED_AT = gg.rsmod.game.model.attr.AttributeKey<Tile>()

    /**
     * One recovery teleport, or none: the arrival GFX and sound only accompany a teleport that really happens. Without a
     * valid tile the familiar stays where it is until its owner stands somewhere else - the owner's tile is the state that
     * decides placement, so a new tile is the only thing that can change the answer (no timer involved).
     */
    private fun recover(
        player: Player,
        npc: Npc,
        reason: String,
        recovered: (Player, Npc) -> Unit,
    ) {
        val destination = recoveryPlacement(player, npc)
        if (destination == null) {
            if (npc.attr[RECOVERY_BLOCKED_AT]?.sameAs(player.tile) != true) {
                // Darkan Familiar.call (sentRequestMoveMessage) / Novite: told once until the familiar appears again.
                if (!npc.attr.has(RECOVERY_BLOCKED_AT)) {
                    player.message("Theres not enough space for your familiar to appear.")
                }
                npc.attr[RECOVERY_BLOCKED_AT] = Tile(player.tile)
                gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.SUMMON) {
                    "familiar ${npc.id} (size ${npc.getSize()}) has no free tile beside ${player.username} at ${player.tile} ($reason): waits, no teleport"
                }
            }
            return
        }
        npc.attr.remove(RECOVERY_BLOCKED_AT)
        gg.rsmod.game.model.AvTrace.log {
            "familiar follow teleport npc=${npc.id} from=${npc.tile} to=$destination owner=${player.tile} reason=$reason cycle=${player.world.currentCycle}"
        }
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.SUMMON) { "familiar ${npc.id} recalled to ${player.username}: $reason" }
        npc.teleportNpc(destination)
        FamiliarCombat.cameBack(player, npc)
        recovered(player, npc)
        npc.facePawn(player)
    }

    /**
     * Every tile of a [size] body at [tile] is free and no wall runs between two of its tiles (Darkan canTravel(size)). PETS-AFVINKEN-3112: a wall
     * along one side of a tile does not fill it. Asked with isClipped it did, so in a passage of one or two tiles wide (the arch of Varrock
     * square, 3212,3428) no familiar or pet came along after a teleport. Whether a wall stands between him and his owner is asked apart.
     */
    private fun bodyOpen(
        player: Player,
        tile: Tile,
        size: Int,
    ): Boolean {
        val collision = player.world.collision
        for (x in 0 until size) {
            for (z in 0 until size) {
                val part = tile.transform(x, z)
                if (collision.isClosedOff(part)) return false
                if (x < size - 1 && collision.isBlocked(part, gg.rsmod.game.model.Direction.EAST, projectile = false)) return false
                if (z < size - 1 && collision.isBlocked(part, gg.rsmod.game.model.Direction.NORTH, projectile = false)) return false
            }
        }
        return true
    }

    /**
     * The real summon-appearance effect, sourced from Novite's rev-667 `Familiar.java`
     * `call(boolean)`: `setNextGraphics(new Graphics(getDefinitions().size > 1 ? 1315 : 1314))`.
     * Played whenever a familiar is placed or repositioned beside its owner - initial summon,
     * "Call familiar", and login restore (Novite's own `respawnFamiliar` reaches this same
     * `call(true)` path). Voluntary dismiss deliberately gets no matching effect: Novite's
     * `dissmissFamiliar` plays none either, so that absence is a real sourced silence, not a gap
     * (see [SummoningAudioTests]'s own note on this, now half-resolved rather than fully silent).
     */
    internal fun playAppearanceGraphic(npc: Npc) {
        // teleportNpc hides the NPC for one sync and that sync clears its update blocks.
        // Novite also schedules this effect: send it only when the NPC can reappear.
        if (npc.invisible) {
            npc.attr[APPEARANCE_PENDING] = true
            return
        }
        val size = npc.world.definitions.get(NpcDef::class.java, npc.id).size
        npc.graphic(if (size > 1) 1315 else 1314)
    }

    internal fun flushAppearanceGraphic(npc: Npc) {
        if (!npc.invisible && npc.attr[APPEARANCE_PENDING] == true) {
            npc.attr.remove(APPEARANCE_PENDING)
            playAppearanceGraphic(npc)
        }
    }

    fun summon(
        player: Player,
        data: SummoningPouchData,
    ): Boolean {
        if (gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions.refuse(
                player, gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction.SUMMON,
            )
        ) {
            return false
        }
        if (player.skills.getMaxLevel(Skills.SUMMONING) < data.level) {
            player.message("You need a Summoning level of ${data.level} to summon this familiar.")
            return false
        }
        // Authentic RS behaviour: summoning while a follower is already out does NOT swap it for
        // the new one - the new summon is rejected outright and the existing familiar is
        // untouched. (2026-09-06 owner human retest: summoning another pouch incorrectly replaced
        // the old familiar; this used to unconditionally `dismiss(player)` below instead.)
        if (current(player) != null || Pets.current(player) != null) {
            player.message("You can only have one follower at a time.")
            return false
        }
        val definition = definition(data)
        val cost = definition.summonPoints
        if (currentPoints(player) < cost) {
            player.message("You don't have enough Summoning points to summon this familiar.")
            return false
        }
        // R07.1 pouch-consumption fix: summon() never removed the pouch at all (root cause of
        // the owner-reported "pouch remains in inventory after summon" bug) - consume exactly
        // one pouch, and fail before touching XP/timer/familiar state if it's not actually there
        // (e.g. this same pouch triggered summon twice in one client tick).
        // SPELER-20261210-22 (eigenaar: 'summoning monster staat stuck in een bank'): with no free side the last resort used to be
        // the owner's own tile, so a big familiar stood half inside the Varrock West bank booths. Donor Darkan Familiar.call:
        // "Theres not enough space for your familiar to appear." - nothing is summoned and the pouch is kept.
        val spawnTile = placementTile(player, data.npc)
        if (noSpaceFor(player, spawnTile, data.npc)) {
            player.message(NO_SPACE_MESSAGE)
            return false
        }
        if (!player.inventory.remove(data.pouch, assureFullRemoval = true).hasSucceeded()) {
            return false
        }

        val npc = Npc(player, data.npc, spawnTile, player.world)
        npc.publicOwner = true
        npc.followsOwner = true
        // Familiars walk in their owner's footsteps; other creatures must not stop them dead.
        npc.ignoresEntityCollision = true
        npc.respawnOverride = false
        npc.attr[DAMAGE_CREDIT_ATTR] = WeakReference(player)
        // G9: the cache gives every familiar combatLevel 0, so the client draws no level at all
        // unless the server sends one. Combat familiars get their sourced 2011 level; non-combat
        // ones are left alone and keep showing none, which is correct for them.
        SummoningCombatLevels.forNpc(npc.id)?.let { npc.setCombatLevel(it) }
        player.world.spawn(npc)
        applySourcedLifepoints(npc)
        playArrivalPresentation(player, npc, data)
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.SUMMON) {
            "summon ${data.name} npc ${data.npc}#${npc.index} by ${player.username} at ${npc.tile.x},${npc.tile.z} size=${npc.getSize()} pendingAnim=${npc.pendingAnimation()}"
        }

        player.attr[FAMILIAR_ATTR] = WeakReference(npc)
        player.attr[FAMILIAR_NPC_ID_ATTR] = data.npc
        player.timers[FAMILIAR_LIFETIME_TIMER] = lifetimeCycles(player, data)
        setPoints(player, currentPoints(player) - cost)
        player.addXp(Skills.SUMMONING, data.summonExperience)
        player.message("You summon your familiar.")
        updateHud(player)
        // Mount the panel; SummoningUi.settle focuses it on the next cycle (the follower changed). The same mount is kept
        // when no familiar is out so the owner's permanent spare-tab entry can still open an empty Follower Details panel.
        SummoningUi.restorePanel(player)
        return true
    }

    /**
     * Renew consumes one matching pouch and restores the familiar's native duration to full; it
     * does not charge Summoning points a second time.
     *
     * 2026-09-06 owner human retest: "Renew Familiar behavior/message/threshold previously
     * behaved incorrectly." The former "You need less than 2:50 remaining" gate had no source -
     * runescape.wiki's Summoning familiars article describes no minimum/maximum remaining-time
     * requirement for Renew at all, and its one Renew-related changelog entry ("Players can no
     * longer prevent their familiars from despawning by clicking the Renew button at the right
     * moment", 5 Jul 2010) is a fix for exploiting renewal *at* the expiry moment, which only
     * makes sense if Renew was otherwise usable at any remaining duration, including near zero.
     * A 170-second floor invented on top of that would itself block the exact case the patch note
     * describes fixing an exploit around, not a real restriction. Removed rather than retuned.
     */
    fun renew(player: Player): Boolean {
        val npc = current(player) ?: return false
        val data = SummoningPouchData.values.firstOrNull { it.npc == npc.id } ?: return false
        if (!player.inventory.remove(data.pouch, assureFullRemoval = true).hasSucceeded()) {
            player.message("You need another pouch of this type to renew your familiar.")
            return false
        }
        player.timers[FAMILIAR_LIFETIME_TIMER] = lifetimeCycles(player, data)
        player.message("You renew your familiar's summoning duration.")
        updateHud(player)
        return true
    }

    fun dismiss(player: Player) {
        val npc = current(player) ?: return
        BeastOfBurden.release(player)
        FamiliarAudio.dismissSound(npc)?.let { FamiliarAudio.play(player, it) }
        despawnWithAnimation(npc)
        clearState(player)
        player.message("Your familiar is dismissed.")
        updateHud(player)
        // Owner requirement (2026-09-09): the Follower Details tab is a permanent fixture, always
        // reachable - SummoningUi.refreshPanel blanks slot 95's content, but the player is no
        // longer moved off it. See FollowerDetailsTab.
    }

    /**
     * R07.7: logout - despawn the npc (a dead client connection can't render it) but keep the
     * persisted state ([FAMILIAR_NPC_ID_ATTR], the lifetime timer, the drain-remaining total)
     * intact so [restoreOnLogin] can bring the same familiar back with the same time/points
     * left. Distinct from [dismiss], which is a full, permanent clear.
     */
    fun disconnect(player: Player) {
        val npc = current(player) ?: return
        player.world.remove(npc)
        player.attr.remove(FAMILIAR_ATTR)
    }

    /**
     * R07.7: login counterpart to [disconnect] - if persisted state says the player had an
     * active familiar with time left (the timer paused offline via `tickOffline = false`, so a
     * present, non-zero value means it's still owed), respawn it in place rather than leaving
     * the player's persisted points/timer state orphaned with no npc to show for it. If the
     * persisted npc id is missing its timer (e.g. it or the drain-remaining state was cleared
     * independently), the state is stale - clear it instead of respawning nothing.
     */
    fun restoreOnLogin(player: Player) {
        val npcId = player.attr[FAMILIAR_NPC_ID_ATTR]
        if (npcId == null) {
            return
        }
        if (!player.timers.has(FAMILIAR_LIFETIME_TIMER) || player.timers[FAMILIAR_LIFETIME_TIMER] <= 0) {
            player.attr.remove(FAMILIAR_NPC_ID_ATTR)
            player.timers.remove(FAMILIAR_LIFETIME_TIMER)
            return
        }
        val npc = Npc(player, npcId, placementTile(player, npcId), player.world)
        npc.publicOwner = true
        npc.followsOwner = true
        // Familiars walk in their owner's footsteps; other creatures must not stop them dead.
        npc.ignoresEntityCollision = true
        npc.respawnOverride = false
        npc.attr[DAMAGE_CREDIT_ATTR] = WeakReference(player)
        // G9: the cache gives every familiar combatLevel 0, so the client draws no level at all
        // unless the server sends one. Combat familiars get their sourced 2011 level; non-combat
        // ones are left alone and keep showing none, which is correct for them.
        SummoningCombatLevels.forNpc(npc.id)?.let { npc.setCombatLevel(it) }
        player.world.spawn(npc)
        applySourcedLifepoints(npc)
        playAppearanceGraphic(npc)
        player.attr[FAMILIAR_ATTR] = WeakReference(npc)
        updateHud(player)
    }

    /**
     * "Call familiar" - instant recall, distinct from passive following. Uses the real
     * [gg.rsmod.game.model.entity.Pawn.teleportNpc] respawn-style reposition API (sets
     * moved/teleported/invisible + clears movement queue), now onto a valid [placementTile]
     * beside the owner rather than the owner's own tile.
     *
     * The knowledge base also gives this button a second job: "If you are fighting in a
     * multicombat area, this button will also make your familiar attack your enemy." That is a
     * re-order, not just the passive per-tick assistance - it pulls a familiar off a stale target
     * onto whatever the owner is currently fighting.
     */
    fun call(player: Player): Boolean {
        val npc = current(player) ?: return false
        val data = SummoningPouchData.values.firstOrNull { it.npc == npc.id } ?: return false
        // Call is a recovery boundary, not just a teleport. A dead/stale combat target would make
        // follow() return on every tick and leave the familiar stranded after the recall.
        val tile = placementTile(player, npc.id)
        if (noSpaceFor(player, tile, npc.id)) {
            player.message(NO_SPACE_MESSAGE)
            return false
        }
        npc.removeCombatTarget()
        npc.resetFacePawn()
        npc.teleportNpc(tile)
        playArrivalPresentation(player, npc, data, summoned = false)
        npc.facePawn(player)
        player.message("You call your familiar to your side.")
        FamiliarCombat.recallToOwnerTarget(player)
        updateHud(player)
        return true
    }

    /**
     * Shared successful summon/call presentation. Void supplies the roster-wide spawn animation
     * table and Novite supplies the size-sensitive 1314/1315 graphic. Neither donor contains an
     * arrival sound; the generic sound 188 comes from 2009Scape's `Familiar.call()` fallback and
     * is present in this production cache. Its own TODO explicitly records that per-familiar first-
     * summon sounds were still unknown, so this intentionally does not invent a 78-row sound map.
     */
    private fun playArrivalPresentation(
        player: Player,
        npc: Npc,
        data: SummoningPouchData,
        summoned: Boolean = true,
    ) {
        playAppearanceGraphic(npc)
        FamiliarCombat.arrived(npc)
        SummoningSpawnDespawnAnimations.spawnAnim(data).takeIf { it != -1 }?.let { npc.animate(it) }
        arrivalSoundIds(data, summoned).forEach { FamiliarAudio.play(player, it) }
    }

    /**
     * Generic arrival cue is mandatory for every roster entry; the familiar's own QC3 spawn cue only accompanies the actual
     * summon. Overnight run 2026-10-02 (owner: "when the steel titan is teleported to me a loud hit/footstep sound plays"):
     * Call and the automatic follow recovery reused the summon presentation, so every recall replayed the spawn cue - for
     * the Steel titan 4638, rendered with the client's own synth code a 1 s clipped impact (RMS 55, attack 0 ms, the same
     * profile as its ranged impact 4670) against the generic call cue 188 (RMS 13). The 14 familiars with a spawn cue all
     * had it on every Call and teleport; a recall now plays the generic cue only (2009Scape `Familiar.call()`).
     */
    internal fun arrivalSoundIds(
        data: SummoningPouchData,
        summoned: Boolean = true,
    ): List<Int> = listOfNotNull(ARRIVAL_SOUND, FamiliarAudio.spawnSound(data).takeIf { summoned })

    /**
     * Automatic follow recovery is the same visible re-entry event as summon and Call. Keeping
     * it on this shared presentation path is important: the generic arrival sound is available
     * for every familiar, while the optional QC3 familiar-specific cue is emitted only when its
     * mapping is source-backed. A recovery must never silently become a soundless teleport just
     * because it was initiated by the follow task.
     */
    /**
     * The Summoning orb / panel "Call Follower" presentation for a follower that is not a familiar (an OSRS pet): the same
     * size-sensitive appearance graphic and generic arrival sound [ARRIVAL_SOUND] every familiar's Call plays, since the pet
     * is called through the same orb and panel buttons (owner 2026-09-30: "Call audio ontbreekt"). ADAPTED: OSRS has no
     * orb; its Call follower cue is not sourced, so the 667 call chain is used rather than an invented id.
     */
    fun playFollowerCall(player: Player, npc: Npc) = playRecoveryPresentation(player, npc)

    private fun playRecoveryPresentation(player: Player, npc: Npc) {
        val data = SummoningPouchData.values.firstOrNull { it.npc == npc.id }
        if (data == null) {
            // This should be unreachable for a live familiar. Keep the generic cue as a safe
            // fallback rather than inventing a per-NPC sound for an unknown definition.
            playAppearanceGraphic(npc)
            FamiliarAudio.play(player, ARRIVAL_SOUND)
        } else {
            playArrivalPresentation(player, npc, data, summoned = false)
        }
    }

    /**
     * Sourced revision-667 owner-death behaviour, and deliberately not the modern one.
     *
     * Two later RuneScape updates fix what this era did: the 22 August 2016 ninja strike added
     * "A beast of burden's inventory is now dropped to the floor when a player dies", and the
     * 13 November 2023 patch added "Familiars no longer despawn on death". Both are changes
     * *away* from the behaviour of this revision, so here the familiar despawns when its owner
     * dies and whatever it was carrying goes with it - it is not dropped for the killer, and it
     * is not kept.
     *
     * This is destructive, so it is isolated in its own function rather than reusing [dismiss]
     * (which drops the cargo, the correct behaviour for a voluntary dismissal). Serving the
     * modern, friendlier rule instead is a one-line change: call [dismiss] from the owner-death
     * hook in `familiar.plugin.kts`.
     */
    /** @param safeDeath the owner died in a safe minigame: the rescued cargo costs nothing to take back. */
    fun ownerDeath(
        player: Player,
        safeDeath: Boolean = false,
    ) {
        val npc = current(player) ?: return
        BeastOfBurden.discard(player, free = safeDeath)
        player.world.remove(npc)
        clearState(player)
        // The cargo is no longer lost here - CUSTOM_SERVER_OVERRIDE, see BeastOfBurden.release,
        // which posts its own red Death's Office line. This one only reports the familiar.
        player.message("Your familiar vanishes.")
        updateHud(player)
    }

    /**
     * Handles the familiar itself dying. Beast-of-burden cargo is released at the
     * familiar's death tile, then the owner's familiar state is cleared so a dead
     * NPC cannot continue following, attacking, renewing or receiving specials.
     */
    fun onDeath(npc: Npc) {
        val owner = npc.attr[DAMAGE_CREDIT_ATTR]?.get() as? Player ?: return
        if (owner.attr[FAMILIAR_ATTR]?.get() !== npc) return
        if (BeastOfBurden.isBobNpc(npc.id)) {
            // N503 D16 (owner 2026-11-01, OSRS): its items fall where it died, as the owner's ground items - not to Death's Office.
            BeastOfBurden.dropAtFamiliar(owner, npc.tile)
        }
        // Overnight 2026-10-02 block 6: the death was silent unless a player landed the killing blow (NpcCombatAudio.onDeath
        // only reached the killer) - the owner and everyone near hear it now, whoever killed it.
        FamiliarAudio.deathSound(npc)?.let { FamiliarAudio.play(owner, it) }
        clearState(owner)
        // Novite 667 Familiar.sendDeath (first death tick): the owner was never told (conform summoning, every familiar).
        owner.message("Your familiar slowly begins to fade away..")
        updateHud(owner)
    }
    /**
     * Darkan Pouch.dismiss(): plays the familiar's sourced despawn animation, then removes the npc
     * three ticks later so the animation has time to play on connected clients, instead of the npc
     * vanishing instantly. Familiars with no sourced despawn animation (Albino rat only, -1) are
     * removed immediately, unchanged from the prior behaviour.
     */
    private fun despawnWithAnimation(npc: Npc) {
        val despawnAnim =
            SummoningPouchData.values.firstOrNull { it.npc == npc.id }
                ?.let { SummoningSpawnDespawnAnimations.despawnAnim(it) }
                ?.takeIf { it != -1 }
        if (despawnAnim == null) {
            npc.world.remove(npc)
            return
        }
        despawnWithAnimation(npc, despawnAnim)
    }

    /** [animation], and the npc is gone [ticks] later. */
    internal fun despawnWithAnimation(
        npc: Npc,
        animation: Int,
        ticks: Int = 3,
    ) {
        npc.animate(animation)
        val world = npc.world
        world.queue {
            wait(ticks)
            world.remove(npc)
        }
    }

    private fun clearState(player: Player) {
        // The Familiar Inventory window belongs to a familiar that no longer exists - close it
        // before the state it renders is gone, on every despawn route (dismiss, expiry, either
        // death). Leaving it open would show a live-looking grid backed by nothing.
        FamiliarInventory.close(player)
        player.attr.remove(FAMILIAR_ATTR)
        player.attr.remove(FAMILIAR_NPC_ID_ATTR)
        player.timers.remove(FAMILIAR_LIFETIME_TIMER)
        player.attr.remove(FAMILIAR_PASSIVE_HEAL_CYCLES_ATTR)
        player.attr.remove(FAMILIAR_DRAIN_CYCLES_ATTR)
    }

    /** Common despawn-and-notify cleanup shared by expiry (timer or points) and manual dismiss. */
    private fun expire(
        player: Player,
        npc: Npc,
    ) {
        BeastOfBurden.release(player)
        despawnWithAnimation(npc)
        clearState(player)
        player.message("Your familiar has run out of time and returns home.")
        updateHud(player)
        // Same reason as dismiss: the Follower Details tab is permanent now, so expiry only needs
        // to blank the panel content (SummoningUi.refreshPanel), not move the player off it.
    }

    /** Called once/cycle per online player - see `familiar.plugin.kts`. */
    fun tick(player: Player) {
        // First, and unconditionally: the deferred interface gating. It has to run on the cycle
        // *after* the varps it competes with were flushed (see SummoningUi.invalidate), and it has
        // to run when there is no familiar too - clearing the panel after a dismiss is precisely
        // the case the owner reported as "stale Steel titan graphics".
        SummoningUi.settle(player)
        val npc = current(player) ?: return
        flushAppearanceGraphic(npc)
        regenerateSpecialPoints(player)
        applyPassiveHealing(player, npc)
        SummoningPouchData.values.firstOrNull { it.npc == npc.id }?.let {
            drainPoints(player, it)
            FamiliarUpkeep.tick(player, npc, it, if (player.timers.has(FAMILIAR_LIFETIME_TIMER)) player.timers[FAMILIAR_LIFETIME_TIMER] else 0)
        }
        FamiliarCombat.assist(player)
        if (!player.timers.has(FAMILIAR_LIFETIME_TIMER)) {
            // Lifetime ran out - real RS despawns the familiar, it doesn't just sit there inert.
            expire(player, npc)
            return
        }
        // Owner 2026-10-04 (priority 2, after testing the Darkan port: "summoning familiars are still running" - answer: "always
        // walk", also while he runs): Void Follow - a follower never runs (Movement.kt: a run step only if character.running, never
        // set for followers); it falls behind a running owner and is called back beside him past FOLLOW_RECOVERY_DISTANCE.
        follow(player, npc, runs = false)
        updateHud(player)
    }

    /**
     * Authentic follower movement, rewritten 2026-09-06 after the owner's round-2 retest still
     * reported "stays much too far behind" and "clips through walls".
     *
     * The three things real 2011 familiar following actually requires, and what each fixes:
     *
     * (1) CHASE THE OWNER'S END-OF-CYCLE TILE, NOT ITS CURRENT ONE. This runs inside
     *     `SequentialPlayerCycleTask`, well before `SequentialSynchronizationTask` moves anyone;
     *     `PlayerPreSynchronizationTask` (players) runs there *before*
     *     `NpcPreSynchronizationTask` (npcs), so within one cycle the owner moves first and the
     *     familiar moves second - exactly like real RS, where a familiar steps into the tile its
     *     owner just left. To land there, the target must be where the owner will *finish* this
     *     cycle. [MovementQueue.cycle] consumes two queued steps for a running pawn and one for a
     *     walking one, so that tile is the owner's second queued step while running and its first
     *     while walking. The previous code always used the first step, which is one full tile
     *     short every single cycle a running owner moves - a permanent, compounding gap that
     *     never closes while the owner keeps running. That is the "much too far behind" bug.
     *
     * (2) MATCH THE OWNER'S SPEED. A familiar chasing a running owner has to cover two tiles per
     *     cycle too, so the step type mirrors how far the owner is actually moving this cycle
     *     rather than the owner's run *toggle* (which is on even while the owner stands still).
     *
     * (3) DON'T STOP DEAD ON OTHER CREATURES. [MovementQueue.cycle] clears an npc's entire queue
     *     when its next tile holds any other pawn. A familiar walking one tile behind its owner
     *     targets occupied tiles constantly, and every such cycle it froze and lost another tile.
     *     [Npc.ignoresEntityCollision] (set at spawn) exempts familiars from that entity check
     *     only - scenery/wall collision is a separate `canTraverse` test and is untouched, so
     *     this cannot reintroduce wall clipping.
     *
     * Walls: routing stays on [BFSPathFindingStrategy] - genuine breadth-first search with
     * per-tile `isStepBlocked` collision - rather than [gg.rsmod.game.model.path.strategy.SimplePathFindingStrategy],
     * which is what `Pawn.walkTo` resolves to for a non-player pawn and which has no real obstacle
     * routing. Remaining reports of a familiar crossing scenery are the recovery teleport below
     * firing, not the walk: it is now gated on the familiar genuinely being unable to path (a
     * different plane, or beyond the distance at which the client can even render it), which is
     * the same "your familiar reappears next to you" behaviour real RS has after a teleport.
     */
    /**
     * Darkan Familiar.processNPC / Pet (revision 727): a follower is called back next to its owner when it is not within 12 tiles
     * (or on another plane). Was Void's 15 (owner 2026-10-04: "port everything from darkan"; follow reported 3x STILL).
     */
    const val FOLLOW_RECOVERY_DISTANCE = 12

    /** How many ticks a follower stands without a way to its owner before it is put beside him. */
    internal const val SHUT_OUT_TICKS = 3
    private val SHUT_OUT = gg.rsmod.game.model.attr.AttributeKey<Int>()
    private val OWNER_STOOD = gg.rsmod.game.model.attr.AttributeKey<Int>()

    /**
     * RCV-010 D2 root cause ("familiar noclips while following"): the recovery teleport used the rounded-up Euclidean
     * `Tile.getDistance`, so a familiar trailing diagonally (e.g. 11 east + 11 north = 16) was teleported next to its
     * owner while it could still walk - on screen, a jump through scenery. Void `Follow.kt` teleports a follower only
     * when the planes differ or the Chebyshev distance (`Tile.distanceTo` → `Distance.chebyshev`) exceeds 15; this is
     * that rule. Returns "plane", "distance" or null (keep walking).
     */
    fun followRecoveryReason(
        npcTile: Tile,
        ownerTile: Tile,
    ): String? =
        when {
            npcTile.height != ownerTile.height -> "plane"
            !npcTile.isWithinRadius(ownerTile, FOLLOW_RECOVERY_DISTANCE) -> "distance"
            else -> null
        }

    /**
     * [recovered] is the presentation of a recovery teleport: a familiar's arrival effect, nothing for an OSRS pet ([Pets]).
     * [runs]: the follower keeps up with a running owner - every familiar (Novite 667) and the OSRS pets Nexling and Babi
     * ([Pets.FAST_PETS]); every other OSRS pet walks.
     */
    internal fun follow(
        player: Player,
        npc: Npc,
        runs: Boolean = false,
        recovered: (Player, Npc) -> Unit = { _, n -> playFollowRecoveryPresentation(n) },
    ) {
        val recovery = followRecoveryReason(npc.tile, player.tile)
        if (recovery != null) {
            // RCV-010 D2 evidence (owner "familiar noclips while following"): every recovery teleport is traced (recover).
            recover(player, npc, recovery, recovered)
            return
        }
        // Combat owns its chase path; following must not overwrite it every player tick. A dead
        // target is explicitly cleared here so a familiar cannot remain in a permanent idle
        // state because its combat lock outlived the target.
        val combatTarget = npc.getCombatTarget()
        if (combatTarget?.isAlive() == true) {
            npc.approach?.takeIf { it.follower }?.let { npc.approach = null }
            return
        }
        if (combatTarget != null) {
            npc.removeCombatTarget()
            npc.resetFacePawn()
        }
        /*
         * Darkan EntityFollow (rev 727, game/model/entity/actions/EntityFollow.java) - owner 2026-10-04 priority 2: "familiars still
         * run", "pathing weird", "they face wherever the player looks"; every earlier home-made follow failed.
         *
         *  - Facing: Darkan faceEntity(owner) on start and on every re-route and keeps it until the follow stops; Npc.cycle used to
         *    drop the face target whenever the familiar's corner was more than one tile from its owner (every tick it trailed, and
         *    always for a 2x2+ body on the west/south side), so it faced its walking direction = where the owner looked.
         *  - Target: the owner's tile at the start of the tick. Darkan moves npcs before players and routes to that tile; here the
         *    familiar moves after its owner, towards the same tile, which ends in the same place. The old end-of-cycle target
         *    (justified by a reversed tick order) re-routed the familiar to a tile it could only reach by running.
         *  - Stop: in range 0 and lineOfSightTo(owner, melee) = MeleeReach.bordersWithoutWall (an edge shared with the owner, no
         *    wall between). Nothing else happens then (Darkan does not reset its steps).
         *  - Route: routeEntityToEntity(objShape -2) = a melee route to the owner's body; addSteps(route, run ? 2 : 1) - familiars
         *    are setRun(true) (2 steps when the route has 2), pets walk (1). rsmod2 findPath walks to the closest tile when the
         *    owner cannot be reached (moveNear), which the search's partial route is.
         */
        npc.attr[gg.rsmod.game.model.attr.HOLD_FACING_ATTR] = true
        val target = player.tile
        if (gg.rsmod.game.model.path.MeleeReach.bordersWithoutWall(
                npc.world.collision, npc.tile, npc.getSize(), npc.getSize(), target, player.getSize(), player.getSize(),
            )
        ) {
            npc.facePawn(player)
            // N245: the owner may still walk onto it this tick - the follower then steps out of him (PawnPathAction.beforeStep).
            npc.approach = followApproach(player, npc, target, MovementQueue.StepType.FORCED_WALK, 1)
            return
        }
        val request =
            PathRequest.Builder()
                .setPoints(Tile(npc.tile), Tile(target))
                .setSourceSize(npc.getSize(), npc.getSize())
                .setTargetSize(player.getSize(), player.getSize())
                .setTouchRadius(1)
                .clipPathNodes(node = true, link = true)
                .clipDiagonalTiles()
                .clipOverlapTiles()
                .build()
        val route = BFSPathFindingStrategy(npc.world.collision).calculateRoute(request)
        val ownerFootprint = footprint(target, player.getSize())
        // Darkan addSteps(route, run ? 2 : 1). Owner 2026-10-04 ("familiars still run" - 154124: speed-2 bursts while he walked):
        // a familiar takes its second step only while its owner really runs this tick (MovementQueue's own decision), so it walks
        // beside a walking owner and runs beside a running one.
        val steps = route.path.toList().dropLastWhile { step -> footprint(step, npc.getSize()).any { it in ownerFootprint } }
            .take(if (runs && ownerRunsThisCycle(player)) 2 else 1)
        if (!route.success) {
            gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.SUMMON) {
                "familiar ${npc.id} cannot reach ${player.username}: ${if (steps.isEmpty()) "waits" else "walks to the closest tile ${route.tail}"}, no teleport"
            }
        }
        // PET-GEBOUW-IN (owner 2026-12-31, "battle pet lijkt niet goed te teleporteren naar de owner wanneer je een gebouw binnen gaat"):
        // a door that shut behind the owner, or a doorway too small for its body, leaves it standing at the nearest tile outside, well
        // within the twelve tiles. After [SHUT_OUT_TICKS] ticks there without a way to him it comes to his side, if there is room.
        // Only while he stands still: a wide follower that waits at a corner as he walks on through a street catches up by itself.
        val stands = npc.attr[OWNER_STOOD] == player.tile.as30BitInteger
        npc.attr[OWNER_STOOD] = player.tile.as30BitInteger
        val shutOut = if (!route.success && steps.isEmpty() && stands) (npc.attr[SHUT_OUT] ?: 0) + 1 else 0
        npc.attr[SHUT_OUT] = shutOut
        if (shutOut >= SHUT_OUT_TICKS && recoveryPlacement(player, npc) != null) {
            npc.attr[SHUT_OUT] = 0
            recover(player, npc, "shut out", recovered)
            return
        }
        if (steps.isEmpty()) {
            npc.movementQueue.clear()
        } else {
            val stepType = if (steps.size >= 2) MovementQueue.StepType.FORCED_RUN else MovementQueue.StepType.FORCED_WALK
            npc.walkPath(java.util.ArrayDeque(steps), stepType = stepType, detectCollision = true)
            // N245 (conformance 'walk: never on the owner's tile', bull ant / desert wyrm / evil turnip / spirit mosquito): the
            // route aims at the owner's tile from the START of the tick, but the owner moves first - checked again right before the
            // follower moves, against where he stands then (PawnPathAction.beforeStep): beside him = no step, else a new route there.
            npc.approach = followApproach(player, npc, target, stepType, steps.size)
        }
        npc.facePawn(player)
    }

    private fun followApproach(
        player: Player,
        npc: Npc,
        ownerTile: Tile,
        stepType: MovementQueue.StepType,
        maxSteps: Int,
    ) = gg.rsmod.game.action.PawnPathAction.Approach(
        java.lang.ref.WeakReference(player), 1, false, Tile(ownerTile), stepType, follower = true, maxSteps = maxSteps,
    )

    /**
     * Whether a familiar of [npcSize] with its south-west corner on [npcTile] is already standing
     * where a follower should stand, relative to an owner of [ownerSize] on [ownerTile].
     *
     * Being in the follow slot is **two** conditions, and the previous implementation tested
     * neither of them properly. It asked `npc.tile.isWithinRadius(target, 1)`, which compares the
     * familiar's south-west *corner* against the owner's tile. For a size-2 familiar the corner
     * can sit on the owner's south-west diagonal - inside that radius - while the familiar's own
     * body covers the owner completely. Because the caller returns as soon as this is true, such
     * a familiar never routed anywhere again and stayed embedded in its owner permanently. That
     * is the owner's "familiar can appear partly inside the player" report, and it applied to the
     * 43 of 78 familiars this cache gives `size=2` - the common case, not an exotic one.
     *
     * So the test is expressed over footprints: the familiar must be **touching** the owner and
     * must **not overlap** them, which is what a real 2011 follower does.
     */
    /**
     * Whether [player] moves two tiles this cycle - the same decision [MovementQueue.cycle] makes: the FIRST queued step's
     * type (NORMAL = the run toggle, varp 173 == 1, never while resting; FORCED_RUN = only with energy left; FORCED_WALK =
     * never) and a second step queued.
     */
    internal fun ownerRunsThisCycle(player: Player): Boolean {
        val steps = player.movementQueue.peekSteps(2)
        if (steps.size < 2) return false
        return when (steps.first().type) {
            MovementQueue.StepType.NORMAL -> player.isRunning() && !player.isResting()
            MovementQueue.StepType.FORCED_RUN -> player.runEnergy >= 1.0
            MovementQueue.StepType.FORCED_WALK -> false
        }
    }

    /**
     * The automatic follow recovery (another plane, or more than [FOLLOW_RECOVERY_DISTANCE] tiles away): Novite 667
     * `Familiar.processNPC` -> `call(false)` shows only the size 1314/1315 appearance graphic, Void `Follow.tick` not even
     * that. No sound and no spawn animation (owner B1/A4: every recall played sound 188 and the titan's spawn cue). The
     * player's own "Call follower" keeps the full call presentation ([call]).
     */
    private fun playFollowRecoveryPresentation(npc: Npc) = playAppearanceGraphic(npc)

    /** Chebyshev tiles between two square bodies (0 = overlapping, 1 = touching). */
    internal fun footprintGap(
        aTile: Tile,
        aSize: Int,
        bTile: Tile,
        bSize: Int,
    ): Int {
        val a = aSize.coerceAtLeast(1)
        val b = bSize.coerceAtLeast(1)
        val dx = maxOf(0, aTile.x - (bTile.x + b - 1), bTile.x - (aTile.x + a - 1))
        val dz = maxOf(0, aTile.z - (bTile.z + b - 1), bTile.z - (aTile.z + a - 1))
        return maxOf(dx, dz)
    }

    fun isInFollowSlot(
        npcTile: Tile,
        npcSize: Int,
        ownerTile: Tile,
        ownerSize: Int,
    ): Boolean {
        val owner = footprint(ownerTile, ownerSize)
        val standing = footprint(npcTile, npcSize)
        if (standing.any { it in owner }) {
            return false
        }
        return standing.any { tile -> owner.any { tile.isWithinRadius(it, 1) } }
    }

    /** Every tile a pawn of [size] occupies with its south-west corner on [origin]. */
    private fun footprint(
        origin: Tile,
        size: Int,
    ): List<Tile> =
        (0 until size.coerceAtLeast(1)).flatMap { x ->
            (0 until size.coerceAtLeast(1)).map { z -> origin.transform(x, z) }
        }
}
