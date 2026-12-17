package gg.rsmod.plugins.content.activity.toa.bosses

import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.CombatScript
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.PlayerAttackRules
import gg.rsmod.plugins.content.activity.toa.ToaBossRooms
import gg.rsmod.plugins.content.activity.toa.ToaHeadIcons

/** Sources: Elidinis' Warden oldid15272445; Tumeken's Warden oldid15343238; Strategies oldid15392814 lines1429-1579.
 * T19: detailed two-source route wins over general ToA text. T20: detailed P3 intervals7/6/4/3 win over generic invocation table.
 * Geometry/cutscenes are adapter inputs; this file never edits the raid skeleton, chunks, rewards or player death rules.
 */
object WardensCombat : CombatScript() {
    override val ids: IntArray get() = listOf(ToaBossNpcs.OBELISK, ToaBossNpcs.ELIDINIS_P2, ToaBossNpcs.TUMEKEN_P2,
        ToaBossNpcs.ELIDINIS_P3, ToaBossNpcs.TUMEKEN_P3).mapNotNull(ToaBossNpcs::local).distinct().toIntArray()
    val OBELISK_STATS = ToaNpcStats(ToaDuration.boss(260), 200, 150, 100, 100, 100, 4, stab = 70, slash = 70, crush = 70, mage = 50, range = 20)
    val ELIDINIS_P2_STATS = ToaNpcStats(ToaDuration.boss(140), 300, 150, 100, 190, 190, 7, 0, 225, 225, 10, 0, 0, 70, 70, 70, -30, 70, 9662)
    val TUMEKEN_P2_STATS = ELIDINIS_P2_STATS.copy(speed = 8, strengthBonus = 25, magicStrength = 12, rangedStrength = 12)
    val P3_STATS = ToaNpcStats(ToaDuration.boss(880), 150, 150, 150, 150, 150, 7, 0, 230, 300, 40, 40, 40, 40, 40, 20, 20, 20, 9662)
    enum class Warden { ELIDINIS, TUMEKEN }
    enum class Phase { OBELISK, P2, CORE, P3, SIPHONS, ENRAGE }
    enum class Slam { EAST, WEST, CENTRE }
    enum class ObeliskSpecial { CONVERGING, WINDMILL, LIGHTNING }
    val OBELISK_CENTRE = Tile(3808, 5154, 1) // Obelisk Wiki LocLine, cache2686 npc11751 size3.
    // map15696 p1 loc45646..48:21wide north floor (x3926..3946,z5157..5165); Phantom Wiki centre3937,5142 south.
    // Strategies1546 calls the Warden's RIGHT east, so it faces NORTH. Never reverse the wave/enrage direction.
    // ONZEKER T02: exact NPC/landing not published; infer the5x5 Warden just south of a16deep playable floor.
    const val ARENA_HALF_WIDTH = 10
    const val ARENA_DEPTH = 16
    /** OSRS spotanims SPOTANIM_WARDENS01_UNDERTILE01_EXPLODE01..04 = the P3 earthquake on a struck tile (see [Session.defaultSlam]). */
    val EARTHQUAKE_GFX = intArrayOf(2220, 2221, 2222, 2223)
    /** Red-skull flight Warden -> siphon tile (Kaoz Entry guide 2358.4-2360.0 s, see [Session.defaultSiphons]). */
    const val SIPHON_FLIGHT = 3
    /** N609 14-11: charge points per Warden attack = the 20 ring segments of charging_platform_0.._20 (see addEnergy). */
    const val CHARGE_STEPS = 20
    /** ONZEKER T20: flight of the ejected/returning core projectile (2239/2240 have no seq); see exposeCore. */
    const val CORE_FLIGHT = 2
    val P3_ORIGIN = Tile(3934, 5145, 1)
    val P3_CENTRE = Tile(3936, 5158, 1)
    val P3_ENTRY = Tile(3936, 5156, 1)
    fun phaseTwo(blockedWest: Boolean) = if (blockedWest) Warden.TUMEKEN else Warden.ELIDINIS
    fun opposite(warden: Warden) = if (warden == Warden.ELIDINIS) Warden.TUMEKEN else Warden.ELIDINIS
    // TOA-INVOCATIONS deel 2 (owner 29-11, replaces 'no Overclocked/Insanity'): Strategies 1621-1640 + T20 detail 7/6/4/3
    // (OpenRune SLAM_RATE 7, OVERCLOCKED 6, OVERCLOCKED_2 4, INSANITY 3; Overclocked 2 needs Overclocked, Insanity needs Overclocked 2).
    fun slamInterval(invocations: Set<String>): Int = when {
        "Insanity" in invocations -> 3
        "Overclocked 2" in invocations -> 4
        "Overclocked" in invocations -> 6
        else -> 7
    }
    /** Ancient Haste (Strategies 1597): P1 charges faster - the obelisk pulses every 3 instead of 4 ticks (T20 note; ONZEKER rate). */
    fun p1PulseInterval(haste: Boolean) = if (haste) 3 else 4
    /** Acceleration (Strategies 1605): the P2 Warden attacks one tick faster (OpenRune ACCELERATION_REDUCTION 1) and the obelisk
     *  charges faster - an obelisk special every 3rd instead of every 4th P2 attack (ONZEKER: rate not published). */
    fun p2AttackInterval(warden: Warden, acceleration: Boolean) = (if (warden == Warden.ELIDINIS) 7 else 8) - if (acceleration) 1 else 0
    fun obeliskEvery(acceleration: Boolean) = if (acceleration) 3 else 4
    /** Penetration (Strategies 1613): obelisk hits deal more (39 = the 1.5 fallback in the T20 note) and disable overhead prayers. */
    fun obeliskMax(penetration: Boolean) = if (penetration) 39 else 26

