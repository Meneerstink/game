package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.inter.emotes.Emote
import kotlin.random.Random

/**
 * FOTO-ACTEREN-2612 (owner 26-12 'de plekken zijn goed maar t acteren niet'): how the cast of a ready-made scene behaves. A fighter keeps
 * its own opponent until the scene is over; everybody else reacts to who is talking, makes a gesture now and then instead of the same
 * emote without a break, or walks a route.
 */
internal object PhotoActing {
    /** What one bot does in the scene that is up now. [still] = it poses for the camera: it never turns away. */
    class Role(var home: Tile?, val still: Boolean) {
        var target: Pawn? = null
        /** "m", "m2": the monster he fights as soon as it is there. */
        var waitsFor: String? = null
        var retry = 0
        var nextSpecial = 0
        var emotes: List<Emote> = emptyList()
        var lastEmote: Emote? = null
        var nextEmote = 0
        var route: List<Tile> = emptyList()
        var leg = 0
        var nextLeg = 0
        var arrived = true
        var lookAt: Tile? = null
        var lookCycle = 0
        var nextGlance = 0

        fun look(tile: Tile, cycle: Int) {
            lookAt = tile
            lookCycle = cycle
        }
    }

    /** Dances go on and on; everything else is done once and then there is a pause, as with a real player. */
    private val DANCES = setOf(Emote.DANCE, Emote.JIG, Emote.SPIN, Emote.HEADBANG, Emote.AIR_GUITAR)

    fun pauseAfter(emote: Emote, random: Random = Random): Int = if (emote in DANCES) random.nextInt(0, 2) else random.nextInt(6, 16)

    /** Another emote than the last one, when there is a choice. */
    fun pick(emotes: List<Emote>, last: Emote?, random: Random = Random): Emote? = emotes.filter { it != last }.ifEmpty { emotes }.randomOrNull(random)

    private val GESTURES = listOf(
        Regex("\\b(lol|lmao|haha+|rofl)\\b") to Emote.LAUGH,
        Regex("\\b(omg|gz|gratz|yess+|yay|wooo*|ely+|merry)\\b") to Emote.CHEER,
        Regex("^(hi|hello|hey|bye|gl|gl hf)\\b") to Emote.WAVE,
        Regex("^(no|nope|nah|never)\\b") to Emote.NO,
        Regex("^(yes|yep|yeah|sure|ok|of course)\\b") to Emote.YES,
        Regex("\\b(noo+|rip|my claws)\\b") to Emote.CRY,
        Regex("\\b(no idea|who knows|dunno)\\b") to Emote.SHRUG,
        Regex("\\?$") to Emote.THINK,
    )

    /** What somebody does with his hands while he says [text]; null = he just says it. */
    fun gesture(text: String): Emote? = text.trim().lowercase().let { said -> GESTURES.firstOrNull { it.first.containsMatchIn(said) }?.second }

    /** Every tile that can be walked to from [start], at most [radius] tiles away. */
    fun walkable(collision: CollisionManager, start: Tile, radius: Int): Set<Tile> {
        val seen = linkedSetOf(start)
        val queue = ArrayDeque(listOf(start))
        while (queue.isNotEmpty()) {
            val tile = queue.removeFirst()
            for (direction in Direction.NESW) {
                val next = tile.step(direction)
                if (next in seen || !next.isWithinRadius(start, radius) || !collision.canStep(tile, direction)) continue
                seen += next
                queue += next
            }
        }
        return seen
    }

    private val GOOD_AMMO = listOf(Items.DRAGON_ARROW, Items.DRAGON_BOLTS_E, Items.RUNE_ARROW, Items.BOLT_RACK)

    /** The ammunition for a weapon that takes [fits]: what it already has when that is right, else a good kind. */
    fun ammo(fits: Array<Int>, worn: Int?): Int? = worn?.takeIf { it in fits } ?: GOOD_AMMO.firstOrNull { it in fits } ?: fits.lastOrNull()
}
