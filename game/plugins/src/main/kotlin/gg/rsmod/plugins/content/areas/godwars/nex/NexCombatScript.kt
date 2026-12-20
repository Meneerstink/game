package gg.rsmod.plugins.content.areas.godwars.nex

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.ANIM_CALL_MINION
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.ANIM_MAGIC
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.ANIM_NO_ESCAPE
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.ANIM_SIPHON
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.ANIM_SPECIAL
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.CENTRE
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.GFX_BLOOD_HIT
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.GFX_DARKNESS
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.GFX_ICE_HIT
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.GFX_ICE_PRISON
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.GFX_NO_ESCAPE
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.GFX_PLAYER_SACRIFICE
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.GFX_SHADOW_TRAP
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.GFX_SIPHON
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.PROJ_BLOOD
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.PROJ_MAGIC
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.PROJ_SHADOW
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.PROJ_SMOKE_ZAROS
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.Phase
import gg.rsmod.plugins.content.areas.godwars.nex.NexOsrsRules.Special
import gg.rsmod.plugins.content.combat.*
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.Prayers

/**
 * SPELER-20261220-2 (eigenaar 20-12 'nex compleet nakijken langs de donors'): Nex fights by the OSRS rules ([NexOsrsRules], source
 * TSPS-241 = OSRS rev 234 captures + Wiki). Replaces the Darkan rev-727 port (attack-counter specials, 50 hit cap, x0.6 prayer).
 * The 667 animations, graphics, projectiles and sounds stay.
 *
 * - An attack every 4 ticks. Each phase opens with a special (4 ticks after its line), then a special after every 5 auto attacks;
 *   the phase's two specials take turns and the next phase starts in the lane of the last special ([NexOsrsRules.Schedule]).
 *   Every special sets its own wait until her next attack ([Special.hold]).
 * - Auto attack: melee (27) only on a target straight beside her body, at most 3 in a row; otherwise the phase's spell (33; the
 *   shadow arrows 60 beside her down to 2 at 10 tiles). Protection: melee x0.2 (Zaros x1/3), magic/ranged x0.5. She keeps a
 *   target 4 attacks, then turns to the nearest other player within 10.
 * - Smoke: poison on damage, and a landing may drag someone 2-6 tiles away to her (1 in 4, 1 in 8 praying magic).
 *   Shadow drains prayer by a tenth of the damage, blood hits the 3x3 around her target and heals a quarter, ice drains half the
 *   damage from prayer and freezes (not through Protect from Magic), Zaros drains 5 prayer.
 */
object NexCombatScript : CombatScript() {
    override val ids = intArrayOf(gg.rsmod.plugins.api.cfg.Npcs.NEX)

    private val schedule = NexOsrsRules.Schedule()

    /** Attacks (auto or special) in the current phase: the trace's count=, and the Zaros form cycle (4 attacks a form). */
    var phaseAttacks = 0
        private set
    private var countPhase: Phase? = null
    private var meleeChain = 0
    private var attacksOnTarget = 0
    private var lastTarget: Pawn? = null
    private var busy = false

    /** The running Dash (world-owned, see [dash]); [busy] is set while it runs. */
    private var rush: Any? = null

    /** Tests fix the drag roll of a smoke landing (true = always, false = never); null = the OSRS chance. */
    internal var dragRollForTests: Boolean? = null

    /** Tests that check one mechanic switch the specials off (auto attacks only). */
    internal var onlyAutosForTests = false

    /**
     * N25: Darkan's per-tick npc combat process (the delay counts down each tick, an attack fires when it is 0); a lost target is
     * replaced by another arena player instead of ending her fight.
     */
    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        val world = npc.world
        val enc = NexEncounter
        var exit = "no-target"