    /** TOA-1911/29 obelisk death blast, OpenRune WardensObeliskBlast companion (source coords, east = Tumeken's side). */
    const val OBELISK_BLAST_DAMAGE = 11 // OpenRune BLAST_DAMAGE 11 x raid damage multiplier, spread 0.
    const val OBELISK_BLAST_SOUND = 6191 // gameval SYNTH TOA_WARDENS_THUNDER_TRAVELLING_WARDEN_01.
    const val OBELISK_BLAST_EDGE_X = 3810
    const val OBELISK_BLAST_LENGTH = 8
    const val OBELISK_BLAST_DELAY_PER_TILE = 6 // client cycles
    private const val OBELISK_BLAST_MIRROR_SUM = 7616 // 2 x OBELISK_CENTRE.x
    class BlastScarab(val spot: Int, val delay: Int, val height: Int, val x: Int, val z: Int)
    /** gameval VFX_SCARAB_EXPLOSION01 2156 / 03 2158 / 04 2159, positions + delays + heights as OpenRune SCARABS. */
    val OBELISK_BLAST_SCARABS = listOf(
        BlastScarab(2156, 54, 25, 3819, 5152), BlastScarab(2158, 54, 25, 3819, 5154), BlastScarab(2156, 54, 25, 3819, 5156),
        BlastScarab(2158, 60, 105, 3820, 5153), BlastScarab(2158, 60, 176, 3820, 5154), BlastScarab(2156, 60, 159, 3820, 5155),
        BlastScarab(2159, 66, 105, 3821, 5154))
    /** Elidinis stands west (orbSide -1), Tumeken east: the trough runs towards the Warden that fell. */
    fun mirrorBlast(tile: Tile, loser: Warden): Tile =
        if (loser == Warden.TUMEKEN) tile else Tile(OBELISK_BLAST_MIRROR_SUM - tile.x, tile.z, tile.height)
    /** The central trough (OpenRune laneTiles): middle row x+1..8, the two side rows from x+3 and their x+2 joints. */
    fun obeliskBlastLane(loser: Warden): List<Pair<Tile, Int>> {
        val mid = OBELISK_CENTRE.z
        val lane = mutableListOf<Pair<Tile, Int>>()
        for (d in 1..OBELISK_BLAST_LENGTH) lane += Tile(OBELISK_BLAST_EDGE_X + d, mid, 1) to d * OBELISK_BLAST_DELAY_PER_TILE
        for (z in listOf(mid - 1, mid + 1)) lane += Tile(OBELISK_BLAST_EDGE_X + 2, z, 1) to 2 * OBELISK_BLAST_DELAY_PER_TILE
        for (d in 3..OBELISK_BLAST_LENGTH) {
            lane += Tile(OBELISK_BLAST_EDGE_X + d, mid - 2, 1) to d * OBELISK_BLAST_DELAY_PER_TILE
            lane += Tile(OBELISK_BLAST_EDGE_X + d, mid + 2, 1) to d * OBELISK_BLAST_DELAY_PER_TILE
        }
        return lane.map { (t, delay) -> mirrorBlast(t, loser) to delay }
    }
    /** Insanity: floor rows go faster (OpenRune 18 -> 12 = two thirds: ours 8 -> 5), phantoms attack faster in the enrage
     *  (OpenRune 5 -> 4: ours 6 -> 4) and the siphon window is only a few ticks over what is needed (2 per siphon + 4; groups
     *  keep more time because they have more siphons). ONZEKER: exact OSRS ticks are not published. */
    fun enrageRowInterval(insanity: Boolean) = if (insanity) 5 else 8
    fun phantomInterval(id: Int, insanityEnrage: Boolean) = if (insanityEnrage) 4 else if (id == 11774) ZebakCombat.STATS.speed else 6
    fun siphonWindow(insanity: Boolean, siphons: Int) = if (insanity) minOf(20, 4 + 2 * siphons) else 20
    /** Strategies1546: side hits include centre; the combined slam leaves the centre column safe. */
    fun slamHits(slam: Slam, offsetX: Int): Boolean = when (slam) {
        Slam.EAST -> offsetX >= 0
        Slam.WEST -> offsetX <= 0
        Slam.CENTRE -> offsetX != 0
    }
    /** RuneLite ToA Extended WardenP3.SlamDirection: RIGHT(9674 Elidinis, 9675 Tumeken) is the first slam and leaves the west tile
     *  (region 15696 x31 = centre-1) safe = our EAST strike; LEFT(9676, 9677) leaves x33 safe = WEST; MIDDLE(9678, 9679) = CENTRE. */
    fun slamSeq(slam: Slam, warden: Warden): Int = when (slam) { Slam.EAST -> 9674; Slam.WEST -> 9676; Slam.CENTRE -> 9678 } +
        (if (warden == Warden.TUMEKEN) 1 else 0)
    fun siphonHp(living: Int): Int { require(living in 1..8); return if (living <= 3) 1 else living / 2 }
    fun coreExposure(hp: Int, max: Int): Int = when {
        hp.toLong() * 5 >= max.toLong() * 4 -> 21
        hp.toLong() * 5 >= max.toLong() * 3 -> 29
        else -> 37
    }
    /** 75% reduction to the additional-RL slope (2022 changelog). T04: final truncation, intermediate OSRS order unverified. */
    // Wiki infobox P2 "hitpoints2 = 4500" (core-ejected) = the P2 Warden's real health pool -> ToaDuration like the other boss pools.
    fun coreHp(c: ToaEncounterContext): Int = (ToaDuration.boss(4500).toLong() * (1000 + c.raidLevel) * ToaScale.groupTenths(c.partySize) / 10000).toInt()
    fun coreDamage(hit: Int) = hit * 5
    fun allowedStyle(warden: Warden, returnedCores: Int): CombatClass =
        if ((warden == Warden.ELIDINIS) == (returnedCores % 2 == 0)) CombatClass.MAGIC else CombatClass.RANGED
    /** Akkha's Phantom oldid15196965: ranged first, then three attacks of each style. */
    fun akkhaPhantomStyle(attackIndex: Int): CombatClass = if (attackIndex / 3 % 2 == 0) CombatClass.RANGED else CombatClass.MAGIC
    /** Walkable P1/P2 floor around the obelisk centre: 21 columns x 23 rows (wiki 'Warden phase 2 - Windmill rotation' diagram; clipmap 6677..6699 incl. the stair edges). */
    const val ARENA_ROWS = 11
    /** Number of windmill strikes: 5 wedge positions twice + the closing cardinal one (Kaoz Entry guide 2241.8-2259.7 s: 11 strikes 1.8 s = 3 ticks apart). */
    const val WINDMILL_STEPS = 11
    /**
     * Windmill Beam (Strategies; wiki diagram 'Warden phase 2 - Windmill rotation'): FOUR arms 90 degrees apart sweep ANTI-clockwise (diagram caption
     * + Kaoz 2241.8 s -> 2243.6 s: the south arm moves from the west side back to the middle). The floor is cut into 18-degree wedges around the
     * obelisk (fitted exactly to the diagram: bands D [0,18), E [18,36), A [36,54), B [54,72), C [72,90) degrees clockwise from north, mod 90);
     * every strike lights one wedge of each arm. Order D, C, B, A, E ('starts at the brightest blue', D); the cardinal lines are the striped
     * overlap of D and C. Steps 0..4 repeat in steps 5..9, step 10 = D again (two laps, like the video). ONZEKER: the first band (D) comes from
     * the 'brightest blue = start' remark; the wedge-to-tile rounding on the diagonals follows the diagram colours exactly.
     */
    fun windmillTiles(centre: Tile, step: Int): Set<Tile> {
        val time = Math.floorMod(step, 5)
        val tiles = mutableSetOf<Tile>()
        for (dx in -ARENA_HALF_WIDTH..ARENA_HALF_WIDTH) for (dz in -ARENA_ROWS..ARENA_ROWS) {
            if (kotlin.math.abs(dx) <= 1 && kotlin.math.abs(dz) <= 1) continue // the obelisk
            val theta = (Math.toDegrees(Math.atan2(dx.toDouble(), dz.toDouble())) + 360.0) % 90.0
            val axis = dx == 0 || dz == 0
            val band = Math.floorMod(-(theta / 18.0).toInt(), 5)
            if (band == time || (axis && time == 1)) tiles += centre.transform(dx, dz)
        }
        return tiles
    }
    /** Lightning Skull 7x7 area (offset from the skull tile): the 8 tiles 1-2 steps north/east/south/west are safe (wiki WardenP2Skull.png). */
    fun lightningSafe(dx: Int, dz: Int): Boolean =
        (dz == 0 && kotlin.math.abs(dx) in 1..2) || (dx == 0 && kotlin.math.abs(dz) in 1..2)
    fun phantoms(warden: Warden) = if (warden == Warden.ELIDINIS) listOf(11777, 11776) else listOf(11774, 11775)
    override suspend fun handleSpecialCombat(it: QueueTask) {
        val npc = it.npc
        if (npc.attr[ToaEncounter.SESSION]?.closed != false) ToaEncounter.context(npc)?.let { ToaEncounter.attach(npc, it, ::Session) }
    }
    class Session(npc: Npc, input: ToaEncounterContext) : ToaBossSession(npc, input) {
        val rootNpc = npc
        override val stats = OBELISK_STATS
        override val minimumDefence: Int get() = if (phase in listOf(Phase.P3, Phase.SIPHONS, Phase.ENRAGE)) 120 else 60
        var phase = Phase.OBELISK
        var phaseTwoWarden = Warden.TUMEKEN
        var phaseThreeWarden = Warden.ELIDINIS
        var westBlocked = 0
        var eastBlocked = 0
        var returnedCores = 0
        var coreHealth = coreHp(context)
        val coreMaximum = coreHp(context)
        /**
         * N606 OSRS HP HUD (Kaoz 34:10-36:40): P2 = the Warden's damage bar in yellow ("Elidinis' Warden 106 / 225"); while the core
         * is out the Warden's real health green/red ("60 / 5180" = coreHp); Obelisk and P3 the active form's health (default).
         */
        override fun hpHud() = when {
            !active() -> null
            phase == Phase.P2 -> gg.rsmod.plugins.content.mechanics.hud.BossHpHud.Bar(npc, npc.getCurrentLifepoints(), npc.getMaximumLifepoints(),
                gg.rsmod.plugins.content.mechanics.hud.BossHpHud.Style.DAMAGE)
            phase == Phase.CORE -> gg.rsmod.plugins.content.mechanics.hud.BossHpHud.Bar(npc, coreHealth, coreMaximum)
            else -> super.hpHud()
        }
        var core: Npc? = null
        var siphonStage = 0
        var slamIndex = 0
        var enraged = false
        val siphons = mutableSetOf<Npc>()
        private val reversedSiphons = mutableSetOf<Npc>()
        val usedObeliskSpecials = mutableSetOf<ObeliskSpecial>()
        var p1Director: (Session) -> Unit = { it.defaultP1() }
        var p2Director: (Session) -> Unit = { it.defaultP2() }
        var slamDirector: (Session, Slam) -> Unit = { s, slam -> s.defaultSlam(slam) }
        var siphonDirector: (Session) -> Unit = { it.defaultSiphons() }
        var enrageDirector: (Session) -> Unit = { it.defaultEnrage() }
        var phantomDirector: (Session, Int) -> Unit = { s, id -> s.defaultPhantom(id) }
        var phaseChanged: ((Phase) -> Unit)? = null
        var origin = Tile(npc.spawnTile)
        var centre = origin.transform(1, 1) // P1/P2 obelisk centre; P3 installs its separate north-facing floor geometry.
        var coreTile: Tile? = null // ONZEKER T02: relative to the active P2 form unless a measured tile is supplied.
        private val charging = mutableMapOf<Warden, Npc>()
        private val energy = mutableMapOf(Warden.ELIDINIS to 0, Warden.TUMEKEN to 0)
        private val chargedAttacks = mutableMapOf(Warden.ELIDINIS to 0, Warden.TUMEKEN to 0)
        private val phantomNpcs = mutableMapOf<Int, Npc>()
        private val phantomNext = mutableMapOf<Int, Int>()
        private val phantomAttacks = mutableMapOf<Int, Int>()
        private var p2Attacks = 0
        private var phaseTwoStarted = Int.MIN_VALUE
        private var lastShieldHit = 0
        private var removedRows = 0
        private var enrageStart = 0
        private val floor = mutableMapOf<Tile, () -> Unit>()
        private val hiddenFloorScenery = mutableListOf<gg.rsmod.game.model.entity.GameObject>()
        private val baseFloorIds = listOf(45646, 45647, 45648).mapNotNull(ToaBossFx::loc).toSet()

        private fun hideBaseFloor(tile: Tile) {
            // Cache15696 has ground-decor45646..48 (models45432/45469/45471) at the same height as the encounter's type10 floor.
            // Different client layers do not replace each other: leaving both produces coplanar flicker and shows floor after collapse.
            val existing = npc.world.getObject(tile, gg.rsmod.game.model.collision.ObjectType.FLOOR_DECORATION) ?: return
            if (existing.id !in baseFloorIds) return
            npc.world.remove(existing)
            hiddenFloorScenery += existing
        }
        /** P3 floor tiles that are blocked terrain in map15696 (the static floor is only z5157..5165) and walkable while the
         *  encounter's floor stands (testclient round 10: 'I can't reach that!' - no route on the whole P3 floor). */
        private val openedFloor = mutableSetOf<Tile>()
        private fun setFloorWalkable(tile: Tile, walkable: Boolean) {
            val world = npc.world
            if (walkable) {
                val blocked = gg.rsmod.game.model.Direction.NESW.none {
                    world.collision.canTraverse(tile = tile, direction = it, projectile = false, water = false)
                }
                if (!blocked || !openedFloor.add(tile)) return
            } else if (!openedFloor.remove(tile)) return
            val u = gg.rsmod.game.model.collision.CollisionUpdate.Builder()
            u.setType(if (walkable) gg.rsmod.game.model.collision.CollisionUpdate.Type.REMOVE else gg.rsmod.game.model.collision.CollisionUpdate.Type.ADD)
            // N462 12-11 (testserver, ranged from the P3 floor: 'I can't reach that!'; clipmap proj: every floor tile only passable
            // westwards): the encounter floor loc 45643 also adds PROJECTILE flags, which only walking was cleared of - a crossbow or
            // spell from the floor never reached the Warden. Opening a tile clears both (impenetrable = true on REMOVE); a collapsed
            // tile blocks walking only (OSRS: projectiles fly over the void, the Warden himself stands there).
            u.putTile(tile, walkable, *gg.rsmod.game.model.Direction.NESW)
            world.collision.applyUpdate(u.build())
        }
        private val lightningStruck = mutableMapOf<Tile, Int>()
        private var amascut: Npc? = null
        private var fallenWarden: Npc? = null
        private val uncreditedP2 = mutableSetOf<Npc>()
        private val raidContext = input as? ToaBossRooms.RaidContext
        private val raidRoom = raidContext != null
        private val standaloneRoom = input is StandaloneToaContext
        private val initialCentre = npc.spawnTile.transform(npc.getSize() / 2, npc.getSize() / 2)

