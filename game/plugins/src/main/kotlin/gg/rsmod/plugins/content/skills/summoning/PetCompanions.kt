package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.MovementQueue
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.game.model.path.MeleeReach
import gg.rsmod.plugins.content.combat.canEngageCombat
import gg.rsmod.plugins.content.combat.getCombatTarget
import java.lang.ref.WeakReference

/**
 * QUEENS-2712 (owner 2026-12-27: "voor 1 pet wil ik dat ze nog een kleine pet er achteraan lopen haha kan dat?", then the Creeping hand, the grey
 * bulldog pup and the Little Parasite): the little one behind a pet. Only something to look at: no options, no hitpoints that matter, never a
 * second follower. It walks where its pet walked, one tile behind, and is gone the moment the pet is, however that went.
 *
 * And the skeletons of the Witch, first called Queen of Bones ("een queen met doodskop die skeletten spawnt en zweeft dat vind ik uniek"): [raise].
 */
object PetCompanions {
    /** [form] = its row in pet_forms.tsv; [pounce] = the animation when it jumps on the enemy (-1 = it just stands there), with [sound]. */
    enum class Kind(
        val form: String,
        val pounce: Int,
        val sound: Int,
    ) {
        HAND("hand", 9125, -1),
        PUP("pup", -1, Sfx.PET_DOG_BARK),
        PARASITE("parasite", -1, -1),
    }

    private val COMPANION = AttributeKey<WeakReference<Npc>>()

    /** The tiles its pet has walked and it has not, oldest first; the last one is where the pet stands. */
    private val TRAIL = AttributeKey<ArrayDeque<Tile>>()

    /** Until this cycle it is at the enemy. */
    private val POUNCING = AttributeKey<Int>()
    private const val POUNCE_TICKS = 3

    /** Further behind than this it is simply there again. */
    internal const val LOST = 8

    /** The tile it tried to walk from, and how often. */
    private val STUCK = AttributeKey<Pair<Tile, Int>>()
    private const val STUCK_TICKS = 2

    fun of(pet: Npc): Npc? = pet.attr[COMPANION]?.get()

    private fun decoration(
        owner: Player,
        npc: Int,
        tile: Tile,
    ): Npc =
        Npc(owner, npc, tile, owner.world).also {
            it.publicOwner = true
            it.followsOwner = true
            it.ignoresEntityCollision = true
            it.respawnOverride = false
            // Nobody can click it; whatever hits a whole square leaves it alone too.
            it.hitModifier = { hit -> hit.hitmarks.forEach { mark -> mark.damage = 0 } }
        }

    /** [pet] came out: his little one with him, until he is gone. */
    fun appear(
        owner: Player,
        pet: Npc,
        kind: Kind,
    ) {
        val id = PetShapes.form(kind.form) ?: return
        val npc = decoration(owner, id, place(owner, pet))
        npc.smartPathfinding = true
        owner.world.spawn(npc)
        pet.attr[COMPANION] = WeakReference(npc)
        npc.attr[TRAIL] = ArrayDeque(listOf(pet.tile))
        npc.facePawn(pet)
        owner.world.queue {
            // Whatever goes wrong, it never stays behind alone.
            try {
                while (owner.isOnline && Pets.current(owner) === pet && !pet.isDead()) {
                    follow(owner, npc, pet)
                    wait(1)
                }
            } finally {
                owner.world.remove(npc)
            }
        }
    }

    /** What the little one does this cycle. */
    enum class Way { STAY, ALONG, BACK, WALK, JUMP }

    /**
     * [at] is where the pet stands now: every tile he walked over goes on [trail]. False when he did not walk there (Call Follower, a teleport of his
     * owner): the old trail is worth nothing then.
     */
    internal fun walked(
        trail: ArrayDeque<Tile>,
        at: Tile,
    ): Boolean {
        val last = trail.lastOrNull()
        if (last != null && last.sameAs(at)) return true
        if (last == null || last.height != at.height || !last.isWithinRadius(at, 2)) {
            trail.clear()
            trail.addLast(at)
            return false
        }
        // He ran: the tile in between too.
        if (!last.isWithinRadius(at, 1)) trail.addLast(last.transform((at.x - last.x).coerceIn(-1, 1), (at.z - last.z).coerceIn(-1, 1)))
        trail.addLast(at)
        while (trail.size > LOST + 2) trail.removeFirst()
        return true
    }

