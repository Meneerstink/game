package gg.rsmod.plugins.content.activity.toa.bosses

import gg.rsmod.game.model.Hit
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.activity.toa.ToaHeadIcons
import kotlin.math.abs

/** Sources: Akkha oldid15383708; Strategies oldid15392814 lines1108-1153; official Summer Sweep Up: Combat (25Jun2025).
 * Published rules take priority; missing server timings use cache measurements under the task card's ONZEKER policy.
 */
object AkkhaCombat : CombatScript() {
    override val ids: IntArray get() = listOfNotNull(ToaBossNpcs.local(ToaBossNpcs.AKKHA)).toIntArray()
    val STATS = ToaNpcStats(ToaDuration.boss(400), 100, 140, 80, 100, 100, 6, 115, 115, 115, 30, 40, 40,
        60, 120, 120, 10, 60, 9792)
    val SHADOW_STATS = STATS.copy(hp = 70, defence = 30)
    // Wiki infobox gives 55 as overall max, not a complete per-style table. Do not silently use 55 for all three styles.
    const val PUBLISHED_MAX = 55
    // TOA-INVOCATIONS deel 2 (owner 29-11: invocations as OSRS): Strategies 1128 'every seven attacks (six with Stay Vigilant)'.
    fun autosBeforeSpecial(stayVigilant: Boolean = false) = if (stayVigilant) 5 else 6
    /** Stay Vigilant (Wiki Akkha 57, Mod Ash 17-03-2025): 1/4 roll after an auto, 1/5 after a special, minimum two attacks per style. */
    fun vigilantSwitchOdds(afterSpecial: Boolean) = if (afterSpecial) 5 else 4
    const val VIGILANT_MIN_STYLE_ATTACKS = 2
    fun nextStyle(style: CombatClass) = when (style) {
        CombatClass.MELEE -> CombatClass.RANGED
        CombatClass.RANGED -> CombatClass.MAGIC
        else -> CombatClass.MELEE
    }
    fun shadowThreshold(stage: Int, max: Int): Int = max * (80 - 20 * stage) / 100
    fun enrageHits(size: Int) = 3 + size - 1
    // Feeling Special? (Strategies 1221): 'Memory Blast will only provide two ticks for players to move between safe quadrants'.
    fun blastInterval(feelingSpecial: Boolean = false) = if (feelingSpecial) 2 else 4
    // ONZEKER T12:4-flash2tick preview+1teleport tick; orbs expire after base memory but before path2+ memory (Strategies1142).
    // The trail length does not change with Feeling Special? (only an extra orb in front), so it keeps the base interval.
    @Suppress("UNUSED_PARAMETER") fun trailDuration(feelingSpecial: Boolean) = 3 + 5 * blastInterval(false)
    // Wiki Akkha 70: every two path levels = an additional Memory Blast iteration (OpenRune: max 2 extra).
    fun extraMemoryBursts(path: Int) = minOf(2, path / 2)
    fun orbDamage(beforeCap: Int, protected: Boolean, quiet: Boolean = false): Int = minOf(25, ToaProtection.damage(beforeCap, protected, 3, 4, quiet))
    enum class Quadrant { FIRE, SHADOW, LIGHTNING, ICE }
    fun quadrant(t: Tile, centre: Tile): Quadrant = when {
        t.x < centre.x && t.z >= centre.z -> Quadrant.FIRE
        t.x >= centre.x && t.z >= centre.z -> Quadrant.SHADOW
        t.x >= centre.x -> Quadrant.LIGHTNING
        else -> Quadrant.ICE
    }
    fun adjacent(a: Quadrant, b: Quadrant): Boolean = abs(a.ordinal - b.ordinal) in listOf(1, 3)
    fun detonationHits(a: Tile, b: Tile, diagonal: Boolean): Boolean {
        val dx = abs(a.x - b.x); val dz = abs(a.z - b.z)
        return a.height == b.height && dx <= 1 && dz <= 1 && dx + dz > 0 &&
            if (diagonal) dx == dz else dx == 0 || dz == 0
    }
    data class Tank(val player: Player, val distance: Int, val highestDefence: Int, val bulwark: Boolean)
    fun tank(candidates: List<Tank>): Player? = candidates.withIndex().minWithOrNull(
        compareBy<IndexedValue<Tank>> { it.value.distance }
            .thenByDescending { it.value.highestDefence * if (it.value.bulwark) 3 else 2 }.thenBy { it.index })?.value?.player

    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        if (npc.attr[ToaEncounter.SESSION]?.closed != false) {
            val c = ToaEncounter.context(npc) ?: return
            ToaEncounter.attach(npc, c, ::Session)
        }
    }
    class Session(npc: Npc, input: ToaEncounterContext) : ToaBossSession(npc, input) {
        override val stats = STATS
        override val minimumDefence = 70 // Wiki Akkha/Strategies1110.
        var style = CombatClass.MELEE
            set(value) {
                val changed = value != field
                field = value
                if (changed) styleAttacks = 0
                if (!enraged) showProtection()
                // Wiki Akkha Changes 14 Sep 2022: "Players will now stop attacking when Akkha changes attack styles/protection prayers"
                // (never reverted): every player attacking him loses the target and has to click Attack again.
                if (changed && !enraged) players().forEach { p ->
                    if (p.attr[gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR]?.get() === npc) gg.rsmod.plugins.content.combat.Combat.reset(p)
                }
            }
        var autos = 0
        /** Attacks (autos + specials) in the current style - Stay Vigilant needs at least two before a switch. */
        var styleAttacks = 0
        /** Test hook: the Stay Vigilant roll (odds 4 or 5 -> true = switch). */
        var vigilantRoll: (Int) -> Boolean = { odds -> npc.world.random(odds - 1) == 0 }
        var shadowStage = 0
        var enraged = false
        var successfulHits = 0
        var memoryActive = false
        var target: Player? = null
        val shadows = linkedMapOf<Quadrant, Npc>()
        var centre = npc.spawnTile.transform(1, 1)
        // T02: these are explicit room inputs; the adapter must set the four actual corner spawn tiles.
        // ONZEKER T02: cache2686 square14676 floor-platform envelope3672..3687; NPC corners inferred inside that envelope.
        var shadowTiles: Map<Quadrant, Tile> = mapOf(Quadrant.FIRE to centre.transform(-7, 5), Quadrant.SHADOW to centre.transform(5, 5),
            Quadrant.LIGHTNING to centre.transform(5, -7), Quadrant.ICE to centre.transform(-7, -7))
        var specialDirector: (Session) -> Unit = { it.defaultSpecial() }
        var orbDirector: (Session) -> Unit = { it.defaultOrbs() }
        var shadowChargeDirector: (Session) -> Unit = { it.chargeShadows() }
        // ONZEKER T12: no complete per-style max table. Melee22 uses the same encounter's published shadow max22;
        // ranged18 follows lvl100/+40strength; magic18 follows that closest quantified ranged value. Infobox55 is not a per-style table.
        private val baseAutos = mapOf(
            CombatClass.MELEE to ToaAutoAttack(22, CombatClass.MELEE, 1, 1, 4, prayerAtLaunch = true),
            CombatClass.RANGED to ToaAutoAttack(18, CombatClass.RANGED, 3, 1, 10, prayerAtLaunch = true, projectile = 2255),
            CombatClass.MAGIC to ToaAutoAttack(18, CombatClass.MAGIC, 3, 1, 10, prayerAtLaunch = true, projectile = 2253))
        var autoEvidence: Map<CombatClass, ToaAutoAttack> = baseAutos
        private var shadowCharge = 0
        private var lastAttack = 0
        private val slowUntil = mutableMapOf<Player, Int>()
        private val previousDelay = mutableMapOf<Player, Int>()
        private val burning = mutableMapOf<Player, Int>()

        override fun configure() {
            super.configure()
            showProtection()
            // Akkha Wiki infobox (checked2026-11-06): Freeze100% resistance. Use the engine's existing immunity gate.
            npc.timers[gg.rsmod.game.model.timer.FREEZE_IMMUNITY_TIMER] = Int.MAX_VALUE
        }
        private fun showProtection() {
            // OSRS cache2686 npc11790/91/92/93-96, archive440 frames0/1/2/6 (Claude's measured clone table).
            ToaHeadIcons.show(npc, if (enraged) 6 else when (style) {
                CombatClass.MELEE -> 0
                CombatClass.RANGED -> 1
                else -> 2
            })
        }
        fun immune(): Boolean = memoryActive || (shadowStage > 0 && !enraged &&
            shadows[quadrant(npc.getCentreTile(), centre)]?.let { it.isSpawned() && !it.isDead() } != false
            )

        override fun incoming(hit: Hit) {
            var remaining = npc.getCurrentLifepoints()
            hit.hitmarks.forEach { mark ->
                val attackStyle = incomingStyle(hit, mark.type)
                if (immune() || (!enraged && attackStyle == style) || (enraged && attackStyle != CombatClass.MELEE)) mark.damage = 0
                if (!enraged && mark.damage >= remaining) {
                    // Intercept before Pawn.hitsCycle starts a real death. Remaining marks see the new phase.
                    mark.damage = remaining.coerceAtLeast(0)
                    enterEnrage(preserveIncoming = true)
                    remaining = maxOf(1, npc.getMaximumLifepoints() / 5)
                } else {
                    remaining -= mark.damage
                    if (enraged && mark.damage > 0 && hit.source is Player) {
                        successfulHits++
                        if (successfulHits >= enrageHits(context.partySize)) {
                            successfulHits = 0
                            relocate()
                        }
                    }
                }
            }
        }
        override fun onTick() {
            val attackDelay = gg.rsmod.game.model.timer.ATTACK_DELAY
            slowUntil.toMap().forEach { (p, until) ->
                if (!eligible(p) || tick >= until) {
                    slowUntil.remove(p); previousDelay.remove(p)
                    if (eligible(p)) p.message("The ice around you melts away.")
                } else {
                    val delay = if (p.timers.has(attackDelay)) p.timers[attackDelay] else 0
                    if (delay > ((previousDelay[p] ?: delay) - 1).coerceAtLeast(0)) p.timers[attackDelay] = delay + 1
                    previousDelay[p] = if (p.timers.has(attackDelay)) p.timers[attackDelay] else 0
                }
            }
            val max = npc.getMaximumLifepoints()
            if (!enraged && shadowStage < 4 && npc.getCurrentLifepoints() <= shadowThreshold(shadowStage, max)) restoreShadows()
            if (enraged) { orbDirector(this); return }
            shadowChargeDirector(this)
            // ONZEKER T12: more than one minute becomes101ticks; prevents an unreachable melee target stalling forever.
            if (tick - lastAttack > 100 && !memoryActive) { style = nextStyle(style); autos = 0; lastAttack = tick; retarget() }
            if (memoryActive || tick < nextAttack) return
            val live = players()
            val tank = target?.takeIf { it in live } ?: live.firstOrNull() ?: return
            target = tank
            // N610 14-11: OSRS Akkha keeps its target as interacting between attacks (ToA Extended AkkhaSceneOverlay puts the attack
            // tick counter on actor.getInteracting()); Npc.cycle dropped the face as soon as the target stood > 1 tile away (ranged/
            // magic), so the client saw target -1. HOLD_FACING_ATTR keeps it, as CityGuards / Familiar do.
            npc.attr[gg.rsmod.game.model.attr.HOLD_FACING_ATTR] = true
            npc.facePawn(tank)
            follow(tank)
            val meleeTarget = live.firstOrNull { distance(it.tile) == 0 } ?: tank
            if (style == CombatClass.MELEE && !meleeReach(meleeTarget.tile)) return
            val vigilant = inv("Stay Vigilant")
            if (autos >= autosBeforeSpecial(vigilant)) {
                specialDirector(this)
                autos = 0; styleAttacks++
                // Without Stay Vigilant he changes style after every special; with it only on the 1/5 roll (Wiki Akkha 57).
                if (!vigilant || vigilantSwitch(afterSpecial = true)) style = nextStyle(style)
                lastAttack = tick; retarget()
            } else {
                val spec = autoEvidence[style] ?: baseAutos.getValue(style)
                run {
                    // Keep Back (Strategies 1203): ranged/magic attacks also deal melee damage to anyone next to him; the melee
                    // strike lands first and has no animation, so it is fired before the ranged/magic attack.
                    if (style != CombatClass.MELEE && inv("Keep Back")) {
                        val melee = autoEvidence[CombatClass.MELEE] ?: baseAutos.getValue(CombatClass.MELEE)
                        live.filter { meleeReach(it.tile) }.forEach { melee.fire(this, it) }
                    }
                    animate(when (style) { CombatClass.MELEE -> 9770; CombatClass.RANGED -> 9772; else -> 9774 })
                    val victims = if (style == CombatClass.MELEE) live.filter { it.tile.isWithinRadius(meleeTarget.tile, 1) && meleeReach(it.tile) } else live
                    victims.forEach { spec.fire(this, it) }
                    // N606: the magic orb's landing (cache AKKHA_MAGIC_IMPACT 2254, pair of AKKHA_MAGIC_TRAVEL 2253) was never sent.
                    if (style == CombatClass.MAGIC) later(spec.delay) { victims.filter { eligible(it) }.forEach { p -> ToaBossFx.spot(2254)?.let { p.graphic(it) } } }

                }
                autos++; styleAttacks++
                // Wiki Akkha57: the minute counts inability to attack, not time spent in the current style.
                lastAttack = tick
                if (vigilant && vigilantSwitch(afterSpecial = false)) style = nextStyle(style)
            }
            nextAttack = tick + stats.speed
        }
        /** Stay Vigilant: random style switch (still melee -> ranged -> magic), never before two attacks in the style. */
        private fun vigilantSwitch(afterSpecial: Boolean): Boolean =
            styleAttacks >= VIGILANT_MIN_STYLE_ATTACKS && vigilantRoll(vigilantSwitchOdds(afterSpecial))
        fun retarget() {
            target = tank(players().map { p -> Tank(p, p.tile.getDistance(npc.getCentreTile()),
                (5..9).maxOf { p.equipmentBonuses[it] }, p.equipment[3]?.let {
                    p.world.definitions.get(ItemDef::class.java, it.id).name.startsWith("Dinh's bulwark")
                } == true) })
        }
        private fun defaultSpecial() {
            // ONZEKER T12: Wiki lists the choices but no weights; uniform selection among legal specials.
            // Double Trouble (Strategies 1139 + OpenRune AkkhaEncounter.pickSpecial): two specials at once = Trailing Orbs together
            // with Memory Blast or Detonate; solo (no Detonate) that is always Memory Blast + Trailing Orbs.
            val double = inv("Double Trouble")
            val feeling = inv("Feeling Special?")
            val solo = context.partySize == 1
            val choices = if (double) (if (solo) listOf(0) else listOf(0, 1)) else if (solo) listOf(0, 2) else listOf(0, 1, 2)
            val selected = listOf(choices[npc.world.random(choices.lastIndex)]) + (if (double) listOf(2) else emptyList())
            selected.forEach { choice -> when (choice) {
                0 -> {
                    // ONZEKER T12: four base flashes, one per arena quadrant; Wiki Akkha 70: +1 per two path levels.
                    val count = 4 + extraMemoryBursts(context.pathLevel)
                    val pattern = mutableListOf(Quadrant.values()[npc.world.random(3)])
                    repeat(count - 1) {
                        val options = Quadrant.values().filter { adjacent(pattern.last(), it) }
                        pattern += options[npc.world.random(options.lastIndex)]
                    }
                    // ONZEKER T12: flash2ticks=stomp seq9788(60cycles), disappear1tick=seq9784(30cycles), impact after full preview.
                    memoryBlast(pattern, count * 2 + 1, 22, feeling)
                }
                // Feeling Special?: 'the Detonate attack CAN trigger in a cross-shape' - OpenRune rolls 1/2.
                1 -> detonate(stats.speed, 22, feeling && npc.world.random(1) == 0)
                else -> trail(players().associateWith { Tile(it.tile) }, trailDuration(feeling), 1, stats.speed, 22, feeling)
            } }
        }
        private fun defaultOrbs() {
            // TOA-1911 nachtrun 20-11 (eigenaar: elke mechanic naast OSRS): OSRS final stand = 'numerous Unstable Orbs all over the arena'
            // (pre-nerf video NoXUxDnB4M0: orbs start at the rim, 6 -> 35 visible in 12 ticks, ~50 steady), each moving 1 tile/tick in ONE
            // direction across the platform. Was: 1 orb per 6 ticks, always through the centre. ONZEKER: exact spawn tiles / direction set (no source).
            // MEASURED CURRENT VERSION (wiki 25 Jun 2025 'enrage phase now spawns fewer orbs'; Iron Verde video mT3DJ4ad8Bw 1264-1294 s, Oct 2025):
            // ~20-25 orbs on the whole platform at steady state, i.e. ~45% of the pre-nerf ~50 -> ~1.2 new orbs per tick (x ~18 ticks of travel).
            val n = 1 + (if (tick % 5 == 0) 1 else 0)
            val dirs = Direction.ANGLED_ORDER.toList() // the 8 compass directions in ring order
            repeat(n) {
                val angle = Math.toRadians(npc.world.random(359).toDouble())
                val rim = centre.transform(Math.round(Math.cos(angle) * 8).toInt(), Math.round(Math.sin(angle) * 8).toInt())
                // heading = the compass direction pointing best towards the centre, now and then turned one step (45 degrees)
                val best = dirs.indices.maxByOrNull { i -> -(dirs[i].getDeltaX() * Math.cos(angle) + dirs[i].getDeltaZ() * Math.sin(angle)) } ?: 0
                val jitter = npc.world.random(5).let { if (it == 0) -1 else if (it == 1) 1 else 0 }
                val d = dirs[Math.floorMod(best + jitter, dirs.size)]
                unstableOrb(rim, d, 17, 1, 22)
            }
        }
        private fun chargeShadows() {
            if (memoryActive || shadowStage == 0) return
            // ONZEKER T12: charge spans six of Akkha's6tick autos; no published hourglass duration.
            if (++shadowCharge < stats.speed * 6) return
            shadowCharge = 0
            shadows.forEach { (q, shadow) -> if (shadow.isSpawned() && !shadow.isDead()) {
                animate(9788, shadow); players().filter { quadrant(it.tile, centre) == q }.forEach { elementalHit(it, 22) }
            } }
        }
        fun restoreShadows() {
            shadowStage++
            shadowCharge = 0
            shadows.values.toList().forEach { remove(it) }; shadows.clear()
            Quadrant.values().forEach { q -> spawn(ToaBossNpcs.AKKHA_SHADOW, shadowTile(q), SHADOW_STATS)?.let {
                shadows[q] = it
                // TOA-1911 (eigenaar 19-11 'akkha shadows kijken de verkeerde kant op'): a spawned npc keeps the default south facing;
                // the shadows stand in the four corners and turn towards the arena centre where Akkha channels from (Kaoz Entry 29:0x).
                it.faceTile(centre)
                ToaBossFx.weakness(it, gg.rsmod.plugins.content.combat.formula.ElementalWeakness.Element.AIR, 60) // Shadow Wiki infobox.
            } }
            message(if (shadowStage == 1) "Shadows appear throughout the room!" else "The shadows in the room are restored!")
        }
        fun enterEnrage(preserveIncoming: Boolean = false) {
            if (enraged) return
            enraged = true; newPhase(); memoryActive = false; npc.invisible = false
            showProtection()
            val restored = maxOf(1, npc.getMaximumLifepoints() / 5)
            npc.setCurrentLifepoints(if (preserveIncoming) npc.getCurrentLifepoints() + restored else restored)
            shadows.values.toList().forEach { remove(it) }; shadows.clear()
            relocate()
        }
        private fun shadowTile(q: Quadrant): Tile = shadowTiles[q] ?: when (q) {
            // ONZEKER T02: retain the measured-envelope debug corner if an adapter supplies an incomplete map.
            Quadrant.FIRE -> centre.transform(-7, 5); Quadrant.SHADOW -> centre.transform(5, 5)
            Quadrant.LIGHTNING -> centre.transform(5, -7); Quadrant.ICE -> centre.transform(-7, -7)
        }
        private fun relocate() {
            val choices = Quadrant.values().map(::shadowTile).filter { !sameTile(it, npc.tile) }
            choices.randomOrNull()?.let { npc.moveTo(it); animate(9785) }
        }
        /** Validate the whole pattern before scheduling anything; adjacent flash rule is not a diagonal random walk. */
        fun memoryBlast(pattern: List<Quadrant>, firstImpact: Int, baseDamage: Int, feelingSpecial: Boolean = false) {
            require(pattern.isNotEmpty() && pattern.zipWithNext().all { adjacent(it.first, it.second) })
            require(firstImpact >= 0 && baseDamage >= 0)
            memoryActive = true; npc.stopMovement(); animate(9784); message("Sections of the room start to glow...")
            // The preview is the actual glowing floor symbol, not the elemental damage graphic on a far-away shadow npc.
            // Cache locs45868..45871 + seq9759 (90 client cycles, final30 cycles blank). Preserve existing T12 preview cadence.
            pattern.forEachIndexed { i, q -> later(i * 2) {
                val clearMarker = placeObject(AkkhaArena.markerLoc(q), AkkhaArena.markerTile(centre, q))
                later(3, acrossPhase = true) { clearMarker() }
            } }
            // S1130: Akkha disappears throughout Memory Blast, not just for the disappearance animation.
            // Cache9784 is one tick long. Hide after that clip and restore visibility before the return clip.
            later(1) { npc.invisible = true }
            val interval = blastInterval(feelingSpecial)
            pattern.forEachIndexed { i, safe -> later(firstImpact + i * interval) {
                // Strategies1130 + Wiki Fighting_Akkha image: all three unsafe quadrants erupt, even with no player standing there.
                AkkhaArena.blastTiles(centre, safe).forEach { t -> gfx(AkkhaArena.impactSpot(quadrant(t, centre)), t) }
                players().filter { quadrant(it.tile, centre) != safe }.forEach { elementalHit(it, baseDamage, showGraphic = false) }
            } }
            later(firstImpact + pattern.lastIndex * interval + interval) {
                memoryActive = false; npc.invisible = false; animate(9785)
            }
        }
        fun detonate(delay: Int, baseDamage: Int, diagonal: Boolean = false) {
            if (context.partySize == 1) return
            message("You have been marked for detonation!")
            later(delay) {
                val live = players(); val tiles = live.associateWith { Tile(it.tile) }
                live.forEach { victim -> if (tiles.any { (source, t) -> source !== victim && detonationHits(t, tiles.getValue(victim), diagonal) }) elementalHit(victim, baseDamage) }
            }
        }
        fun elementalHit(p: Player, baseDamage: Int, showGraphic: Boolean = true) {
            attack(p, ToaScale.damage(baseDamage, context), null, accuracy = false)
            if (showGraphic) gfx(AkkhaArena.impactSpot(quadrant(p.tile, centre)), p.tile)
            // ONZEKER T12: expiry uses four published6tick attack intervals; proc cadence derives from2tick stomp seq9788.
            when (quadrant(p.tile, centre)) {
                Quadrant.FIRE -> burn(p)
                Quadrant.SHADOW -> {
                    listOf(gg.rsmod.plugins.api.Skills.ATTACK, gg.rsmod.plugins.api.Skills.STRENGTH, gg.rsmod.plugins.api.Skills.DEFENCE,
                        gg.rsmod.plugins.api.Skills.RANGED, gg.rsmod.plugins.api.Skills.MAGIC).forEach { skill -> p.skills.alterCurrentLevel(skill, -3) }
                    repeat(3) { i -> later((i + 1) * 2) { if (eligible(p)) attack(p, 3, null, accuracy = false, minHit = 3) } }
                }
                Quadrant.LIGHTNING -> gg.rsmod.plugins.content.mechanics.prayer.Prayers.disableOverheads(p, stats.speed)
                Quadrant.ICE -> {
                    slowUntil[p] = tick + stats.speed * 4
                }
            }
        }
        private fun burn(p: Player) {
            if (!eligible(p) || (burning[p] ?: 0) > tick) return
            burning[p] = tick + stats.speed * 4
            repeat(4) { i -> later((i + 1) * stats.speed) {
                if (eligible(p)) {
                    attack(p, 5, null, accuracy = false, minHit = 5)
                    players().filter { it !== p && it.tile.isWithinRadius(p.tile, 1) }.forEach { burn(it) }
                }
                if (i == 3) burning.remove(p)
            } }
        }
        override fun close() {
            if (closed) return
            npc.invisible = false
            ToaHeadIcons.clear(npc)
            npc.timers.remove(gg.rsmod.game.model.timer.FREEZE_IMMUNITY_TIMER)
            slowUntil.clear(); previousDelay.clear(); burning.clear(); shadows.clear(); super.close()
        }
        fun trail(previous: Map<Player, Tile>, duration: Int, armDelay: Int, orbLife: Int, baseDamage: Int, feelingSpecial: Boolean = false) {
            require(duration > 0 && armDelay >= 0 && orbLife > 0)
            message("Magical orbs begin to materialise around you!")
            val last = previous.toMutableMap()
            fun sample(left: Int) {
                if (left == 0) { message("The magical orbs stop materialising."); return }
                players().forEach { p ->
                    val old = last.put(p, Tile(p.tile)) ?: return@forEach
                    if (!sameTile(old, p.tile)) {
                        trailOrb(old, armDelay, orbLife, baseDamage)
                        // Feeling Special? (Strategies 1221): an additional orb in front of the player (walking or running) =
                        // one step further along the move just made (OpenRune AkkhaTrail: now + (now - before)).
                        if (feelingSpecial) trailOrb(p.tile.transform(p.tile.x - old.x, p.tile.z - old.z), armDelay, orbLife, baseDamage)
                    }
                }
                later(1) { sample(left - 1) }
            }
            sample(duration)
        }
        private fun trailOrb(tile: Tile, armDelay: Int, life: Int, baseDamage: Int) {
            val id = when (quadrant(tile, centre)) { Quadrant.FIRE -> 11802; Quadrant.SHADOW -> 11801; Quadrant.LIGHTNING -> 11800; Quadrant.ICE -> 11803 }
            val orb = spawn(id, tile, SHADOW_STATS.copy(hp = 1), path = false, group = false)
            fun check(left: Int) {
                if (left == 0) { orb?.let { remove(it) }; return }
                val touched = players().filter { sameTile(it.tile, tile) }
                if (touched.isNotEmpty()) { touched.forEach { elementalHit(it, baseDamage) }; orb?.let { remove(it) }; return }
                later(1) { check(left - 1) }
            }
            later(armDelay) { check(life) }
        }
        fun unstableOrb(start: Tile, direction: Direction, steps: Int, interval: Int, baseDamage: Int) {
            require(steps > 0 && interval > 0 && baseDamage >= 0 && direction != Direction.NONE)
            val orb = spawn(ToaBossNpcs.UNSTABLE_ORB, start, SHADOW_STATS.copy(hp = 1), path = false, group = false) ?: return
            orb.faceTile(start.transform(direction.getDeltaX(), direction.getDeltaZ()))
            fun move(left: Int) {
                if (!orb.isSpawned()) return
                if (left == 0) { remove(orb); return }
                val touched = players().filter { sameTile(it.tile, orb.tile) }
                if (touched.isNotEmpty()) {
                    val beforeCap = ToaScale.damage(baseDamage, context) / touched.size
                    touched.forEach { p ->
                        val damage = orbDamage(beforeCap, p.isProtectedFrom(CombatClass.MAGIC), false)
                        attack(p, damage, null, accuracy = false, minHit = damage); gfx(2260, p.tile)
                    }
                    remove(orb); return
                }
                gg.rsmod.plugins.content.activity.toa.ToaSlide.step(orb, orb.tile.transform(direction.getDeltaX(), direction.getDeltaZ())) // N606: walk, not moveTo
                later(interval) { move(left - 1) }
            }
            move(steps)
        }
    }
}

/** Each supplied field must have a server/tick source. A missing T01 field does not acquire an invented default. */
data class ToaAutoAttack(val baseMax: Int, val style: CombatClass, val delay: Int,
    val protectionNumerator: Int = 0, val protectionDenominator: Int = 1, val prayerAtLaunch: Boolean = false,
    val projectile: Int = -1) {
    init { require(baseMax >= 0 && delay >= 0 && protectionDenominator > 0 && protectionNumerator in 0..protectionDenominator) }
    fun fire(s: ToaBossSession, p: Player, after: (Int) -> Unit = {}) {
        if (projectile >= 0) ToaBossFx.projectile(s.npc, p, projectile, style == CombatClass.MAGIC, delay)
        s.attack(p, ToaScale.damage(baseMax, s.context), style, delay, protectionNumerator, protectionDenominator,
            prayerAtLaunch = prayerAtLaunch, after = after)
    }
}
