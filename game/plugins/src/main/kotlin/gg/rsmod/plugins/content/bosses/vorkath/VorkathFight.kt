package gg.rsmod.plugins.content.bosses.vorkath

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.combat.WeaponStyle
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.timer.FROZEN_TIMER
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossArena
import gg.rsmod.plugins.content.bosses.BossFight
import gg.rsmod.plugins.content.bosses.BossFights
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRecords
import gg.rsmod.plugins.content.bosses.BossRetrieval
import gg.rsmod.plugins.content.bosses.changeIncomingDamage
import gg.rsmod.plugins.content.bosses.vorkath.VorkathRules.Attack
import gg.rsmod.plugins.content.bosses.vorkath.VorkathRules.Special
import gg.rsmod.plugins.content.bosses.vorkath.VorkathRules.Spot
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.DragonfireFormula
import gg.rsmod.plugins.content.combat.formula.DragonfireTable.Potion
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.items.osrs.DragonfireShield
import gg.rsmod.plugins.content.mechanics.poison.Venom
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.Prayers
import gg.rsmod.plugins.content.quests.tab.KillCounts
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * One player's own crater on Ungael. She sleeps until she is poked, and after a kill she lies there asleep again. Donor: TSPS-241
 * `Combat/Specials/Wake/Area.Vorkath.js` (recorded in OSRS); rules and numbers: OSRS Wiki, see [VorkathRules].
 */
class VorkathFight(player: Player, map: InstancedMap) : BossFight(player, ARENA, map) {
    enum class Stage { ASLEEP, WAKING, FIGHT, DYING }

    private enum class Breath(val shot: Shot, val kind: String, val sounds: List<Pair<Int, Int>>, val impactSound: Int) {
        DRAGONFIRE(Shot(393, 1466), "fiery", listOf(585 to 0, 3750 to 15), 156),
        VENOM(Shot(1470, 1472), "venomous", listOf(587 to 0, 3750 to 15), 129),
        PRAYER(Shot(1471, 1473), "corrupting", listOf(284 to 0, 3750 to 15), 135),
    }

    private data class Shot(val projectile: Int, val impact: Int, val impactHeight: Int = 124)

    var stage = Stage.ASLEEP
        private set
    var vorkath: Npc? = null
        private set
    /** Which kill the running death is, for the head that always comes on the fiftieth. */
    var killNumber = 0
        private set

    private var special: Special? = null
    private var nextSpecial = Special.ACID
    private var standards = 0
    private var startedAt = 0
    private var nextAt = 0
    private var specialAt = 0
    private val pools = LinkedHashMap<Spot, DynamicObject?>()
    private var minion: Npc? = null
    private var minionAt = 0
    private var exploding = false
    private var frozen = false
    private var immuneToldAt = -IMMUNE_MESSAGE_TICKS

    override val retrieval get() = TORFINN
    val duration: Int get() = tick - startedAt

    override fun mayAttack(npc: Npc): Boolean = stage == Stage.FIGHT
    override fun recoilImmune(npc: Npc): Boolean = npc === vorkath || npc === minion

    // ------------------------------------------------------------------ asleep and awake

    fun lieDown() {
        stage = Stage.ASLEEP
        special = null
        minion = null
        vorkath = spawn(NPC_ASLEEP, tile(HOME_X, HOME_Z))
    }

    fun poke() {
        val sleeper = vorkath ?: return
        if (stage != Stage.ASLEEP || player.isDead()) return
        stage = Stage.WAKING
        player.faceTile(sleeper.getCentreTile())
        animate(player, ANIM_POKE)
        sound(2581, 15)
        BossIds.npc(NPC_WAKING)?.let { sleeper.setTransmogId(it) }
        later(VorkathRules.WAKE_ANIMATION_TICKS) {
            animate(sleeper, ANIM_WAKE)
            sound(1522, 25)
            sound(1518, 115)
        }
        later(VorkathRules.RISE_TICKS) { rise(sleeper) }
    }

    private fun rise(sleeper: Npc) {
        remove(sleeper)
        val npc = spawn(NPC_AWAKE, tile(HOME_X, HOME_Z)) ?: run { vorkath = null; return }
        vorkath = npc
        npc.changeIncomingDamage { hit, damage -> incoming(hit.source, damage) }
        npc.facePawn(player)
        stage = Stage.FIGHT
        startedAt = tick
        // The poke counts as her first attack, unless the player strikes her the moment she stands: then she answers at once.
        standards = 1
        nextAt = tick + VorkathRules.FIRST_ATTACK_TICKS
        nextSpecial = if (world.random(0..1) == 0) Special.ACID else Special.SPAWN
        later(1) {
            if (stage == Stage.FIGHT && alive(npc) && player.getCombatTarget() === npc) { standards = 0; nextAt = tick }
        }
    }

