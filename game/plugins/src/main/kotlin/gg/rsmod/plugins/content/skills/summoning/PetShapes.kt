package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.api.cfg.Sfx
import java.io.File

/**
 * QUEENS-2712 (owner 2026-12-27: "pets zo eng mogelijk", "unieke mechanics"): the other shapes and the own movements of the four scary pets. The
 * ids are what `QueenPetTool` put in the cache: `pet_forms.tsv` (shape, npc) and `pet_stances.tsv` (movement, sequence).
 *
 *  - The Hopeless creature has three lives, as in A Soul's Bane: he dies, gets up again and is smaller each time ([life]).
 *  - The Ghost Queen fades away after her special; until she is back nothing can hurt her ([fade]).
 *  - The Fear reaper jumps at whoever looks at him ([scare]).
 */
object PetShapes {
    private const val FORMS = "pet_forms.tsv"
    private const val MOTIONS = "pet_stances.tsv"

    @Volatile
    private var forms: Map<String, Int> = emptyMap()

    @Volatile
    private var motions: Map<String, Int> = emptyMap()

    fun parse(lines: List<String>): Map<String, Int> =
        lines.filter { it.isNotBlank() && !it.startsWith("#") }.associate { it.split('\t').let { c -> c[0].trim() to c[1].trim().toInt() } }

    /** Both tables from the directory of the pet tables. */
    fun load(directory: File) {
        fun read(name: String) = File(directory, name).let { if (it.exists()) parse(it.readLines()) else emptyMap() }
        forms = read(FORMS)
        motions = read(MOTIONS)
    }

    fun form(key: String): Int? = forms[key]

    fun motion(key: String): Int? = motions[key]

    /** [pet] looks like [key] (his Upgraded one if he is); null = himself again. */
    internal fun show(
        pet: Npc,
        key: String?,
    ) {
        pet.setTransmogId(key?.let { form(if (Pets.isUpgradedNpc(pet.id)) "${it}_upgraded" else it) } ?: pet.id)
        // The client takes the level of the new shape, and a pet has none in the cache.
        BarrowsPets.combatLevel(pet.id)?.let { pet.setCombatLevel(it) }
    }

    // ---- the Hopeless creature ----

    private val LIFE = AttributeKey<Int>()

    /** Until this cycle he lies on the ground between two lives, and does not hit. */
    private val DOWN = AttributeKey<Int>()
    const val DOWN_TICKS = 3
    const val FALLS = 3827

    /** The life he is in with [hitpoints] of [max]: 1, 2 below two thirds, 3 below one third. */
    fun lifeOf(
        hitpoints: Int,
        max: Int,
    ): Int = if (hitpoints * 3 > max * 2) 1 else if (hitpoints * 3 > max) 2 else 3

    fun isDown(pet: Npc): Boolean = pet.attr[DOWN]?.let { it > pet.world.currentCycle } == true

    /** The life changed: he falls, and gets up smaller. A pet that healed grows back without falling. True when he just died once. */
    fun life(pet: Npc): Boolean {
        val now = lifeOf(pet.getCurrentLifepoints(), pet.getMaximumLifepoints())
        val before = pet.attr[LIFE]
        if (now == before) return false
        pet.attr[LIFE] = now
        val shape = listOf(null, "hopeless_second", "hopeless_third")[now - 1]
        if (before == null || now < before) {
            show(pet, shape)
            return false
        }
        pet.attr[DOWN] = pet.world.currentCycle + DOWN_TICKS
        pet.stopMovement()
        pet.animate(FALLS, priority = true)
        pet.world.queue {
            wait(DOWN_TICKS - 1)
            if (pet.isDead() || pet.attr[LIFE] != now) return@queue
            show(pet, shape)
            pet.animate(motion("hopeless_rise") ?: -1, priority = true)
        }
        return true
    }

    // ---- the Ghost Queen ----

    private val FADED = AttributeKey<Int>()

    /** 3 ticks = 1.8 seconds in which nothing hurts her (owner 2026-12-30; was 6). */
    const val FADE_TICKS = 3

    fun isFaded(pet: Npc): Boolean = pet.attr[FADED]?.let { it > pet.world.currentCycle } == true

    fun fade(pet: Npc) {
        val until = pet.world.currentCycle + FADE_TICKS
        pet.attr[FADED] = until
        show(pet, "ghost_faded")
        pet.world.queue {
            wait(FADE_TICKS)
            if (pet.isDead() || pet.attr[FADED] != until) return@queue
            show(pet, null)
            pet.owner?.let { FamiliarAudio.play(it, Sfx.BIGGHOST_REAPPEAR, at = pet.tile) }
        }
    }

    // ---- the Fear reaper ----

    /** His own jump at you: his face fills the screen. The sequence holds its last frame, so it is ended here. */
    const val SCARE = 3814
    const val SCARE_TICKS = 3

    /** About once in four minutes when he has nothing to do. */
    const val SCARE_CHANCE = 400

    fun scare(pet: Npc) {
        pet.animate(SCARE, priority = true)
        settle(pet.world, pet, SCARE)
    }

    /**
     * Ends an [animation] that holds its last frame, unless he does something else by then. The Fear reaper stays a face, and Cow1337's cow
     * teleport leaves him in the ground (audit 30-12: he was invisible until his owner walked).
     */
    fun settle(
        world: World,
        pet: Npc,
        animation: Int,
    ) {
        val ticks = settleTicks(world.definitions, animation) ?: return
        world.queue {
            wait(ticks)
            if (!pet.isDead()) pet.animate(-1)
        }
    }

    /** Ticks after which [animation] has to be ended; null when it ends by itself. */
    fun settleTicks(definitions: DefinitionSet, animation: Int): Int? {
        if (animation == SCARE) return SCARE_TICKS
        val anim = definitions.getNullable(AnimDef::class.java, animation) ?: return null
        // A last frame of 200+ client ticks, or one that is repeated up to maxLoops times (the cow teleport: loop offset 1).
        val holds = anim.frameLength > anim.playedFrameLength || anim.clientCycleLength > anim.cycleLength
        return if (holds) anim.cycleLength.coerceAtLeast(1) else null
    }
}