    /**
     * PETFIJN-2712 (owner 2026-12-27: "spawnen in elkaar", "bij t callen volgt het vliegje niet", "de crawling hand bugt met pathing"): the little one
     * at [from] belongs one tile behind its pet, the last of [trail], and never on the same one.
     */
    internal fun way(
        from: Tile,
        trail: List<Tile>,
        walked: Boolean,
    ): Way {
        val pet = trail.last()
        val near = from.height == pet.height && from.isWithinRadius(pet, 1)
        return when {
            from.sameAs(pet) -> if (trail.size > 1) Way.BACK else Way.WALK
            near -> Way.STAY
            !walked || from.height != pet.height || !from.isWithinRadius(pet, LOST) -> Way.JUMP
            trail.any { it.sameAs(from) } -> Way.ALONG
            else -> Way.WALK
        }
    }

    /** The free tile next to [pet] furthest from [front] (his owner, or who he fights): behind him. His own tile when he is walled in. */
    internal fun behind(
        collision: CollisionManager,
        pet: Tile,
        front: Tile,
    ): Tile =
        Direction.RS_ORDER.filter { collision.canStep(pet, it) }.map { pet.step(it) }.filter { !it.sameAs(front) }
            .maxByOrNull { (it.x - front.x) * (it.x - front.x) + (it.z - front.z) * (it.z - front.z) } ?: pet

    private fun place(
        owner: Player,
        pet: Npc,
    ): Tile = behind(owner.world.collision, pet.tile, pet.getCombatTarget()?.tile ?: owner.tile)

    private fun follow(
        owner: Player,
        npc: Npc,
        pet: Npc,
    ) {
        val trail = npc.attr[TRAIL] ?: return
        val walked = walked(trail, pet.tile)
        if (!walked) npc.attr.remove(POUNCING)
        if ((npc.attr[POUNCING] ?: 0) > npc.world.currentCycle) return
        npc.facePawn(pet)
        // Two cycles on the same tile without getting any nearer: something stands in between, so it is simply there again.
        val from = npc.attr[STUCK]?.takeIf { it.first.sameAs(npc.tile) }
        val way = way(npc.tile, trail, walked).let { if (it == Way.WALK && (from?.second ?: 0) >= STUCK_TICKS) Way.JUMP else it }
        if (way == Way.WALK) npc.attr[STUCK] = Tile(npc.tile) to (from?.second ?: 0) + 1 else npc.attr.remove(STUCK)
        if (way == Way.STAY) return
        npc.movementQueue.clear()
        when (way) {
            Way.JUMP -> npc.teleportNpc(place(owner, pet))
            Way.WALK -> npc.walkTo(place(owner, pet))
            // He turned round and stands on its tile: they change places.
            Way.BACK -> npc.movementQueue.addStep(trail[trail.size - 2], MovementQueue.StepType.FORCED_WALK, detectCollision = false)
            else -> {
                val ahead = trail.drop(trail.indexOfLast { it.sameAs(npc.tile) } + 1).dropLast(1)
                val type = if (ahead.size > 1) MovementQueue.StepType.FORCED_RUN else MovementQueue.StepType.FORCED_WALK
                ahead.take(2).forEach { npc.movementQueue.addStep(it, type, detectCollision = false) }
            }
        }
    }

    /** The little one of [pet] jumps on [target] for a moment. */
    fun pounce(
        owner: Player,
        pet: Npc,
        kind: Kind,
        target: Pawn,
    ) {
        val npc = of(pet) ?: return
        if (npc.tile.height != target.tile.height) return
        npc.attr[POUNCING] = npc.world.currentCycle + POUNCE_TICKS
        npc.movementQueue.clear()
        npc.teleportNpc(target.getCentreTile())
        npc.facePawn(target)
        if (kind.pounce >= 0) npc.animate(kind.pounce, priority = true)
        if (kind.sound >= 0) FamiliarAudio.play(owner, kind.sound, at = target.tile)
        // It walks back by itself: the old trail does not lead there from here.
        npc.attr[TRAIL] = ArrayDeque(listOf(pet.tile))
    }

    // ---- the skeletons ----