    /** Only the player's own attacks hurt her: nothing while her spawn is about, half during the acid. */
    private fun incoming(source: Any?, damage: Int): Int {
        if (source !== player) return 0
        return when (special) {
            Special.SPAWN -> {
                if (tick - immuneToldAt >= IMMUNE_MESSAGE_TICKS) {
                    immuneToldAt = tick
                    player.message("The dragon is currently immune to your attacks.")
                }
                0
            }
            Special.ACID -> damage / 2
            null -> damage
        }
    }

    override fun onTick() {
        if (stage != Stage.FIGHT || player.isDead()) return
        val npc = vorkath ?: return
        if (!alive(npc)) return
        when (special) {
            Special.ACID -> tickAcid(npc)
            Special.SPAWN -> tickSpawn(npc)
            null -> if (tick >= nextAt && distance(npc) <= VorkathRules.DISTANCE) act(npc)
        }
    }

    private fun act(npc: Npc) {
        npc.facePawn(player)
        if (standards >= VorkathRules.STANDARDS_BEFORE_SPECIAL) {
            standards = 0
            val now = nextSpecial
            nextSpecial = VorkathRules.other(now)
            special = now
            specialAt = tick
            if (now == Special.ACID) acid(npc) else freeze(npc)
            return
        }
        standards++
        nextAt = tick + VorkathRules.ATTACK_TICKS
        val beside = meleeReach(npc)
        when (VorkathRules.attack(world.random(0 until VorkathRules.weight(beside)), beside)) {
            Attack.MELEE -> {
                animate(npc, ANIM_BITE)
                sound(1521)
                attack(npc, CombatClass.MELEE, VorkathRules.MELEE_MAX, 0)
            }
            Attack.RANGED -> {
                val delay = launch(npc, RANGED, listOf(408 to 10, 1965 to 20), 3403)
                attack(npc, CombatClass.RANGED, VorkathRules.RANGED_MAX, delay)
            }
            Attack.MAGIC -> {
                val delay = launch(npc, MAGIC, listOf(408 to 10, 222 to 20), 223)
                attack(npc, CombatClass.MAGIC, VorkathRules.MAGIC_MAX, delay)
            }
            Attack.DRAGONFIRE -> breathe(npc, Breath.DRAGONFIRE)
            Attack.VENOM -> breathe(npc, Breath.VENOM)
            Attack.PRAYER -> breathe(npc, Breath.PRAYER)
            Attack.FIREBALL -> fireball(npc)
        }
    }

    // ------------------------------------------------------------------ standard attacks

    /** Her mouth: two tiles from the middle of her body toward [target]. */
    private fun mouth(npc: Npc, target: Tile): Tile {
        val centre = npc.getCentreTile()
        val dx = (target.x - centre.x).toDouble()
        val dz = (target.z - centre.z).toDouble()
        val length = sqrt(dx * dx + dz * dz)
        if (length == 0.0) return centre
        return Tile(centre.x + (dx / length * 2).roundToInt(), centre.z + (dz / length * 2).roundToInt(), centre.height)
    }

    /** One shot at the player, seen and heard; returns the ticks until it lands. */
    private fun launch(npc: Npc, shot: Shot, sounds: List<Pair<Int, Int>>, impactSound: Int): Int {
        animate(npc, ANIM_BREATH)
        val from = mouth(npc, player.tile)
        val end = VorkathRules.shotEnd(maxOf(kotlin.math.abs(from.x - player.tile.x), kotlin.math.abs(from.z - player.tile.z)))
        shoot(npc, player, Flight(shot.projectile, VorkathRules.SHOT_DELAY, end, from = 35, to = 31, angle = 14, progress = 128), from)
        BossIds.spot(shot.impact)?.let { player.graphic(it, shot.impactHeight, end) }
        sounds.forEach { (id, delay) -> sound(id, delay) }
        sound(impactSound, end)
        return VorkathRules.landTicks(end)
    }