        /** Same unrotated source->instance translation as the adapter, accounting for its centred obelisk spawn. */
        fun fromSource(tile: Tile): Tile = Tile(initialCentre.x + tile.x - OBELISK_CENTRE.x,
            initialCentre.z + tile.z - OBELISK_CENTRE.z, tile.height)

        // Wiki centres3794/3823,5154; cache2686 npc11746/11747 SIZE5, so subtract2 on each axis.
        fun chargingTile(warden: Warden): Tile = fromSource(Tile(
            if (warden == Warden.ELIDINIS) 3792 else 3821, 5152, initialCentre.height))

        /** Strategies1474: the active Warden comes out to pursue players. Cache2686 loc45605 blocks the charging plinth
         * (west3792..3796 / east3820..3824). Keeping P2 there blocks even ranged LOS and ejects an unreachable core.
         * T02: these are the nearest complete5x5 footprints on the room floor x3797..3819, not measured OSRS landing pins.
         */
        fun phaseTwoTile(warden: Warden): Tile = fromSource(Tile(
            if (warden == Warden.ELIDINIS) 3797 else 3815, 5152, initialCentre.height))

        fun transferToPhaseThree() {
            val party = players().toList() // Snapshot before moving root: eligibility checks use its plane.
            origin = fromSource(P3_ORIGIN); centre = fromSource(P3_CENTRE)
            npc.stopMovement(); npc.moveTo(origin)
            party.forEachIndexed { index, p ->
                p.stopMovement(); p.teleportTo(fromSource(P3_ENTRY).transform(index % 4 - 1, index / 4))
            }
        }

        override fun playerAttackRule(player: Player, target: Npc, type: HitType): PlayerAttackRules.Rule? = when {
            target === npc && phase == Phase.P2 && incomingStyle(type.id) == allowedStyle(phaseTwoWarden, returnedCores) -> PlayerAttackRules.Rule.ACCURACY_SCALED
            target === core && phase == Phase.CORE && incomingStyle(type.id) == CombatClass.MELEE -> PlayerAttackRules.Rule.MAX_HIT
            target in siphons && phase == Phase.SIPHONS && target !in reversedSiphons && incomingStyle(type.id) == CombatClass.MELEE -> PlayerAttackRules.Rule.ACCURATE
            else -> null
        }

        private fun addEnergy(w: Warden) {
            energy[w] = energy.getValue(w) + 1
            // N609 14-11: OSRS charges a Warden in CHARGE_STEPS steps - the plinth has exactly 21 states
            // (cache2686 locs 45606..45626 = toa_wardens_default_charging_platform_0.._20, each 6 more red ring faces); Kaoz entry
            // 2020-2064 s: ~37 ticks from shot to shot with orbs partly blocked. Replaces the ONZEKER threshold 8 (3x too many shots).
            if (energy.getValue(w) >= CHARGE_STEPS) { energy[w] = 0; wardenCharged(w) }
            showCharge(w)
        }
        private val platform = mutableMapOf<Warden, Pair<Tile, Int>?>()
        private val platformState = mutableMapOf<Warden, Int>()
        private val platformCleanup = mutableMapOf<Warden, () -> Unit>()
        /** The static charging platform (map loc 45605) under [w]'s statue: its tile + rotation, looked up once. */
        private fun platformOf(w: Warden): Pair<Tile, Int>? = platform.getOrPut(w) {
            val local = ToaBossFx.loc(45605) ?: return@getOrPut null
            val around = chargingTile(w)
            (-3..3).flatMap { dx -> (-3..3).map { dz -> around.transform(dx, dz) } }.firstNotNullOfOrNull { t ->
                npc.world.getObject(t, gg.rsmod.game.model.collision.ObjectType.INTERACTABLE)?.takeIf { it.id == local }?.let { Tile(it.tile) to it.rot }
            }
        }
        /** N609: the red ring on the plinth fills with the Warden's charge (charging_platform_<n>, n = 0..20). */
        private fun showCharge(w: Warden) {
            // N609 14-11: the yellow charge bar above the statue (OSRS healthbar 36; our statue npc 11748/11749 carries it as
            // NPCType opcode 122, ToaChargeBarTool). The bar shows lifepoints/max, so the charge is mirrored into the lifepoints
            // (>= 1: a pawn at 0 skips its hits) and a bar-only hit (no hitmarks -> no damage, no death check) sends it.
            charging[w]?.takeIf { it.isSpawned() }?.let { s ->
                val max = s.getMaximumLifepoints()
                if (max > 0) {
                    s.setCurrentLifepoints((max * energy.getValue(w) / CHARGE_STEPS).coerceAtLeast(1))
                    s.addHit(gg.rsmod.game.model.Hit.Builder().onlyShowHitbar().build())
                }
            }
            val state = (energy.getValue(w) * 20 / CHARGE_STEPS).coerceIn(0, 20)
            if (platformState[w] == state) return
            val (tile, rot) = platformOf(w) ?: return
            platformCleanup.remove(w)?.invoke()
            platformState[w] = state
            platformCleanup[w] = placeObject(45606 + state, tile, rot)
        }
        /** End of P1: the plinths return to the static map platform. */
        private fun clearCharge() { platformCleanup.values.toList().forEach { it() }; platformCleanup.clear(); platformState.clear() }

