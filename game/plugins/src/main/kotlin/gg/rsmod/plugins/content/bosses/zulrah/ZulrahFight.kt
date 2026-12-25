package gg.rsmod.plugins.content.bosses.zulrah

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.ForcedMovement
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossArena
import gg.rsmod.plugins.content.bosses.BossFight
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.BossRecords
import gg.rsmod.plugins.content.bosses.BossRetrieval
import gg.rsmod.plugins.content.bosses.changeIncomingDamage
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahRotations.Form
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahRotations.Phase
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahRotations.Spot
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahRotations.Step
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahRotations.Style
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.mechanics.poison.Venom
import gg.rsmod.plugins.content.quests.tab.KillCounts

/**
 * One fight at Zulrah's shrine. Donor: TSPS-241 `Fight.Zulrah.js` / `Hazards.Zulrah.js` (timings, projectiles and tail measured there
 * in recorded OSRS fights); rules and numbers: OSRS Wiki, see [ZulrahRules].
 */
class ZulrahFight(player: Player, map: InstancedMap) : BossFight(player, ARENA, map) {
    enum class Stage { WAITING, FIGHT, WON }

    private class Action(val run: () -> Int)
    private class Cloud(val centre: Spot, val loc: DynamicObject?, var left: Int)
    private class Snakeling(val npc: Npc, val magic: Boolean, var left: Int, var nextAttack: Int)

    var stage = Stage.WAITING
        private set
    /** Set once the boat dialogue is closed; until then Zulrah only rises when the player walks. */
    var arrived = false
    var zulrah: Npc? = null
        private set
    var exitScroll: DynamicObject? = null
        private set

    private val cursor = ZulrahRotations.Cursor { world.random(0..3) }
    private val actions = ArrayDeque<Action>()
    private val clouds = mutableListOf<Cloud>()
    private val snakelings = mutableListOf<Snakeling>()
    private var phase = ZulrahRotations.OPENING
    private var nextAt = 0
    private var attackableAt = Int.MAX_VALUE
    private var startedAt = 0
    private var surfaced = false
    private var facingTile = false
    private var tailTarget: Spot? = null
    private var tailSwing = ZulrahRules.Tail.RIGHT

    /** The player's action counter at the moment of the diary's resurrection; the fight goes on with the next one. */
    private var pausedAt: Long? = null

    init { player.preventDeath = { stage != Stage.WAITING && ZulrahResurrection.use(player).also { if (it) pausedAt = player.actionRevision } } }

    override fun paused(): Boolean {
        if (pausedAt != null && player.actionRevision != pausedAt) pausedAt = null
        return pausedAt != null
    }

    override fun onClose() { player.preventDeath = null }

    override val retrieval get() = PRIESTESS
    val duration: Int get() = tick - startedAt

    override fun mayAttack(npc: Npc): Boolean = stage == Stage.FIGHT && (npc !== zulrah || tick >= attackableAt)

    override fun onTick() {
        if (stage == Stage.WAITING && (arrived || !player.tile.sameAs(tile(START_X, START_Z)))) rise()
        if (stage != Stage.FIGHT) return
        val boss = zulrah
        if (!alive(boss)) return
        tickClouds()
        tickSnakelings()
        if (player.isDead()) return
        if (surfaced && !facingTile) boss!!.facePawn(player)
        while (stage == Stage.FIGHT && tick >= nextAt) {
            if (actions.isEmpty()) begin(cursor.next(), dive = true)
            nextAt = tick + actions.removeFirst().run()
        }
    }

    // ------------------------------------------------------------------ phases

    private fun rise() {
        val at = ZulrahRotations.Position.MIDDLE
        val npc = spawn(ZulrahRules.osrsNpc(Form.GREEN), tile(at.x, at.z)) ?: return
        zulrah = npc
        npc.changeIncomingDamage { hit, damage -> if (hit.source is Player) ZulrahRules.capDamage(damage, world.randomDouble()) else damage }
        applyForm(npc, Form.GREEN)
        animate(npc, ANIM_SPAWN)
        npc.facePawn(player)
        stage = Stage.FIGHT
        surfaced = true
        startedAt = tick
        attackableAt = tick + ZulrahRules.INTERACT_AFTER_RISE
        nextAt = tick + ZulrahRules.FIRST_STEP_TICKS
        begin(cursor.next(), dive = false)
    }

