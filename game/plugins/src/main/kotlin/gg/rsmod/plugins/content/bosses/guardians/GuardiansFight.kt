package gg.rsmod.plugins.content.bosses.guardians

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.SLAYER_AMOUNT
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.message.impl.LocAnimMessage
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.NpcSkills
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossArena
import gg.rsmod.plugins.content.bosses.BossFight
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRecords
import gg.rsmod.plugins.content.bosses.changeIncomingDamage
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
import gg.rsmod.plugins.content.skills.slayer.Krystilia
import gg.rsmod.plugins.content.skills.slayer.SlayerEquipment
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment

/**
 * The Grotesque Guardians, Dusk and Dawn, on one player's own copy of the Slayer Tower roof. They stand as statues until the Cloister
 * Bell is rung and stand there again after a kill. Donor: TSPS-241 `bosses/grotesqueguardians` (recorded in OSRS); numbers: OSRS Wiki.
 * Damage on the player is x10, as everywhere; the guardians' own hitpoints are counted in OSRS units (450 each).
 */
class GuardiansFight(player: Player, map: InstancedMap) : BossFight(player, ARENA, map) {
    enum class Stage { IDLE, WAKING, FIGHT, DYING }

    var stage = Stage.IDLE
        private set
    var phase = 0
        private set
    var dusk: Npc? = null
        private set
    var dawn: Npc? = null
        private set

    private val statues = mutableListOf<DynamicObject>()
    private var idle = 0
    private var startedAt = 0
    private var dawnHp = HITPOINTS
    /** Nobody can be hurt before this tick: a guardian is changing shape. */
    private var changingUntil = 0
    private var nextDawn = 0
    private var nextDusk = 0
    private var dawnAttacks = 0
    private var duskAttacks = 0
    private var nextRocks = 0
    private var nextTrample = 0
    private var lightningUntil = 0
    private var spheresDone = false
    private val spheres = mutableListOf<Tile>()
    private var enraged = false
    private var firstPrison = true
    private var duskStyle: CombatClass? = null

    init {
        place(LOC_BELL, tile(BELL_X, BELL_Z), rotation = 3)
        stand()
    }

    fun arrive() = player.message("You enter the passageway, and it takes you to the roof of the tower.")

    private fun stand() {
        statues.forEach(::remove)
        statues.clear()
        place(LOC_DUSK, tile(1685, 4573, 1), rotation = 3)?.let { statues += it }
        place(LOC_DAWN, tile(1705, 4573, 1), rotation = 1)?.let { statues += it }
        stage = Stage.IDLE
        phase = 0
        idle = 0
    }

    // ------------------------------------------------------------------ the bell

    fun ring(bell: gg.rsmod.game.model.entity.GameObject) {
        if (stage != Stage.IDLE) {
            player.message("Concentrate on your fight!")
            return
        }
        stage = Stage.WAKING
        player.animate(ANIM_RING)
        BossIds.seq(SEQ_BELL)?.let { player.write(LocAnimMessage(bell, it)) }
        sound(SYNTH_BELL, 20)
        player.message("You ring the bell, the sound echoes out across the roof...")
        later(4) { wake() }
    }

    private fun wake() {
        statues.forEach(::remove)
        statues.clear()
        val first = spawn(NPC_DUSK, tile(1689, 4573))
        val second = spawn(NPC_DAWN, tile(1701, 4573))
        if (first == null || second == null) {
            listOfNotNull(first, second).forEach(::remove)
            stand()
            return
        }
        dusk = first
        dawn = second
        listOf(first, second).forEach { npc ->
            npc.changeIncomingDamage { _, damage -> landing(npc, damage) }
            npc.facePawn(player)
        }
        animate(first, 7778)
        animate(second, 7766)
        dawnHp = HITPOINTS
        dawnAttacks = 0
        duskAttacks = 0
        spheresDone = false
        spheres.clear()
        enraged = false
        firstPrison = true
        duskStyle = null
        phase = 1
        stage = Stage.FIGHT
        startedAt = tick
        changingUntil = tick + WAKE_TICKS
        nextDawn = tick + WAKE_TICKS + 2
    }