        private fun defaultP1() {
            if (charging.isEmpty()) {
                // N609 14-11: the ACTIVE charging statues are OSRS 11748/11749 (TOA_WARDEN_*_PHASE1; 11746/11747 = *_INACTIVE). Their
                // own local copies carry the charge bar; without ToaChargeBarTool's ids they alias to the old 11753/11756 look.
                listOf(Warden.ELIDINIS to 11748, Warden.TUMEKEN to 11749).forEach { (w, id) ->
                    spawn(id, chargingTile(w), OBELISK_STATS)?.let { child ->
                        child.hitModifier = { h -> h.hitmarks.forEach { it.damage = 0 } }
                        child.faceTile(origin); animate(9665, child) // Cache NPC_WARDENS_DORMANT01 for the charging statues.
                        charging[w] = child
                    }
                }
            }
            // ONZEKER T20: pulse every4ticks (cast9721); Ancient Haste3ticks; charge threshold8(measured9723clip).
            if (tick % p1PulseInterval(inv("Ancient Haste")) != 0) return
            animate(9721)
            Warden.values().forEach { w ->
                val west = w == Warden.ELIDINIS
                val lanes = if (tick < 24) listOf(0) else listOf(-1, 0, 1)
                lanes.forEach { lane ->
                    val start = origin.transform(if (west) -1 else 3, lane)
                    val direction = if (west) -1 else 1
                    val statue = charging[w]
                    val travel = if (statue == null) 7 else
                        kotlin.math.abs(start.x - (statue.tile.x + if (west) statue.getSize() - 1 else 0)).coerceAtLeast(1)
                    val orb = spawn(11769, start, OBELISK_STATS.copy(hp = 1), path = false, group = false)
                    fun pulse(left: Int) {
                        if (orb != null && !orb.isSpawned()) return
                        val tile = orb?.tile ?: start.transform(direction * (travel - left), 0)
                        val blocked = players().firstOrNull { sameTile(it.tile, tile) }
                        if (blocked != null) {
                            absorbOrb(blocked, west); orb?.let { remove(it) }
                            // ONZEKER T20: blocking slows but never stops charge (Strategies1429); one point per four absorbed orbs.
                            if ((if (west) westBlocked else eastBlocked) % 4 == 0) addEnergy(w)
                            return
                        }
                        if (left == 0) {
                            orb?.let { remove(it) }
                            addEnergy(w)
                            return
                        }
                        orb?.let { gg.rsmod.plugins.content.activity.toa.ToaSlide.step(it, tile.transform(direction, 0)) }; later(1) { pulse(left - 1) } // N606
                    }
                    pulse(travel)
                }
            }
        }
        private fun wardenCharged(w: Warden) {
            val index = chargedAttacks.getValue(w); chargedAttacks[w] = index + 1
            if (index % 2 == 1) {
                message(if (w == Warden.ELIDINIS) "<col=0000ff>A large ball of energy is shot your way...</col>" else "<col=ff8000>A large ball of energy is shot your way...</col>")
                charging[w]?.let { child -> animate(9668, child); players().forEach { ToaBossFx.projectile(child, it, if (w == Warden.ELIDINIS) 2237 else 2238, true, 6) } }
                // ONZEKER T20:6tick slow shot from measured launch2+cast4; group damage caps30/~7 when handled properly.
                chargedShot(players(), w, 6) { p ->
                    val neighbours = players().count { it !== p && it.tile.isWithinRadius(p.tile, 1) }
                    if (w == Warden.ELIDINIS) minOf(90, 30 * (neighbours + 1)) else 30 / (neighbours + 1)
                }
            } else {
                // ONZEKER T02/T20: UFO positions use room-relative3x3grid; interval4 from obelisk cast clip; base26 P3 published max.
                charging[w]?.let { animate(9666, it) } // ONZEKER T02/T20: measured special clip for UFO discharge.
                ufos(w)
            }
        }
        /**
         * Strategies 'UFOs - small floating pyramids will spread throughout the area and discharge damaging lights' (wiki picture
         * 'Wardens charging': Elidinis = RED). OSRS locs TOA_WARDENS_PYRAMID01/02 45748/45749 (appear 9525), _LOAD 45750/45751 (idle 9527),
         * attack clip 9524 hits the 3x3 around the pyramid one tick after it starts (RuneLite Mistake Tracker WardensP1P2Detector:
         * PYRAMID_ACTIVE_ANIMATION_ID 9524, hit delay 1). Kaoz Entry guide 2035.8-2040.6 s: pyramids appear, glow ~4 s (7 ticks), flash, leave.
         * The two colours alternate on a single grid of 3x3 footprints (OSRS Wardens footage, VlIIqKFy0lg 1:36 and 1:44).
         * The south-west object anchors follow OpenRune's WardenGod layout, relative to the obelisk centre.
         */
        fun ufos(w: Warden) {
            val red = w == Warden.ELIDINIS
            val spots = buildList {
                for (column in 0 until 7) for (row in 0 until 9) {
                    if (((column + row) % 2 == 1) != red) continue
                    if (column == 3 && row == 4) continue // the obelisk footprint
                    add(centre.transform(-10 + 3 * column, -13 + 3 * row))
                }
            }
            val appear = if (red) 45748 else 45749
            val load = if (red) 45750 else 45751
            val cleanups = spots.map { placeObject(appear, it) }.toMutableList()
            later(2) {
                cleanups.forEach { it() }; cleanups.clear()
                spots.forEach { cleanups += placeObject(load, it) }
            }
            later(7) {
                val attackSeq = gg.rsmod.plugins.content.activity.toa.ToaIds.seq(9524)
                val locId = ToaBossFx.loc(load)
                if (attackSeq != null && locId != null) spots.forEach { t -> players().forEach { p -> p.write(gg.rsmod.game.message.impl.LocAnimMessage(gg.rsmod.game.model.entity.DynamicObject(locId, 10, 0, t), attackSeq)) } }
            }
            later(8) {
                val hit = players().filter { p ->
                    val tile = p.tile
                    spots.any { anchor ->
                        anchor.height == tile.height && tile.x in anchor.x..(anchor.x + 2) && tile.z in anchor.z..(anchor.z + 2)
                    }
                }
                hit.forEach { attack(it, ToaScale.damage(26, context, path = false), null, accuracy = false) }
            }
            later(10) { cleanups.forEach { it() }; cleanups.clear() }
        }
        private fun defaultP2() {
            p2Attacks++
            val target = players().firstOrNull() ?: return
            npc.facePawn(target)
            if (phaseTwoWarden == Warden.TUMEKEN) follow(target)
            else if (distance(target.tile) > 4) npc.walkTo(target.tile)
            val max = if (phaseTwoWarden == Warden.ELIDINIS) 20 else 22
            if (p2Attacks % 5 == 0) { // ONZEKER T20: special every fifth7/8tick attack; exact selection schedule unpublished.
                animate(9661)
                if (coreHealth.toLong() * 100 > coreMaximum.toLong() * 55) {
                    val style = CombatClass.values().filter { it in listOf(CombatClass.MELEE, CombatClass.RANGED, CombatClass.MAGIC) }[npc.world.random(2)]
                    players().forEach { p ->
                        gg.rsmod.plugins.content.mechanics.prayer.Prayers.disableOverheads(p, 1)
                        ToaBossFx.projectile(npc, p, when (style) { CombatClass.MELEE -> 2204; CombatClass.RANGED -> 2206; else -> 2208 }, true, 4)
                        attack(p, ToaScale.damage(max, context, path = false), style, 4, accuracy = false)
                        // N606: the matching cache impacts TOA_WARDENS_PRAYER_MELEE/RANGED/MAGIC_IMPACT (2205/2207/2209) were never sent.
                        later(4) { if (eligible(p)) ToaBossFx.spot(when (style) { CombatClass.MELEE -> 2205; CombatClass.RANGED -> 2207; else -> 2209 })?.let { p.graphic(it) } }
                    }
                } else {
                    val tiles = players().map { Tile(it.tile) }
                    tiles.forEach { gfx(2210, it) }
                    later(4) {
                        val caught = players().filter { p -> tiles.any { sameTile(it, p.tile) } }
                        caught.forEach { p ->
                            p.stopMovement(); p.timers[gg.rsmod.game.model.timer.FROZEN_TIMER] = 4
                            p.timers[gg.rsmod.game.model.timer.ATTACK_DELAY] = 4; ToaBossFx.spot(2211)?.let { p.graphic(it) }
                        }
                        // N606: a dodged entomb shows cache TOA_WARDENS_ENTOMB_MISS (2212) on its empty tile.
                        tiles.filter { t -> caught.none { sameTile(it.tile, t) } }.forEach { gfx(2212, it) }
                    }
                }
            } else {
                val style = if (meleeReach(target.tile)) CombatClass.MELEE else if (npc.world.random(1) == 0) CombatClass.RANGED else CombatClass.MAGIC
                animate(when (style) { CombatClass.MELEE -> 9659; CombatClass.RANGED -> 9660; else -> 9661 })
                players().filter { style != CombatClass.MELEE || it === target }.forEach { p ->
                    // N609 14-11 census: P2 magic auto = red skull 2224 FX_WARDENS_BOMB01 (RuneLite ToA Extended WardenP2 PROJECTILE_ID_RED_SKULL
                    // -> Protect from Magic; WHITE_SKULL 2241 = ranged). 2213 TOA_WARDENS_MAGIC_IMPACT is an impact spotanim, not a projectile.
                    if (style != CombatClass.MELEE) ToaBossFx.projectile(npc, p, if (style == CombatClass.RANGED) 2241 else 2224, style == CombatClass.MAGIC, 4)
                    // ONZEKER T01/T20: 4tick projectile clip9660/61; normal protection fully blocks, special alone disables prayers.
                    attack(p, ToaScale.damage(max, context, path = false), style, if (style == CombatClass.MELEE) 0 else 4)
                }
            }
            if (p2Attacks % obeliskEvery(inv("Acceleration")) == 0) defaultObelisk()
        }
        /** [forced] = test server '::toamech converging|windmill|lightning' (N609 photobook); null = the normal random pick. */
        fun defaultObelisk(forced: ObeliskSpecial? = null) {
            if (forced != null && forced in usedObeliskSpecials) usedObeliskSpecials.clear()
            val choices = ObeliskSpecial.values().filter { it !in usedObeliskSpecials }.ifEmpty { ObeliskSpecial.values().toList() }
            val kind = forced ?: choices[npc.world.random(choices.lastIndex)]
            obeliskSpecial(kind) {
                // N609 14-11 12:2x: 2199/2200 are PER-TILE hit graphics (RuneLite toa-mistake-tracker WardensP1P2Detector
                // OBELISK_DDR_LIGHTNING 2199 / OBELISK_WINDMILL_LIGHTNING 2200, hit delay 0), not an obelisk flash -> placed in beam().
                if (kind == ObeliskSpecial.LIGHTNING) gfx(2198, origin)
                // ONZEKER T20: warnings2ticks=9727clip; beams advance1tile/tick; max26 or39with Penetration (1.5fallback).
                val penetration = inv("Penetration")
                fun hurt(tiles: Set<Tile>, delay: Int) { later(delay) { players().filter { p -> tiles.any { sameTile(it, p.tile) } }.forEach { p ->
                    attack(p, ToaScale.damage(obeliskMax(penetration), context, path = false), null, accuracy = false)
                    // OpenRune lockOverheads + 'prayers disabled' message; same overhead lock as the P2 prayer special (4 ticks, ONZEKER).
                    if (penetration) gg.rsmod.plugins.content.mechanics.prayer.Prayers.disableOverheads(p, 4)
                } } }
                // N609 13-11 (gelijke-camera Kaoz 2243-2248 s: rode bundeltegels over de arena; wiki Strategies: 'The floor will briefly glow
                // before the beam is discharged'): the beam tiles were INVISIBLE (converging: no gfx at all; windmill: the yellow
                // LIGHTNING_WARN 2198 per tile). Cache FX_WARDENS02_BLOODWAVE01 2201 (seq 9730 = FX_OBELISK_WARDENS02_WAVE) is the red tile
                // glow (testclient ::gfx 3302 = red tile, screens/N609/beams.png). ONZEKER T20: glow one tick before the hit; 2202 unused.
                // N609 14-11 12:2x CORRECTION (owner 'bloedgolf voller dan OSRS'; Kaoz 2255 s = flat glowing red DISCS per tile, ours were
                // upright domes): 2201 FX_WARDENS02_BLOODWAVE01 is NOT the beam tile. Two independent RuneLite sources name the tile
                // graphics: toa-mistake-tracker WardensP1P2Detector + raid-recorder ToaMechanics: DDR (= converging) DDR_GRAPHICS 2235
                // SPOTANIM_WARDENS01_DRONESTRIKE01_FIRE01 (scaleY 80 = the flat disc; hit 1 tick after it) + 2199 on the hit; windmill
                // WINDMILL_SHADOW 2236 SPOTANIM_AMASCUT01_STRIKE01_HIGHLIGHT01 + WINDMILL_HIT 2234 SPOTANIM_AMASCUT01_STRIKE01 + 2200,
                // instant. ONZEKER T20: windmill shadow lead (1 tick, like the old glow).
                fun beam(tiles: Set<Tile>, delay: Int) {
                    val windmill = kind == ObeliskSpecial.WINDMILL
                    later(maxOf(0, delay - 1)) { tiles.forEach { gfx(if (windmill) 2236 else 2235, it) } }
                    later(delay) { tiles.forEach { gfx(if (windmill) 2234 else 2199, it); if (windmill) gfx(2200, it) } }
                    hurt(tiles, delay)
                }
                when (kind) {
                    // TOA-1911 20-11: the beams ran over a 17x17 area around the obelisk's SW tile; the real floor is 21 columns x 23 rows around the centre
                    // (wiki windmill diagram; Strategies 'two beams heading north and south of the arena ... another two to the east and west').
                    ObeliskSpecial.CONVERGING -> {
                        repeat(ARENA_ROWS + 1) { i ->
                            val row = mutableSetOf<Tile>()
                            for (x in -ARENA_HALF_WIDTH..ARENA_HALF_WIDTH) { row += centre.transform(x, ARENA_ROWS - i); row += centre.transform(x, i - ARENA_ROWS) }
                            beam(row, 2 + i)
                        }
                        repeat(ARENA_HALF_WIDTH + 1) { i ->
                            val column = mutableSetOf<Tile>()
                            for (z in -ARENA_ROWS..ARENA_ROWS) { column += centre.transform(ARENA_HALF_WIDTH - i, z); column += centre.transform(i - ARENA_HALF_WIDTH, z) }
                            beam(column, 2 + ARENA_ROWS + 1 + i)
                        }
                    }
                    ObeliskSpecial.WINDMILL -> repeat(WINDMILL_STEPS) { i -> beam(windmillTiles(centre, i), 2 + i * 3) }
                    ObeliskSpecial.LIGHTNING -> players().map { Tile(it.tile) }.forEach { t ->
                        val tiles = mutableSetOf<Tile>()
                        // TOA-1911 nachtrun 20-11: wiki image WardenP2Skull.png (green = safe) = the TWO tiles in each cardinal direction
                        // (distance 1 AND 2, 8 tiles); the centre (skull tile) and every diagonal tile are hit. Was: only distance 2 spared.
                        for (dx in -3..3) for (dz in -3..3) if (!lightningSafe(dx, dz)) tiles += t.transform(dx, dz)
                        // Wiki Strategies: 'launch several red skulls and discharge lightning outwards in 7x7 areas centred on where each skull
                        // landed' - skull = PROJECTILE_ID_LIGHTNING 2225 (ToA Extended WardenP2), lightning = WARDENS_LIGHTNING 2197 per tile.
                        // TOA-1911 nachtrun 20-11: the P2 skull's strike graphic is 2198 (RuneLite toa-mistake-tracker WardensP1P2Detector
                        // BOMB_GRAPHICS_ID 2198, LIGHTNING_HIT_DELAY 0; cache recolour 9162 = YELLOW bolts, wiki obelisk_lightning.png).
                        // 2197 (red, recolour 968) is the P3 shadow lightning only. Was: 2197 on every tile (red) + a 2198 flash at launch.
                        ToaBossFx.tileProjectile(npc, origin, t, 2225, 4)
                        later(4) { tiles.forEach { gfx(2198, it) } }
                        hurt(tiles, 4)
                    }
                }
            }
        }
        private fun defaultSlam(slam: Slam) {
            // ONZEKER T02/T20: wave travels NORTH from the Warden over the floor; three rows/tick, sampled for late dodges.
            // N609 13-11: 'The floor rises' (wiki Strategies; Kaoz Entry guide 2310.0-2310.7 s: the struck floor tiles lift as blocks in
            // a travelling band, never flip). The earthquake = graphics objects 2220-2223 SPOTANIM_WARDENS01_UNDERTILE01_EXPLODE01..04
            // (one model 45299, skeletal clips 490-493) on every struck tile, damage on the tick they start (RuneLite ToA Mistake
            // Tracker WardensP3Detector EARTHQUAKE_GRAPHICS_IDS, hit delay 0). NOT 2228 SPOTANIM_WARDENS_TILES01: that is the flying
            // 'tile debris' PROJECTILE (ToA Extended WardenP3 PROJECTILE_ID_TILE_DEBRIS) - its seq 9722 tumbles the slab up to 127°,
            // which drew black wedges (the dark underside) on the floor. ONZEKER: which of the four variants OSRS puts on which tile has
            // no source - one of the four OSRS variants at random per tile.
            repeat(ARENA_DEPTH) { row -> later(1 + row / 3) {
                val z = centre.z - 8 + row
                for (dx in -ARENA_HALF_WIDTH..ARENA_HALF_WIDTH) if (slamHits(slam, dx)) gfx(EARTHQUAKE_GFX[npc.world.random(EARTHQUAKE_GFX.lastIndex)], Tile(centre.x + dx, z, origin.height))
                players().filter { p -> p.tile.z == z && slamHits(slam, p.tile.x - centre.x) }.forEach { attack(it, ToaScale.damage(26, context, path = false), null, accuracy = false) }
            } }
        }
        private fun defaultSiphons() {
            val living = players().size.coerceAtLeast(1)
            // ONZEKER T02/T20: four solo/eight group siphons over the21wide room; timeout20ticks from core21 fallback.
            // N609 13-11 (solo, MEASURED - wiki: 'solo and groups having their own batch', no number): Kaoz Entry guide solo sets
            // land AROUND the player, 5 / 6 / 7 siphons in sets 1 / 2 / 3 (2361.0 s, 2407.6 s 2x3 block, 2445 s) = 4 + set number.
            // ONZEKER: the exact tiles (random free floor within 3 of the player, never the player's own tile); groups unchanged.
            val tiles = if (living == 1) soloSiphonTiles(players().firstOrNull()?.tile ?: centre, 4 + siphonStage)
                    .ifEmpty { listOf(-5, -2, 2, 5).map { centre.transform(it, -3) } } // never an empty set (spawnSiphons requires one)
                else listOf(-6, -2, 2, 6).flatMap { x -> listOf(centre.transform(x, -4), centre.transform(x, 2)) }
            // N609 13-11: the siphons arrive as red skulls flying out of the Warden (projectile 2226 FX_WARDENS_BOMB03; ToA Extended
            // PROJECTILE_ID_ENERGY_SIPHON, ToA Stats plugin 'the energy siphons (red skulls) as they fly to or from the Warden'). Kaoz
            // Entry guide 2358.4-2360.0 s: out of the Warden, fanned over the floor, landed as siphons after ~1.6 s = 3 ticks.
            val from = npc.getCentreTile()
            tiles.forEach { ToaBossFx.tileProjectile(npc, from, it, 2226, SIPHON_FLIGHT) }
            later(SIPHON_FLIGHT) { if (phase == Phase.SIPHONS) spawnSiphons(tiles, siphonWindow(inv("Insanity"), tiles.size), (npc.getMaximumLifepoints() * 53L / 1000).toInt()) { s, left ->
                // ONZEKER T20: base26 per untouched siphon; travelling ring preserves documented skull-skip opportunity.
                repeat(12) { r -> s.later(r) { s.players().filter { kotlin.math.max(kotlin.math.abs(it.tile.x - centre.x), kotlin.math.abs(it.tile.z - centre.z)) == r }.forEach {
                    s.attack(it, ToaScale.damage(26 * left, context, path = false), null, accuracy = false)
                } } }
            } }
        }
        private fun defaultPhantom(id: Int) {
            val spec = when (id) { 11774 -> ZebakCombat.STATS; 11775 -> BabaCombat.STATS; 11776 -> KephriCombat.STATS; else -> AkkhaCombat.STATS }
            spawn(id, origin.transform(if (phantomNpcs.isEmpty()) -8 else 8, 5), spec.copy(hp = 1, deathSeq = -1), path = false, group = false)?.let { child ->
                child.faceTile(centre)
                child.hitModifier = { h -> h.hitmarks.forEach { it.damage = 0 } }; phantomNpcs[id] = child
            }
        }
        private fun phantomsTick() {
            if (phase !in listOf(Phase.P3, Phase.ENRAGE, Phase.SIPHONS)) return
            phantomNpcs.forEach { (id, child) ->
                if (!child.isSpawned() || tick < (phantomNext[id] ?: tick)) return@forEach
                val interval = phantomInterval(id, phase == Phase.ENRAGE && inv("Insanity"))
                phantomNext[id] = tick + interval
                val count = phantomAttacks[id] ?: 0; phantomAttacks[id] = count + 1
                when (id) {
                    11774, 11777 -> {
                        val style = if (id == 11777) akkhaPhantomStyle(count)
                            else if (npc.world.random(1) == 0) CombatClass.RANGED else CombatClass.MAGIC
                        animate(if (id == 11777) { if (style == CombatClass.MAGIC) 9774 else 9772 } else 9624, child)
                        players().forEach { p ->
                            // N609 14-11 census: the P3 Zebak phantom fires 2181 ZEBAK_MAGE_PROJANIM_SPLIT (magic) / 2187 ZEBAK_RANGED_FRAGMENT01
                            // (ranged) - toa-mistake-tracker WardensP3Detector ZEBAK_ATTACKS + raid-recorder PJ_P3_ZEBAK_GHOST_*; the rocks
                            // 2176/2178 are the Zebak BOSS's own autos (ZebakCombat), not the phantom's.
                            ToaBossFx.projectile(child, p, if (id == 11777) { if (style == CombatClass.MAGIC) 2253 else 2255 } else if (style == CombatClass.MAGIC) 2181 else 2187, style == CombatClass.MAGIC, 3)
                            attack(p, ToaScale.damage(if (id == 11774) 16 else 18, context), style, 3,
                                if (id == 11777) 1 else 0, if (id == 11777) 10 else 1,
                                prayerAtLaunch = id == 11777, actor = child)
                        }
                    }
                    else -> {
                        val targets = players().map { Tile(it.tile) }; animate(if (id == 11776) 9575 else 9744, child)
                        // N609 13-11: the Kephri phantom drops the same bomb as Kephri (ToA Extended WardenP3 PROJECTILE_ID_FIREBALL 2266,
                        // Mistake Tracker WardensP3Detector KEPHRI_BOMB_GRAPHICS_IDS 2156-2159): falling 2266 + 4-tick shadow 1447, burst on
                        // the hit (was 2147 = the kamikaze scarab projectile drawn as a floor graphic). Ba-Ba: falling boulder 2250.
                        // 14-11: + pre-fireball 1481 (WardenP3 PROJECTILE_ID_PRE_FIREBALL) via ToaBossFx.kephriBomb.
                        if (id == 11776) { ToaBossFx.kephriBomb(child, Tile(child.getCentreTile()), targets, 4); targets.forEach { t -> gfx(1447, t) } }
                        else targets.forEach { gfx(2250, it) }
                        if (id == 11776) later(4) { targets.forEach { gfx(KephriCombat.BOMB_EXPLOSIONS[npc.world.random(KephriCombat.BOMB_EXPLOSIONS.lastIndex)], it) } }
                        // ONZEKER T01/T20: four-tick impact from the original boss's measured projectile clip.
                        later(4) { players().filter { p -> targets.any { sameTile(it, p.tile) } }.forEach {
                            attack(it, ToaScale.damage(24, context), if (id == 11776) CombatClass.MAGIC else null, accuracy = false,
                                protectedNumerator = if (id == 11776) 1 else 0, protectedDenominator = if (id == 11776) 3 else 1, actor = child)
                        } }
                    }
                }
            }
        }
        private fun defaultEnrage() {
            // ONZEKER T02/T20: floor rows every8ticks; lightning every2ticks from measured9722tile duration1.67. No Insanity variant.
            if ((tick - enrageStart) % enrageRowInterval(inv("Insanity")) == 0 && removedRows < 15) {
                val z = centre.z + 7 - removedRows
                for (x in centre.x - ARENA_HALF_WIDTH..centre.x + ARENA_HALF_WIDTH) {
                    val t = Tile(x, z, origin.height)
                    floor.remove(t)?.invoke(); floor[t] = placeObject(45649, t); setFloorWalkable(t, false)
                }
                removedRows++
            }
            players().filter { it.tile.z > centre.z + 7 - removedRows }.forEach { p ->
                val end = Tile(p.tile.x, centre.z + 7 - removedRows, p.tile.height)
                p.teleportTo(end); attack(p, ToaScale.damage(26, context, path = false), null, accuracy = false)
            }
            if (tick % 2 != 0) return
            val tiles = players().map { Tile(it.tile) }.toMutableSet()
            repeat(3) { tiles += centre.transform(npc.world.random(ARENA_HALF_WIDTH * 2) - ARENA_HALF_WIDTH,
                npc.world.random((15 - removedRows).coerceAtLeast(0)) - 8) }
            // Strategies1571: recently struck tiles have a grace period before another shadow can target them.
            // ONZEKER T20: two ticks is the measured9722 lightning-tile clip rounded up; exact server grace is untraced.
            tiles.removeAll { tile -> tick - (lightningStruck[tile] ?: -100) < 2 }
            lightningStruck.entries.removeAll { tick - it.value >= 2 }
            tiles.forEach { gfx(2198, it) }
            later(2) { tiles.forEach { lightningStruck[it] = tick; gfx(2197, it) }; players().filter { p -> tiles.any { sameTile(it, p.tile) } }.forEach { attack(it, ToaScale.damage(26, context, path = false), null, accuracy = false) } }
        }