    private fun begin(next: Phase, dive: Boolean) {
        phase = next
        actions.clear()
        if (dive) {
            actions += Action(::dive)
            actions += Action { resurface(next) }
        }
        next.steps.forEachIndexed { index, step ->
            actions += expand(step)
            val extra = ZulrahRules.extraTicksAfter(next.steps, index)
            if (extra > 0) actions += Action { extra }
        }
    }

    private fun expand(step: Step): List<Action> = when (step) {
        is Step.Ranged -> List(step.count) {
            Action {
                val mixed = duration >= ZulrahRules.LONG_FIGHT_TICKS && world.randomDouble() < ZulrahRules.LONG_GREEN_MAGIC_CHANCE
                shootPlayer(if (mixed) Style.MAGIC else Style.RANGED)
            }
        }
        is Step.Magic -> List(step.count) {
            Action { shootPlayer(if (world.randomDouble() < ZulrahRules.BLUE_RANGED_CHANCE) Style.RANGED else Style.MAGIC) }
        }
        is Step.Jad -> {
            val other = if (step.first == Style.RANGED) Style.MAGIC else Style.RANGED
            List(step.count) { index -> Action { shootPlayer(if (index % 2 == 0) step.first else other) } }
        }
        is Step.Clouds -> listOf(Action { spitClouds(step) })
        is Step.Snakeling -> listOf(Action { spitSnakeling(step.spot) })
        is Step.Wait -> listOf(Action { step.ticks })
        Step.Melee -> listOf(
            Action { aimTail(); ZulrahRules.TAIL_STRIKE_DELAY },
            Action { strikeTail(first = true); ZulrahRules.TAIL_SECOND_AIM - ZulrahRules.TAIL_STRIKE_DELAY },
            Action { aimTail(); ZulrahRules.TAIL_STRIKE_DELAY },
            Action { strikeTail(first = false); ZulrahRules.TAIL_END - ZulrahRules.TAIL_SECOND_AIM - ZulrahRules.TAIL_STRIKE_DELAY },
        )
    }

    private fun dive(): Int {
        val npc = zulrah!!
        attackableAt = Int.MAX_VALUE
        surfaced = false
        npc.resetFacePawn()
        animate(npc, ANIM_DIVE)
        if (player.getCombatTarget() === npc) Combat.reset(player)
        npc.holdHits(ZulrahRules.DIVE_HOLDS_HITS_TICKS)
        return ZulrahRules.DIVE_TICKS
    }

    private fun resurface(next: Phase): Int {
        val npc = zulrah!!
        npc.moveTo(tile(next.position.x, next.position.z))
        applyForm(npc, next.form)
        animate(npc, ANIM_RISE)
        sound(SOUND_RISE)
        surfaced = true
        facingTile = false
        npc.facePawn(player)
        attackableAt = tick + ZulrahRules.INTERACT_AFTER_RISE
        return ZulrahRules.RISE_TO_ACT_TICKS
    }

    /** The three forms share their hitpoints and levels; only the look and the magic and ranged defence differ (Wiki infobox). */
    private fun applyForm(npc: Npc, form: Form) {
        npc.setTransmogId(if (form == Form.GREEN) -1 else BossIds.npc(ZulrahRules.osrsNpc(form)) ?: -1)
        val (magic, ranged) = when (form) {
            Form.GREEN -> -45 to 50
            Form.RED -> 0 to 300
            Form.BLUE -> 300 to 0
        }
        npc.equipmentBonuses[BonusSlot.DEFENCE_MAGIC.id] = magic
        npc.equipmentBonuses[BonusSlot.DEFENCE_RANGED.id] = ranged
    }

    // ------------------------------------------------------------------ attacks

