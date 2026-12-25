package gg.rsmod.plugins.content.activity.evil_tree

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.ForcedMovement
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.TestClock
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.skills.summoning.SummoningBoosts
import gg.rsmod.plugins.content.skills.woodcutting.AxeType
import java.util.concurrent.TimeUnit

/**
 * The Evil Tree event, taken over from the donor Void-634 (`content/activity/evil_tree/EvilTree.kt`): a seedling sprouts somewhere
 * in the world, players nurture it (Farming) until it turns evil, then chop it (Woodcutting), chop its roots for kindling and burn
 * that against the trunk (Firemaking). Lightning halves what is left after 10 and 20 minutes and fells it after 30.
 */
object EvilTree {
    const val TICK = 10
    const val STARTUP_TICKS = 200
    /** The donor's default: the next tree two hours after this one fell. */
    const val RESPAWN_TICKS = 12_000
    const val GROWTH_TICKS = 100
    const val DAILY_TREES = 2
    const val DAILY_KINDLING = 200
    const val REWARD_VARBIT = 1542
    val LEPRECHAUN = 418
    val LEPRECHAUN_PANIC = 419
    /** Seedling, sapling, large sapling (1x1, in the middle), then young tree and large young tree (3x3). */
    val SAPLINGS = listOf(11391, 11392, 11393, 11394, 11395)

    private const val ROOT_RESPAWN_TICKS = 100
    private const val DEATH_TICKS = 20
    private const val LIGHTNING_TICKS = 1000
    private const val LIGHTNING_STRIKES = 3
    private const val FIRE_TICKS = 100
    private const val STUN_TICKS = 2
    private const val ANIM_NURTURE = 1132
    private const val ANIM_KNOCK_BACK = 6999
    private const val GFX_ROOT = 314
    private const val GFX_STUN = 80

    class Root(val obj: GameObject, var life: Int)

    var type = EvilTreeType.NORMAL; private set
    var place: EvilTreePlace? = null; private set
    var tile: Tile? = null; private set
    var obj: GameObject? = null; private set
    var health = 0; private set
    /** Unique over restarts: a player's daily count remembers which tree it was. */
    var spawnId = 0; private set
    var stage = 0; private set
    var grown = false; private set
    var dead = false; private set
    val roots = HashMap<EvilRoot, Root>()
    val fires = HashMap<EvilFire, Int>()
    private var leprechaun: Npc? = null
    private var growth = 0
    private var growthDelay = 0
    private var rootDelay = 0
    private var deathDelay = 0
    private var grownFor = 0
    private var strikes = 0
    private val noticed = HashSet<String>()

    val active: Boolean get() = tile != null
    val alive: Boolean get() = active && grown && !dead
    val sapling: Boolean get() = active && !grown && !dead
    val centre: Tile? get() = tile?.transform(1, 1)

    fun isTree(other: GameObject): Boolean = active && other === obj

    // ------------------------------------------------------------------------------------------------------------ event

    fun spawn(
        world: World,
        type: EvilTreeType = EvilTreeType.values()[world.random(EvilTreeType.values().size - 1)],
        place: EvilTreePlace = EvilTreePlace.values()[world.random(EvilTreePlace.values().size - 1)],
        at: Tile = place.tiles[world.random(place.tiles.size - 1)],
    ) {
        clear(world)
        this.type = type
        this.place = place
        tile = at
        spawnId = maxOf(spawnId + 1, (TestClock.millis() / 1000).toInt())
        displace(world)
        setLoc(world, SAPLINGS[0], centre!!)
        val npc = Npc(LEPRECHAUN, at.transform(-1, -1), world)
        npc.respawnOverride = false
        world.spawn(npc)
        leprechaun = npc
        world.timers[EvilTreeTimer] = TICK
        world.players.forEach { it.message("<col=990000>An evil tree has begun to sprout ${place.hint}.</col>") }
    }

    fun clear(world: World) {
        world.timers.remove(EvilTreeTimer)
        clearRoots(world)
        clearFires(world)
        obj?.let { world.remove(it) }
        leprechaun?.let { world.remove(it) }
        leprechaun = null
        obj = null
        tile = null
        place = null
        health = 0; stage = 0; growth = 0; growthDelay = 0; rootDelay = 0; deathDelay = 0; grownFor = 0; strikes = 0
        grown = false
        dead = false
        noticed.clear()
    }

