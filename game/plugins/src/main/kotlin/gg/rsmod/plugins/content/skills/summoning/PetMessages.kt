package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.combat.getLastHitBy
import gg.rsmod.util.Misc
import java.lang.ref.WeakReference

/**
 * PETS-9-2712 (owner 2026-12-27: "volledige chatmeldingen in de chatbox van je eigen character en chatbox van de enemy die missen wij", the
 * six Barrows pets too): what a fight with a pet says in the chatbox. The owner reads it, the enemy when he is a player. Sent only when it
 * really happened - frozen, lowered, healed - and never for an ordinary hit.
 *
 * PETMELD-2812 (owner 2026-12-28: "ze zijn nu nog raar", "teksten zijn akkoord"): no "Your" before a name, a monster is "your opponent", and the
 * same effect is told once in [EFFECT_MEMORY]. The texts are his approved list (team\dossiers\PETS-MELDINGEN-2812\MELDINGEN.txt).
 */
object PetMessages {
    /**
     * PETMELD-2812, his "optie 7": whole lines in bright colours with a black shadow. What your own pet does is gold, what is bad for you
     * (somebody else's pet, your own defeated) red, what is good for you (rested, a pet you defeated) green. A refusal stays plain black.
     */
    const val OURS = "<col=ffc83c><shad=000000>"
    const val THEIRS = "<col=ff4b3c><shad=000000>"
    const val GOOD = "<col=5ae650><shad=000000>"

    /** [text] in [colour] to its end: a name with a colour of its own would end it early. */
    fun coloured(
        colour: String,
        text: String,
    ): String = colour + text.replace("</col>", "</col>$colour")

    /**
     * `{pet}` the pet, `{e}` the enemy, `{b}` the owner, `{n}` the real number (points drained, hitpoints healed); null when that side has
     * nothing to read.
     */
    class Line(
        val ours: String?,
        val theirs: String?,
    )

    /** The owner sees it himself; the player who is attacked is warned. */
    val FIGHTS = Line(null, "{b}'s {pet} is attacking you!")
    val FREEZES = Line("{pet} has frozen {e}!", "You have been frozen by {b}'s {pet}!")
    const val DEFEATED = "You have defeated {b}'s {pet}!"
    const val RECOVERED = "{pet} is ready to fight again."
    const val TO_BACKPACK = "{pet} has been defeated and returns to your backpack."
    const val TO_PERDU = "{pet} has been defeated. Your backpack is full, so Perdu at the Grand Exchange has your pet."

    /** Refusals, in plain black. */
    const val OWN_PET = "You can't attack your own pet!"
    const val NOT_THAT = "Your pet can't attack that."
    const val ONLY_MULTI = "Your pet can only fight in a multi-way combat area."
    const val IN_FIGHT = "You can't pick up {pet} during a fight."