    private fun breathe(npc: Npc, breath: Breath) {
        val delay = launch(npc, breath.shot, breath.sounds, breath.impactSound)
        val worn = DragonfireFormula.protectionOf(player)
        val protection = VorkathRules.Protection(
            shield = worn.shield,
            wyvernShield = player.hasEquipped(EquipmentType.SHIELD, Items.ANCIENT_WYVERN_SHIELD, Items.ANCIENT_WYVERN_SHIELD_UNCHARGED),
            prayer = worn.prayer, potion = worn.potion)
        npc.prepareAttack(CombatClass.MAGIC, StyleType.MAGIC, WeaponStyle.ACCURATE)
        val resisted = MagicCombatFormula.getUnprotectedAccuracy(npc, player) < world.randomDouble()
        val damage = if (worn.immune) 0
            else VorkathRules.breathDamage(world.random(0..VorkathRules.breathCap(protection, resisted)), protection.potion)
        DragonfireShield.gainChargeFromDragonfire(player)
        npc.dealHit(target = player, minHit = damage.toDouble(), maxHit = damage.toDouble(), landHit = damage > 0, delay = delay,
            hitType = HitType.REGULAR_HIT, applyDeflectProtection = false, onHit = {
                explain(breath, protection)
                when (breath) {
                    Breath.VENOM -> Venom.envenom(player)
                    Breath.PRAYER -> disablePrayers()
                    Breath.DRAGONFIRE -> Unit
                }
            })
    }

    private fun explain(breath: Breath, protection: VorkathRules.Protection) {
        if (protection.prayer) player.message("Your prayers resist some of the dragon's ${breath.kind} breath!")
        if (protection.shield) player.message("Your shield absorbs most of the dragon's ${breath.kind} breath!")
        if (!protection.prayer && !protection.shield) player.message("You're horribly burnt by the dragon's ${breath.kind} breath!")
        when (protection.potion) {
            Potion.SUPER_ANTIFIRE -> player.message("Your super antifire potion helps to protect you from the dragon's ${breath.kind} breath!")
            Potion.ANTIFIRE -> player.message("Your antifire potion helps to protect you from the dragon's breath!")
            Potion.NONE -> Unit
        }
    }

    private fun disablePrayers() {
        Prayers.deactivateAll(player)
        AncientCurses.deactivateAllCurses(player)
        player.message("<col=ff3045>Your prayers have been disabled!</col>")
    }

    /** Thrown high up at the tile the player stands on one tick later; there is time to run two tiles. */
    private fun fireball(npc: Npc) {
        animate(npc, ANIM_THROW)
        sound(1519, 20)
        later(VorkathRules.FIREBALL_THROW_TICKS) {
            if (stage != Stage.FIGHT || !alive(npc)) return@later
            val aimed = Tile(player.tile)
            shoot(npc, aimed, FIREBALL, mouth(npc, aimed))
            later(VorkathRules.FIREBALL_LAND_TICKS) {
                burst(1466, aimed, 38)
                sound(163)
                val away = maxOf(kotlin.math.abs(player.tile.x - aimed.x), kotlin.math.abs(player.tile.z - aimed.z))
                val damage = VorkathRules.fireballDamage(world.random(VorkathRules.FIREBALL_DAMAGE), away)
                if (damage > 0 && !player.isDead()) player.hit(damage, source = npc)
            }
        }
    }

    private fun burst(spot: Int, at: Tile, height: Int) { BossIds.spot(spot)?.let { world.spawn(TileGraphic(at, it, height)) } }

    // ------------------------------------------------------------------ acid and the rapid fire

    private fun here() = Spot(osrsX(player.tile), osrsZ(player.tile))
    private fun under(npc: Npc, at: Tile) =
        at.x in npc.tile.x until npc.tile.x + npc.getSize() && at.z in npc.tile.z until npc.tile.z + npc.getSize()

    private fun acid(npc: Npc) {
        animate(npc, ANIM_ACID)
        later(VorkathRules.ACID_STILL_TICKS) { if (special == Special.ACID && stage == Stage.FIGHT && alive(npc)) npc.animate(-1) }
        sound(736, 20)
        val spots = VorkathRules.acidSpots(here()) { world.random(0..2) }.filter { spot ->
            val at = tile(spot.x, spot.z)
            !world.collision.isClipped(at) && !under(npc, at)
        }
        spots.forEach { shoot(npc, tile(it.x, it.z), ACID_LOB) }
        later(VorkathRules.ACID_LAND_TICKS) {
            if (special != Special.ACID || stage != Stage.FIGHT) return@later
            sound(3308)
            spots.forEach { pools[it] = place(LOC_ACID, tile(it.x, it.z), rotation = world.random(0..3)) }
        }
    }