    /** Every [TICK] ticks. */
    fun tick(world: World) {
        if (!active) return
        if (dead) {
            deathDelay -= TICK
            if (deathDelay <= 0) setLoc(world, type.stump, tile!!) else world.timers[EvilTreeTimer] = TICK
            return
        }
        world.timers[EvilTreeTimer] = TICK
        if (!grown) {
            notice(world)
            growthDelay += TICK
            if (growthDelay >= GROWTH_TICKS) {
                growthDelay = 0
                addGrowth(world)
            }
            return
        }
        if (fires.isNotEmpty()) {
            damage(world, fires.size)
            if (dead) return
            val out = fires.filterValues { it <= TICK }.keys
            fires.replaceAll { _, left -> left - TICK }
            if (out.isNotEmpty()) {
                out.forEach { removeFire(world, it) }
                syncFires(world)
            }
        }
        rootDelay += TICK
        if (rootDelay >= ROOT_RESPAWN_TICKS) {
            rootDelay = 0
            val free = EvilRoot.values().filter { it !in roots }
            if (free.isNotEmpty()) spawnRoot(world, free[world.random(free.size - 1)])
        }
        grownFor += TICK
        lightning(world)
    }

    private fun lightning(world: World) {
        if (strikes >= LIGHTNING_STRIKES || grownFor < (strikes + 1) * LIGHTNING_TICKS) return
        strikes++
        val text = "A bolt of lightning strikes the evil tree!"
        leprechaun?.forceChat(text)
        near(world, 15).forEach { it.message("<col=990000>$text</col>") }
        if (strikes >= LIGHTNING_STRIKES) damage(world, health)
        else (health - (type.health shr strikes)).takeIf { it > 0 }?.let { damage(world, it) }
    }

    /** Roots shoot out of the ground around a sprouting sapling, once per player per tree. */
    private fun notice(world: World) {
        near(world, 8).filter { noticed.add(it.username) }.forEach {
            world.spawn(gg.rsmod.game.model.TileGraphic(Tile(it.tile), GFX_ROOT, 0))
            it.forceChat("What was that?")
        }
    }

    private fun addGrowth(world: World) {
        growth++
        if (growth < type.seedHealth) return
        growth = 0
        stage++
        when (stage) {
            1, 2 -> setLoc(world, SAPLINGS[stage], centre!!)
            3 -> {
                displace(world)
                setLoc(world, SAPLINGS[stage], tile!!)
            }
            4 -> setLoc(world, SAPLINGS[stage], tile!!)
            else -> {
                mature(world)
                return
            }
        }
        leprechaun?.forceChat("Whoa!")
    }

    /** The young tree turns evil: roots on all four sides. */
    fun mature(world: World) {
        if (!sapling) return
        displace(world)
        grown = true
        health = type.health
        setLoc(world, type.full, tile!!)
        leprechaun?.setTransmogId(LEPRECHAUN_PANIC)
        leprechaun?.forceChat("It's alive!")
        EvilRoot.values().forEach { spawnRoot(world, it) }
    }

    fun damage(world: World, amount: Int) {
        if (!alive) return
        health = (health - amount).coerceAtLeast(0)
        if (health > 0) {
            val loc = type.locFor(health)
            if (obj?.id != loc) setLoc(world, loc, tile!!)
            return
        }
        dead = true
        clearRoots(world)
        clearFires(world)
        leprechaun?.setTransmogId(LEPRECHAUN)
        setLoc(world, type.dying, tile!!)
        deathDelay = DEATH_TICKS
        world.timers[EvilTreeTimer] = TICK
        world.timers[EvilTreeSpawnTimer] = RESPAWN_TICKS
    }

    private fun setLoc(world: World, id: Int, at: Tile) {
        obj?.let { world.remove(it) }
        val new = DynamicObject(id, 10, 0, Tile(at))
        world.spawn(new)
        obj = new
    }

    private fun near(world: World, radius: Int): List<Player> {
        val c = centre ?: return emptyList()
        return world.players.entries.filterNotNull().filter { it.tile.height == c.height && it.tile.isWithinRadius(c, radius) }
    }

    // ------------------------------------------------------------------------------------------------------------ roots