    val EFFECTS: Map<FightingPet, Line> =
        mapOf(
            BarrowsPets.Brother.AHRIM to Line("{pet} drains {e}'s Strength.", "{b}'s {pet} drains your Strength."),
            BarrowsPets.Brother.GUTHAN to Line("{pet} feeds on {e} and heals {n}.", "{b}'s {pet} feeds on you and heals {n}."),
            BarrowsPets.Brother.KARIL to Line("{pet} drains {e}'s Ranged.", "{b}'s {pet} drains your Ranged."),
            BarrowsPets.Brother.TORAG to Line("{pet} drains {e}'s Defence.", "{b}'s {pet} drains your Defence."),
            BarrowsPets.Brother.VERAC to Line("{pet} hits straight through {e}'s armour.", "{b}'s {pet} hits straight through your armour."),
            UniquePet.LIL_DICK to Line("{pet} drains {n} Prayer points from {e}.", "{b}'s {pet} drains {n} of your Prayer points."),
            UniquePet.COW1337 to Line("{pet} slaughters the cow. Cows never learn!", null),
            UniquePet.SMALL_MARK to Line("{pet} drinks {e}'s blood and heals {n}.", "{b}'s {pet} drinks your blood and heals {n}."),
            UniquePet.STRANGER to Line("{pet} has poisoned {e}!", "You have been poisoned by {b}'s {pet}!"),
            UniquePet.HOPELESS_CREATURE to Line("{pet} eats along with {e} and heals {n}.", "{b}'s {pet} eats along with you and heals {n}."),
            UniquePet.FEAR_REAPER to Line("{pet} scares {e} and drains some Attack.", "{b}'s {pet} scares you and drains your Attack."),
            UniquePet.SPOOKY_QUEEN to Line("A dead hand grabs {e} and drains some Defence.", "The dead hand of {b}'s {pet} drains your Defence."),
            UniquePet.GHOST_QUEEN to Line("{pet}'s pup brings you {n} hitpoints.", "The pup of {b}'s {pet} runs off with {n} hitpoints."),
            UniquePet.IORWERTH to Line("{pet}'s blood fury heals him {n} hitpoints.", "The blood fury of {b}'s {pet} heals him {n} hitpoints."),
            UniquePet.ZURIEL to Line("{pet}'s miasma slows {e} down!", "The miasma of {b}'s {pet} slows your attacks down!"),
            UniquePet.DEADMAN to Line("{pet}'s blood fury heals him {n} hitpoints.", "The blood fury of {b}'s {pet} heals him {n} hitpoints."),
            UniquePet.COLD_BLOODED to Line("{pet}'s dead hand grabs {e} and drains some Defence.", "The dead hand of {b}'s {pet} drains your Defence."),
            UniquePet.HOLY_SMOKE to Line("{pet} has set {e} on fire!", "{b}'s {pet} has set you on fire!"),
            UniquePet.JACK to Line("{pet}'s scythe drinks {e}'s blood and heals him {n}.", "The scythe of {b}'s {pet} drinks your blood and heals him {n}."),
        )

    val SPECIALS: Map<FightingPet, Line> =
        mapOf(
            BarrowsPets.Brother.AHRIM to Line("{pet} curses {e} and drains {n} Strength!", "{b}'s {pet} curses you and drains {n} Strength!"),
            BarrowsPets.Brother.DHAROK to Line("{pet} hits {e} with all his rage!", "{b}'s {pet} hits you with all his rage!"),
            BarrowsPets.Brother.GUTHAN to Line("{pet} heals himself and you!", "{b}'s {pet} heals himself and his owner!"),
            BarrowsPets.Brother.KARIL to
                Line("{pet} hits {e} with a tainted bolt and drains {n} Ranged!", "{b}'s {pet} hits you with a tainted bolt and drains {n} Ranged!"),
            BarrowsPets.Brother.TORAG to
                Line("{pet} hammers {e} and drains Defence and run energy!", "{b}'s {pet} hammers you and drains your Defence and run energy!"),
            BarrowsPets.Brother.VERAC to Line("{pet} smashes through {e}'s prayers!", "{b}'s {pet} smashes through your prayers!"),
            UniquePet.I_DSCIM_YOU to Line("{pet} turns off {e}'s protection prayers!", "{b}'s {pet} turns off your protection prayers!"),
            UniquePet.CRAZY_GNOME to Line("{pet} lands a huge godsword hit on {e}!", "{b}'s {pet} lands a huge godsword hit on you!"),
            UniquePet.ENRAGED_PERDU to Line("{pet} goes berserk on {e}!", "{b}'s {pet} goes berserk on you!"),
            UniquePet.BATTLEMAGE_SARA to Line("{pet} drains {n} Prayer points from {e}!", "{b}'s {pet} drains {n} of your Prayer points!"),
            UniquePet.BATTLEMAGE_ZAMMY to Line("{pet} drains {n} Magic from {e}!", "{b}'s {pet} drains {n} of your Magic!"),
            UniquePet.BATTLEMAGE_GUTHIX to Line("{pet} drains {n} Defence from {e}!", "{b}'s {pet} drains {n} of your Defence!"),
            UniquePet.STRANGER to Line("{pet} stabs {e} twice!", "{b}'s {pet} stabs you twice!"),
            UniquePet.HOPELESS_CREATURE to
                Line("{pet} crushes {e}'s hope! Attack, Strength and Defence drop by {n}.", "{b}'s {pet} crushes your hope! Attack, Strength and Defence drop by {n}."),
            UniquePet.FEAR_REAPER to Line("{pet} jumps right in {e}'s face!", "{b}'s {pet} jumps right in your face!"),
            UniquePet.SPOOKY_QUEEN to Line("{pet} raises the dead against {e}!", "{b}'s {pet} raises the dead against you!"),
            UniquePet.GHOST_QUEEN to Line("{pet} fades away. Nothing can hurt her now!", "{b}'s {pet} fades away. You can't hurt her now!"),
            UniquePet.MORRIGAN to Line("{pet} takes aim and blasts {e}!", "{b}'s {pet} takes aim and blasts you!"),
            UniquePet.DEADMAN to Line("{pet} strikes {e} with Voidwaker lightning!", "{b}'s {pet} strikes you with Voidwaker lightning!"),
            UniquePet.COLD_BLOODED to Line("{pet} calls his skeletons on {e}!", "{b}'s {pet} calls his skeletons on you!"),
            UniquePet.HOLY_SMOKE to Line("{pet} strikes {e} with holy lightning!", "{b}'s {pet} strikes you with holy lightning!"),
        )