        override fun configure() { super.configure(); applyStats(OBELISK_STATS); npc.scriptedDeath = true }
        override fun incoming(hit: Hit) {
            if (hit.source is Player && !eligible(hit.source as Player)) { hit.hitmarks.forEach { it.damage = 0 }; return }
            when (phase) {
                Phase.OBELISK -> if (hit.hitmarks.sumOf { it.damage } >= npc.getCurrentLifepoints()) {
                    hit.addAction { startPhaseTwo() }
                }
                Phase.P2 -> {
                    lastShieldHit = tick
                    val allowed = allowedStyle(phaseTwoWarden, returnedCores)
                    hit.hitmarks.forEach { mark ->
                        val style = incomingStyle(hit, mark.type)
                        if (style != allowed) mark.damage = 0
                        // Accuracy is resolved before the roll by PlayerAttackRules; never turn BLOCK into uncredited damage.
                        // ONZEKER T20: exact accuracy-bonus-to-damage conversion remains unpublished.
                    }
                    if (hit.hitmarks.sumOf { it.damage } >= npc.getCurrentLifepoints()) hit.addAction { exposeCore() }
                }
                Phase.CORE, Phase.SIPHONS -> hit.hitmarks.forEach { it.damage = 0 }
                Phase.P3 -> {
                    val threshold = maxOf(1, npc.getMaximumLifepoints() / 20)
                    var remaining = npc.getCurrentLifepoints()
                    hit.hitmarks.forEach { mark ->
                        // Strategies1563: enrage starts upon REACHING five percent, including an exact-boundary hit.
                        if (!enraged && remaining - mark.damage <= threshold) {
                            mark.damage = (remaining - threshold).coerceAtLeast(0)
                            enterEnrage(preserveIncoming = true)
                        }
                        remaining -= mark.damage
                    }
                    // A second hitsplat in the same attack may kill the newly healed enrage form.
                    // Do not leave scriptedDeath=true at0HP: that suppresses the real death/completion hook.
                    if (enraged && hit.hitmarks.sumOf { it.damage } >= npc.getCurrentLifepoints()) npc.scriptedDeath = false
                }
                Phase.ENRAGE -> if (hit.hitmarks.sumOf { it.damage } >= npc.getCurrentLifepoints()) npc.scriptedDeath = false
            }
        }
        override fun onTick() {
            phantomsTick()
            when (phase) {
                Phase.OBELISK -> p1Director(this)
                Phase.P2 -> {
                    // ONZEKER T20: Strategies says slowly restores when idle;1shield point/7ticks after four7tick intervals.
                    if (tick - lastShieldHit > 28 && tick % 7 == 0) heal(1)
                    if (tick >= nextAttack) {
                        p2Director(this)
                        nextAttack = tick + p2AttackInterval(phaseTwoWarden, inv("Acceleration"))
                    }
                }
                Phase.CORE -> Unit
                Phase.SIPHONS -> {
                    players().filter { it.getCombatTarget() in siphons }.forEach { it.timers.remove(gg.rsmod.game.model.timer.ATTACK_DELAY) }
                    // N609 13-11: while a set runs, red streams flow from every live siphon up into the Warden (Kaoz Entry guide
                    // 2407.9-2409.4 s; ToA Extended PROJECTILE_ID_ENERGY_SIPHON_CHARGE 2227 FX_WARDENS_CHARGING01). ONZEKER: interval
                    // (every 2 ticks), flight and end height are read off the video, the OSRS packet values are not known.
                    if (tick % 2 == 0) {
                        val warden = npc.getCentreTile()
                        siphons.filter { it.isSpawned() && it !in reversedSiphons }.forEach {
                            ToaBossFx.tileProjectile(npc, it.tile, warden, 2227, 3, startHeight = 0, endHeight = 160)
                        }
                    }
                }
                Phase.P3 -> {
                    if (siphonStage < 4 && npc.getCurrentLifepoints().toLong() * 100 <= npc.getMaximumLifepoints().toLong() * (80 - 20 * siphonStage)) {
                        siphonStage++; phase = Phase.SIPHONS; newPhase(); ToaHeadIcons.show(npc, 9); animate(9682)
                        fun chargingPose() {
                            if (phase != Phase.SIPHONS) return
                            animate(9683); later(4) { chargingPose() } // cache charging idle=120cycles=4ticks.
                        }
                        later(7) { chargingPose() } // cache9682 charge transition=210cycles=7ticks.
                        if (siphonStage in 2..3) phantomDirector(this, phantoms(phaseThreeWarden)[siphonStage - 2])
                        siphonDirector(this)
                        return
                    }
                    if (tick >= nextAttack) {
                        val slam = Slam.values()[slamIndex % 3]
                        animate(slamSeq(slam, phaseThreeWarden))
                        slamDirector(this, slam)
                        slamIndex = (slamIndex + 1) % 3
                        nextAttack = tick + slamInterval(context.invocations)
                    }
                }
                Phase.ENRAGE -> enrageDirector(this)
            }
        }
        fun absorbOrb(p: Player, west: Boolean) {
            if (phase != Phase.OBELISK || !eligible(p)) return
            if (west) westBlocked++ else eastBlocked++
            // Absorption is exactly3 unscaled damage (Strategies1429), not a raid-level attack.
            attack(p, 3, null, accuracy = false, minHit = 3)
        }
        fun chargedShot(victims: List<Player>, warden: Warden, delay: Int, groupDamage: (Player) -> Int) {
            val solo = context.partySize == 1
            val impact = tick + delay
            val maxima = victims.associateWith { p -> if (solo) { if (warden == Warden.ELIDINIS) 45 else 30 } else groupDamage(p) }
            // Strategies1446: an orb with ~3seconds left still hits after the obelisk falls. Keep only this P1
            // callback across the transition, not UFOs/other hazards. T20: the approximate3seconds becomes5ticks.
            later(delay, acrossPhase = true) {
                if (phase == Phase.OBELISK || phase == Phase.P2 && impact.toLong() - phaseTwoStarted <= 5) {
                    maxima.forEach { (p, max) -> attack(p, max, null, accuracy = false) }
                }
            }
        }
        private fun applyStats(spec: ToaNpcStats) {
            npc.combatDef = spec.definition(context, path = false).copy(completesEncounter = false,
                deathAnimation = listOf(ToaBossFx.seqFor(npc, spec.deathSeq)))
            applyBonuses()
            if (phase != Phase.OBELISK) ToaBossFx.weakness(npc, gg.rsmod.plugins.content.combat.formula.ElementalWeakness.Element.EARTH, 50)
            npc.combatDef.stats.forEachIndexed { i, level -> npc.stats.setMaxLevel(i, level); npc.stats.setCurrentLevel(i, level) }
            npc.setCurrentLifepoints(npc.getMaximumLifepoints())
        }
        /** Separate source identities keep ToaChest's per-NPC point multipliers correct. Never remove the adapter root. */
        private fun activate(osrs: Int, tile: Tile, spec: ToaNpcStats): Boolean {
            val previous = npc
            val actor = spawn(osrs, tile, spec, path = false) ?: return false
            npc = actor
            actor.attr[ToaEncounter.SESSION] = this
            actor.scriptedDeath = true
            actor.hitModifier = { hit ->
                if (hit.source is Player && !eligible(hit.source as Player)) hit.hitmarks.forEach { it.damage = 0 }
                else incoming(hit)
            }
            applyStats(spec)
            // Cache11753/54/56/57: melee+ranged(7) admits magic, melee+magic(8) admits ranged.
            // Strategies1542: P3 has no protection prayer; frame9 is used only while charging siphons.
            if (phase == Phase.P2) ToaHeadIcons.show(actor,
                if (allowedStyle(phaseTwoWarden, returnedCores) == CombatClass.MAGIC) 7 else 8)
            else ToaHeadIcons.clear(actor)
            if (phase == Phase.P2 && returnedCores >= 3) uncreditedP2 += actor
            if (previous !== rootNpc) remove(previous)
            else {
                rootNpc.setCurrentLifepoints(1)
                rootNpc.hitModifier = { hit -> hit.hitmarks.forEach { it.damage = 0 } }
            }
            return true
        }
        /**
         * TOA-1911/29: at 0 HP the obelisk "will discharge a blast of energy down the corridors, dealing damage to anyone standing
         * in the central trough" (Wiki ToA/Strategies). Taken over from OpenRune WardensObeliskBlast.detonate (donor
         * import-source/donors/github-2811/OpenRune_OpenRune-Server/.../wardens/WardensObeliskBlast.kt): the trough runs from
         * the obelisk towards the FALLEN Warden's side, OBELISK_EXPLODE_ENERGY 2196 per tile 6 client cycles apart, the scarab
         * explosions 2156/2158/2159 at its end, thunder synth 6191, and every party member on a trough tile takes the hit.
         */
        fun obeliskBlast(loser: Warden) {
            val lane = obeliskBlastLane(loser)
            lane.forEach { (tile, delay) -> ToaBossFx.spot(2196)?.let { npc.world.spawn(gg.rsmod.game.model.TileGraphic(fromSource(tile), it, 0, delay)) } }
            OBELISK_BLAST_SCARABS.forEach { s ->
                ToaBossFx.spot(s.spot)?.let { npc.world.spawn(gg.rsmod.game.model.TileGraphic(fromSource(mirrorBlast(Tile(s.x, s.z, 1), loser)), it, s.height, s.delay)) }
            }
            val blastCentre = fromSource(mirrorBlast(Tile(OBELISK_BLAST_EDGE_X + OBELISK_BLAST_LENGTH / 2, OBELISK_CENTRE.z, 1), loser))
            gg.rsmod.plugins.content.activity.toa.ToaIds.synth(OBELISK_BLAST_SOUND)?.let { id ->
                players().filter { it.tile.isWithinRadius(blastCentre, 15) }.forEach { it.playSound(id) }
            }
            val hit = lane.map { fromSource(it.first) }.map { it.x to it.z }.toSet()
            val damage = ToaScale.damage(OBELISK_BLAST_DAMAGE, context, path = false)
            players().filter { (it.tile.x to it.tile.z) in hit }.forEach { attack(it, damage, null, accuracy = false, minHit = damage) }
        }