    private fun spawnRoot(world: World, root: EvilRoot) {
        val sw = tile ?: return
        val at = sw.transform(root.dx, root.dz)
        val id = spawnId
        val burst = DynamicObject(root.burst, 10, root.rot, at)
        world.spawn(burst)
        near(world, 4).filter { it.tile.isWithinRadius(at, 1) }.forEach {
            it.message("You dive out of the way as a new root bursts from the ground.")
            knockAway(it)
        }
        world.queue {
            wait(2)
            world.remove(burst)
            if (alive && spawnId == id && root !in roots) {
                val settled = DynamicObject(root.loc, 10, root.rot, at)
                world.spawn(settled)
                roots[root] = Root(settled, world.random(3..7))
            }
        }
    }

    private fun clearRoots(world: World) {
        roots.values.forEach { world.remove(it.obj) }
        roots.clear()
    }

    /** Anyone standing where the tree grows is moved out of the way. */
    private fun displace(world: World) {
        val sw = tile ?: return
        near(world, 1).forEach { p ->
            if (inTrunk(p.tile, sw)) slide(p, outside(p.tile, sw) { world.collision.isClipped(it) } ?: return@forEach, p.tile)
        }
    }

    private fun ring(sw: Tile): List<Tile> =
        (-1..3).flatMap { x -> (-1..3).map { z -> x to z } }.filter { (x, z) -> x !in 0..2 || z !in 0..2 }.map { (x, z) -> sw.transform(x, z) }

    fun inTrunk(at: Tile, sw: Tile): Boolean = at.x in sw.x..sw.x + 2 && at.z in sw.z..sw.z + 2

    /** The closest free tile round the trunk that no root takes. */
    fun outside(from: Tile, sw: Tile, blocked: (Tile) -> Boolean): Tile? =
        ring(sw).filter { at -> EvilRoot.values().none { at.sameAs(sw.transform(it.dx, it.dz)) } && !blocked(at) }.minByOrNull { it.getDistance(from) }

    /** One tile away from the trunk, and dazed for a moment. */
    private fun knockAway(player: Player) {
        val c = centre ?: return
        val sw = tile ?: return
        // Still in the trunk (he tended the sapling): this push replaces the one of [displace], so it has to bring him out as well.
        if (inTrunk(player.tile, sw)) {
            slide(player, outside(player.tile, sw) { player.world.collision.isClipped(it) } ?: return, c, dazed = true)
            return
        }
        val dx = Integer.signum(player.tile.x - c.x)
        val dz = Integer.signum(player.tile.z - c.z)
        val way =
            listOf(dx to dz, dx to 0, 0 to dz).mapNotNull { (x, z) -> COMPASS.firstOrNull { it.getDeltaX() == x && it.getDeltaZ() == z } }
                .firstOrNull { player.world.collision.canStep(player.tile, it) }
        slide(player, way?.let { player.tile.step(it) } ?: Tile(player.tile), c, dazed = true)
    }

    private fun slide(player: Player, to: Tile, face: Tile, dazed: Boolean = false) {
        val from = Tile(player.tile)
        player.resetInteractions()
        player.stopMovement()
        player.queue(TaskPriority.STRONG) {
            if (dazed) {
                player.animate(ANIM_KNOCK_BACK)
                player.graphic(GFX_STUN, 124)
            }
            if (!to.sameAs(from)) {
                val way = COMPASS.firstOrNull { it.getDeltaX() == Integer.signum(face.x - to.x) && it.getDeltaZ() == Integer.signum(face.z - to.z) } ?: Direction.SOUTH
                player.forceMove(this, ForcedMovement.of(from, to, clientDuration1 = 0, clientDuration2 = 60, directionAngle = way.angle, lockState = LockState.FULL))
            }
            if (dazed) {
                player.lock = LockState.FULL
                wait(STUN_TICKS)
                player.unlock()
            }
        }
    }

    /** A settled root within one tile throws anyone who works on the trunk off it. */
    private fun swept(player: Player): Boolean {
        val c = centre ?: return false
        if (!player.tile.isWithinRadius(c, 2) || roots.values.none { player.tile.isWithinRadius(it.obj.tile, 1) }) return false
        knockAway(player)
        return true
    }

