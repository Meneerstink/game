package gg.rsmod.plugins.content.bosses.cerberus

import gg.rsmod.game.model.MovementQueue
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossFight
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRecords
import gg.rsmod.plugins.content.bosses.BossRoom
import gg.rsmod.plugins.content.bosses.cerberus.CerberusRules.Special
import gg.rsmod.plugins.content.combat.SpiritShields
import gg.rsmod.plugins.content.combat.formula.DragonfireFormula
import java.util.ArrayDeque

/**
 * One Cerberus, from standing up for the first player in her cave until she dies or the cave is empty ([BossRoom] sits her down again).
 * Donor: TSPS-241 `bosses/cerberus` with the numbers of the OSRS Wiki, see [CerberusRules].
 */
class CerberusFight(player: Player, private val room: BossRoom, private val cave: CerberusLair.Cave) : BossFight(player, room.arena, null) {
    private enum class Soul(val npc: Int, val style: CombatClass, val anim: Int, val spot: Int) {
        RANGED(5867, CombatClass.RANGED, 8530, 34),
        MAGIC(5868, CombatClass.MAGIC, 8529, 100),
        MELEE(5869, CombatClass.MELEE, 8528, 1248),
    }

    private class Pool(val at: Tile, val landsAt: Int)

    private var attacks = 0
    private var nextAt = CerberusRules.FIRST_ATTACK_TICKS
    private var dying = false
    private val pools = mutableListOf<Pool>()

    val cerberus: Npc? = spawn(NPC_STANDING, cave.home)?.also { animate(it, ANIM_STAND) }

    init {
        // The fire wall between the entrance and her stands as long as she does.
        cave.flames.forEach { place(LOC_FLAMES, it, rotation = 3) }
    }

    override fun mayAttack(npc: Npc): Boolean = npc === cerberus && !dying
    override fun mayFight(other: Player, npc: Npc): Boolean {
        if (other !== player) return false
        if (npc !== cerberus || CerberusLair.onTask(other)) return true
        if (world.plugins.notifyAttackRefusal) other.message(CerberusLair.NO_TASK)
        return false
    }

    override fun listeners(): List<Player> = room.players(world)

    override fun onTick() {
        val npc = cerberus ?: return
        if (dying || !alive(npc)) return
        tickPools(npc)
        if (player.isDead()) return
        npc.facePawn(player)
        val away = distance(npc)
        if (away > CerberusRules.DISTANCE) { chase(npc); return }
        if (tick < nextAt) return
        nextAt = tick + CerberusRules.ATTACK_TICKS
        attacks++
        when (CerberusRules.special(attacks, npc.getCurrentLifepoints(), world.random(99) < CerberusRules.SKIP_PERCENT)) {
            Special.TRIPLE -> triple(npc)
            Special.SOULS -> callSouls(npc)
            Special.LAVA -> spewLava(npc)
            null -> ordinary(npc)
        }
    }

    // ------------------------------------------------------------------ her own attacks

    private fun ordinary(npc: Npc) {
        when (world.random(if (meleeReach(npc) && distance(npc) > 0) 2 else 1)) {
            0 -> breathe(npc)
            1 -> spit(npc)
            else -> bite(npc)
        }
    }

    /** Magic, ranged and melee after each other; the bite of this one reaches the whole cave. */
    private fun triple(npc: Npc) {
        val target = player
        breathe(npc)
        fun part(after: Int, action: (Npc) -> Unit) = later(after) {
            if (!dying && alive(npc) && player === target && !target.isDead()) action(npc)
        }
        part(CerberusRules.TRIPLE_SPACING, ::spit)
        part(CerberusRules.TRIPLE_SPACING * 2, ::bite)
    }

    private fun breathe(npc: Npc) {
        val delay = CerberusRules.magicDelay(distance(npc))
        animate(npc, ANIM_BREATH)
        sound(162)
        shoot(npc, player, Flight(1242, start = 20, end = delay * 30, from = 60, to = 31))
        BossIds.spot(1243)?.let { player.graphic(it, 100, delay * 30) }
        sound(163, delay * 30)
        attack(npc, CombatClass.MAGIC, CerberusRules.MAX_HIT, delay)
    }

    private fun spit(npc: Npc) {
        val delay = CerberusRules.rangedDelay(distance(npc))
        animate(npc, ANIM_SPIT)
        shoot(npc, player, Flight(1245, start = 20, end = delay * 30, from = 60, to = 31))
        BossIds.spot(1244)?.let { player.graphic(it, 100, delay * 30) }
        attack(npc, CombatClass.RANGED, CerberusRules.MAX_HIT, delay)
    }

    private fun bite(npc: Npc) {
        animate(npc, ANIM_BITE)
        attack(npc, CombatClass.MELEE, CerberusRules.MAX_HIT, 0)
    }

    // ------------------------------------------------------------------ the souls

    private fun callSouls(npc: Npc) {
        animate(npc, ANIM_HOWL)
        npc.forceChat("Aaarrrooooooo")
        sound(911)
        val target = player
        Soul.values().toList().shuffled(world.random).forEachIndexed { index, kind ->
            val post = tile(cave.home.x + 1 + index, cave.home.z + CerberusRules.SOUL_ROW_Z)
            val hidden = post.transform(0, CerberusRules.SOUL_WALK)
            val soul = spawn(kind.npc, hidden) ?: return@forEachIndexed
            later(1) { walk(soul, hidden, post) }
            later(CerberusRules.SOUL_FIRST_TICKS + index * CerberusRules.SOUL_SPACING) {
                // Without her, or without the player they were called for, they are simply gone.
                if (dying || player !== target || target.isDead()) { remove(soul); return@later }
                soulAttack(soul, kind, target)
                later(CerberusRules.SOUL_BACK_TICKS) { walk(soul, post, hidden) }
                later(CerberusRules.SOUL_BACK_TICKS + CerberusRules.SOUL_WALK) { remove(soul) }
            }
        }
    }