    private fun shootPlayer(style: Style): Int {
        val npc = zulrah!!
        facingTile = false
        npc.facePawn(player)
        animate(npc, ANIM_ATTACK)
        if (!world.collision.raycast(npc.tile, npc.getSize(), npc.getSize(), player.tile, 1, 1, projectile = true)) return ZulrahRules.STEP_TICKS
        val ranged = style == Style.RANGED
        val flight = if (ranged) RANGED else MAGIC
        shoot(npc, player, flight)
        sound(if (ranged) 213 else 162)
        sound(if (ranged) 224 else 163, flight.end)
        attack(npc, if (ranged) CombatClass.RANGED else CombatClass.MAGIC, ZulrahRules.MAX_HIT, ZulrahRules.landTicks(flight.end)) { Venom.envenom(player) }
        return ZulrahRules.STEP_TICKS
    }

    private fun spitClouds(step: Step.Clouds): Int {
        val npc = zulrah!!
        faceSpot(npc, step.first)
        animate(npc, ANIM_ATTACK)
        sound(790)
        listOf(step.first to CLOUD_FIRST, step.second to CLOUD_SECOND).forEach { (centre, flight) ->
            shoot(npc, tile(centre.x - 1, centre.z - 1), flight)
            later(ZulrahRules.landTicks(flight.end)) { if (stage == Stage.FIGHT && alive(zulrah)) addCloud(centre) }
        }
        return ZulrahRules.STEP_TICKS
    }

    private fun spitSnakeling(spot: Spot): Int {
        val npc = zulrah!!
        faceSpot(npc, spot)
        animate(npc, ANIM_ATTACK)
        sound(788)
        shoot(npc, tile(spot.x, spot.z), SNAKELING_ORB)
        later(ZulrahRules.landTicks(SNAKELING_ORB.end)) { if (stage == Stage.FIGHT && alive(zulrah)) addSnakeling(spot) }
        return ZulrahRules.STEP_TICKS
    }

    private fun faceSpot(npc: Npc, spot: Spot) {
        facingTile = true
        npc.resetFacePawn()
        npc.faceTile(tile(spot.x, spot.z))
    }

    private fun here() = Spot(osrsX(player.tile), osrsZ(player.tile))

    private fun aimTail() {
        val npc = zulrah!!
        val here = here()
        tailTarget = here
        faceSpot(npc, here)
        val swing = ZulrahRules.tailSwing(here.x, here.z, osrsX(npc.tile))
        if (swing != null) animate(npc, if (swing == ZulrahRules.Tail.LEFT) ANIM_TAIL_LEFT else ANIM_TAIL_RIGHT)
        tailSwing = swing ?: ZulrahRules.Tail.RIGHT
    }

    private fun strikeTail(first: Boolean) {
        val aimed = tailTarget ?: return
        val npc = zulrah!!
        sound(SOUND_TAIL)
        if (player.isDead() || !ZulrahRules.tailReaches(aimed, here(), first, cursor.rotation)) return
        if (!world.collision.raycast(tile(aimed.x, aimed.z), npc.getCentreTile(), projectile = true)) return
        // Thrown east, away from Zulrah, up to the first obstacle. canStep asks the tile being ENTERED too: the water around the
        // shrine flags only its own tiles, so canTraverse alone threw the player into the sea (stuck there, 24-12 rb check).
        val landing = tailLanding(world.collision, Tile(player.tile), tailSwing.knockback)
        player.stun(ZulrahRules.TAIL_STUN_TICKS)
        val from = Tile(player.tile)
        player.animate(ANIM_KNOCKBACK)
        if (!landing.sameAs(from)) {
            player.queue(TaskPriority.STRONG) {
                player.forceMove(this, ForcedMovement.of(from, landing, clientDuration1 = 0, clientDuration2 = 30,
                    directionAngle = Direction.WEST.angle, lockState = LockState.DELAY_ACTIONS))
            }
        }
        player.hit(world.random(ZulrahRules.TAIL_DAMAGE), source = npc)
        Venom.envenom(player)
    }

    // ------------------------------------------------------------------ venom clouds and snakelings