    // ------------------------------------------------------------------------------------------------------------ player actions

    suspend fun nurture(task: QueueTask, player: Player, target: GameObject) {
        if (!isTree(target) || !sapling) return
        if (player.skills.getCurrentLevel(Skills.FARMING) < type.farming) {
            player.message("You need a Farming level of ${type.farming} to help this sapling grow.")
            return
        }
        if (!EvilTreeDaily.interact(player)) return
        player.filterableMessage("You begin tending to the sapling.")
        val id = spawnId
        // The three stages stand on the middle tile and the two young trees fill 3x3, so growing into the young tree ends the action.
        while (sapling && spawnId == id) {
            player.animate(ANIM_NURTURE)
            task.wait(3)
            if (!sapling || spawnId != id) break
            player.addXp(Skills.FARMING, type.nurtureXp / type.seedHealth)
            addGrowth(player.world)
        }
        player.animate(Anims.RESET)
    }

    suspend fun chop(task: QueueTask, player: Player, target: GameObject) {
        if (!isTree(target) || !ready(player)) return
        val id = spawnId
        while (alive && spawnId == id) {
            if (swept(player)) return
            if (swing(task, player) && alive && spawnId == id) {
                player.addXp(Skills.WOODCUTTING, type.treeXp, checkBrawlingGloves = true)
                damage(player.world, 1)
            }
        }
        player.animate(Anims.RESET)
    }

    suspend fun chopRoot(task: QueueTask, player: Player, target: GameObject) {
        val (side, root) = roots.entries.firstOrNull { it.value.obj === target }?.toPair() ?: return
        if (!ready(player)) return
        while (alive && roots[side] === root) {
            if (player.inventory.isFull && !player.inventory.contains(Items.EVIL_TREE_KINDLING)) {
                player.message("Your inventory is too full to hold any more kindling.")
                break
            }
            if (!swing(task, player) || roots[side] !== root) continue
            player.addXp(Skills.WOODCUTTING, type.rootXp, checkBrawlingGloves = true)
            player.inventory.add(Items.EVIL_TREE_KINDLING, 1)
            if (--root.life <= 0) {
                roots.remove(side)
                player.world.remove(root.obj)
            }
        }
        player.animate(Anims.RESET)
    }

    /** One swing of the best hatchet, 4 ticks like every other tree. */
    private suspend fun swing(task: QueueTask, player: Player): Boolean {
        val axe = hatchet(player) ?: return false
        player.animate(axe.animation, idleOnly = true)
        task.wait(4)
        val tree = type.chance
        return interpolate((tree.lowChance * axe.ratio).toInt(), (tree.highChance * axe.ratio).toInt(),
            SummoningBoosts.effectiveLevel(player, Skills.WOODCUTTING)) > RANDOM.nextInt(255)
    }

    private fun hatchet(player: Player): AxeType? =
        AxeType.values.reversed().firstOrNull {
            player.skills.getMaxLevel(Skills.WOODCUTTING) >= it.level && (player.equipment.contains(it.item) || player.inventory.contains(it.item))
        }

    private fun ready(player: Player): Boolean {
        if (!alive) return false
        if (hatchet(player) == null) {
            player.message("You need a hatchet to chop down this tree.")
            player.message("You do not have a hatchet which you have the Woodcutting level to use.")
            return false
        }
        if (player.skills.getCurrentLevel(Skills.WOODCUTTING) < type.level) {
            player.message("You need a Woodcutting level of ${type.level} to chop this evil tree.")
            return false
        }
        return EvilTreeDaily.interact(player)
    }

    /** The side or corner of the trunk [at] stands on. */
    fun fireSpot(at: Tile): EvilFire? {
        val sw = tile ?: return null
        val dx = if (at.x < sw.x) -1 else if (at.x > sw.x + 2) 1 else 0
        val dz = if (at.z < sw.z) -1 else if (at.z > sw.z + 2) 1 else 0
        // Along a side the outer tiles light the corner fires, the middle one the fire of that side.
        val x = if (dx != 0) dx else Integer.signum(at.x - sw.x - 1)
        val z = if (dz != 0) dz else Integer.signum(at.z - sw.z - 1)
        return EvilFire.values().firstOrNull { it.side.getDeltaX() == x && it.side.getDeltaZ() == z }
    }