    const val SKELETONS = 3
    private const val SKELETON_ATTACK = 5485
    private const val SKELETON_DEATH = 5491
    private val AROUND = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, 1 to 1, -1 to 1, 1 to -1)

    /** Falling apart (5491) takes 120 client cycles, four ticks; one more on the ground. They were gone in the middle of it (owner 2026-12-28). */
    internal const val SKELETON_FALLS = 5

    /** Where they climb out: beside [target], nothing in between; only where there is no such tile on a free one near it. */
    internal fun graves(
        collision: CollisionManager,
        target: Tile,
        size: Int,
    ): List<Tile> {
        return beside(collision, target, size).take(SKELETONS).ifEmpty { listOf(target) }
    }

    /**
     * The free tiles round [target], the corners too. Of a big enemy the middle of each side (PET-SKELETTEN, owner 1-1, at the King Black Dragon: "soms
     * kijkt 1 ander kant op"): at its south-west corner they looked past it, each another way.
     */
    private fun around(
        collision: CollisionManager,
        target: Tile,
        size: Int,
    ): List<Tile> = AROUND.map { (x, z) -> target.transform(if (x > 0) size else if (x == 0) (size - 1) / 2 else x, if (z > 0) size else if (z == 0) (size - 1) / 2 else z) }.filter { !collision.isClipped(it) }

    /** Every tile beside [target] to hit him from, or where there is none every free one near him. */
    private fun beside(
        collision: CollisionManager,
        target: Tile,
        size: Int,
    ): List<Tile> {
        val free = around(collision, target, size)
        return free.filter { MeleeReach.bordersWithoutWall(collision, it, 1, 1, target, size, size) }.ifEmpty { free }
    }

    /**
     * Who goes where: each of the [skeletons] to the nearest of the [free] tiles that no other has yet. A fixed side for each made them run round an
     * enemy who walked away (SPELER-20261230-7: "zo chases ze hun enemy niet zo goed"). More of them than tiles: the rest share the last one.
     */
    internal fun sides(
        skeletons: List<Tile>,
        free: List<Tile>,
    ): List<Tile> {
        val left = free.toMutableList()
        return skeletons.map { from ->
            val nearest = left.minByOrNull { (it.x - from.x) * (it.x - from.x) + (it.z - from.z) * (it.z - from.z) } ?: free.lastOrNull() ?: from
            left.remove(nearest)
            nearest
        }
    }

    /**
     * PETWENS-2912: every so many ticks they all swing, and this many times; then they fall apart. PET-SKELETTEN (owner 1-1: "ze verdwijnen te snel"):
     * they fight for half a minute; the swings that can hurt stay the same three ([raise]).
     */
    internal const val SKELETON_SPEED = 4
    internal const val SKELETON_SWINGS = 12

    /** An enemy who keeps running is never beside them: after this many ticks they give up. */
    internal const val SKELETON_STAYS = 50

    /** Further away than this from their enemy they have lost him. */
    internal const val SKELETON_LOST = 10

    /** Further than this from her enemy the pet has left the fight (she teleported away with her owner): her skeletons go too. */
    internal const val PET_LEFT = 15

    /** Whether the pet at [pet] is still in the fight with an enemy at [enemy]. */
    internal fun stillThere(
        pet: Tile,
        enemy: Tile,
    ) = pet.height == enemy.height && pet.isWithinRadius(enemy, PET_LEFT)

    /** What a skeleton at [from] does to stay at its [place] beside the enemy: a step, or two when it is further behind. */
    internal fun pace(
        from: Tile,
        place: Tile,
    ): MovementQueue.StepType? =
        when {
            from.sameAs(place) -> null
            from.isWithinRadius(place, 1) -> MovementQueue.StepType.FORCED_WALK
            else -> MovementQueue.StepType.FORCED_RUN
        }

    /**
     * Up to [SKELETONS] of them climb out of the ground around [target], stay at him wherever he goes and swing [SKELETON_SWINGS] times.
     *
     * PETWENS-2912 (owner 29-12-2026: "skelletten ... despawnen veel te snel ze lijken ook niet goed mee te lopen wanneer ze hun enemy attacken",
     * SPELER-20261228 "skelletten van cold blooded pet chases niet"): they stood where they rose, swung once and were gone. The damage is what it
     * was: each skeleton can hurt him with one of its swings ([strike] true), a different one in every round; the others are only the movement.
     */
    fun raise(
        owner: Player,
        pet: Npc,
        target: Pawn,
        strike: (Boolean) -> Unit,
    ) {
        val id = PetShapes.form("skeleton") ?: return
        val world = owner.world
        val size = target.getSize().coerceAtLeast(1)
        val risen = graves(world.collision, target.tile, size).map { decoration(owner, id, it) }
        risen.forEach {
            it.smartPathfinding = true
            // Npc.cycle drops the facing of whoever is more than a tile from the south-west corner: beside a big monster that was most of them.
            it.attr[gg.rsmod.game.model.attr.HOLD_FACING_ATTR] = true
            world.spawn(it)
            it.facePawn(target)
            it.animate(PetShapes.motion("skeleton_rise") ?: -1, priority = true)
        }
        FamiliarAudio.play(owner, Sfx.SUMMON_ZOMBIE, at = target.tile)

        fun fighting() =
            owner.isOnline && Pets.current(owner) === pet && !pet.isDead() && !target.isDead() && present(target) && stillThere(pet.tile, target.tile)

        fun near(skeleton: Npc) = skeleton.tile.height == target.tile.height && skeleton.tile.isWithinRadius(target.getCentreTile(), size + SKELETON_LOST)
        world.queue {
            try {
                wait(RISE_TICKS)
                val swings = IntArray(risen.size)
                // One after the other, not all three in the same tick.
                val next = IntArray(risen.size) { it }
                var tick = 0
                while (tick < SKELETON_STAYS && swings.any { it < SKELETON_SWINGS } && fighting() && risen.any(::near)) {
                    // Behind one who walks on the corners will do: with the four straight sides only, two of the three ran from side to side.
                    val walks = target.hasMoveDestination()
                    val places = sides(risen.map { it.tile }, if (walks) around(world.collision, target.tile, size) else beside(world.collision, target.tile, size))
                    risen.forEachIndexed { index, skeleton ->
                        follow(skeleton, target, places[index], walks)
                        if (tick >= next[index] && swings[index] < SKELETON_SWINGS && reaches(skeleton, target) && pet.canEngageCombat(target)) {
                            skeleton.animate(SKELETON_ATTACK, priority = true)
                            // One of the swings of each can hurt him: the first one's first, the second one's second ...
                            strike(swings[index] == index)
                            swings[index]++
                            next[index] = tick + SKELETON_SPEED
                        }
                    }
                    wait(1)
                    tick++
                }
                risen.forEach {
                    it.movementQueue.clear()
                    it.animate(SKELETON_DEATH, priority = true)
                }
                wait(SKELETON_FALLS)
            } finally {
                risen.forEach { world.remove(it) }
            }
        }
    }

    /** Coming up out of the ground (skeleton_rise). */
    private const val RISE_TICKS = 2

    private fun present(target: Pawn) = if (target is Player) target.isOnline else target.index >= 0

    /** Beside him, or a step behind him while he walks on. */
    private fun reaches(
        skeleton: Npc,
        target: Pawn,
    ): Boolean {
        val size = target.getSize().coerceAtLeast(1)
        val dx = maxOf(target.tile.x - skeleton.tile.x, skeleton.tile.x - (target.tile.x + size - 1), 0)
        val dz = maxOf(target.tile.z - skeleton.tile.z, skeleton.tile.z - (target.tile.z + size - 1), 0)
        return skeleton.tile.height == target.tile.height && maxOf(dx, dz) in 1..2 &&
            (maxOf(dx, dz) <= 1 && MeleeReach.bordersWithoutWall(skeleton.world.collision, skeleton.tile, 1, 1, target.tile, size, size) || target.hasMoveDestination() && skeleton.world.collision.raycast(skeleton.tile, 1, 1, target.tile, size, size, projectile = false))
    }

    private fun follow(
        skeleton: Npc,
        target: Pawn,
        place: Tile,
        walks: Boolean,
    ) {
        if (skeleton.tile.height != target.tile.height) return
        skeleton.facePawn(target)
        val pace = pace(skeleton.tile, place)
        // Beside him already is good enough while he stands still: they do not change places all the time.
        val size = target.getSize().coerceAtLeast(1)
        if (pace == null || !walks && MeleeReach.bordersWithoutWall(skeleton.world.collision, skeleton.tile, 1, 1, target.tile, size, size)) {
            skeleton.movementQueue.clear()
            return
        }
        skeleton.movementQueue.clear()
        skeleton.walkTo(place, pace)
    }
}