    // ------------------------------------------------------------------ who can be hurt

    private fun changing() = tick < changingUntil
    private fun dawnOpen() = stage == Stage.FIGHT && !changing() && (phase == 1 || (phase == 3 && tick >= lightningUntil))
    private fun duskOpen() = stage == Stage.FIGHT && !changing() && (phase == 2 || (phase == 4 && enraged && !firstPrison))

    override fun mayAttack(npc: Npc): Boolean = stage == Stage.FIGHT && (npc === dusk || npc === dawn)

    override fun damageTaken(npc: Npc, attacker: Pawn, type: HitType, damage: Int): Int {
        val who = attacker as? Player
        if (npc === dusk) {
            if (!duskOpen()) {
                who?.message("Dusk is defending himself with his wing! He absorbs the attack.")
                return 0
            }
            if (type != HitType.MELEE) {
                who?.message("Dusk's stone armour absorbs all magic and ranged based attacks.")
                return 0
            }
        } else if (npc === dawn) {
            if (!dawnOpen()) return 0
            if (type == HitType.MELEE && who != null && !SlayerEquipment.wornName(who, EquipmentType.WEAPON).contains("halberd")) {
                who.message("I can't reach that!")
                return 0
            }
        }
        return damage
    }

    /** Just before a hit lands: each guardian keeps half its health until the other one has had its turn. */
    private fun landing(npc: Npc, damage: Int): Int = when {
        npc === dusk && !duskOpen() -> 0
        npc === dawn && !dawnOpen() -> 0
        (npc === dawn && phase == 1) || (npc === dusk && phase == 2) -> minOf(damage, maxOf(0, npc.getCurrentLifepoints() - HALF))
        else -> damage
    }

    // ------------------------------------------------------------------ every tick

    override fun onTick() {
        when (stage) {
            Stage.IDLE -> idle()
            Stage.FIGHT -> fight()
            else -> {}
        }
    }

    private fun idle() {
        when (++idle) {
            400 -> player.message("<col=ff0000>The instance will close automatically in 1 minute.")
            450 -> player.message("<col=ff0000>The instance will close automatically in 30 seconds.")
            500 -> {
                player.message("<col=ff0000>The instance has closed.")
                BossFights.leave(player)
            }
        }
    }

    private fun fight() {
        if (player.isDead()) return
        val first = dusk?.takeIf { alive(it) }
        val second = dawn?.takeIf { alive(it) }
        tickSpheres()
        if (changing()) return
        when (phase) {
            1 -> {
                if (second == null) return
                if (second.getCurrentLifepoints() <= HALF) dawnLeaves(second, first) else dawnAttack(second)
            }
            2 -> {
                if (first == null) return
                if (first.getCurrentLifepoints() <= HALF) { dawnReturns(first); return }
                if (tick >= nextRocks) rocks(first)
                trample(first)
                duskAttack(first)
            }
            3 -> {
                if (second == null) return
                if (tick < lightningUntil) {
                    if ((lightningUntil - tick) % 2 == 1) lightning()
                    return
                }
                if (!spheresDone) { spheresDone = true; spheres(second) }
                dawnAttack(second)
            }
            4 -> {
                if (first == null || !enraged) return
                trample(first)
                enragedAttack(first)
            }
        }
    }

    // ------------------------------------------------------------------ Dawn (phases 1 and 3)

    private fun dawnAttack(npc: Npc) {
        npc.facePawn(player)
        val away = distance(npc)
        if (away > REACH) { chase(npc); return }
        if (tick < nextDawn) return
        nextDawn = tick + ATTACK_TICKS
        dawnAttacks++
        when {
            dawnAttacks % 5 == 0 -> stoneBall(npc)
            meleeReach(npc) && away > 0 -> {
                animate(npc, 7769)
                attack(npc, CombatClass.MELEE, 15, delay = 1)
            }
            else -> {
                val delay = 1 + (3 + away) / 6
                animate(npc, 7770)
                shoot(npc, player, Flight(1444, start = 30, end = delay * 30, from = 70, to = 31))
                repeat(2) { attack(npc, CombatClass.RANGED, 9, delay) }
            }
        }
    }