    suspend fun light(task: QueueTask, player: Player, target: GameObject) {
        if (!isTree(target) || !alive) return
        if (player.skills.getCurrentLevel(Skills.FIREMAKING) < type.level) {
            player.message("You need a Firemaking level of ${type.level} to set fire to this evil tree.")
            return
        }
        if (!player.inventory.contains(Items.TINDERBOX_590)) {
            player.message("You need a tinderbox in order to light a fire.")
            return
        }
        if (!player.inventory.contains(Items.EVIL_TREE_KINDLING)) {
            player.message("You don't have any kindling to burn.")
            return
        }
        if (!EvilTreeDaily.interact(player)) return
        val spot = fireSpot(player.tile) ?: return
        if (spot in fires) {
            player.message("That part of the tree is already on fire!")
            return
        }
        if (swept(player)) return
        val id = spawnId
        player.message("You crouch to light the kindling.")
        player.animate(Anims.LIGHT_FIRE)
        task.wait(4)
        player.animate(Anims.RESET)
        if (!alive || spawnId != id) return
        if (spot in fires) {
            player.message("That part of the tree is already on fire!")
            return
        }
        if (!player.inventory.remove(Items.EVIL_TREE_KINDLING, 1, assureFullRemoval = true).hasSucceeded()) return
        player.addXp(Skills.FIREMAKING, type.burnXp)
        addFire(player.world, spot)
    }

    fun percentLeft(): Int = health * 100 / type.health

    fun inspectText(): String {
        val need = "A Woodcutting and Firemaking level of at least ${type.level} is required to interact with"
        return if (sapling) "This is going to be an ${type.label.replaceFirstChar { it.lowercase() }}. $need it and the surrounding roots."
        else "$need this tree and the surrounding roots.<br>There is ${percentLeft()}% of this tree left."
    }

    // ------------------------------------------------------------------------------------------------------------ fires

    private val fireObjects = HashMap<EvilFire, GameObject>()

    private fun addFire(world: World, spot: EvilFire) {
        val sw = tile ?: return
        val fire = DynamicObject(spot.loc, spot.type, spot.rot, sw.transform(spot.dx, spot.dz))
        world.spawn(fire)
        fireObjects[spot] = fire
        fires[spot] = FIRE_TICKS
        syncFires(world)
    }

    private fun removeFire(world: World, spot: EvilFire) {
        fires.remove(spot)
        fireObjects.remove(spot)?.let { world.remove(it) }
    }

    private fun clearFires(world: World) {
        if (fires.isEmpty()) return
        fires.keys.toList().forEach { removeFire(world, it) }
        syncFires(world)
    }

    private fun syncFires(world: World) = world.players.forEach { syncFires(it) }

    /** The client draws a fire only while its varbit is 1; also run at login. */
    fun syncFires(player: Player) {
        EvilFire.values().forEach { fire ->
            val lit = if (fire in fires) 1 else 0
            if (player.getVarbit(fire.varbit) != lit) player.setVarbit(fire.varbit, lit)
        }
    }

    private val COMPASS =
        listOf(Direction.NORTH, Direction.NORTH_EAST, Direction.EAST, Direction.SOUTH_EAST, Direction.SOUTH, Direction.SOUTH_WEST, Direction.WEST, Direction.NORTH_WEST)
}

/** The daily limits: 2 trees and 200 kindling a day. */
object EvilTreeDaily {
    /** "day:trees:kindling:spawnId" */
    private val DAILY = AttributeKey<String>("evil_tree_daily")

    private fun read(player: Player): IntArray {
        val now = TimeUnit.MILLISECONDS.toDays(TestClock.millis()).toInt()
        val parts = player.attr[DAILY]?.split(':')?.mapNotNull { it.toIntOrNull() }
        return if (parts != null && parts.size == 4 && parts[0] == now) parts.toIntArray() else intArrayOf(now, 0, 0, parts?.getOrNull(3) ?: 0)
    }

    private fun write(player: Player, v: IntArray) {
        player.attr[DAILY] = v.joinToString(":")
    }

    fun kindlingLeft(player: Player): Int = (EvilTree.DAILY_KINDLING - read(player)[2]).coerceAtLeast(0)

    fun handIn(player: Player, amount: Int) = write(player, read(player).also { it[2] += amount })