        fun startPhaseTwo() {
            if (phase != Phase.OBELISK) return
            phaseTwoStarted = tick
            newPhase(); phase = Phase.P2
            // Tie selection is unpublished. A room adapter must supply a choice if both sides were disrupted equally.
            // ONZEKER T19: ties use the existing Tumeken default; all unequal choices follow detailed Strategies.
            if (westBlocked != eastBlocked) phaseTwoWarden = phaseTwo(westBlocked > eastBlocked)
            phaseThreeWarden = opposite(phaseTwoWarden)
            // Red Rookie TombsOfAmascutStats 2dc8a8eb:117-120 reads these exact OSRS phase messages.
            message("As ${if (phaseThreeWarden == Warden.ELIDINIS) "Elidinis'" else "Tumeken's"} Warden falls, " +
                "${if (phaseTwoWarden == Warden.ELIDINIS) "Elidinis'" else "Tumeken's"} Warden powers up!")
            // N609 14-11 (eigenaar 'in fase 1/2 is de baas onzichtbaar'; Kaoz entry 2068-2096 s): the Warden that loses P1 is NOT removed -
            // it collapses on its plinth (DEATH01 9662) and lies there as the damaged non-combat Warden (cache2686 11759/11760
            // TOA_WARDEN_*_PHASE3_INACTIVE, models 46335/46333, stand IDLE02 9654; RuneLite ToA points trackers list 11759/11760
            // as the 'non-combat wardens' of the P1->P2 transition) until it is restored for P3.
            clearCharge()
            val fallen = charging.remove(phaseThreeWarden)
            charging.values.toList().forEach { remove(it) }; charging.clear()
            children.toList().forEach { if (it !== fallen) remove(it) }
            fallenWarden = fallen?.also { f ->
                ToaBossNpcs.local(if (phaseThreeWarden == Warden.ELIDINIS) 11759 else 11760)?.let { f.setTransmogId(it) }
                animate(9662, f)
            }
            ToaBossNpcs.local(11752)?.let { rootNpc.setTransmogId(it) }
            obeliskBlast(phaseThreeWarden)
            activate(if (phaseTwoWarden == Warden.ELIDINIS) ToaBossNpcs.ELIDINIS_P2 else ToaBossNpcs.TUMEKEN_P2,
                phaseTwoTile(phaseTwoWarden), if (phaseTwoWarden == Warden.ELIDINIS) ELIDINIS_P2_STATS else TUMEKEN_P2_STATS)
            animate(9663); lastShieldHit = tick; nextAttack = tick + 13; phaseChanged?.invoke(phase) // measured wake9663=13ticks.
        }
        /**
         * [wanted] when walkable, else the first walkable tile stepping from [wanted] towards the Warden's centre (the Warden stands
         * on the arena floor, so this never picks a tile behind the arena wall); [wanted] if none is found (test fixtures).
         */
        /** [count] distinct free arena tiles within 3 of [around] (not [around] itself), picked with the world's random. */
        fun soloSiphonTiles(around: Tile, count: Int): List<Tile> {
            val clip = npc.world.collision
            val pool = (-3..3).flatMap { dx -> (-3..3).map { dz -> Tile(around.x + dx, around.z + dz, around.height) } }
                .filter { t -> !(t.x == around.x && t.z == around.z) && kotlin.math.abs(t.x - centre.x) <= ARENA_HALF_WIDTH &&
                    t.z in (centre.z - 8) until (centre.z - 8 + ARENA_DEPTH) && !clip.isClipped(t) }.toMutableList()
            return List(count.coerceAtMost(pool.size)) { pool.removeAt(npc.world.random(pool.lastIndex)) }
        }
        fun freeFloor(wanted: Tile): Tile {
            val clip = npc.world.collision
            if (!clip.isClipped(wanted)) return wanted
            val centre = npc.getCentreTile()
            var t = wanted
            repeat(10) {
                val dx = Integer.signum(centre.x - t.x); val dz = Integer.signum(centre.z - t.z)
                if (dx == 0 && dz == 0) return wanted
                t = t.transform(dx, dz)
                if (!clip.isClipped(t)) return t
            }
            return wanted
        }
        fun exposeCore() {
            if (phase != Phase.P2) return
            newPhase(); phase = Phase.CORE
            // N609 14-11: OSRS swaps the Warden for its EXPOSED form while the core is out (cache2686 11755/11758
            // TOA_WARDEN_*_PHASE2_EXPOSED, stand+walk = KNEELING01 9671, no ops) - it stays kneeling until STANDUP01 9672 in
            // returnCore(). Before, only KNEEL01 played once and the Warden stood up again at once (idle 9653).
            ToaBossNpcs.local(if (phaseTwoWarden == Warden.ELIDINIS) 11755 else 11758)?.let { npc.setTransmogId(it) }
            animate(9670); npc.setCurrentLifepoints(1)
            ToaHeadIcons.clear(npc)
            // N606 13-11 (round 6 toagfx: Tumeken's core 'volledig in muur' at the south wall): OSRS lands the core on open floor
            // a few tiles in front of the Warden, next to the player (Kaoz Entry guide 36:24-36:42). Keep the T02 offset, but a
            // blocked landing tile takes the nearest free floor tile instead.
            val tile = freeFloor(coreTile ?: npc.tile.transform(1, -3))
            val duration = coreExposure(coreHealth, coreMaximum)
            // N606 / Wiki ('Tumeken's Warden core ejection and destruction'): the core is EJECTED - it flies out of the Warden as
            // cache PROJECTILE_WARDEN_TUMEKEN_CORE 2239 / ELIDINIS_CORE 2240 and only then lies on the floor.
            // ONZEKER T20: flight time unpublished (projectile has no seq) -> CORE_FLIGHT ticks, added to the exposure so its length is unchanged.
            ToaBossFx.tileProjectile(npc, npc.getCentreTile(), tile, if (phaseTwoWarden == Warden.TUMEKEN) 2239 else 2240, CORE_FLIGHT)
            later(CORE_FLIGHT) { if (phase == Phase.CORE) spawnCore(tile) }
            later(CORE_FLIGHT + duration) { returnCore() }
            phaseChanged?.invoke(phase)
        }
        private fun spawnCore(tile: Tile) {
            core = spawn(if (phaseTwoWarden == Warden.TUMEKEN) ToaBossNpcs.CORE else 11771, tile, P3_STATS.copy(hp = coreMaximum, deathSeq = -1), path = false, group = false)?.also { child ->
                child.combatDef = child.combatDef.copy(lifepoints = coreMaximum); child.setCurrentLifepoints(coreHealth)
                child.scriptedDeath = true
                child.hitModifier = { hit ->
                    hit.hitmarks.forEach { mark ->
                        val p = hit.source as? Player
                        if (p != null && !eligible(p)) mark.damage = 0
                        // Melee max-hit was already rolled by PlayerAttackRules; keep the ordinary hit and its credit.
                        coreHealth = (coreHealth - coreDamage(mark.damage)).coerceAtLeast(0)
                    }
                    hit.addAction {
                        if (coreHealth == 0) startPhaseThree()
                        else if (child.isSpawned()) child.setCurrentLifepoints(coreHealth)
                    }
                }
            }
        }
        fun returnCore() {
            if (phase != Phase.CORE) return
            // N606: the surviving core flies back into the Warden (same core projectile, reversed).
            core?.takeIf { it.isSpawned() }?.let { c -> ToaBossFx.tileProjectile(c, c.tile, npc.getCentreTile(),
                if (phaseTwoWarden == Warden.TUMEKEN) 2239 else 2240, CORE_FLIGHT) }
            core?.let { remove(it) }; core = null
            returnedCores++; newPhase(); phase = Phase.P2
            activate(if (phaseTwoWarden == Warden.ELIDINIS) ToaBossNpcs.ELIDINIS_P2 else ToaBossNpcs.TUMEKEN_P2,
                Tile(npc.tile), if (phaseTwoWarden == Warden.ELIDINIS) ELIDINIS_P2_STATS else TUMEKEN_P2_STATS)
            animate(9672); nextAttack = tick + 4; phaseChanged?.invoke(phase) // ONZEKER T20:4ticks from normal ranged clip.
        }
        fun startPhaseThree() {
            if (phase != Phase.CORE) return
            core?.let { remove(it) }; core = null; newPhase(); phase = Phase.P3
            fallenWarden?.let { remove(it) }; fallenWarden = null // N609: the collapsed P1 Warden is the one restored for P3.
            message("${if (phaseTwoWarden == Warden.ELIDINIS) "Elidinis'" else "Tumeken's"} Warden uses the last of its power to restore " +
                "${if (phaseThreeWarden == Warden.ELIDINIS) "Elidinis'" else "Tumeken's"} Warden!")
            // Root stays in the lower room until the final P3 actor dies.
            activate(if (phaseThreeWarden == Warden.ELIDINIS) ToaBossNpcs.ELIDINIS_P3 else ToaBossNpcs.TUMEKEN_P3,
                if (raidRoom) fromSource(P3_ORIGIN) else origin, P3_STATS)
            animate(9673); slamIndex = 0; nextAttack = tick + slamInterval(context.invocations)
            if (raidRoom) transferToPhaseThree()
            else {
                centre = origin.transform(2, 13)
                if (standaloneRoom) players().forEachIndexed { index, p ->
                    p.stopMovement(); p.teleportTo(centre.transform(index % 4 - 1, index / 4 - 2))
                }
            }
            // Let the raid transfer the party/NPC to the void and set origin/centre BEFORE building its floor and phantoms.
            phaseChanged?.invoke(phase)
            if (!active()) return
            npc.faceTile(centre)
            // The room's instance already contains square15696; no allocation or raid-skeleton mutation is needed.
            for (x in -ARENA_HALF_WIDTH..ARENA_HALF_WIDTH) for (z in -8..7) {
                val tile = centre.transform(x, z)
                hideBaseFloor(tile)
                floor[tile] = placeObject(45643, tile); setFloorWalkable(tile, true)
            }
            // Phantom Wiki centre3937,5142,size8(cache): south-west3933,5138, behind the north-facing Warden.
            amascut = spawn(11767, if (raidRoom) fromSource(Tile(3933, 5138, 1)) else origin.transform(-1, -7), P3_STATS.copy(hp = 1), path = false, group = false)?.also { a ->
                a.facePawn(npc)
                a.hitModifier = { h -> h.hitmarks.forEach { it.damage = 0 } }
            }
        }
        /** An adapter supplies each proved safe-tile set and the travelling impact tick (T20). */
        fun slam(safe: Set<Tile>, delay: Int, baseMax: Int = 26) {
            later(delay) { players().filter { p -> safe.none { sameTile(it, p.tile) } }.forEach {
                attack(it, ToaScale.damage(baseMax, context, path = false), null, accuracy = false)
            } }
        }
        fun spawnSiphons(tiles: List<Tile>, timeout: Int, reflectedDamage: Int, failed: (Session, Int) -> Unit) {
            require(phase == Phase.SIPHONS && timeout > 0 && tiles.isNotEmpty())
            val hp = siphonHp(players().size.coerceIn(1, 8))
            tiles.forEach { tile -> spawn(11772, tile, P3_STATS.copy(hp = hp), path = false, group = false)?.let { siphon ->
                siphon.combatDef = siphon.combatDef.copy(lifepoints = hp); siphon.setCurrentLifepoints(hp)
                siphon.scriptedDeath = true
                siphons += siphon
                siphon.hitModifier = { hit ->
                    val p = hit.source as? Player
                    hit.hitmarks.forEach { mark ->
                        val style = incomingStyle(hit, mark.type)
                        mark.damage = if (siphon !in reversedSiphons && p != null && eligible(p) && style == CombatClass.MELEE) 1 else 0
                    }
                    hit.addAction {
                        p?.timers?.remove(gg.rsmod.game.model.timer.ATTACK_DELAY)
                        if (siphon.getCurrentLifepoints() <= 0) {
                            reversedSiphons += siphon; siphon.setCurrentLifepoints(1); siphon.facePawn(npc)
                            ToaBossNpcs.local(11773)?.let { siphon.setTransmogId(it) }
                        }
                    }
                }
            } }
            later(timeout) {
                val left = siphons.count { it.isSpawned() && it !in reversedSiphons }
                siphons.toList().forEach { remove(it) }; siphons.clear(); reversedSiphons.clear()
                newPhase(); phase = Phase.P3
                ToaHeadIcons.clear(npc)
                if (left == 0) {
                    npc.setCurrentLifepoints((npc.getCurrentLifepoints() - reflectedDamage).coerceAtLeast(1))
                } else failed(this, left)
                // Energy Siphon Wiki: base cycle resets even after a failed set; Insanity (Strategies 1640): the slams resume where the
                // Warden left off instead of resetting to the right.
                if (!inv("Insanity")) slamIndex = 0
                if (!enraged && npc.getCurrentLifepoints().toLong() * 20 <= npc.getMaximumLifepoints()) enterEnrage()
                else phaseChanged?.invoke(phase)
                nextAttack = tick + slamInterval(context.invocations)
            }
        }
        fun obeliskSpecial(kind: ObeliskSpecial, execute: () -> Unit) {
            if (usedObeliskSpecials.size == 3) usedObeliskSpecials.clear()
            require(kind !in usedObeliskSpecials) { "Obelisk specials cannot repeat before the full set" }
            usedObeliskSpecials += kind; execute()
        }
        fun enterEnrage(preserveIncoming: Boolean = false) {
            if (enraged) return
            enraged = true; phase = Phase.ENRAGE; newPhase(); animate(9684); enrageStart = tick
            ToaHeadIcons.clear(npc)
            amascut?.let { a ->
                ToaBossNpcs.local(11768)?.let { a.setTransmogId(it) }
                animate(9718, a) // NPC_AMASCUT_GIANT01_ENRAGE01, measured9ticks.
                fun suction() {
                    if (phase != Phase.ENRAGE || !a.isSpawned()) return
                    //11768 and11767 share a local model id, so transmog alone cannot select9717 instead of the9716 idle.
                    animate(9717, a); later(8) { suction() } // cache9717=240cycles=8ticks.
                }
                later(9) { suction() }
            }
            fun enragedIdle() {
                if (phase != Phase.ENRAGE) return
                animate(9685); later(4) { enragedIdle() } // shared-model11763/64 idle,120cycles=4ticks.
            }
            later(2) { enragedIdle() } //9684 transition=60cycles=2ticks.
            val restored = npc.getMaximumLifepoints() / 5
            if (preserveIncoming) npc.setCurrentLifepoints(npc.getCurrentLifepoints() + restored) else heal(restored)
            npc.stats.setMaxLevel(2, ToaScale.stat(180, context)); npc.stats.setCurrentLevel(2, ToaScale.stat(180, context))
            phaseChanged?.invoke(phase)
        }
        override fun close() {
            if (closed) return
            val dying = npc.takeIf { it !== rootNpc && it.isDead() && phase in listOf(Phase.P3, Phase.ENRAGE) }
            if (dying != null) raidContext?.finalWardenDied()
            val vortex = amascut?.takeIf { dying != null && it.isSpawned() }
            // Wiki: P2 awards no points after its third down. Every down has its own scoped actor/damageMap.
            uncreditedP2.forEach { it.damageMap.reset() }; uncreditedP2.clear()
            if (dying != null) children.remove(dying) // Engine owns the complete33.3tick death animation and despawn.
            if (vortex != null) children.remove(vortex)
            siphons.clear(); reversedSiphons.clear(); floor.clear(); lightningStruck.clear(); charging.clear()
            phantomNpcs.clear(); phantomNext.clear(); phantomAttacks.clear()
            super.close(); npc.scriptedDeath = false
            hiddenFloorScenery.forEach { rootNpc.world.spawn(gg.rsmod.game.model.entity.DynamicObject(it)) }
            hiddenFloorScenery.clear()
            if (dying != null) rootNpc.world.queue {
                var elapsed = 0
                while (dying.isSpawned() && rootNpc.isSpawned()) {
                    if (vortex?.isSpawned() == true && elapsed++ % 8 == 0) animate(9717, vortex)
                    wait(1)
                }
                vortex?.takeIf { it.isSpawned() }?.let { rootNpc.world.remove(it) }
                // Wiki Wardens: 'A white teleportation crystal will appear from where the Warden once stood, leading players to
                // Osmumten's chamber' (loc 45579 Use; the static copy sits in the P1 room only). On the Warden's north row, next to the
                // party's floor (the 5x5 footprint itself is void), so the party can reach it.
                gg.rsmod.plugins.content.activity.toa.ToaIds.loc(45579)?.let { id ->
                    val size = dying.getSize()
                    rootNpc.world.spawn(gg.rsmod.game.model.entity.DynamicObject(id, 10, 0,
                        gg.rsmod.game.model.Tile(dying.tile.x + size / 2, dying.tile.z + size - 1, dying.tile.height)))
                }
                completeAfterDespawn(dying)
                if (standaloneRoom && rootNpc.isSpawned()) rootNpc.world.remove(rootNpc)
            }
        }
        override fun finishStandalone(root: Npc) {
            if (root === rootNpc && npc !== root && npc.isDead() && npc.isSpawned() && phase in listOf(Phase.P3, Phase.ENRAGE)) return
            super.finishStandalone(root)
        }
        internal fun completeAfterDespawn(finalActor: Npc) {
            if (closed && phase in listOf(Phase.P3, Phase.ENRAGE) && finalActor === npc && finalActor.isDead() && !finalActor.isSpawned() && rootNpc.isSpawned()) {
                rootNpc.attr[ToaBossRooms.ENCOUNTER_DONE] = true
            }
        }
    }
}