    private fun stoneBall(npc: Npc) {
        val at = Tile(player.tile)
        animate(npc, 7771)
        shoot(npc, at, Flight(1445, start = 30, end = 90, from = 70, to = 0))
        later(3) {
            if (stage != Stage.FIGHT || player.isDead() || !player.tile.isWithinRadius(at, 1)) return@later
            player.hit(damage = world.random(0..15), source = npc)
            player.freeze(10, npc) { player.message("You have been trapped in stone!") }
        }
    }

    /** Phase 2: Dawn flies off with half her health and Dusk comes out from behind his wing. */
    private fun dawnLeaves(npc: Npc, other: Npc?) {
        phase = 2
        changingUntil = tick + 5
        npc.setTransmogId(BossIds.npc(7853) ?: -1)
        later(3) { if (alive(npc)) animate(npc, 7773) }
        later(5) {
            dawnHp = maxOf(1, npc.getCurrentLifepoints())
            remove(npc)
            dawn = null
        }
        other?.setTransmogId(BossIds.npc(7882) ?: -1)
        duskAttacks = 0
        nextDusk = tick + 5 + 2
        nextRocks = tick + 16
        nextTrample = tick + 5
    }

    /** Phase 3: Dusk hides behind his wing again and Dawn lands with a storm. */
    private fun dawnReturns(first: Npc) {
        phase = 3
        changingUntil = tick + 3
        first.setTransmogId(BossIds.npc(7883) ?: -1)
        animate(first, 7785)
        val npc = spawn(NPC_DAWN, tile(1699, 4573))
        dawn = npc
        if (npc == null) {
            // Without her the fight cannot go on: Dusk finishes it alone.
            startEnrage(first)
            return
        }
        npc.setTransmogId(BossIds.npc(7884) ?: -1)
        npc.setCurrentLifepoints(dawnHp)
        npc.changeIncomingDamage { _, damage -> landing(npc, damage) }
        npc.facePawn(player)
        animate(npc, 7774)
        lightningUntil = tick + 3 + LIGHTNING_TICKS
        spheresDone = false
        dawnAttacks = 0
        nextDawn = lightningUntil + 4
    }

    private fun lightning() {
        val spots = listOf(Tile(player.tile)) + List(5) { roofTileNear(player.tile, 6) }
        spots.forEach { at -> BossIds.spot(3040)?.let { world.spawn(TileGraphic(at, it, 0)) } }
        later(2) {
            if (stage != Stage.FIGHT || player.isDead()) return@later
            if (spots.any { player.tile.isWithinRadius(it, 1) }) player.hit(damage = world.random(5..10), source = dawn)
        }
    }

    private fun spheres(npc: Npc) {
        spheres.clear()
        repeat(3) { spheres += roofTileNear(npc.getCentreTile(), 6) }
        spheres.forEach { at -> BossIds.spot(1437)?.let { world.spawn(TileGraphic(at, it, 0)) } }
        later(SPHERE_TICKS) {
            val left = spheres.size
            spheres.clear()
            val healed = dawn
            if (left > 0 && phase == 3 && healed != null && alive(healed)) {
                healed.setCurrentLifepoints(minOf(healed.getMaximumLifepoints(), healed.getCurrentLifepoints() + left * 90))
            }
        }
    }

    private fun tickSpheres() {
        if (spheres.isEmpty()) return
        val on = spheres.firstOrNull { it.sameAs(player.tile) } ?: return
        spheres.remove(on)
        BossIds.spot(1438)?.let { world.spawn(TileGraphic(on, it, 0)) }
        player.message("You absorb the energy sphere.")
    }

    // ------------------------------------------------------------------ Dusk (phase 2)