        while (true) {
            if (!enc.fightActive || enc.nex !== npc) { exit = "fight-over"; break }
            // The Dash owns Nex while it runs (its start is an aisle end, possibly beyond canEngage's reach).
            if (busy) {
                it.wait(1)
                continue
            }
            val current = npc.getCombatTarget()
            var target: Pawn =
                if (current != null && npc.canEngageCombat(current)) {
                    current
                } else {
                    enc.players().filter { npc.canEngageCombat(it) }.randomOrNull()?.also { npc.setCombatTarget(it) } ?: break
                }
            if (enc.intro || enc.siphoning || busy || !npc.isAttackDelayReady()) {
                it.wait(1)
                continue
            }
            if (countPhase != enc.phase) phaseStarted(enc.phase)
            target = retarget(npc, target)
            npc.facePawn(target)
            enc.consumeFirstStageAttack()
            val phase = enc.phase
            val special = if (onlyAutosForTests) null else schedule.next(phase)
            val count = phaseAttacks
            if (special != null) {
                traceAttack(npc, count, special.name)
                performSpecial(npc, target, special)
                schedule.specialDone(phase)
                meleeChain = 0
            } else {
                if (!autoAttack(it, npc, target)) {
                    it.wait(1)
                    continue
                }
                schedule.autoDone()
                traceAttack(npc, count, "AUTO")
            }
            phaseAttacks++
            noteTargetAttack(target)
            if (phase == Phase.ZAROS) {
                val form = NexZarosForms.formAfterAttacks(phaseAttacks)
                if (form != NexZarosForms.formOf(npc)) NexZarosForms.apply(npc, form)
            }
            npc.postAttackLogic(target)
            // TSPS Specials: every special returns its own wait until her next attack (nex.json nextAttackTicks).
            if (special != null) npc.timers[gg.rsmod.game.model.timer.ATTACK_DELAY] = special.hold
            it.wait(1)
        }
        // N25: why Nex stopped attacking - breach trace (watched npc ids).
        if (gg.rsmod.game.model.BreachTrace.watches(npc.id)) {
            gg.rsmod.game.model.BreachTrace.log("combat.exit") { "npc=${npc.id}#${npc.index} script=nex reason=$exit cycle=${world.currentCycle}" }
        }
        npc.resetFacePawn()
        npc.removeCombatTarget()
    }

    /**
     * Fight.startPhase: the phase opens with a special 4 ticks after its line (NexEncounter: the end of the intro and every minion's
     * death), in the lane of the last special.
     */
    fun phaseStarted(phase: Phase, npc: Npc? = null) {
        if (countPhase == phase) return
        countPhase = phase
        phaseAttacks = 0
        meleeChain = 0
        schedule.phaseStarted(phase)
        npc?.timers?.set(gg.rsmod.game.model.timer.ATTACK_DELAY, NexOsrsRules.PHASE_START_TICKS)
    }

    /** Fight.retarget: after 4 attacks on one player she turns to the nearest other player within 10 tiles. */
    private fun retarget(npc: Npc, target: Pawn): Pawn {
        if (target !== lastTarget) {
            lastTarget = target
            attacksOnTarget = 0
            return target
        }
        if (attacksOnTarget < NexOsrsRules.RETARGET_EVERY) return target
        val next =
            NexEncounter.players()
                .filter { it !== target && NexEncounter.distanceToBody(npc, it.tile) <= NexOsrsRules.MAGIC_RANGE && npc.canEngageCombat(it) }
                .minByOrNull { NexEncounter.distanceToBody(npc, it.tile) }
        attacksOnTarget = 0
        if (next == null) return target
        npc.setCombatTarget(next)
        lastTarget = next
        meleeChain = 0
        return next
    }

    private fun noteTargetAttack(target: Pawn) {
        if (target === lastTarget) attacksOnTarget++
    }

    /** Soul Split (Zaros form 13448) heals one fifth of the incoming damage. */
    fun soulSplitAmount(damage: Int): Int = damage / 5

    private fun traceAttack(npc: Npc, count: Int, what: String) {
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.COMBAT) {
            "nex attack npc ${npc.id}#${npc.index} phase=${NexEncounter.phase} count=$count special=$what"
        }
    }

    private fun performSpecial(npc: Npc, target: Pawn, special: Special) {
        when (special) {
            Special.VIRUS -> virusAttack(npc)
            Special.DASH -> dash(npc)
            Special.DARKNESS -> embraceDarkness(npc)
            Special.SMASH -> shadowSmash(npc)
            Special.SIPHON -> siphon(npc)
            Special.SACRIFICE -> bloodSacrifice(npc, target)
            Special.PRISON -> icePrison(npc, target)
            Special.CONTAINMENT -> {
                npc.forceChat("Contain this!")
                NexEncounter.playEncounterSound(npc, NexEncounter.SOUND_ICE_BARRICADE)
                npc.animate(ANIM_SPECIAL)
                npc.stopMovement()
                NexEncounter.containment(npc)
            }
        }
    }

    /**
     * Attacks.attack: melee when her target stands straight beside her body (at most 3 in a row), otherwise the phase's spell.
     * False = she is still walking towards a target beyond 10 tiles (no attack this tick).
     */
    private suspend fun autoAttack(it: QueueTask, npc: Npc, target: Pawn): Boolean {
        val phase = NexEncounter.phase
        if (NexEncounter.distanceToBody(npc, target.tile) > NexOsrsRules.MAGIC_RANGE) {
            if (!npc.moveToAttackRange(it, target, distance = NexOsrsRules.MAGIC_RANGE, projectile = true)) return false
            if (phase != NexEncounter.phase) return false
        }
        if (meleeChain < NexOsrsRules.MELEE_CHAIN && straightBeside(npc, target.tile)) {
            meleeChain++
            meleeAttack(npc, target)
            return true
        }
        meleeChain = 0
        when (phase) {
            Phase.SMOKE -> smokeAttack(npc)
            Phase.SHADOW -> shadowAttack(npc)
            Phase.BLOOD -> bloodAttack(npc, target)
            Phase.ICE -> iceAttack(npc)
            Phase.ZAROS -> zarosAttack(npc)
        }
        return true
    }

    /** A tile touching one side of her body (not a diagonal corner, not under her). */
    internal fun straightBeside(npc: Npc, tile: Tile): Boolean {
        if (tile.height != npc.tile.height) return false
        val size = npc.getSize()
        val minX = npc.tile.x
        val minZ = npc.tile.z
        val maxX = minX + size - 1
        val maxZ = minZ + size - 1
        val besideX = (tile.x == minX - 1 || tile.x == maxX + 1) && tile.z in minZ..maxZ
        val besideZ = (tile.z == minZ - 1 || tile.z == maxZ + 1) && tile.x in minX..maxX
        return besideX || besideZ
    }

    /**
     * One Nex hit: the accuracy roll ignores the "npc never lands on a protection prayer" rule; a protection PRAYER cuts the max
     * ([NexOsrsRules.protectionMultiplier]), a Deflect curse keeps its own cut (AncientCurses.deflectDamageTaken in dealHit).
     */
    private fun nexHit(
        npc: Npc,
        target: Pawn,
        style: CombatClass,
        max: Double,
        delay: Int,
        hitType: HitType,
        onHit: (Int) -> Unit = {},
    ) {
        val accuracy =
            when (style) {
                CombatClass.MAGIC -> MagicCombatFormula.getUnprotectedAccuracy(npc, target)
                CombatClass.RANGED -> RangedCombatFormula.getUnprotectedAccuracy(npc, target)
                else -> MeleeCombatFormula.getUnprotectedAccuracy(npc, target)
            }
        val land = accuracy >= npc.world.randomDouble()
        val phase = NexEncounter.phase
        val prayer = target.isProtectedFrom(style) && !AncientCurses.deflects(target, style)
        val realMax = if (prayer) max * NexOsrsRules.protectionMultiplier(style == CombatClass.MELEE, phase) else max
        val soulSplit = phase == Phase.ZAROS && NexZarosForms.soulSplitActive(NexZarosForms.formOf(npc))
        npc.dealHit(target = target, maxHit = realMax, landHit = land, delay = delay, hitType = hitType, onHit = { hit ->
            val damage = hit.hit.hitmarks.sumOf { it.damage }
            if (soulSplit && damage > 0 && npc.isAlive() && npc.isSpawned() && NexEncounter.nex === npc) {
                NexEncounter.heal(npc, soulSplitAmount(damage))
            }
            onHit(damage)
        })
    }

    /* ------------------------------- shared ------------------------------- */

    /** Attacks.melee: 27 in every phase, anim 6354 (her 667 attack animation); Zaros: Turmoil on 1 in 4 outside Soul Split. */
    private fun meleeAttack(npc: Npc, target: Pawn) {
        npc.prepareAttack(CombatClass.MELEE, StyleType.SLASH, WeaponStyle.AGGRESSIVE)
        npc.animate(npc.combatDef.attackAnimation)
        val zaros = NexEncounter.phase == Phase.ZAROS
        val turmoil = zaros && !NexZarosForms.soulSplitActive(NexZarosForms.formOf(npc))
        nexHit(npc, target, CombatClass.MELEE, NexOsrsRules.MELEE_MAX, 1, HitType.MELEE) { damage ->
            if (turmoil && damage > 0 && target is Player && npc.world.randomDouble() < NexOsrsRules.TURMOIL_CHANCE) {
                for (stat in DRAIN_STATS) target.skills.decrementCurrentLevel(stat, NexOsrsRules.TURMOIL_DRAIN, capped = false)
            }
        }
    }

    /** Attacks.smoke: smoke barrage at every arena player, poison on damage; a landing may drag someone in. */
    private fun smokeAttack(npc: Npc) {
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(ANIM_CALL_MINION)
        npc.graphic(1214)
        var dragged = false
        for (player in NexEncounter.players()) {
            npc.world.spawn(npc.createProjectile(player, PROJ_SMOKE_ZAROS, ProjectileType.MAGIC))
            nexHit(npc, player, CombatClass.MAGIC, NexOsrsRules.MAGIC_MAX, 2, HitType.MAGIC) { damage ->
                player.graphic(NexEncounter.GFX_MAGIC_IMPACT)
                if (damage > 0) player.poison(8)
                if (!dragged && dragRoll(npc, player)) {
                    dragged = true
                    pullPlayer(npc, player)
                }
            }
        }
    }

    /** Wiki/drag: a player 2-6 tiles from her body, 1 in 4 (1 in 8 praying against magic). */
    private fun dragRoll(npc: Npc, player: Player): Boolean {
        if (!npc.isSpawned() || npc.isDead() || NexEncounter.nex !== npc || NexEncounter.phase != Phase.SMOKE || busy) return false
        if (NexEncounter.distanceToBody(npc, player.tile) !in NexOsrsRules.DRAG_DISTANCE) return false
        dragRollForTests?.let { return it }
        return npc.world.randomDouble() < NexOsrsRules.dragChance(player.isProtectedFrom(CombatClass.MAGIC))
    }

    /** Attacks.zaros: a magic attack (33) at every arena player, 5 prayer off a damaging hit. */
    private fun zarosAttack(npc: Npc) {
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(ANIM_CALL_MINION)
        for (player in NexEncounter.players()) {
            npc.world.spawn(npc.createProjectile(player, PROJ_SMOKE_ZAROS, ProjectileType.MAGIC))
            nexHit(npc, player, CombatClass.MAGIC, NexOsrsRules.MAGIC_MAX, 2, HitType.MAGIC) { damage ->
                player.graphic(NexEncounter.GFX_MAGIC_IMPACT)
                drainPrayer(player, NexOsrsRules.prayerDrain(Phase.ZAROS, damage))
            }
        }
    }

    private fun drainPrayer(player: Player, amount: Int) {
        if (amount > 0) player.decreasePrayerPoints(amount.coerceAtMost(player.getCurrentPrayerPoints()))
    }

    /** The drag on the farthest arena player (the reflection entry of the tests; the fight drags through [smokeAttack]). */
    private fun pullAttack(npc: Npc) {
        val player = NexEncounter.players().maxByOrNull { NexEncounter.distanceToBody(npc, it.tile) } ?: return
        pullPlayer(npc, player)
    }

    /**
     * Drag: "Nex draws you in..." - the player lands beside her body; one praying is injured and cannot use protection prayers
     * for 8 ticks. The pull is owned by the player (a world queue could outlive his death or logout).
     */
    private fun pullPlayer(npc: Npc, player: Player) {
        // N25: the fight the player was in when he was pulled is handed back when the lock ends.
        val fighting = player.getCombatTarget()
        player.stopMovement()
        npc.animate(ANIM_MAGIC)
        npc.setCombatTarget(player)
        npc.facePawn(player)
        npc.stopMovement()
        player.lockingQueue(priority = TaskPriority.STRONG) {
            wait(1)
            if (!npc.isSpawned() || npc.isDead() || !player.isOnline || player.isDead() || !NexEncounter.inArena(player.tile)) {
                return@lockingQueue
            }
            player.animate(14388)
            player.graphic(GFX_PLAYER_SACRIFICE)
            wait(1)
            if (!npc.isSpawned() || npc.isDead() || !player.isOnline || player.isDead() || !NexEncounter.inArena(player.tile)) {
                return@lockingQueue
            }
            besideBody(npc)?.let { player.moveTo(it) }
            player.message(DRAG_MESSAGE)
            if (protectionOn(player)) {
                player.message(INJURED_MESSAGE)
                NexPrayer.disableProtection(player, NexOsrsRules.PRAYER_BLOCK_TICKS)
            }
            if (fighting != null && fighting.isAlive() && (fighting !is Npc || fighting.isSpawned()) && player.getCombatTarget() == null) {
                player.setCombatTarget(fighting)
                player.world.plugins.executeCombat(player)
            }
        }
    }

    const val DRAG_MESSAGE = "<col=ff3045>Nex draws you in...</col>"
    const val INJURED_MESSAGE = "You've been injured and can't use protection prayers!"

    private fun protectionOn(player: Player): Boolean =
        player.isProtectedFrom(CombatClass.MELEE) || player.isProtectedFrom(CombatClass.MAGIC) || player.isProtectedFrom(CombatClass.RANGED)

    /** A free tile straight beside Nex's body (no diagonal corner, never under her). */
    private fun besideBody(npc: Npc): Tile? {
        val size = npc.getSize()
        val ring = ArrayList<Tile>()
        for (dx in -1..size) {
            for (dz in -1..size) {
                if (dx in 0 until size && dz in 0 until size) continue
                if ((dx == -1 || dx == size) && (dz == -1 || dz == size)) continue
                val tile = npc.tile.transform(dx, dz)
                if (!npc.world.collision.isClipped(tile)) ring.add(tile)
            }
        }
        return if (ring.isEmpty()) null else ring[npc.world.random(ring.size - 1)]
    }

    /**
     * Dash: "There is..." - on tick 5 she stands at the end of an aisle, "NO ESCAPE!", and charges through it on tick 6: up to 50 to
     * anyone in the aisle. Then back to her centre tile. The rush is world-owned (N25 round 2: an interrupt of her combat queue
     * must never strand it), keyed by its own [rush] token; every step checks that the fight is still this Nex's.
     */
    private fun dash(npc: Npc) {
        val token = Any()
        rush = token
        busy = true
        npc.forceChat("There is...")
        NexEncounter.playEncounterSound(npc, NexEncounter.SOUND_NO_ESCAPE_START)
        npc.animate(ANIM_NO_ESCAPE)
        npc.graphic(GFX_NO_ESCAPE)
        val world = npc.world
        world.queue {
            try {
                wait(NexOsrsRules.DASH_ESCAPE_TICK - 1)
                if (!rushing(token, npc)) return@queue
                val aisle = NexOsrsRules.AISLES[world.random(NexOsrsRules.AISLES.size - 1)]
                npc.moveTo(Tile(aisle.end))
                npc.forceChat("NO ESCAPE!")
                NexEncounter.playEncounterSound(npc, NexEncounter.SOUND_NO_ESCAPE_HIT)
                wait(1)
                if (!rushing(token, npc)) return@queue
                for (player in NexEncounter.players()) {
                    if (!aisle.contains(player.tile)) continue
                    player.animate(10070)
                    player.hit(world.random(0..NexOsrsRules.DASH_MAX), HitType.REGULAR_HIT, source = npc)
                }
                wait(1)
                if (!rushing(token, npc)) return@queue
                npc.moveTo(Tile(CENTRE))
            } finally {
                if (rush === token) {
                    rush = null
                    busy = false
                }
            }
        }
    }

    /** The rush [token] is still the live one and its Nex is still fighting (not dead, removed or replaced by a new fight). */
    private fun rushing(token: Any, npc: Npc): Boolean =
        rush === token && NexEncounter.fightActive && NexEncounter.nex === npc && npc.isSpawned() && !npc.isDead()

    /* ------------------------------- smoke ------------------------------- */

    /**
     * Specials.virus "Let the virus flow through you!": the player with the lowest magic defence (the farthest on a tie) is infected
     * for 11 ticks; he coughs on tick 2, 5 and 8 and passes it to anyone beside him ([NexEncounter.infect]).
     */
    private fun virusAttack(npc: Npc) {
        npc.forceChat("Let the virus flow through you!")
        NexEncounter.playEncounterSound(npc, NexEncounter.SOUND_VIRUS)
        npc.animate(ANIM_CALL_MINION)
        val victim =
            NexEncounter.players().sortedWith(
                compareBy<Player> { it.getBonus(gg.rsmod.plugins.api.BonusSlot.DEFENCE_MAGIC) }
                    .thenByDescending { NexEncounter.distanceToBody(npc, it.tile) },
            ).firstOrNull() ?: return
        NexEncounter.infect(victim)
    }

    /** The virus drains 4 (2 behind a gas mask, facemask or slayer helmet) of prayer and of the player's best combat stat. */
    fun virusCough(player: Player) {
        player.forceChat("*Cough*")
        val drain = NexOsrsRules.virusDrain(virusProtected(player))
        drainPrayer(player, drain)
        val best = VIRUS_STATS.maxByOrNull { player.skills.getCurrentLevel(it) } ?: return
        player.skills.decrementCurrentLevel(best, drain, capped = false)
    }

    private fun virusProtected(player: Player): Boolean =
        VIRUS_MASKS.any { player.equipment.contains(it) }

    private val VIRUS_MASKS = intArrayOf(Items.GAS_MASK, Items.FACE_MASK, Items.SLAYER_HELMET, Items.FULL_SLAYER_HELMET)
    private val VIRUS_STATS = intArrayOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE, Skills.RANGED, Skills.MAGIC)
    private val DRAIN_STATS = intArrayOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE, Skills.RANGED, Skills.MAGIC)

    /* ------------------------------- shadow ------------------------------- */

    /** Attacks.shadow: arrows at every player within 10 tiles, 60 beside her down to 2 at 10; prayer -ceil(damage / 10). */
    private fun shadowAttack(npc: Npc) {
        npc.prepareAttack(CombatClass.RANGED, StyleType.RANGED, WeaponStyle.ACCURATE)
        npc.animate(ANIM_CALL_MINION)
        for (player in NexEncounter.players()) {
            val max = NexOsrsRules.shadowMax(NexEncounter.distanceToBody(npc, player.tile)) ?: continue
            npc.world.spawn(npc.createProjectile(player, PROJ_SHADOW, ProjectileType.ARROW))
            nexHit(npc, player, CombatClass.RANGED, max, 2, HitType.RANGE) { damage ->
                player.graphic(NexEncounter.GFX_MAGIC_IMPACT)
                drainPrayer(player, NexOsrsRules.prayerDrain(Phase.SHADOW, damage))
            }
        }
    }

    /** Specials.smash "Fear the shadow!": a shadow under every player; it erupts after 4 ticks, up to 50 to anyone still on it. */
    private fun shadowSmash(npc: Npc) {
        npc.forceChat("Fear the shadow!")
        NexEncounter.playEncounterSound(npc, NexEncounter.SOUND_SHADOW_TRAPS)
        npc.animate(ANIM_SPECIAL)
        npc.graphic(GFX_ICE_PRISON)
        val world = npc.world
        val tiles = NexEncounter.players().map { Tile(it.tile) }.distinct()
        tiles.forEach { world.spawnTemporaryObject(DynamicObject(Objs.SHADOW_57261, 10, 0, it), NexOsrsRules.SMASH_ERUPT_TICKS) }
        world.queue {
            wait(NexOsrsRules.SMASH_ERUPT_TICKS)
            if (!NexEncounter.fightActive) return@queue
            tiles.forEach { tile ->
                world.spawn(gg.rsmod.game.model.TileGraphic(tile, GFX_SHADOW_TRAP, 0))
                NexEncounter.players().filter { it.tile.sameAs(tile) }.forEach { player ->
                    player.hit(world.random(0..NexOsrsRules.SMASH_MAX), HitType.REGULAR_HIT, source = npc)
                }
            }
        }
    }

    /** Specials.darkness "Embrace darkness!": 31 ticks of darkness, darker near her ([NexEncounter.startDarkness]). */
    private fun embraceDarkness(npc: Npc) {
        npc.forceChat("Embrace darkness!")
        NexEncounter.playEncounterSound(npc, NexEncounter.SOUND_DARKNESS)
        npc.animate(NexEncounter.ANIM_START)
        npc.graphic(GFX_DARKNESS)
        NexEncounter.startDarkness()
    }

    /* ------------------------------- blood ------------------------------- */

    /** Attacks.blood: a blood barrage on her target and the 3x3 around him; a quarter of the damage heals her, 5 prayer off. */
    private fun bloodAttack(npc: Npc, target: Pawn) {
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(ANIM_MAGIC)
        npc.world.spawn(npc.createProjectile(target, PROJ_BLOOD, ProjectileType.MAGIC))
        val centre = Tile(target.tile)
        val victims = NexEncounter.players().filter { it === target || NexOsrsRules.virusReaches(centre, it.tile) }
        for (victim in victims) {
            nexHit(npc, victim, CombatClass.MAGIC, NexOsrsRules.MAGIC_MAX, 2, HitType.MAGIC) { damage ->
                if (damage > 0) victim.graphic(GFX_BLOOD_HIT)
                val heal = NexOsrsRules.bloodHeal(damage)
                if (heal > 0 && npc.isAlive() && npc.isSpawned() && NexEncounter.nex === npc) NexEncounter.heal(npc, heal)
                drainPrayer(victim, NexOsrsRules.prayerDrain(Phase.BLOOD, damage))
            }
        }
    }

    /** Specials.siphon "A siphon will solve this!": she kneels 8 ticks, every hit on her heals her; reavers join (1 per 3 players). */
    private fun siphon(npc: Npc) {
        NexEncounter.clearReavers()
        npc.forceChat("A siphon will solve this!")
        NexEncounter.playEncounterSound(npc, NexEncounter.SOUND_SIPHON)
        npc.animate(ANIM_SIPHON)
        npc.graphic(GFX_SIPHON)
        NexEncounter.siphoning = true
        NexEncounter.spawnReavers(npc)
        npc.world.queue {
            wait(NexOsrsRules.SIPHON_TICKS)
            NexEncounter.siphoning = false
        }
    }

    /**
     * Specials.sacrifice "I demand a blood sacrifice!": her target has 6 ticks to get 7 tiles from her; else he takes up to 50 and
     * loses a third of his prayer, those beside him up to 12, and she heals the total.
     */
    private fun bloodSacrifice(npc: Npc, target: Pawn) {
        val player = target as? Player ?: return
        npc.forceChat("I demand a blood sacrifice!")
        NexEncounter.playEncounterSound(npc, NexEncounter.SOUND_BLOOD_SACRIFICE)
        player.attr[NexEncounter.SACRIFICE_TARGET] = true
        player.graphic(GFX_PLAYER_SACRIFICE)
        player.message("<col=480000>Nex has marked you as a sacrifice, RUN!")
        val world = npc.world
        world.queue {
            wait(NexOsrsRules.SACRIFICE_TICKS)
            player.attr.remove(NexEncounter.SACRIFICE_TARGET)
            if (!NexEncounter.fightActive || !player.isOnline || player.isDead() || !npc.isSpawned() || npc.isDead()) return@queue
            if (NexEncounter.distanceToBody(npc, player.tile) >= NexOsrsRules.SACRIFICE_ESCAPE) return@queue
            player.message("You didn't make it far enough in time - Nex fires a punishing attack!")
            npc.animate(ANIM_CALL_MINION)
            var total = 0
            val marked = world.random(0..NexOsrsRules.SACRIFICE_MAX)
            world.spawn(npc.createProjectile(player, PROJ_BLOOD, ProjectileType.MAGIC))
            player.hit(marked, HitType.REGULAR_HIT, 1, source = npc)
            total += marked
            drainPrayer(player, player.getCurrentPrayerPoints() / 3)
            val centre = Tile(player.tile)
            NexEncounter.players().filter { it !== player && NexOsrsRules.virusReaches(centre, it.tile) }.forEach { other ->
                val splash = world.random(0..NexOsrsRules.SACRIFICE_SPLASH_MAX)
                other.hit(splash, HitType.REGULAR_HIT, 1, source = npc)
                total += splash
            }
            if (total > 0) NexEncounter.heal(npc, total)
        }
    }

    /* ------------------------------- ice ------------------------------- */

    /** Attacks.ice: an ice barrage at every player; prayer -damage/2, a 15-tick freeze unless praying against magic. */
    private fun iceAttack(npc: Npc) {
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        npc.animate(ANIM_MAGIC)
        for (player in NexEncounter.players()) {
            npc.world.spawn(npc.createProjectile(player, PROJ_MAGIC, ProjectileType.MAGIC))
            nexHit(npc, player, CombatClass.MAGIC, NexOsrsRules.MAGIC_MAX, 1, HitType.MAGIC) { damage ->
                drainPrayer(player, NexOsrsRules.prayerDrain(Phase.ICE, damage))
                if (damage > 0 && !player.isProtectedFrom(CombatClass.MAGIC)) {
                    player.freeze(NexOsrsRules.ICE_FREEZE_TICKS)
                    player.graphic(GFX_ICE_HIT)
                }
            }
        }
    }

    /** Specials.prison "Die now, in a prison of ice!": stalagmites around her target, they shatter after 8 ticks for up to 75. */
    private fun icePrison(npc: Npc, target: Pawn) {
        npc.forceChat("Die now, in a prison of ice!")
        NexEncounter.playEncounterSound(npc, NexEncounter.SOUND_ICE_PRISON)
        npc.animate(ANIM_MAGIC)
        val world = npc.world
        val player = (target as? Player)?.takeIf { NexEncounter.inArena(it.tile) } ?: return
        world.spawn(npc.createProjectile(player, PROJ_MAGIC, ProjectileType.MAGIC))
        val base = Tile(player.tile)
        val prison = ArrayList<DynamicObject>()
        for (dx in -1..1) {
            for (dz in -1..1) {
                val tile = base.transform(dx, dz)
                if (tile == base || world.collision.isClipped(tile)) continue
                val obj = DynamicObject(Objs.STALAGMITE_57263, 10, 0, tile)
                world.spawn(obj)
                prison.add(obj)
            }
        }
        world.queue {
            wait(NexOsrsRules.PRISON_TICKS)
            if (!player.isOnline || player.isDead()) {
                prison.forEach { world.remove(it) }
                return@queue
            }
            if (player.tile.sameAs(base) && NexEncounter.fightActive) {
                player.message("The centre of the ice prison freezes you to the bone!")
                player.stopMovement()
                player.hit(world.random(0..NexOsrsRules.PRISON_MAX), HitType.REGULAR_HIT, source = npc)
            }
            prison.forEach { world.remove(it) }
        }
    }

    fun reset() {
        schedule.reset()
        phaseAttacks = 0
        countPhase = null
        meleeChain = 0
        attacksOnTarget = 0
        lastTarget = null
        busy = false
        rush = null
        dragRollForTests = null
        onlyAutosForTests = false
    }
}