    private fun tickAcid(npc: Npc) {
        val since = tick - specialAt
        if (here() in pools) {
            val damage = world.random(VorkathRules.ACID_DAMAGE)
            player.hit(damage, HitType.POISON, source = npc)
            later(1) {
                if (stage == Stage.FIGHT && alive(npc)) npc.setCurrentLifepoints(minOf(npc.getMaximumLifepoints(), npc.getCurrentLifepoints() + damage))
            }
        }
        if (since in VorkathRules.RAPID_START_TICKS..VorkathRules.ACID_END_TICKS) rapidShot(npc)
        if (since < VorkathRules.ACID_END_TICKS) return
        special = null
        clearPools()
        nextAt = tick + VorkathRules.ATTACK_TICKS
    }

    private fun rapidShot(npc: Npc) {
        val aimed = Tile(player.tile)
        shoot(npc, aimed, RAPID, mouth(npc, aimed))
        sound(3749, 2)
        later(1) {
            burst(131, aimed, 30)
            sound(158)
            if (!player.isDead() && player.tile.sameAs(aimed)) player.hit(world.random(VorkathRules.RAPID_DAMAGE), source = npc)
        }
    }

    private fun clearPools() {
        pools.values.forEach { it?.let(::remove) }
        pools.clear()
    }

    // ------------------------------------------------------------------ the zombified spawn

    private fun freeze(npc: Npc) {
        val delay = launch(npc, ICE, listOf(586 to 0, 3750 to 15), 168)
        later(delay) {
            if (special != Special.SPAWN || stage != Stage.FIGHT || player.isDead()) return@later
            frozen = true
            player.stopMovement()
            player.timers[FROZEN_TIMER] = VorkathRules.FREEZE_TICKS
            player.message("<col=ff3045>You have been frozen!</col>")
            sound(1784, 28)
            animate(npc, ANIM_THROW)
            val at = spawnTile(npc) ?: return@later endSpawn()
            shoot(npc, at, SPAWN_LOB, mouth(npc, at))
            later(VorkathRules.SPAWN_LAND_TICKS) {
                if (special != Special.SPAWN || stage != Stage.FIGHT) return@later
                val spawn = spawn(NPC_SPAWN, at) ?: return@later endSpawn()
                sound(232)
                spawn.facePawn(player)
                spawn.changeIncomingDamage { hit, damage ->
                    if (hit.source !== player) 0
                    else if (hit.sourceSpellId == CombatSpell.CRUMBLE_UNDEAD.uniqueId && damage > 0) spawn.getCurrentLifepoints()
                    else damage
                }
                minion = spawn
                minionAt = tick
                exploding = false
            }
        }
    }

    /** A free tile well away from the player with a clear walk to them, not under her. */
    private fun spawnTile(npc: Npc): Tile? {
        val here = here()
        for (distance in VorkathRules.SPAWN_DISTANCES) {
            val ring = (-distance..distance).flatMap { d -> listOf(d to -distance, d to distance, -distance to d, distance to d) }.distinct()
            ring.map { (dx, dz) -> Spot(here.x + dx, here.z + dz) }
                .filter { it.x in CRATER_X && it.z in CRATER_Z }
                .map { tile(it.x, it.z) }
                .filter { !world.collision.isClipped(it) && !under(npc, it) && world.collision.raycast(it, player.tile, projectile = false) }
                .takeIf { it.isNotEmpty() }?.let { return it[world.random(0 until it.size)] }
        }
        return null
    }

    private fun tickSpawn(npc: Npc) {
        npc.facePawn(player)
        val spawn = minion ?: return
        if (!alive(spawn) || exploding) return
        if (distance(spawn) > 1 && tick - minionAt < VorkathRules.SPAWN_FUSE_TICKS) { chase(spawn); return }
        exploding = true
        spawn.stopMovement()
        animate(spawn, ANIM_EXPLODE)
        BossIds.spot(1460)?.let { spawn.graphic(it, 30, 22) }
        sound(232)
        sound(208, 22)
        unfreeze()
        player.message("<col=ff3045>The spawn violently explodes, unfreezing you as it does so.</col>")
        val damage = VorkathRules.spawnDamage(spawn.getCurrentLifepoints())
        later(1) {
            if (damage > 0 && !player.isDead()) player.hit(damage, source = spawn)
            remove(spawn)
            endSpawn()
        }
    }

