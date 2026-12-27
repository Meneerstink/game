package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.MovementQueue
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.content.combat.canEngageCombat
import java.lang.ref.WeakReference

/**
 * QUEENS-2712 (owner 2026-12-27: "voor 1 pet wil ik dat ze nog een kleine pet er achteraan lopen haha kan dat?", then the Creeping hand, the grey
 * bulldog pup and the Little Parasite): the little one behind a pet. Only something to look at: no options, no hitpoints that matter, never a
 * second follower. It walks where its pet walked, one tile behind, and is gone the moment the pet is, however that went.
 *
 * And the skeletons of Lil' Spooky Queen ("een queen met doodskop die skeletten spawnt en zweeft dat vind ik uniek"): [raise].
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
    private const val LOST = 6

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
        val npc = decoration(owner, id, Familiar.placementTile(owner, id))
        owner.world.spawn(npc)
        pet.attr[COMPANION] = WeakReference(npc)
        npc.attr[TRAIL] = ArrayDeque(listOf(pet.tile))
        npc.facePawn(pet)
        owner.world.queue {
            while (owner.isOnline && Pets.current(owner) === pet && !pet.isDead()) {
                follow(npc, pet)
                wait(1)
            }
            owner.world.remove(npc)
        }
    }

    private fun follow(
        npc: Npc,
        pet: Npc,
    ) {
        val trail = npc.attr[TRAIL] ?: return
        if (trail.lastOrNull() != pet.tile) trail.addLast(pet.tile)
        if ((npc.attr[POUNCING] ?: 0) > npc.world.currentCycle) return
        npc.facePawn(pet)
        while (trail.size > 1 && trail.first() == npc.tile) trail.removeFirst()
        val behind = trail.first()
        if (npc.tile.height != pet.tile.height || !npc.tile.isWithinRadius(pet.tile, LOST)) {
            npc.movementQueue.clear()
            npc.teleportNpc(behind)
            while (trail.size > 1) trail.removeFirst()
            return
        }
        if (trail.size == 1) return
        val steps = trail.take(if (trail.size > 2) 2 else 1)
        npc.movementQueue.clear()
        steps.forEach { npc.movementQueue.addStep(it, if (steps.size > 1) MovementQueue.StepType.FORCED_RUN else MovementQueue.StepType.FORCED_WALK, detectCollision = false) }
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
        npc.teleportNpc(target.tile)
        npc.facePawn(target)
        if (kind.pounce >= 0) npc.animate(kind.pounce, priority = true)
        if (kind.sound >= 0) FamiliarAudio.play(owner, kind.sound, at = target.tile)
        // Back along the shortest way: the old trail lies behind him.
        npc.attr[TRAIL] = ArrayDeque(listOf(pet.tile))
    }

    // ---- the skeletons ----

    const val SKELETONS = 3
    private const val SKELETON_ATTACK = 5485
    private const val SKELETON_DEATH = 5491
    private val AROUND = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, 1 to 1, -1 to 1, 1 to -1)

    /** Up to [SKELETONS] of them climb out of the ground around [target]; each strikes once ([strike]) and falls apart. */
    fun raise(
        owner: Player,
        pet: Npc,
        target: Pawn,
        strike: () -> Unit,
    ) {
        val id = PetShapes.form("skeleton") ?: return
        val world = owner.world
        val size = target.getSize().coerceAtLeast(1)
        val tiles =
            AROUND.map { (x, z) -> target.tile.transform(if (x > 0) size else x, if (z > 0) size else z) }
                .filter { !world.collision.isClipped(it) }.take(SKELETONS).ifEmpty { listOf(target.tile) }
        val risen = tiles.map { decoration(owner, id, it) }
        risen.forEach {
            world.spawn(it)
            it.facePawn(target)
            it.animate(PetShapes.motion("skeleton_rise") ?: -1, priority = true)
        }
        FamiliarAudio.play(owner, Sfx.SUMMON_ZOMBIE, at = target.tile)
        world.queue {
            wait(2)
            for (skeleton in risen) {
                skeleton.animate(SKELETON_ATTACK, priority = true)
                if (owner.isOnline && Pets.current(owner) === pet && !pet.isDead() && pet.canEngageCombat(target) && skeleton.tile.isWithinRadius(target.tile, size + 1)) strike()
                wait(1)
            }
            wait(1)
            risen.forEach { it.animate(SKELETON_DEATH, priority = true) }
            wait(3)
            risen.forEach { world.remove(it) }
        }
    }
}