    private fun addCloud(centre: Spot) {
        clouds.firstOrNull { it.centre == centre }?.let { it.left = ZulrahRules.CLOUD_TICKS; return }
        clouds += Cloud(centre, place(LOC_CLOUD, tile(centre.x - 1, centre.z - 1)), ZulrahRules.CLOUD_TICKS)
        sound(1930)
    }

    private fun tickClouds() {
        for (cloud in clouds.toList()) {
            if (cloud.left-- <= 0) {
                removeCloud(cloud)
                sound(if (world.random(0..1) == 0) 795 else 796)
            } else if (!player.isDead() && ZulrahRules.cloudCovers(cloud.centre, here())) {
                player.hit(world.random(ZulrahRules.CLOUD_DAMAGE), HitType.VENOM)
            }
        }
    }

    private fun removeCloud(cloud: Cloud) {
        clouds.remove(cloud)
        cloud.loc?.let(::remove)
    }

    private fun addSnakeling(spot: Spot) {
        val magic = world.randomDouble() < ZulrahRules.SNAKELING_MAGIC_CHANCE
        val npc = spawn(if (magic) NPC_SNAKELING_MAGIC else NPC_SNAKELING_MELEE, tile(spot.x, spot.z)) ?: return
        animate(npc, ANIM_SNAKELING_SPAWN)
        sound(797)
        npc.facePawn(player)
        snakelings += Snakeling(npc, magic, ZulrahRules.SNAKELING_LIFE_TICKS, tick + ZulrahRules.SNAKELING_WAKE_TICKS)
    }

    private fun tickSnakelings() {
        for (snakeling in snakelings.toList()) {
            val npc = snakeling.npc
            if (!alive(npc)) { snakelings.remove(snakeling); continue }
            if (--snakeling.left <= 0) { kill(snakeling); continue }
            if (player.isDead() || snakeling.left > ZulrahRules.SNAKELING_LIFE_TICKS - ZulrahRules.SNAKELING_WAKE_TICKS) continue
            npc.facePawn(player)
            val reaches = if (snakeling.magic) {
                distance(npc) in 1..ZulrahRules.SNAKELING_MAGIC_RANGE && world.collision.raycast(npc.tile, player.tile, projectile = true)
            } else distance(npc) > 0 && meleeReach(npc)
            if (!reaches) { chase(npc); continue }
            npc.stopMovement()
            if (tick < snakeling.nextAttack) continue
            snakeling.nextAttack = tick + ZulrahRules.SNAKELING_SPEED
            animate(npc, ANIM_SNAKELING_ATTACK)
            if (snakeling.magic) {
                shoot(npc, player, SNAKELING_SPELL)
                sound(224)
                sound(794, SNAKELING_SPELL.end)
                attack(npc, CombatClass.MAGIC, ZulrahRules.SNAKELING_MAGIC_MAX, ZulrahRules.landTicks(SNAKELING_SPELL.end)) { Venom.envenom(player) }
            } else {
                sound(794)
                attack(npc, CombatClass.MELEE, ZulrahRules.SNAKELING_MELEE_MAX, 0) { Venom.envenom(player) }
            }
        }
    }

    private fun kill(snakeling: Snakeling) {
        snakelings.remove(snakeling)
        if (alive(snakeling.npc)) snakeling.npc.hit(snakeling.npc.getCurrentLifepoints())
    }

    // ------------------------------------------------------------------ the end

    /** Its clouds and snakelings go with it; the loot and the way out follow in the plugin's death hook. */
    override fun onNpcDeath(npc: Npc) {
        if (npc !== zulrah || stage != Stage.FIGHT) return
        stage = Stage.WON
        actions.clear()
        clouds.toList().forEach(::removeCloud)
        for (snakeling in snakelings.toList()) {
            BossIds.npc(NPC_SNAKELING_DEAD)?.let { snakeling.npc.setTransmogId(it) }
            kill(snakeling)
        }
        BossRecords.finish(player, ARENA.key, duration)
    }

    fun openExit() { exitScroll = place(LOC_EXIT, freeTileBeside()) }

