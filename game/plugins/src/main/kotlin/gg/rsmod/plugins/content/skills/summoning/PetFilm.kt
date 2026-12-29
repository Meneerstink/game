package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.skills.summoning.BarrowsPetTalk.Moment
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Effect
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Special

/**
 * PETTOOL-2712 (owner 2026-12-27: "wij willen zien pet attackt met een knop en wordt dan bijvoorbeeld 4 seconden filmd de normale attack/ de
 * spec attack/ het praat gedeelte met de pet. zijn spawn en despawn", "wij willen tenminste de spec effect van hun forceren"): the one short
 * film the Photo Studio is making of [player]'s fighting pet. While it is there the pet does and says only what the film is about; without it
 * nothing changes. Only PhotoPets (the studio, so the owner alone) puts it there.
 */
class PetFilm(val kind: Kind, val line: String? = null) {
    enum class Kind { SPAWN, FOLLOW, TALK, ATTACK, SPECIAL, EFFECT, DESPAWN, SHOW }

    /** He stands ready beside his target and waits until the camera runs. */
    var holds = true
    var inPlace = false
    private var due: Kind? = kind.takeIf { it == Kind.SPECIAL || it == Kind.EFFECT }

    /** Attacks he made in this film. */
    var attacks = 0
        private set

    /** The next attack is the special move or the effect this film is about: once, what comes after it is an ordinary attack. */
    fun forces(wanted: Kind): Boolean = due == wanted

    /** [Kind.SHOW]: his next attack is his special move. */
    fun specialNext() {
        due = Kind.SPECIAL
    }

    /** [Kind.SHOW]: his next attack has his effect, and he says [words] with it. */
    fun effectNext(words: String?) {
        due = Kind.EFFECT
        effectWords = words
    }

    private var effectWords: String? = null

    fun shown() {
        due = null
        attacks++
    }

    /**
     * The chosen line when this is the moment for it; everything else he would say now stays unsaid. A fight starts before the camera runs, so
     * PhotoPets says that line itself.
     */
    fun says(moment: Moment): String? = if (kind == Kind.SHOW) effectWords?.takeIf { moment == Moment.EFFECT } else line?.takeIf { moment == momentOf(kind) && kind != Kind.ATTACK }

    companion object {
        private val MARK = AttributeKey<Tile>()

        /** The Photo Studio's stage: [player]'s pet comes out on exactly this tile, so that every picture is the same; null = beside him as always. */
        fun mark(player: Player, tile: Tile?) {
            if (tile == null) player.attr.remove(MARK) else player.attr[MARK] = tile
        }

        fun markOf(player: Player): Tile? = player.attr[MARK]

        /** On the stage of the Photo Studio: no monster of the map picks a fight with him there, and his pet only fights in its own film. */
        fun onStage(player: Player): Boolean = player.attr[MARK]?.isWithinRadius(player.tile, STAGE_RADIUS) == true

        private const val STAGE_RADIUS = 12

        private val FILM = AttributeKey<PetFilm>()

        fun of(player: Player?): PetFilm? = player?.attr?.get(FILM)

        fun start(player: Player, film: PetFilm) {
            player.attr[FILM] = film
        }

        fun stop(player: Player) {
            player.attr.remove(FILM)
        }

        /** Whose lines go with a film; a conversation has its own ([BarrowsPetTalk.Script.chats]). */
        fun momentOf(kind: Kind): Moment? =
            when (kind) {
                Kind.SPAWN -> Moment.APPEARS
                Kind.FOLLOW -> Moment.RANDOM
                Kind.TALK, Kind.SHOW -> null
                Kind.ATTACK -> Moment.FIGHTS
                Kind.SPECIAL -> Moment.SPECIAL
                Kind.EFFECT -> Moment.EFFECT
                Kind.DESPAWN -> Moment.PUT_AWAY
            }

        /** What he can say in a film of [kind]; a line that needs a number filled in is left out. */
        fun lines(pet: FightingPet, kind: Kind): List<String> =
            momentOf(kind)?.let { BarrowsPetTalk.linesOf(pet, it) }.orEmpty().filter { '{' !in it }

        /**
         * Whether an effect can be seen on a monster: ice, poison or one of the Barrows sets' own lights. The others only change numbers: of those
         * he says a line of his own with it ([effectLine]). Every effect is named, so a new effect does not compile until somebody decided.
         */
        fun showsEffect(pet: FightingPet): Boolean =
            when (pet.effect) {
                Effect.ICE, Effect.POISON, Effect.INFESTATION, Effect.BURN, Effect.FETCH -> true
                // Seen as the set's own light, or as his little one that jumps at the enemy.
                Effect.DRAIN -> pet is BarrowsPets.Brother || pet.companion != null
                Effect.NONE, Effect.WRETCHED_STRENGTH, Effect.DEFILER, Effect.LEECH_PRAYER, Effect.LEECH_BLOOD, Effect.COWS,
                Effect.HOPELESS, Effect.MIASMA, Effect.HOLD,
                -> false
            }

        /** Owner 2026-12-28 "geen effect of passive die je kan forceren": whoever has an effect or a passive gets the film, seen or not. */
        fun hasEffect(pet: FightingPet): Boolean = pet.effect != Effect.NONE || pet.ice.isNotEmpty()

        /** What he says with an effect that shows nothing by itself; null = it speaks for itself. */
        fun effectLine(pet: FightingPet): String? = if (showsEffect(pet)) null else lines(pet, Kind.EFFECT).firstOrNull()

        /** The films that can be made of [pet]. */
        fun kinds(pet: FightingPet): List<Kind> =
            Kind.values().filter {
                when (it) {
                    Kind.SPECIAL -> pet.special != Special.NONE
                    Kind.EFFECT -> hasEffect(pet)
                    else -> true
                }
            }

        /** Healing is only seen on somebody who is hurt. */
        fun needsWounds(pet: FightingPet, kind: Kind): Boolean =
            kind == Kind.SPECIAL && pet.special in setOf(Special.HEAL, Special.RAGE, Special.BERSERK, Special.FIRST_AID, Special.BLOOD_ARROW, Special.BLOOD_BARRAGE, Special.MAD_COW) || 
                kind == Kind.EFFECT && pet.effect in setOf(Effect.INFESTATION, Effect.LEECH_BLOOD, Effect.WRETCHED_STRENGTH, Effect.HOPELESS)
    }
}