    private fun duskAttack(npc: Npc) {
        npc.facePawn(player)
        if (!meleeReach(npc)) { chase(npc); return }
        if (tick < nextDusk || distance(npc) == 0) return
        nextDusk = tick + ATTACK_TICKS
        duskAttacks++
        if (duskAttacks % 6 == 0) {
            animate(npc, 7792)
            later(2) {
                if (stage == Stage.FIGHT && alive(npc) && !player.isDead() && distance(npc) <= 1) player.hit(damage = world.random(0..30), source = npc)
            }
        } else {
            animate(npc, 7786)
            attack(npc, CombatClass.MELEE, 15, delay = 1)
        }
    }

    private fun trample(npc: Npc) {
        if (distance(npc) != 0 || tick < nextTrample) return
        nextTrample = tick + 4
        player.hit(damage = world.random(30..40), source = npc)
        player.message("You get trampled under Dusk's massive body.")
    }

    private fun rocks(npc: Npc) {
        nextRocks = tick + world.random(15..30)
        val targets = List(3) { roofTileNear(player.tile, 3) } + List(world.random(6..7)) { roofTile() }
        targets.forEach { at ->
            val kind = world.random(0..3)
            val lands = 6 + kind
            BossIds.spot(SHADOWS[kind])?.let { world.spawn(TileGraphic(at, it, 0)) }
            shoot(npc, at, Flight(1435, start = world.random(90..106), end = 185 + kind * 30, from = 200, to = 2), from = Tile(at.x - 1, at.z - 1, at.height))
            later(lands) {
                if (stage != Stage.FIGHT || player.isDead() || !player.tile.isWithinRadius(at, 1)) return@later
                player.hit(damage = world.random(0..22), source = npc)
                if (player.tile.sameAs(at)) {
                    player.stun(10) {
                        BossIds.spot(245)?.let { player.graphic(it, 124) }
                        player.message("You have been knocked out!")
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ Dusk alone (phase 4)

    private fun startEnrage(npc: Npc) {
        phase = 4
        enraged = false
        firstPrison = true
        changingUntil = tick + 3
        spheres.clear()
        npc.setTransmogId(BossIds.npc(7887) ?: -1)
        animate(npc, 7795)
        later(3) {
            if (!alive(npc) || stage != Stage.FIGHT) return@later
            npc.setTransmogId(BossIds.npc(7888) ?: -1)
            npc.stats.setCurrentLevel(NpcSkills.ATTACK, 300)
            npc.stats.setCurrentLevel(NpcSkills.STRENGTH, 250)
            npc.stats.setCurrentLevel(NpcSkills.DEFENCE, 150)
            npc.stats.setCurrentLevel(NpcSkills.MAGIC, 250)
            npc.stats.setCurrentLevel(NpcSkills.RANGED, 250)
            enraged = true
            duskAttacks = 0
            duskStyle = null
            nextTrample = tick + 4
            nextDusk = tick + ATTACK_TICKS
            prison(npc)
        }
    }

    private fun enragedAttack(npc: Npc) {
        npc.facePawn(player)
        val away = distance(npc)
        if (away > REACH) { chase(npc); return }
        if (tick < nextDusk) return
        nextDusk = tick + ATTACK_TICKS
        duskAttacks++
        if (duskAttacks % 8 == 0) { prison(npc); return }
        val style = nextStyle()
        duskStyle = style
        val prays = player.isProtectedFrom(style)
        if (style == CombatClass.MELEE && meleeReach(npc) && away > 0) {
            animate(npc, 7800)
            attack(npc, CombatClass.MELEE, if (prays) 26 / 5 else 26, delay = 1, typeless = true)
            return
        }
        val praysRanged = player.isProtectedFrom(CombatClass.RANGED)
        val max = if (praysRanged) 8 else 16
        val delay = 1 + (3 + away) / 6
        animate(npc, 7801)
        shoot(npc, player, Flight(1436, start = 30, end = delay * 30, from = 70, to = 31))
        later(delay) {
            if (stage != Stage.FIGHT || player.isDead()) return@later
            player.hit(damage = max, source = npc)
            player.hit(damage = world.random(0..world.random(0..max)), source = npc)
        }
    }

    /** OSRS: he starts with what the player is probably not praying against, and tends to switch when his last style is prayed off. */
    private fun nextStyle(): CombatClass {
        fun other(style: CombatClass) = if (style == CombatClass.MELEE) CombatClass.RANGED else CombatClass.MELEE
        val last = duskStyle
        if (last == null) {
            val unprayed = if (player.isProtectedFrom(CombatClass.MELEE)) CombatClass.RANGED else CombatClass.MELEE
            return if (world.random(1..3) <= 2) unprayed else other(unprayed)
        }
        val switch = world.random(1..(if (player.isProtectedFrom(last)) 3 else 6)) == 1
        return if (switch) other(last) else last
    }

    /** A ring of flames two tiles around the player with one gap; whoever is still inside when it closes feeds Dusk. */
    private fun prison(npc: Npc) {
        val centre = Tile(player.tile)
        val ring = (-2..2).flatMap { x -> (-2..2).map { z -> x to z } }.filter { (x, z) -> maxOf(kotlin.math.abs(x), kotlin.math.abs(z)) == 2 }
            .map { (x, z) -> Tile(centre.x + x, centre.z + z, centre.height) }
        val open = ring.filter { !world.collision.isClipped(it) }
        val gap = (open.ifEmpty { ring })[world.random(0 until open.ifEmpty { ring }.size)]
        animate(npc, 7802)
        ring.filter { !it.sameAs(gap) }.forEach { at -> BossIds.spot(1434)?.let { world.spawn(TileGraphic(at, it, 0)) } }
        later(5) {
            firstPrison = false
            if (stage != Stage.FIGHT || player.isDead() || !alive(npc)) return@later
            if (!player.tile.isWithinRadius(centre, 2) || player.tile.sameAs(gap)) return@later
            val damage = world.random(0..65)
            player.hit(damage = damage, source = npc)
            npc.setCurrentLifepoints(minOf(npc.getMaximumLifepoints(), npc.getCurrentLifepoints() + damage))
        }
    }

    // ------------------------------------------------------------------ the end

    override fun onNpcDeath(npc: Npc) {
        if (stage != Stage.FIGHT) return
        if (npc === dawn) {
            release(npc)
            dawn = null
            dusk?.takeIf { alive(it) }?.let(::startEnrage)
            return
        }
        if (npc !== dusk) return
        stage = Stage.DYING
        spheres.clear()
        BossRecords.finish(player, ARENA.key, tick - startedAt)
    }

    /** After the loot: the statues are back on their plinths until the bell rings again. */
    fun rest() {
        dawn?.let(::remove)
        dusk?.let(::release)
        dusk = null
        dawn = null
        later(2) { stand() }
    }

    fun lootTile(npc: Npc): Tile = npc.getCentreTile().takeIf { !world.collision.isClipped(it) } ?: Tile(player.tile)

    fun bar(): Npc? = when {
        stage != Stage.FIGHT -> null
        phase == 1 || phase == 3 -> dawn
        else -> dusk
    }

    private fun roofTile(): Tile = tile(world.random(ROOF_X), world.random(ROOF_Z))

    private fun roofTileNear(centre: Tile, radius: Int): Tile {
        val x = (osrsX(centre) + world.random(-radius..radius)).coerceIn(ROOF_X.first, ROOF_X.last)
        val z = (osrsZ(centre) + world.random(-radius..radius)).coerceIn(ROOF_Z.first, ROOF_Z.last)
        return tile(x, z)
    }

    companion object {
        const val NPC_DUSK = 7851
        const val NPC_DAWN = 7852
        const val LOC_ENTRANCE = 31673
        const val LOC_EXIT = 31674
        const val LOC_BELL = 31684
        private const val LOC_DUSK = 31676
        private const val LOC_DAWN = 31677
        const val ITEM_KEY = 21724
        /** Local ids: these two were imported before the boss table existed. */
        const val ITEM_GRANITE_HAMMER = 26066
        const val ITEM_NOON = 23981
        const val ANIM_DEATH_DUSK = 7803
        const val ANIM_DEATH_DAWN = 7776
        private const val ANIM_RING = 390
        private const val SEQ_BELL = 7748
        private const val SYNTH_BELL = 3879
        private const val BELL_X = 1695
        private const val BELL_Z = 4583

        const val HITPOINTS = 450
        const val HALF = 225
        const val ATTACK_TICKS = 6
        const val KEY_ONE_IN = 150
        private const val REACH = 8
        private const val WAKE_TICKS = 4
        private const val LIGHTNING_TICKS = 15
        private const val SPHERE_TICKS = 10
        private val SHADOWS = listOf(1449, 1889, 1890, 1938)
        private val ROOF_X = 1689..1704
        private val ROOF_Z = 4567..4582

        /** Where the roof entrance stands on the top floor of the Slayer Tower, and where the way down ends. */
        val ENTRANCE = Tile(3426, 3542, 2)

        /** OSRS square 13623: multiloc 31681 (4x4, rot 1) at 3426,3542; the rev 667 room has a table and a chair in that corner. */
        const val ENTRANCE_ROT = 1
        val ENTRANCE_FOOTPRINT = (0..3).flatMap { x -> (0..3).map { z -> Tile(3426 + x, 3542 + z, 2) } }
        val TOWER = Tile(3426, 3541, 2)
        val ARENA = BossArena("guardians", originX = 1664, originZ = 4544, chunksX = 8, chunksZ = 8, exit = TOWER, planes = 2)
        val UNLOCKED = AttributeKey<Boolean>(persistenceKey = "guardians_roof_unlocked")

        fun of(player: Player): GuardiansFight? = BossFights.of(player) as? GuardiansFight

        fun ready(): Boolean = BossIds.ready(npcs = listOf(NPC_DUSK, NPC_DAWN, 7853, 7882, 7883, 7884, 7887, 7888), regions = ARENA.regions,
            locs = listOf(LOC_ENTRANCE, LOC_EXIT, LOC_BELL, LOC_DUSK, LOC_DAWN))

        fun onTask(player: Player): Boolean = gg.rsmod.plugins.content.skills.slayer.SlayerFreePass.has(player) || (player.attr[SLAYER_AMOUNT] ?: 0) > 0 && player.attr[Krystilia.TASK] != true &&
            player.getSlayerAssignment().let { it == SlayerAssignment.GARGOYLE || it == SlayerAssignment.GROTESQUE_GUARDIANS }

        /** The Roof Entrance: the Brittle key opens it once and for all; after that it wants a gargoyle task. */
        fun enter(player: Player) {
            if (player.attr[UNLOCKED] != true) {
                val key = BossIds.item(ITEM_KEY)
                if (key == null || !player.inventory.remove(key, 1, assureFullRemoval = true).hasSucceeded()) {
                    player.message("The roof entrance is locked. Perhaps a key would open it.")
                    return
                }
                player.attr[UNLOCKED] = true
                player.message("You use the key and it is absorbed by the gateway as it activates...")
                return
            }
            if (!onTask(player)) {
                player.message("You must have an assigned slayer task of Gargoyles or Grotesque Guardians to access the roof.")
                return
            }
            if (!ready()) {
                println("PROBLEM BOSS guardians: the import is not complete, the roof stays closed")
                player.message("The passageway is blocked at the moment.")
                return
            }
            // Like every other way out of reach of other players.
            DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
                if (BossFights.start(player, ARENA, 1697, 4567, ::GuardiansFight)?.arrive() == null) player.message("The passageway is blocked at the moment.")
            }
        }

        fun keyDrop(player: Player, npc: Int, at: Tile) {
            if (player.attr[UNLOCKED] == true || !onTask(player) || player.world.random(1..KEY_ONE_IN) != 1) return
            val key = BossIds.item(ITEM_KEY) ?: return
            DropTableFactory.giveDrop(player.world, player, npc, at, mutableListOf(Item(key)))
        }

        fun escape(player: Player) {
            if (of(player) == null) return
            player.message("You escape down from the slayer tower roof...")
            BossFights.leave(player)
        }
    }
}