    /** Counts the current tree the first time this player helps with it; false = already two trees today. */
    fun interact(player: Player): Boolean {
        val v = read(player)
        if (v[3] == EvilTree.spawnId) return true
        if (v[1] >= EvilTree.DAILY_TREES) {
            player.message("You've already helped with as many evil trees as you can today.")
            return false
        }
        v[1]++
        v[3] = EvilTree.spawnId
        write(player, v)
        player.setVarbit(EvilTree.REWARD_VARBIT, 1)
        return true
    }
}

/** The leprechaun beside the tree: tools, and the reward for the kindling. */
object EvilTreeRewards {
    fun hasMagic(player: Player): Boolean = player.timers.has(EvilTreeMagicTimer)

    /** Coins and noted logs for [handIn] kindling of a [type] tree; [pick] chooses between the logs. */
    fun reward(type: EvilTreeType, handIn: Int, pick: Int = 0): List<Pair<Int, Int>> {
        val (log, full) = type.logs[pick % type.logs.size]
        return listOf(Items.COINS_995 to type.coins * handIn / EvilTree.DAILY_KINDLING, (log + 1) to full * handIn / EvilTree.DAILY_KINDLING).filter { it.second > 0 }
    }

    suspend fun claim(task: QueueTask, player: Player) {
        if (!EvilTree.active) {
            task.chatNpc("There's no evil tree about just now.", npc = EvilTree.LEPRECHAUN)
            return
        }
        val type = EvilTree.type
        if (player.skills.getMaxLevel(Skills.WOODCUTTING) < type.level) {
            player.message("You need a Woodcutting level of ${type.level} to claim a reward from this evil tree.")
            return
        }
        val handIn = minOf(player.inventory.getItemCount(Items.EVIL_TREE_KINDLING), EvilTreeDaily.kindlingLeft(player))
        if (handIn <= 0) {
            task.chatNpc("Yez've no kindling for me to be tradin' today.", npc = EvilTree.LEPRECHAUN)
            return
        }
        val rewards = reward(type, handIn, player.world.random(type.logs.size - 1))
        // The whole payout is tried on a copy first, so kindling is never taken for a reward that does not fit.
        val copy = gg.rsmod.game.model.container.ItemContainer(player.inventory)
        copy.remove(Items.EVIL_TREE_KINDLING, handIn)
        if (rewards.any { (item, amount) -> copy.add(item, amount, assureFullInsertion = true).hasFailed() }) {
            task.messageBox("You don't have enough inventory space to claim your reward.")
            return
        }
        if (!player.inventory.remove(Items.EVIL_TREE_KINDLING, handIn, assureFullRemoval = true).hasSucceeded()) return
        rewards.forEach { (item, amount) -> player.inventory.add(item, amount, assureFullInsertion = true) }
        EvilTreeDaily.handIn(player, handIn)
        player.setVarbit(EvilTree.REWARD_VARBIT, 0)
        val ticks = type.buffMinutes * 100 * handIn / EvilTree.DAILY_KINDLING
        if (ticks > 0) {
            player.timers[EvilTreeMagicTimer] = ticks + if (hasMagic(player)) player.timers[EvilTreeMagicTimer] else 0
            player.message("You feel the evil tree's magic settle on you.")
        }
        task.messageBox("You hand over $handIn kindling and receive your reward.")
    }

    suspend fun lendTools(task: QueueTask, player: Player) {
        val missing = listOf(Items.BRONZE_HATCHET to "bronze hatchet", Items.TINDERBOX_590 to "tinderbox").filterNot { player.inventory.contains(it.first) }
        if (missing.isEmpty()) {
            task.chatNpc("Yez've got everythin' yez need already.", npc = EvilTree.LEPRECHAUN)
            return
        }
        if (player.inventory.freeSlotCount < missing.size) {
            task.chatNpc("Yez've no room for anythin' else.", npc = EvilTree.LEPRECHAUN)
            return
        }
        missing.forEach { player.inventory.add(it.first, 1) }
        task.chatNpc("Here yez go - mind yez don't lose 'em.", npc = EvilTree.LEPRECHAUN)
        task.messageBox("The leprechaun hands you a ${missing.joinToString(" and a ") { it.second }}.")
    }
}