    /** Guthan when his master had nothing to heal; Torag and Verac against a monster (it has no run energy and no prayers). */
    private val GUTHAN_ALONE = Line("{pet} heals himself!", "{b}'s {pet} heals himself!")
    private val TORAG_MONSTER = Line("{pet} hammers {e} and drains Defence!", null)
    private val VERAC_MONSTER = Line("{pet} can't be stopped!", null)

    /** A player by his name, a monster never: "drains Abyssal demon's Strength" is no sentence. */
    fun name(pawn: Pawn): String = if (pawn is Player) Misc.formatForDisplay(pawn.username) else "your opponent"

    fun fill(
        text: String,
        pet: FightingPet,
        enemy: String,
        owner: String,
        n: Int = 0,
    ): String {
        // One point is no "points".
        val one = if (n == 1) text.replace("{n} Prayer points", "1 Prayer point").replace("{n} hitpoints", "1 hitpoint") else text
        return one.replace("{pet}", pet.petName).replace("{e}", enemy).replace("{b}", owner).replace("{n}", n.toString())
    }

    private fun send(
        line: Line,
        owner: Player,
        pet: FightingPet,
        target: Pawn,
        n: Int = 0,
        tell: (Player) -> Boolean = { true },
    ) {
        if (line.ours != null && tell(owner)) owner.message(coloured(OURS, fill(line.ours, pet, name(target), name(owner), n)))
        if (target is Player && target !== owner && line.theirs != null && tell(target)) {
            target.message(coloured(THEIRS, fill(line.theirs, pet, name(target), name(owner), n)))
        }
    }

    /** The same effect of the same pet is told once in these 30 seconds, to each reader on his own; a special and a freeze always. */
    const val EFFECT_MEMORY = 50
    private val TOLD = AttributeKey<Map<String, Int>>()

    /** Whether [reader] may be told of [what] now; remembers it when he may. */
    fun mayTell(
        reader: Player,
        what: String,
    ): Boolean {
        val now = reader.world.currentCycle
        val recent = reader.attr[TOLD].orEmpty().filterValues { now - it < EFFECT_MEMORY }
        if (what in recent) return false
        reader.attr[TOLD] = recent + (what to now)
        return true
    }

    fun effect(
        owner: Player,
        pet: FightingPet,
        target: Pawn,
        n: Int = 0,
    ) {
        val line = EFFECTS[pet] ?: return
        send(line, owner, pet, target, n) { reader -> mayTell(reader, "${owner.username}:${pet.key}") }
    }

    fun special(
        owner: Player,
        pet: FightingPet,
        target: Pawn,
        n: Int = 0,
    ) {
        val line =
            when {
                pet == BarrowsPets.Brother.GUTHAN && n == 0 -> GUTHAN_ALONE
                pet == BarrowsPets.Brother.TORAG && target !is Player -> TORAG_MONSTER
                pet == BarrowsPets.Brother.VERAC && target !is Player -> VERAC_MONSTER
                else -> SPECIALS[pet] ?: return
            }
        send(line, owner, pet, target, n)
    }

    /** The Hopeless creature died once and gets up again. */
    val RISES = Line("{pet} crawls back up, smaller than before!", "{b}'s {pet} crawls back up!")

    fun rises(
        owner: Player,
        pet: FightingPet,
        enemy: Pawn?,
    ) = send(RISES, owner, pet, enemy ?: owner)