/**
 * Nex's mages (Mages.Nex.js / nex.json mages): Fumus, Umbra, Cruor and Glacies fight only after Nex's "X, don't fail me!" and only
 * their own target, max 29 every 5 ticks: Fumus poisons, Umbra lowers Attack by 15%, Cruor heals a quarter, Glacies freezes 6 ticks.
 */
object NexMinionCombatScript : CombatScript() {
    override val ids = NexEncounter.MINION_IDS

    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        var target = npc.getCombatTarget() ?: return
        val world = npc.world
        while (it.awaitAttackDelay(npc) && npc.canEngageCombat(target) && NexEncounter.fightActive && NexEncounter.mageActive(npc)) {
            npc.facePawn(target)
            if (npc.moveToAttackRange(it, target, distance = 8, projectile = true)) {
                npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
                npc.animate(NexEncounter.ANIM_MAGIC)
                val (projectile, effect) = when (npc.id) {
                    gg.rsmod.plugins.api.cfg.Npcs.FUMUS -> 386 to { p: Pawn, d: Int -> if (d > 0) { p.poison(8); p.graphic(388) } }
                    gg.rsmod.plugins.api.cfg.Npcs.UMBRA -> 380 to { p: Pawn, d: Int ->
                        if (d > 0 && p is Player) {
                            val drain = (p.skills.getCurrentLevel(Skills.ATTACK) * NexOsrsRules.UMBRA_ATTACK_DRAIN).toInt()
                            if (drain > 0) p.skills.decrementCurrentLevel(Skills.ATTACK, drain, capped = false)
                            p.graphic(381)
                        }
                    }
                    gg.rsmod.plugins.api.cfg.Npcs.CRUOR -> 374 to { p: Pawn, d: Int -> if (d > 0) { p.graphic(375); npc.setCurrentLifepoints((npc.getCurrentLifepoints() + NexOsrsRules.cruorHeal(d)).coerceAtMost(npc.getMaximumLifepoints())) } }
                    else -> 362 to { p: Pawn, d: Int -> if (d > 0) { p.freeze(NexOsrsRules.GLACIES_FREEZE_TICKS); p.graphic(369) } }
                }
                world.spawn(npc.createProjectile(target, projectile, ProjectileType.MAGIC))
                val land = MagicCombatFormula.getAccuracy(npc, target) >= world.randomDouble()
                val victim = target
                npc.dealHit(target = victim, maxHit = NexOsrsRules.MAGE_MAX, landHit = land, delay = 1, hitType = HitType.MAGIC, onHit = { hit ->
                    effect(victim, hit.hit.hitmarks.sumOf { it.damage })
                })
            }
            npc.postAttackLogic(target)
            it.wait(npc.combatDef.attackSpeed)
            target = npc.getCombatTarget() ?: break
        }
        npc.resetFacePawn()
        npc.removeCombatTarget()
    }
}

/** Prayer helpers shared by Nex's prayer-disabling attacks. */
object NexPrayer {
    fun disableProtection(player: Player, cycles: Int) {
        Prayers.deactivateAll(player)
        AncientCurses.deactivateAllCurses(player)
        Prayers.disableOverheads(player, cycles)
    }
}