    companion object {
        /** Where a tail hit drops a player who stood on [from]: up to [knockback] tiles east, never onto or through a closed tile. */
        fun tailLanding(collision: gg.rsmod.game.model.collision.CollisionManager, from: Tile, knockback: Int): Tile {
            var landing = from
            for (i in 0 until knockback) {
                if (!collision.canStep(landing, Direction.EAST)) break
                landing = landing.step(Direction.EAST)
            }
            return landing
        }

        const val START_X = 2268
        const val START_Z = 3068
        /** OSRS: the pier of Zul-Andra, beside the sacrificial boat. */
        val PIER = Tile(2213, 3056)
        val ZUL_ANDRA = Tile(2196, 3056)
        val ARENA = BossArena("zulrah", originX = 2240, originZ = 3040, chunksX = 7, chunksZ = 7, exit = PIER)

        const val NPC_SNAKELING_MELEE = 2045
        const val NPC_SNAKELING_MAGIC = 2046
        const val NPC_SNAKELING_DEAD = 2047
        const val NPC_PRIESTESS = 2033
        const val LOC_CLOUD = 11700
        const val LOC_EXIT = 11701
        /** The boat as it lies there for a player who may use it (10068 follows an OSRS varbit): Board, Quick-Board. */
        const val LOC_BOAT = 46242

        const val ANIM_ATTACK = 5069
        const val ANIM_SPAWN = 5071
        const val ANIM_DIVE = 5072
        const val ANIM_RISE = 5073
        const val ANIM_TAIL_LEFT = 5806
        const val ANIM_TAIL_RIGHT = 5807
        const val ANIM_SNAKELING_ATTACK = 1741
        const val ANIM_SNAKELING_SPAWN = 2413
        /** The classic knock-back, the same sequence in both caches. */
        const val ANIM_KNOCKBACK = 1157
        const val SOUND_RISE = 2496
        const val SOUND_TAIL = 2720

        val RANGED = Flight(1044, start = 40, end = 90, from = 92, to = 12)
        val MAGIC = Flight(1046, start = 40, end = 90, from = 92, to = 12)
        val CLOUD_FIRST = Flight(1045, start = 40, end = 90, from = 92, to = 5)
        val CLOUD_SECOND = Flight(1045, start = 45, end = 120, from = 92, to = 5, angle = 10)
        val SNAKELING_ORB = Flight(1047, start = 40, end = 120, from = 92, to = 5)
        val SNAKELING_SPELL = Flight(1230, start = 10, end = 30, from = 15, to = 16, progress = 92)

        /** Everything the fight needs from the import; until it is there the boat does not leave. */
        fun ready() = BossIds.ready(
            npcs = listOf(2042, 2043, 2044, NPC_SNAKELING_MELEE, NPC_SNAKELING_MAGIC),
            regions = ARENA.regions, locs = listOf(LOC_CLOUD, LOC_EXIT),
            seqs = listOf(ANIM_ATTACK, ANIM_SPAWN, ANIM_DIVE, ANIM_RISE, ANIM_TAIL_LEFT, ANIM_TAIL_RIGHT),
            spots = listOf(1044, 1045, 1046, 1047, 1230))

        /** Wiki: free below 50 Zulrah kills, 100,000 coins from then on. */
        const val FEE = 100_000
        const val FREE_KILLS = 50
        fun kills(player: Player): Int = BossIds.npc(2042)?.let { KillCounts.ofNpcs(player, intArrayOf(it)) } ?: 0
        fun fee(kills: Int) = if (kills < FREE_KILLS) 0 else FEE
        val PRIESTESS = BossRetrieval.Holder("zulrah",
            place = "Zul-Andra, with Priestess Zul-Gwenwynig",
            message = "Priestess Zul-Gwenwynig has retrieved some of your items. You can collect them from her at the pier in Zul-Andra.",
            reminder = "Priestess Zul-Gwenwynig is holding some of your items. You can collect them from her at the pier in Zul-Andra.",
            fee = { player -> fee(kills(player)) })
    }
}