    fun freezes(
        owner: Player,
        pet: FightingPet,
        target: Pawn,
    ) = send(FREEZES, owner, pet, target)

    /** The player he fights and the cycle of his last attack on him: a new fight after this long without one. */
    const val FIGHT_MEMORY = 50
    private val FOE = AttributeKey<Pair<WeakReference<Pawn>, Int>>()

    /** His attack on [target]: said once per fight, against a player only. */
    fun fights(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
        target: Pawn,
    ) {
        if (target !is Player) return
        val now = npc.world.currentCycle
        val last = npc.attr[FOE]
        npc.attr[FOE] = WeakReference<Pawn>(target) to now
        if (last != null && last.first.get() === target && now - last.second <= FIGHT_MEMORY) return
        send(FIGHTS, owner, pet, target)
    }

    /** Tells the player who defeated him - himself or with his own follower. */
    fun defeated(
        owner: Player,
        npc: Npc,
        pet: FightingPet,
    ) {
        val killer = npc.getLastHitBy()
        val player = killer as? Player ?: (killer as? Npc)?.owner ?: return
        if (player !== owner) player.message(coloured(GOOD, fill(DEFEATED, pet, "", name(owner))))
    }

    fun recovered(
        owner: Player,
        petName: String,
    ) = owner.message(coloured(GOOD, RECOVERED.replace("{pet}", petName)))

    /** Tells his owner that he lost, and where he is now. */
    fun lost(
        owner: Player,
        pet: FightingPet,
        inBackpack: Boolean,
    ) = owner.message(coloured(THEIRS, fill(if (inBackpack) TO_BACKPACK else TO_PERDU, pet, "", "")))

    /** What the Photo Studio takes pictures of: [you] = the owner's chatbox, [opponent] = that of the player he fights, both in the order of a fight. */
    class Examples(
        val you: List<String>,
        val opponent: List<String>,
        val examine: String,
    )

    /**
     * CHATFOTO-2812 (owner 2026-12-28: "chatmeldingen per pet wat de player krijgt en wat de opponent krijgt"): every line a fight with [pet] can
     * give, the very texts and colours of the game, with the highest number that can stand in it. [owner] is the player who asks.
     */
    fun examples(
        owner: String,
        pet: FightingPet,
    ): Examples {
        val fight = mutableListOf(FIGHTS to 0)
        EFFECTS[pet]?.let { fight += it to exampleOfEffect(pet) }
        if (pet.iceCycles > 0 || pet.effect == FightingPet.Effect.ICE || pet.ice != null || pet == BarrowsPets.Brother.AHRIM) fight += FREEZES to 0
        SPECIALS[pet]?.let { fight += it to exampleOfSpecial(pet) }
        if (pet == UniquePet.HOPELESS_CREATURE) fight += RISES to 0
        val you = fight.mapNotNull { (line, n) -> line.ours?.let { coloured(OURS, fill(it, pet, "your opponent", owner, n)) } }
        val opponent = fight.mapNotNull { (line, n) -> line.theirs?.let { coloured(THEIRS, fill(it, pet, "", owner, n)) } }
        return Examples(
            you + coloured(THEIRS, fill(TO_BACKPACK, pet, "", owner)) + coloured(GOOD, fill(RECOVERED, pet, "", owner)),
            opponent + coloured(GOOD, fill(DEFEATED, pet, "", owner)),
            BarrowsPetTalk.examineOf(pet),
        )
    }

    private fun exampleOfEffect(pet: FightingPet): Int =
        when (pet.effect) {
            FightingPet.Effect.HOPELESS -> BarrowsPets.FEEDS
            FightingPet.Effect.LEECH_PRAYER -> BarrowsPets.PRAYER_DRAIN
            else -> pet.maxHitPlayers
        }

    private fun exampleOfSpecial(pet: FightingPet): Int =
        when (pet.special) {
            FightingPet.Special.DRAIN -> BarrowsPets.SPECIAL_DRAIN
            FightingPet.Special.GOD_DRAIN -> if (pet.drains == Skills.PRAYER) BarrowsPets.PRAYER_DRAIN else BarrowsPets.GOD_DRAIN
            FightingPet.Special.DESPAIR -> BarrowsPets.DESPAIR_DRAIN
            else -> 0
        }
}