    private fun walk(soul: Npc, from: Tile, to: Tile) {
        val step = if (to.z > from.z) 1 else -1
        soul.resetFacePawn()
        soul.walkPath(ArrayDeque((1..CerberusRules.SOUL_WALK).map { from.transform(0, it * step) }), MovementQueue.StepType.NORMAL, detectCollision = false)
    }

    /** What counts is the prayer as the soul attacks: the wrong one is always 30 damage, the right one costs prayer points instead. */
    private fun soulAttack(soul: Npc, kind: Soul, target: Player) {
        soul.facePawn(target)
        animate(soul, kind.anim)
        val prayed = target.isProtectedFrom(kind.style)
        val away = distance(soul, target.tile)
        val end = if (kind == Soul.MELEE) 15 * away else 30 + 10 * away
        val flight = if (kind == Soul.MELEE) Flight(kind.spot, start = 0, end = end, from = 25, to = 25, angle = 50, progress = 50)
            else Flight(kind.spot, start = 30, end = end, from = 30, to = 25, angle = 40)
        shoot(soul, target, flight)
        later(maxOf(1, (end + 29) / 30)) {
            if (target.isDead() || !target.isOnline) return@later
            if (prayed) target.decreasePrayerPoints(minOf(target.getCurrentPrayerPoints(), CerberusRules.soulDrain(target.hasEquipped(EquipmentType.SHIELD, Items.SPECTRAL_SPIRIT_SHIELD))))
            else {
                val elysian = target.hasEquipped(EquipmentType.SHIELD, Items.ELYSIAN_SPIRIT_SHIELD)
                target.hit(if (elysian) SpiritShields.elysian(CerberusRules.SOUL_DAMAGE, world.random(99)) else CerberusRules.SOUL_DAMAGE, source = soul)
            }
        }
    }

    // ------------------------------------------------------------------ the lava

    private fun spewLava(npc: Npc) {
        animate(npc, ANIM_LAVA)
        npc.forceChat("Grrrrrrrrrrrrrr")
        val under = Tile(player.tile)
        val spots = linkedSetOf(under)
        repeat(20) {
            if (spots.size == CerberusRules.POOLS) return@repeat
            val at = under.transform(world.random(-CerberusRules.POOL_SPREAD..CerberusRules.POOL_SPREAD), world.random(-CerberusRules.POOL_SPREAD..CerberusRules.POOL_SPREAD))
            if (at in room && distance(npc, at) > 0 && !world.collision.isClipped(at)) spots += at
        }
        for (at in spots) {
            shoot(npc, at, Flight(1247, start = 0, end = CerberusRules.LAVA_LAND_TICKS * 30, from = 80, to = 0))
            pools += Pool(at, tick + CerberusRules.LAVA_LAND_TICKS)
        }
    }

    private fun tickPools(npc: Npc) {
        for (pool in pools.toList()) {
            val age = tick - pool.landsAt
            if (age < 0 || age % CerberusRules.LAVA_EVERY != 0) continue
            if (age >= CerberusRules.LAVA_LASTS) { pools -= pool; continue }
            BossIds.spot(1246)?.let { world.spawn(TileGraphic(pool.at, it, 0)) }
            for (victim in listeners()) if (victim.tile.sameAs(pool.at)) {
                val worn = DragonfireFormula.protectionOf(victim)
                victim.hit(if (age == 0) CerberusRules.LAVA_LAND_DAMAGE else CerberusRules.lavaDamage(worn.shield, worn.prayer, worn.potion), source = npc)
            }
        }
    }

    // ------------------------------------------------------------------ the end

    override fun onNpcDeath(npc: Npc) {
        if (npc !== cerberus || dying) return
        dying = true
        pools.clear()
        BossRecords.finish(player, arena.key, tick)
    }

    /** She has gone; the flames go with her and the next one sits here nine seconds later. */
    fun finish(npc: Npc) {
        release(npc)
        room.end(CerberusRules.RESPAWN_TICKS)
    }

    companion object {
        const val NPC_STANDING = 5862
        const val NPC_SITTING = 5863
        const val LOC_FLAMES = 23105

        private const val ANIM_STAND = 4486
        const val ANIM_SIT = 4487
        private const val ANIM_SPIT = 4490
        private const val ANIM_BITE = 4491
        private const val ANIM_BREATH = 4492
        private const val ANIM_HOWL = 4494
        const val ANIM_DEATH = 4495
        private const val ANIM_LAVA = 4501

        fun ready() = BossIds.ready(
            npcs = listOf(NPC_STANDING, NPC_SITTING) + Soul.values().map { it.npc }, regions = listOf(4883, 5139, 5140, 5395), locs = listOf(LOC_FLAMES),
            seqs = listOf(ANIM_STAND, ANIM_SIT, ANIM_SPIT, ANIM_BITE, ANIM_BREATH, ANIM_HOWL, ANIM_DEATH, ANIM_LAVA) + Soul.values().map { it.anim },
            spots = listOf(1242, 1243, 1244, 1245, 1246, 1247) + Soul.values().map { it.spot })
    }
}