    private fun unfreeze() {
        if (!frozen) return
        frozen = false
        player.timers.remove(FROZEN_TIMER)
    }

    private fun endSpawn() {
        unfreeze()
        minion = null
        if (special != Special.SPAWN) return
        special = null
        nextAt = tick + 1
    }

    // ------------------------------------------------------------------ the end

    override fun onNpcDeath(npc: Npc) {
        if (npc === minion) {
            if (exploding) return
            unfreeze()
            player.message("<col=229628>You become unfrozen as you kill the spawn.</col>")
            endSpawn()
            return
        }
        if (npc !== vorkath || stage != Stage.FIGHT) return
        stage = Stage.DYING
        special = null
        clearPools()
        unfreeze()
        minion?.let(::remove)
        minion = null
        killNumber = kills(player) + 1
        BossRecords.finish(player, ARENA.key, duration)
    }

    override fun onClose() = unfreeze()

    /** Beside her, on the side nearest to the player. */
    fun lootTile(): Tile = VorkathRules.LOOT_OFFSETS.map { (x, z) -> tile(HOME_X + x, HOME_Z + z) }
        .filter { !world.collision.isClipped(it) }
        .minByOrNull { it.getDistance(player.tile) } ?: Tile(player.tile)

    companion object {
        /** Her south-west tile, in OSRS coordinates. */
        const val HOME_X = 2269
        const val HOME_Z = 4062
        /** Just inside the ice chunks, and just outside them. */
        const val INSIDE_X = 2272
        const val INSIDE_Z = 4054
        val OUTSIDE = Tile(2272, 4052)
        val CRATER_X = 2258..2286
        val CRATER_Z = 4054..4078
        val ARENA = BossArena("vorkath", originX = 2240, originZ = 4032, chunksX = 7, chunksZ = 7, exit = OUTSIDE)

        const val NPC_WAKING = 8058
        const val NPC_ASLEEP = 8059
        const val NPC_AWAKE = 8061
        const val NPC_SPAWN = 8063
        const val LOC_ACID = 32000
        const val LOC_ICE = 31990

        const val ANIM_POKE = 827
        const val ANIM_WAKE = 7950
        const val ANIM_DEATH = 7949
        const val ANIM_BITE = 7951
        const val ANIM_BREATH = 7952
        const val ANIM_ACID = 7957
        const val ANIM_THROW = 7960
        const val ANIM_EXPLODE = 7890
        private const val IMMUNE_MESSAGE_TICKS = 5

        private val RANGED = Shot(1477, 1478)
        private val MAGIC = Shot(1479, 1480)
        private val ICE = Shot(395, 369, impactHeight = 0)
        private val FIREBALL = Flight(1481, start = 0, end = 120, from = 85, to = 9, angle = 46, progress = 128)
        private val ACID_LOB = Flight(1483, start = 32, end = 122, from = 85, to = 0, angle = 46, progress = 128)
        private val RAPID = Flight(1482, start = 0, end = 30, from = 35, to = 8, angle = 22, progress = 128)
        private val SPAWN_LOB = Flight(1484, start = 32, end = 152, from = 85, to = 0, angle = 46, progress = 128)

        fun ready() = BossIds.ready(
            npcs = listOf(NPC_WAKING, NPC_ASLEEP, NPC_AWAKE, NPC_SPAWN), regions = ARENA.regions, locs = listOf(LOC_ACID, LOC_ICE),
            seqs = listOf(ANIM_WAKE, ANIM_DEATH, ANIM_BITE, ANIM_BREATH, ANIM_ACID, ANIM_THROW, ANIM_EXPLODE),
            spots = listOf(1470, 1471, 1472, 1473, 1477, 1478, 1479, 1480, 1481, 1482, 1483, 1484, 1460))

        fun kills(player: Player): Int = BossIds.npc(NPC_AWAKE)?.let { KillCounts.ofNpcs(player, intArrayOf(it)) } ?: 0
        fun of(player: Player): VorkathFight? = BossFights.of(player) as? VorkathFight

        const val FEE = 100_000
        val TORFINN = BossRetrieval.Holder("vorkath",
            place = "Rellekka, with Torfinn",
            message = "Torfinn has retrieved some of your items. You can collect them from him in Rellekka.",
            reminder = "<col=ff3045>You have items stored in an item retrieval service. Please visit Torfinn in Rellekka. If you die again before retrieving them, they will be lost.</col>",
            fee = { FEE })
    }
}
