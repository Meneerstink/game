package gg.rsmod.plugins.content.activity.toa.bosses

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.PlayerAttackRules
import kotlin.math.abs

/** Ba-Ba oldid15200300; Strategies oldid15392814 lines1338-1355; Boulder page in 03-baba-brontekst.
 * June2025: ordinary melee fully protected; blockers fully null Rock Throw. T16 keeps unpublished cadence/formula out.
 */
object BabaCombat : CombatScript() {
    override val ids: IntArray get() = listOfNotNull(ToaBossNpcs.local(ToaBossNpcs.BABA)).toIntArray()
    val STATS = ToaNpcStats(ToaDuration.boss(380), 150, 160, 80, 100, 0, 6, strengthBonus = 26,
        stab = 80, slash = 160, crush = 240, mage = 280, range = 200, deathSeq = 9754, meleeStyle = gg.rsmod.game.model.combat.StyleType.CRUSH)
    val BABOON_STATS = ToaNpcStats(10, 0, 0, 50, 50, 80, 4, rangedBonus = 80, rangedStrength = 20,
        stab = 10, slash = 50, crush = 50, mage = 50, range = 50, deathSeq = 9754)
    fun maxHit(c: ToaEncounterContext) = ToaScale.damage(24, c)
    fun rollingThreshold(stage: Int, hp: Int, max: Int): Boolean = stage < 2 && hp.toLong() * 3 <= max.toLong() * (2 - stage)
    /** TOA-INVOCATIONS deel 2 - Wiki Ba-Ba 65: path level 2 = +2 (27), level 4 = +4 more (31) for the cracked boulder (solo). */
    fun crackedHp(path: Int): Int = boulderHp(1, path)
    /** Boulder page oldid15197004 table: half the ordinary group HP slope, no raid-level multiplier; path tiers x1.10 / x1.25
     *  (OpenRune BOULDER_HP_PATH_PERCENT, = the Wiki 27/31 solo values). */
    fun boulderHp(size: Int, path: Int = 0): Int {
        require(size in 1..8 && path in 0..6)
        return listOf(25, 36, 47, 55, 62, 70, 77, 85)[size - 1] * listOf(100, 110, 125)[minOf(2, path / 2)] / 100
    }
    // TOA-1911 20-11: wiki Strategies = level 77 baboons "ranging from 2-4 depending on party size"; vanilla solo video (baba-8LEeT_kwl7c, 340-350 s) shows 2 baboons with HP bars. One per two members, clamped 2..4 (ONZEKER: exact group steps).
    fun baboonCount(size: Int) = ((size + 1) / 2).coerceIn(2, 4)
    // N606 13-11: measured in the Kaoz Entry guide (static camera, work/claude-scripts/baba_rows_measure.py, 1447.8-1449.4 and
    // 1452.2-1455.8 s): rows travel ~40-42 px/s and lie 141-152 px apart = 3.4-3.75 s = ~6 ticks between sets (3 rows on the floor
    // at a time; 4 gave 6 rows, owner 12-11 'geen opening'). Boulderdash (Strategies 1415): 'doubles the speed in which Ba-Ba
    // sends boulders' -> every 3 ticks, twice the rows in the same phase length (OpenRune also keeps the phase length: 15x6 vs 10x8).
    fun rollingInterval(boulderdash: Boolean) = if (boulderdash) 3 else 6
    fun rollingRows(boulderdash: Boolean) = 10 * 6 / rollingInterval(boulderdash)
    fun validCracks(columns: List<Int>, rows: Int = 10): Boolean = columns.size == rows && columns.first() in 1..3 &&
        columns.all { it in 0..4 } && columns.zipWithNext().all { abs(it.first - it.second) <= 2 }
    const val BOULDER = 11782 // RuneLite NpcID TOA_BABA_BOULDER
    const val CRACKED_BOULDER = 11783
    const val BABOON_MAX = 1 // ONZEKER T16: individual Baboon Wiki infobox explicitly publishes "1?"; prefer that over a guessed formula.
    /** Ba-Ba's base shockwave (graphics object 1447): 3x3 around [centre] plus one tile at distance 2 north, south, east and west. */
    fun shockwaveTiles(centre: Tile): Set<Tile> {
        val tiles = mutableSetOf<Tile>()
        for (dx in -1..1) for (dz in -1..1) tiles += centre.transform(dx, dz)
        tiles += centre.transform(2, 0); tiles += centre.transform(-2, 0); tiles += centre.transform(0, 2); tiles += centre.transform(0, -2)
        return tiles
    }
    /** Shaking Things Up (Strategies 1407): '3x3 (+1 tile on all centre cardinal directions) to 5x5 (+1 ...)' = graphics object 1448. */
    fun shakingShockwaveTiles(centre: Tile): Set<Tile> {
        val tiles = mutableSetOf<Tile>()
        for (dx in -2..2) for (dz in -2..2) tiles += centre.transform(dx, dz)
        tiles += centre.transform(3, 0); tiles += centre.transform(-3, 0); tiles += centre.transform(0, 3); tiles += centre.transform(0, -3)
        return tiles
    }
    /** Mind the Gap! pit rows: OpenRune PIT_MIN_Z..PIT_MAX_Z 5406..5410 = our Ba-Ba spawn z (OSRS 5406) + 0..4; the pit lies west of
     *  the wall x3798 = spawn x (3804) - 6. */
    fun inPitRows(origin: Tile, t: Tile): Boolean = t.z - origin.z in 0..4
    fun wallX(origin: Tile): Int = origin.x - 6
    /** Gotta Have Faith (cache 2686: 'bonus damage based on how many prayer points you're missing'): +1 per 5 missing points
     *  (OpenRune FAITH_PRAYER_DIVISOR 5; ONZEKER: the divisor is not published). */
    fun faithBonus(maxPrayer: Int, prayer: Int): Int = (maxPrayer - prayer).coerceAtLeast(0) / 5
    const val PEEL_DAMAGE = 5 // OpenRune PEEL_DAMAGE; Wiki 'a small amount of damage'
    const val PEEL_STUN_TICKS = 5 // Strategies 1399: 'stunned for 3 seconds'
    fun blockerDamage(kind: BlockerKind) = when (kind) { BlockerKind.DEBRIS -> 10; BlockerKind.SARCOPHAGUS -> 30; BlockerKind.BABOON -> 12 }
    /** Cache2686 map15188, 40-loc-placements.tsv: all eight sarcophagi, retaining their facing. */
    val COFFINS_OSRS = listOf(3803, 3808, 3813, 3818).flatMap { x -> listOf(Tile(x, 5400) to 3, Tile(x, 5416) to 1) }.toMap()
    // ONZEKER T16 source conflict: Ba-Ba's main page also names players as cover; detailed Strategies1343 explicitly
    // lists "these three sources". Follow the detailed mechanic as required by the card; Claude verifies player cover in OSRS.
    enum class BlockerKind { DEBRIS, SARCOPHAGUS, BABOON }
    data class Blocker(val tile: Tile, val kind: BlockerKind, val size: Int = 1, val damage: (Int) -> Unit)
    data class RollingRow(val tiles: List<Tile>, val cracked: Int)
    fun overlaps(a: Tile, sizeA: Int, b: Tile, sizeB: Int): Boolean = a.height == b.height &&
        a.x < b.x + sizeB && a.x + sizeA > b.x && a.z < b.z + sizeB && a.z + sizeA > b.z
    /** Strategies1350: only contact with the FRONT of a rolling boulder knocks a player back.
     * Its rear and sides remain passable; its full footprint still destroys baboons and debris (1354).
     */
    fun rollingContact(player: Tile, rock: Tile, size: Int, direction: Direction): Boolean {
        if (!overlaps(player, 1, rock, size)) return false
        return when (direction) {
            Direction.WEST -> player.x == rock.x
            Direction.EAST -> player.x == rock.x + size - 1
            Direction.SOUTH -> player.z == rock.z
            Direction.NORTH -> player.z == rock.z + size - 1
            else -> false
        }
    }
    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        if (npc.attr[ToaEncounter.SESSION]?.closed != false) ToaEncounter.context(npc)?.let { ToaEncounter.attach(npc, it, ::Session) }
    }
    class Session(npc: Npc, input: ToaEncounterContext) : ToaBossSession(npc, input) {
        override val stats = STATS
        override val minimumDefence = 60 // Wiki Ba-Ba55: base80 ->60.
        var rollingStage = 0
        var rolling = false
        var target: Player? = null
        var rollingDirector: (Session) -> Unit = { it.defaultRolling() }
        var specialDirector: (Session) -> Unit = { it.defaultSpecial() }
        val origin = Tile(npc.spawnTile)
        var meleePastSpawnLine: (Player) -> Boolean = { it.tile.x >= origin.x + 14 }
        val baboons = mutableListOf<Npc>()
        val debris = mutableListOf<Npc>()
        val boulders = mutableListOf<Npc>()
        private val maxHitTargets = mutableMapOf<Npc, Boolean>()
        val blockers = mutableListOf<Blocker>()
        private val coffins = linkedMapOf<Tile, Int>()
        // Same source->instance translation as the room adapter; standalone debug preserves the relative scene.
        // ONZEKER T02: source boss SW3804,5406 is the adapter's provisional spawn, not a measured OSRS NPC spawn.
        var coffinTiles: Map<Tile, Int> = COFFINS_OSRS.mapKeys { (tile, _) -> origin.transform(tile.x - 3804, tile.z - 5406) }
        private val coffinCleanup = mutableMapOf<Tile, () -> Unit>()
        private var coffinAttacker: Npc? = null
        private var coffinTarget: Tile? = null
        private var autoCount = 0
        private var specialIndex = 0
        private var underTicks = 0
        override fun configure() {
            super.configure()
            // ONZEKER T02/T16: room-relative edge positions; sarcophagus HP uses three documented30damage Rock Throws.
            coffinTiles.keys.forEach { coffins[it] = 90 }
            coffins.keys.forEach { t -> coffinCleanup[t] = placeObject(45752, t, coffinTiles.getValue(t)) }
        }
        private fun damageCoffin(t: Tile, amount: Int) {
            val hp = coffins[t] ?: return
            if (hp <= 0) return
            coffins[t] = (hp - amount).coerceAtLeast(0)
            if (coffins[t] == 0) { coffinCleanup.remove(t)?.invoke(); coffinCleanup[t] = placeObject(45753, t, coffinTiles.getValue(t)) }
        }
        /** Special 0 (also '::toamech shockwave'): Ba-Ba's base shockwave towards her target. */
        fun shockwaveSpecial() {
            val centre = target?.let { npc.getFrontFacingTile(it) } ?: npc.getCentreTile()
            // N610 14-11: OSRS sends graphics object 1447 GARGBOSS_DEBRIS_SHADOW_120 on the shockwave centre (RuneLite ToA
            // Extended Baba GRAPHICS_OBJECT_ID_SHOCKWAVE_SMALL); BabaSceneOverlay.renderShockwaveTiles: 3x3 + one tile at distance 2
            // in each direction (= Strategies1347 'rough 5x5'; 1448 = 5x5 + arms at 3 is the Shaking Things Up invocation, not ours).
            val shaking = inv("Shaking Things Up")
            // SHAKING-GFX-1448 29-11: OSRS spotanim 1448 imported (batch toa-baba-shake, local 3525); 1447 stays the fallback without ids.tsv.
            gfx(if (shaking && gg.rsmod.plugins.content.activity.toa.ToaIds.spot(1448) != null) 1448 else 1447, centre)
            // ONZEKER T16: seq9742=2ticks supplies warning; base24 published melee max for unquantified special.
            shockwave(if (shaking) shakingShockwaveTiles(centre) else shockwaveTiles(centre), 2) { ToaScale.damage(24, context) }
        }
        /** '::toamech coffin' (test server): the sarcophagus nearest to [player] breaks open, so its cone attack starts. */
        fun testOpenCoffin(player: Player): String {
            val t = coffins.keys.minByOrNull { it.getDistance(player.tile) } ?: return "geen sarcofaag"
            damageCoffin(t, 9999)
            return "sarcofaag ${t.x},${t.z} open"
        }
        private fun defaultSpecial() {
            if (++autoCount % 4 != 0) return // ONZEKER T16: four6tick autos between specials, fallback to published attack speed.
            when (specialIndex++ % 3) {
                0 -> shockwaveSpecial()
                1 -> {
                    animate(9744)
                    rockfall(4, 24,
                        listOf(origin.transform(-2, -2), origin.transform(6, -2)))
                    later(stats.speed) { animate(9749); rebuildBlockers(); rockThrow(6, 24) }
                }
                else -> summonBaboons(List(baboonCount(context.partySize)) { i -> origin.transform(if (i % 2 == 0) -3 else 7, i * 2 - 4) })
            }
        }
        private fun rebuildBlockers() {
            blockers.clear()
            debris.filter { it.isSpawned() && !it.isDead() }.forEach { d -> blockers += Blocker(Tile(d.tile), BlockerKind.DEBRIS, size = d.getSize()) { amount ->
                // N609 14-11 census: a rock striking the rubble shows graphic 1463 EARTHSURGE_IMPACT on it (RuneLite toa-mistake-
                // tracker BabaDetector RUBBLE_EXPLOSION_GRAPHICS_ID = the Rubble npc's graphic; raid-recorder GO_BABA_RUBBLE_EXPLOSION).
                ToaBossFx.spot(1463)?.let { d.graphic(it) }
                d.setCurrentLifepoints((d.getCurrentLifepoints() - amount).coerceAtLeast(0)); if (d.isDead()) remove(d)
            } }
            baboons.filter { it.isSpawned() && !it.isDead() }.forEach { b -> blockers += Blocker(Tile(b.tile), BlockerKind.BABOON) { amount ->
                b.setCurrentLifepoints((b.getCurrentLifepoints() - amount).coerceAtLeast(0)); if (b.isDead()) { baboonDied(b); remove(b) }
            } }
            coffins.filterValues { it > 0 }.keys.forEach { t -> blockers += Blocker(t, BlockerKind.SARCOPHAGUS) { amount -> damageCoffin(t, amount) } }
        }
        private fun defaultRolling() {
            // Strategies1353: the scream destroys the previous Rockfall debris.
            debris.toList().forEach { remove(it) }; debris.clear()
            // cache2686 5/15188/1: throne45756 at3822,5407 faces west; door45754 at3794,5408.
            // ONZEKER T02: boss SW3819,5406 = first tile of the throne dais (cache2686 15188 terrain p0 x3819+ blocked, arena floor
            // ends x3818), so she borders the floor: Strategies1350 'attacked with melee past the boulder starting point'. SW3820
            // left a blocked tile between floor and Ba-Ba - she could not be meleed and the fight never ended (07-11 testclient).
            npc.stopMovement(); animate(9748); npc.moveTo(origin.transform(15, 0)); npc.faceTile(origin)
            players().forEach { p ->
                var tile = Tile(p.tile)
                repeat((p.tile.x - (origin.x - 8)).coerceAtLeast(0)) {
                    if (npc.world.collision.canStep(tile, Direction.WEST)) tile = tile.transform(-1, 0)
                }
                p.stopMovement(); p.teleportTo(tile)
                // Mind the Gap! (Ba-Ba 61): the scream flings anyone in the middle (pit) rows into the gap = death; the sides are safe.
                if (inv("Mind the Gap!") && inPitRows(origin, tile)) pitDeath(p)
            }
            var lane = 1 + npc.world.random(2)
            val boulderdash = inv("Boulderdash")
            // OpenRune BabaRefs: SW row x3813. All three tiles of each boulder's length fit on the floor below the dais.
            val rowStartX = 9
            val entranceX = -10 // ToA room exit at x3794, relative to the spawn origin at x3804.
            val rows = List(rollingRows(boulderdash)) { index ->
                if (index > 0) {
                    val legal = (0..4).filter { abs(it - lane) <= 2 }; lane = legal[npc.world.random(legal.lastIndex)]
                }
                RollingRow(List(5) { col -> origin.transform(rowStartX, -5 + col * 3) }, lane)
            }
            // ONZEKER T02/T16: falling/rolling clip-derived cadence, pending OSRS room trace.
            later(2) { rollingStones(rows, rollingInterval(boulderdash), 1, Direction.WEST, rowStartX - entranceX, 24) }
        }
        private fun minionsTick() {
            // Wiki ToA/Strategies (Baboon's Discharge): one baboon stops attacking players and
            // attacks a sarcophagus for 20 per hit until it opens. Keep that assignment while
            // walking; the old tick%12 branch sent it back to ranging on the other two swings.
            if (coffinAttacker?.let { !it.isSpawned() || it.isDead() } != false ||
                (coffinTarget?.let { coffins[it] } ?: 0) <= 0) {
                coffinAttacker = null; coffinTarget = null
            }
            // Preserve the existing selection cadence; the exact OSRS selection interval is unpublished.
            if (coffinAttacker == null && tick % (BABOON_STATS.speed * 3) == 0) {
                coffinAttacker = baboons.firstOrNull { it.isSpawned() && !it.isDead() }
                coffinTarget = coffinAttacker?.let { b -> coffins.filterValues { it > 0 }.keys.minByOrNull { it.getDistance(b.tile) } }
                if (coffinTarget == null) coffinAttacker = null
            }
            baboons.toList().forEach { b ->
                if (b.isDead() || !b.isSpawned()) { if (b.isDead()) baboonDied(b); baboons.remove(b); return@forEach }
                val coffin = coffinTarget
                if (b === coffinAttacker && coffin != null) {
                    if (!b.tile.isWithinRadius(coffin, 1)) b.walkTo(coffin)
                    else {
                        b.stopMovement(); b.faceTile(coffin)
                        if (tick % BABOON_STATS.speed == 0) { animate(9742, b); damageCoffin(coffin, 20) }
                    }
                    return@forEach
                }
                if (tick % BABOON_STATS.speed != 0) return@forEach
                players().minByOrNull { it.tile.getDistance(b.tile) }?.let { p ->
                    // N609 14-11: the baboon's own projectile is 2243 TOA_BABOON_RANGED_TRAVEL_2 (model 46350 at 38/128, RuneLite gameval +
                    // ToA Extended Baba.PROJECTILE_ID_BABOON_ATTACK); 2244 TOA_BABA_RANGED_TRAVEL is Ba-Ba's full-size one.
                    ToaBossFx.projectile(b, p, 2243, false, 2)
                    animate(9744, b); attack(p, ToaScale.damage(BABOON_MAX, context), CombatClass.RANGED, 2, actor = b)
                }
            }
            if (tick % stats.speed == 0) coffins.filterValues { it == 0 }.keys.forEach { t ->
                // Strategies1349: energy is a cone IN FRONT of the open coffin, never a homing rock at a player's tile.
                // ONZEKER T16: five-tile cone uses the published5x5 Shockwave span;2tick warning is the swipe clip.
                val sign = if (coffinTiles[t] == 3) 1 else -1
                val cone = (1..5).flatMap { depth -> (-depth / 2..depth / 2).map { x -> t.transform(x, sign * depth) } }.toSet()
                // N610 14-11: OSRS fires projectile 2246 TOA_BABA_SKULL_PROJ from the open coffin to each tile (ToA Extended
                // Baba.onProjectileMoved PROJECTILE_ID_SARCOPHAGUS_ATTACK -> renderSarcophagusTiles on projectile.getTarget()), not a gfx.
                cone.forEach { ToaBossFx.tileProjectile(npc, t, it, 2246, 2) }
                later(2) {
                    players().filter { p -> cone.any { sameTile(it, p.tile) } }.forEach { victim ->
                        // ONZEKER T16: unquantified sarcophagus hit uses the published Ba-Ba max24.
                        val faith = if (inv("Gotta Have Faith")) faithBonus(victim.skills.getMaxLevel(gg.rsmod.plugins.api.Skills.PRAYER),
                            victim.skills.getCurrentLevel(gg.rsmod.plugins.api.Skills.PRAYER)) else 0
                        val hit = ToaScale.damage(24, context) + faith
                        attack(victim, hit, null, accuracy = false, minHit = faith)
                    }
                }
            }
        }

        override fun incoming(hit: Hit) {
            if (rolling && hit.source is Player && hit.hitmarks.any { incomingStyle(hit, it.type) == CombatClass.MELEE } && meleePastSpawnLine(hit.source as Player)) endRolling()
        }
        override fun onTick() {
            if (!rolling && rollingThreshold(rollingStage, npc.getCurrentLifepoints(), npc.getMaximumLifepoints())) {
                rollingStage++; rolling = true; newPhase()
                rollingDirector(this)
            }
            minionsTick()
            stepPeels()
            if (rolling) return
            val live = players()
            val tank = target?.takeIf { it in live } ?: live.firstOrNull() ?: return
            target = tank
            leaveThroneFor(tank)
            npc.facePawn(tank); follow(tank)
            underTicks = if (distance(tank.tile) == 0) underTicks + 1 else 0
            if (underTicks >= 2 && tick >= nextAttack) {
                // ONZEKER T16: accelerated stomp uses measured2tick9742clip,1tick warning, published base24 max.
                val tiles = mutableSetOf<Tile>()
                for (dx in 0 until npc.getSize()) for (dz in 0 until npc.getSize()) tiles += npc.tile.transform(dx, dz)
                shockwave(tiles, 1) { ToaScale.damage(24, context) }
                nextAttack = tick + 2; return
            }
            if (tick >= nextAttack && meleeReach(tank.tile)) {
                animate(9743)
                attack(tank, maxHit(context), CombatClass.MELEE, delay = 1)
                nextAttack = tick + stats.speed
                specialDirector(this)
                // Strategies1338: subsequent aggro is based on current HP; stable room order resolves equal HP (ONZEKER T16).
                target = live.minByOrNull { it.getCurrentLifepoints() }
            } else if (tick >= nextAttack) {
                // TOA-1911 (eigenaar 19-11 'Ba-Ba kan gesafespot worden'): specials only ran after a LANDED melee swing, so a player
                // out of her reach (behind rubble / a sarcophagus, ranging) was never attacked at all. Strategies 1338-1349: Rockfall,
                // Rock Throw and the baboon call hit every player in the arena wherever they stand - the attack cycle keeps running
                // while she cannot reach her target (no melee in that slot), so standing out of reach is never safe.
                nextAttack = tick + stats.speed
                specialDirector(this)
            }
        }
        private fun leaveThroneFor(tank: Player) {
            if (!sameTile(npc.tile, origin.transform(15, 0)) || meleeReach(tank.tile)) return
            // B60/S1350: after Rolling Stones Ba-Ba resumes chasing/attacking. The entire throne dais is
            // walk-blocked in cache2686 map15188, so an ordinary walkTo cannot even take its first step.
            // ONZEKER T02: exact OSRS dismount pin is unpublished. Use the nearest complete walkable body
            // immediately west of that dais, clear of players; subsequent chasing retains normal collision.
            val size = npc.getSize()
            if (npc.world.collision.canBodyStep(npc.tile, size, size, Direction.WEST, water = false)) return
            val live = players()
            val landing = (1..size).flatMap { x -> (-size..size).map { z -> npc.tile.transform(-x, z) } }
                .filter { tile -> npc.world.collision.canBodyStep(tile, size, size, Direction.WEST, water = false) &&
                    live.none { overlaps(tile, size, it.tile, 1) } }
                .minByOrNull { abs(it.x - npc.tile.x) + abs(it.z - npc.tile.z) } ?: return
            npc.stopMovement(); npc.moveTo(landing)
        }
        /** One fixed target tile per player, captured at cast; not a homing falling rock. */
        fun rockfall(impactDelay: Int, baseDamage: Int, debrisTiles: List<Tile>) {
            require(impactDelay >= 0 && debrisTiles.size == 2)
            val tiles = players().map { Tile(it.tile) }
            // Both debris shadows are telegraphed as well as the player-targeted rocks (Strategies1342).
            // N609 14-11 12:4x: the shadow graphic encodes the fall time - RuneLite toa-mistake-tracker BabaDetector
            // FALLING_BOULDER_GRAPHICS_IDS {2250: 6 ticks, 2251: 4 ticks} (raid-recorder GO_BABA_BOULDER_SHADOW_LONG/_SHORT; gameval 2251
            // TOA_BABA_ROCK_FALL_FASTER). Our rocks land after impactDelay 4, so the 6-tick shadow 2250 ran two ticks too long.
            (tiles + debrisTiles).forEach { gfx(if (impactDelay <= 4) 2251 else 2250, it) }
            later(impactDelay) {
                players().filter { p -> (tiles + debrisTiles).any { sameTile(it, p.tile) } }.forEach { attack(it, ToaScale.damage(baseDamage, context), null, accuracy = false) }
                // Debris HP is 10 per room participant (Strategies1342), not the generic raid HP multiplier.
                debrisTiles.forEach { tile ->
                    players().filter { p -> !sameTile(tile, p.tile) && overlaps(tile, 3, p.tile, 1) }.forEach { p ->
                        val d = Direction.between(tile.transform(1, 1), p.tile).takeIf { it != Direction.NONE } ?: Direction.SOUTH
                        var end = Tile(p.tile)
                        repeat(3) { if (overlaps(tile, 3, end, 1) && npc.world.collision.canStep(end, d)) end = end.transform(d.getDeltaX(), d.getDeltaZ()) }
                        p.stopMovement(); p.teleportTo(end)
                    }
                    spawn(11784, tile, STATS.copy(hp = 10 * players().size.coerceAtLeast(1)), path = false, group = false)?.let { piece ->
                        piece.combatDef = piece.combatDef.copy(lifepoints = 10 * players().size.coerceAtLeast(1))
                        piece.setCurrentLifepoints(piece.getMaximumLifepoints()); debris += piece
                    }
                }
            }
        }
        /** ~6 ticks is only an estimate in the Wiki (T16), so the caller supplies the measured delay. */
        fun rockThrow(delay: Int, baseDamage: Int) {
            val targets = players()
            // RuneLite SpotanimID.TOA_BABA_RANGED_TRAVEL; flight matches the documented~6tick Rock Throw warning.
            targets.forEach { ToaBossFx.projectile(npc, it, 2244, false, delay) }
            later(delay) {
                rebuildBlockers()
                val cover = targets.filter { eligible(it) }.associateWith { p ->
                    blockers.filter { distance(p.tile, it.tile, it.size) <= 1 }
                }
                cover.forEach { (p, near) ->
                    if (near.isEmpty()) attack(p, ToaScale.damage(baseDamage, context), null, accuracy = false)
                }
                // Snapshot cover before the volley; each incoming rock spends blocker HP (debris has10HP per participant).
                cover.values.flatten().forEach { it.damage(blockerDamage(it.kind)) }
                if (debris.none { it.isSpawned() && !it.isDead() }) {
                    rockfall(4, baseDamage, listOf(origin.transform(-2, -2), origin.transform(6, -2)))
                }
            }
        }
        fun shockwave(tiles: Set<Tile>, delay: Int, damageAt: (Player) -> Int) {
            require(delay >= 0)
            animate(9742)
            // N609 14-11 census: the slam lands with graphics object 1103 DARKBOW_SMOKE_ARROW_IMPACT under each struck player (RuneLite
            // toa-mistake-tracker BabaDetector BABA_SLAM_GRAPHICS_ID 'spawning under the player'; raid-recorder GO_BABA_SLAM).
            later(delay) { players().filter { p -> tiles.any { sameTile(it, p.tile) } }.forEach { gfx(1103, Tile(it.tile)); attack(it, damageAt(it), null, accuracy = false) } }
        }
        /** Counts/positions are source inputs: wiki 2-4 (TOA-1911 20-11); exact team-size steps unproven. */
        fun summonBaboons(tiles: List<Tile>) {
            require(tiles.size in 1..4)
            baboons.removeAll { !it.isSpawned() || it.isDead() }
            if (baboons.isNotEmpty()) return
            tiles.forEach { tile -> spawn(ToaBossNpcs.BABOON, tile, BABOON_STATS, path = false, group = false)?.let { baboon ->
                baboon.smartPathfinding = true // Route around Ba-Ba, debris and the other sarcophagi.
                baboon.combatDef = baboon.combatDef.copy(lifepoints = 10)
                baboon.setCurrentLifepoints(10)
                guaranteeMaxHit(baboon)
                baboons += baboon
            } }
        }
        fun guaranteeMaxHit(child: Npc, rangedOnly: Boolean = false) {
            maxHitTargets[child] = rangedOnly
            child.hitModifier = { hit ->
                val p = hit.source as? Player
                if (p != null && !eligible(p)) hit.hitmarks.forEach { it.damage = 0 }
            }
        }
        override fun playerAttackRule(player: Player, target: Npc, type: HitType): PlayerAttackRules.Rule? {
            val rangedOnly = maxHitTargets[target] ?: return null
            return if (!rangedOnly || incomingStyle(type.id) == CombatClass.RANGED) PlayerAttackRules.Rule.MAX_HIT else null
        }
        fun rollingStones(rows: List<RollingRow>, spawnInterval: Int, stepInterval: Int, direction: Direction,
            travelSteps: Int, baseDamage: Int, hp: Int = boulderHp(context.partySize, context.pathLevel)) {
            require(rows.all { it.tiles.size == 5 } && validCracks(rows.map { it.cracked }, rows.size))
            require(spawnInterval > 0 && stepInterval > 0 && travelSteps > 0 && hp > 0)
            rows.forEachIndexed { index, row -> later(index * spawnInterval) {
                if (!rolling) return@later
                animate(9749)
                row.tiles.forEachIndexed { col, tile ->
                    val cracked = col == row.cracked
                    spawn(if (cracked) CRACKED_BOULDER else BOULDER, tile, STATS.copy(hp = hp), path = false, group = false)?.let { rock ->
                        rock.combatDef = rock.combatDef.copy(lifepoints = hp); rock.setCurrentLifepoints(hp)
                        if (cracked) guaranteeMaxHit(rock, rangedOnly = true)
                        boulders += rock
                        roll(rock, direction, travelSteps, stepInterval, baseDamage)
                    }
                }
            } }
            later(rows.lastIndex * spawnInterval + travelSteps * stepInterval) { endRolling() }
        }
        private fun roll(rock: Npc, direction: Direction, steps: Int, interval: Int, damage: Int) {
            if (!rolling || !rock.isSpawned() || rock.isDead()) return
            if (steps == 0) { boulders.remove(rock); remove(rock); return }
            val next = rock.tile.transform(direction.getDeltaX(), direction.getDeltaZ())
            gg.rsmod.plugins.content.activity.toa.ToaSlide.step(rock, next) // N606: walk, not moveTo (boulders were never on the client)
            (baboons + debris).filter { overlaps(it.tile, it.getSize(), next, rock.getSize()) }.toList().forEach { if (it in baboons) baboonDied(it); remove(it); baboons.remove(it); debris.remove(it) }
            players().filter { p -> rollingContact(p.tile, next, rock.getSize(), direction) }.forEach { p ->
                attack(p, ToaScale.damage(damage, context), null, accuracy = false)
                var destination = Tile(p.tile)
                // Mind the Gap! (Strategies 1383 + OpenRune knockback): a knock-back past the wall in the pit rows is a lethal fall.
                if (inv("Mind the Gap!") && inPitRows(origin, p.tile) && p.tile.x - 4 < wallX(origin)) { pitDeath(p); return@forEach }
                repeat(4) {
                    if (npc.world.collision.canStep(destination, direction)) destination = destination.transform(direction.getDeltaX(), direction.getDeltaZ())
                }
                p.stopMovement(); p.teleportTo(destination)
            }
            later(interval) { roll(rock, direction, steps - 1, interval, damage) }
        }
        /** Lethal fall (Mind the Gap!): the whole remaining hitpoints as one typeless hit, after the fling (OpenRune dropInPit). */
        fun pitDeath(p: Player) {
            later(2) { if (eligible(p)) p.getCurrentLifepoints().takeIf { it > 0 }?.let { hp -> attack(p, hp, null, accuracy = false, minHit = hp) } }
        }
        private val peels = linkedMapOf<Tile, () -> Unit>()
        /** Jungle Japes (Strategies 1399): a dead baboon drops two banana peels (OpenRune: its tile + one east). */
        fun baboonDied(b: Npc) {
            if (!inv("Jungle Japes")) return
            listOf(Tile(b.tile), b.tile.transform(1, 0)).forEach { t ->
                if (peels.keys.none { sameTile(it, t) }) peels[t] = placeObject(45755, t, 3)
            }
        }
        /** Stepping on (or running past) a peel: small damage + stunned 3 seconds; the peel is used up. */
        fun stepPeels() {
            if (peels.isEmpty()) return
            players().forEach { p ->
                val t = peels.keys.firstOrNull { sameTile(it, p.tile) } ?: return@forEach
                peels.remove(t)?.invoke()
                attack(p, PEEL_DAMAGE, null, accuracy = false, minHit = PEEL_DAMAGE)
                p.stun(PEEL_STUN_TICKS)
            }
        }
        fun endRolling() {
            if (!rolling) return
            rolling = false; newPhase()
            animate(9751)
            boulders.toList().forEach { remove(it) }; boulders.clear()
            nextAttack = tick + stats.speed
        }
        override fun close() { peels.values.forEach { it() }; peels.clear(); coffinAttacker = null; coffinTarget = null; coffinCleanup.clear(); coffins.clear(); baboons.clear(); debris.clear(); boulders.clear(); blockers.clear(); maxHitTargets.clear(); super.close() }
    }
}
