package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.combat.getLastHitBy
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurse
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
     * PETSPEC-2912 (owner 2026-12-29: "volg je advies voor alles ook de voorstelle"), plate PETS-DEEL2-2912/2-KLEUREN-KEUZE, E: his name in brackets, then a
     * short white line, all with a black shadow. The name is blue for what your own pet does, red for what is bad for you (somebody else's pet, your own
     * defeated), green for what is good for you (rested, ready, a pet you defeated). A refusal stays plain black.
     */
    const val OURS = "<col=6ec8ff><shad=000000>"
    const val THEIRS = "<col=ff5a4a><shad=000000>"
    const val GOOD = "<col=5ae650><shad=000000>"
    const val SAYS = "<col=ffffff><shad=000000>"

    /** "[who] text", [who] in [colour]; a monster's name with a colour of its own does not take the rest of the line with it. */
    fun line(
        colour: String,
        who: String,
        text: String,
    ): String = "$colour[$who]</col> $SAYS${text.replaceFirstChar { it.uppercase() }.replace("</col>", "</col><col=ffffff>")}"

    /** Whose pet it is, for somebody else. */
    private fun his(
        owner: String,
        pet: FightingPet,
    ) = "$owner's ${pet.petName}"

    /**
     * What stands behind the name: `{e}` the enemy, `{n}` the real number (points drained, hitpoints healed); null when that side has nothing to read.
     */
    class Line(
        val ours: String?,
        val theirs: String?,
    )

    /** The owner sees it himself; the player who is attacked is warned. */
    val FIGHTS = Line(null, "Attacks you!")
    val FREEZES = Line("{e} is frozen!", "You are frozen!")
    const val DEFEATED = "Defeated by you!"
    const val RECOVERED = "Ready to fight."
    const val TO_BACKPACK = "Defeated. Back in your backpack."
    const val TO_PERDU = "Defeated. Your backpack is full: Perdu at the Grand Exchange has your pet."

    /** Refusals, in plain black. */
    const val OWN_PET = "You can't attack your own pet!"
    const val NOT_THAT = "Your pet can't attack that."
    const val ONLY_MULTI = "Your pet can only fight in a multi-way combat area."
    const val IN_FIGHT = "You can't pick up {pet} during a fight."

    val EFFECTS: Map<FightingPet, Line> =
        mapOf(
            BarrowsPets.Brother.AHRIM to Line("Drained some Strength from {e}.", "Your Strength is drained."),
            BarrowsPets.Brother.GUTHAN to Line("Fed on {e}: healed {n}.", "Feeds on you and heals {n}."),
            BarrowsPets.Brother.KARIL to Line("Drained some Ranged from {e}.", "Your Ranged is drained."),
            BarrowsPets.Brother.TORAG to Line("Drained some Defence from {e}.", "Your Defence is drained."),
            BarrowsPets.Brother.VERAC to Line("Straight through {e}'s armour.", "Hits straight through your armour."),
            UniquePet.LIL_DICK to Line("Drained {n} Prayer points from {e}.", "Drains {n} of your Prayer points."),
            UniquePet.COW1337 to Line("Slaughtered a cow. Cows never learn!", null),
            UniquePet.SMALL_MARK to Line("Drank {e}'s blood: healed {n}.", "Drinks your blood and heals {n}."),
            UniquePet.STRANGER to Line("Poisoned {e}.", "You are poisoned!"),
            UniquePet.HOPELESS_CREATURE to Line("Ate along with {e}: healed {n}.", "Eats along with you and heals {n}."),
            UniquePet.FEAR_REAPER to Line("Scared {e}: some Attack drained.", "Scares you: your Attack is drained."),
            UniquePet.SPOOKY_QUEEN to Line("A dead hand grabs {e}: some Defence drained.", "A dead hand grabs you: your Defence is drained."),
            UniquePet.GHOST_QUEEN to Line("Her pup brings you {n} hitpoints.", "Her pup runs off with {n} hitpoints."),
            UniquePet.IORWERTH to Line("Blood fury: healed {n}.", "Blood fury heals him {n}."),
            UniquePet.ZURIEL to Line("Miasma slows {e} down!", "Miasma slows your attacks down!"),
            UniquePet.DEADMAN to Line("Blood fury: healed {n}.", "Blood fury heals him {n}."),
            UniquePet.COLD_BLOODED to Line("A dead hand grabs {e}: some Defence drained.", "A dead hand grabs you: your Defence is drained."),
            UniquePet.HOLY_SMOKE to Line("{e} is on fire!", "You are on fire!"),
            UniquePet.JACK to Line("His scythe drinks {e}'s blood: healed {n}.", "His scythe drinks your blood and heals him {n}."),
            UniquePet.SCRAP to Line("Holds {e} by the leg: no running!", "Holds you by the leg: you can't run!"),
        )

    val SPECIALS: Map<FightingPet, Line> =
        mapOf(
            BarrowsPets.Brother.AHRIM to Line("Curse on {e}: {n} Strength drained!", "Curse on you: {n} Strength drained!"),
            BarrowsPets.Brother.DHAROK to Line("Hits {e} with all his rage!", "Hits you with all his rage!"),
            BarrowsPets.Brother.GUTHAN to Line("Heals himself and you!", "Heals himself and his owner!"),
            BarrowsPets.Brother.KARIL to Line("Tainted bolt in {e}: {n} Ranged drained!", "Tainted bolt: {n} Ranged drained!"),
            BarrowsPets.Brother.TORAG to Line("Hammers {e}: Defence and run energy drained!", "Hammers you: Defence and run energy drained!"),
            BarrowsPets.Brother.VERAC to Line("Smashes through {e}'s prayers!", "Smashes through your prayers!"),
            UniquePet.I_DSCIM_YOU to Line("{e}'s protection prayers are off!", "Your protection prayers are off!"),
            UniquePet.CRAZY_GNOME to Line("Huge godsword hit on {e}!", "Huge godsword hit on you!"),
            UniquePet.ENRAGED_PERDU to Line("Goes berserk on {e}!", "Goes berserk on you!"),
            UniquePet.BATTLEMAGE_SARA to Line("Drained {n} Prayer points from {e}!", "Drains {n} of your Prayer points!"),
            UniquePet.BATTLEMAGE_ZAMMY to Line("Drained {n} Magic from {e}!", "Drains {n} of your Magic!"),
            UniquePet.BATTLEMAGE_GUTHIX to Line("Drained {n} Defence from {e}!", "Drains {n} of your Defence!"),
            UniquePet.STRANGER to Line("Stabs {e} twice!", "Stabs you twice!"),
            UniquePet.HOPELESS_CREATURE to
                Line("Hope crushed: {e} loses {n} Attack, Strength and Defence!", "Hope crushed: you lose {n} Attack, Strength and Defence!"),
            UniquePet.FEAR_REAPER to Line("Jumps right in {e}'s face!", "Jumps right in your face!"),
            UniquePet.SPOOKY_QUEEN to Line("Skeletons on {e}!", "Skeletons on you!"),
            UniquePet.GHOST_QUEEN to Line("Fades away. Nothing can hurt her now!", "Fades away. You can't hurt her now!"),
            UniquePet.MORRIGAN to Line("Takes aim and blasts {e}!", "Takes aim and blasts you!"),
            UniquePet.DEADMAN to Line("Voidwaker lightning on {e}!", "Voidwaker lightning on you!"),
            UniquePet.COLD_BLOODED to Line("Skeletons on {e}!", "Skeletons on you!"),
            UniquePet.HOLY_SMOKE to Line("Holy lightning on {e}!", "Holy lightning on you!"),
            UniquePet.LIL_CHICKEN to Line("Egg storm on {e}!", "Egg storm on you!"),
            UniquePet.DURIAL321 to Line("Whip lash: took {n}% run energy from {e}!", "Whip lash: takes {n}% of your run energy!"),
            UniquePet.LIL_DICK to Line("Boo! Scared {n}% special energy out of {e}!", "Boo! You lose {n}% special energy!"),
            UniquePet.SMALL_MARK to Line("Blood Barrage on {e}: healed {n}!", "Blood Barrage on you: heals him {n}!"),
            UniquePet.COW1337 to Line("Mad cow! Charges at {e}!", "Mad cow! Charges at you!"),
            UniquePet.AMLODD to Line("Snipes {e}. He never misses!", "Snipes you!"),
            UniquePet.CADARN to Line("Two arrows in {e}!", "Two arrows in you!"),
            UniquePet.CRWYS to Line("Rapid fire on {e}!", "Rapid fire on you!"),
            UniquePet.IORWERTH to Line("Blood arrow in {e}: healed {n}!", "Blood arrow in you: heals him {n}!"),
            UniquePet.MEILYR to Line("First aid: healed you {n}!", "First aid for his owner!"),
            UniquePet.TRAHAEARN to Line("Crystal skin: half damage for 10 seconds!", "Crystal skin: you do half damage for 10 seconds!"),
            UniquePet.ANNIHILATION to Line("Two dragon arrows in {e}!", "Two dragon arrows in you!"),
            UniquePet.ZURIEL to Line("Miasmic Barrage on {e}!", "Miasmic Barrage on you!"),
            UniquePet.JACK to Line("Reaps everything around him!", "Reaps you!"),
            UniquePet.HOLY_PECKER to Line("Holy healing for both of you!", "Holy healing for him and his owner!"),
            UniquePet.HOT_WING to Line("Ice Cleave on {e}!", "Ice Cleave on you!"),
            UniquePet.TWEET to Line("Claws of Guthix: {n} Defence drained from {e}!", "Claws of Guthix: {n} of your Defence drained!"),
            UniquePet.SCRAP to Line("Good boy! Three quick bites in {e}!", "Three quick bites in you!"),
        )

    val SOUL_SPLIT = Line("Soul Split heals him on every hit.", "Soul Split heals him on every hit.")
    val LEECHES: Map<AncientCurse, Line> =
        mapOf(
            AncientCurse.LEECH_RANGED to Line("Leech Ranged drains {e}'s Ranged.", "Leech Ranged drains your Ranged!"),
            AncientCurse.LEECH_MAGIC to Line("Leech Magic drains {e}'s Magic.", "Leech Magic drains your Magic!"),
            AncientCurse.LEECH_ENERGY to Line("Leech Energy drains {e}'s run energy.", "Leech Energy drains your run energy!"),
        )
    val PURGE = Line("Purge drains {e}'s Prayer on every hit.", "Purge drains your Prayer on every hit!")
    val TURMOIL = Line("Turmoil: hits harder for 30 seconds.", "Turmoil: hits harder for 30 seconds!")

    /** Each said once in [EFFECT_MEMORY], as an effect: the prayers of the pets that pray ([PetPrayers]). */
    val PRAYERS: Map<FightingPet, List<Line>> =
        mapOf(
            UniquePet.COLD_BLOODED to listOf(SOUL_SPLIT) + PetPrayers.LEECHES.getValue(UniquePet.COLD_BLOODED).map(LEECHES::getValue),
            UniquePet.ZURIEL to PetPrayers.LEECHES.getValue(UniquePet.ZURIEL).map(LEECHES::getValue),
            UniquePet.SPOOKY_QUEEN to listOf(PURGE),
            UniquePet.DEADMAN to listOf(TURMOIL),
        )

    /** A drain or theft from a monster has no number to tell: it has no run energy, no special energy, no prayer. */
    private val LASH_MONSTER = Line("Whip lash on {e}!", null)
    /** Sever on somebody without a protection prayer. */
    private val SEVER_PLAIN = Line("Sever! A deep cut in {e}!", "Sever! A deep cut in you!")

    /** The god spells on somebody with nothing left to drain. */
    private val GOD_PLAIN =
        mapOf<FightingPet, Line>(
            UniquePet.BATTLEMAGE_SARA to Line("Saradomin Strike on {e}!", "Saradomin Strike on you!"),
            UniquePet.BATTLEMAGE_ZAMMY to Line("Flames of Zamorak on {e}!", "Flames of Zamorak on you!"),
            UniquePet.BATTLEMAGE_GUTHIX to Line("Claws of Guthix on {e}!", "Claws of Guthix on you!"),
            UniquePet.TWEET to Line("Claws of Guthix on {e}!", "Claws of Guthix on you!"),
        )
    private val BOO_MONSTER = Line("Boo! Right in {e}'s face!", null)

    /** Guthan when his master had nothing to heal; Torag and Verac against a monster (it has no run energy and no prayers). */
    private val GUTHAN_ALONE = Line("Heals himself!", "Heals himself!")
    private val TORAG_MONSTER = Line("Hammers {e}: Defence drained!", null)
    private val VERAC_MONSTER = Line("Can't be stopped!", null)

    /** Somebody by his own name, a monster too; one without a name is "the enemy". */
    fun name(pawn: Pawn): String =
        if (pawn is Player) {
            Misc.formatForDisplay(pawn.username)
        } else {
            (pawn as? Npc)?.let { runCatching { it.def.name }.getOrNull() }?.takeIf { it.isNotBlank() && it != "null" } ?: "the enemy"
        }

    fun fill(
        text: String,
        enemy: String,
        n: Int = 0,
    ): String {
        // One point is no "points".
        val one = if (n == 1) text.replace("{n} Prayer points", "1 Prayer point").replace("{n} hitpoints", "1 hitpoint") else text
        // Unhurt he heals nothing, and says so by leaving it out.
        val real = if (n == 0) HEALS.fold(one) { line, heals -> line.replace(heals, "") } else one
        return real.replace("{e}", enemy).replace("{n}", n.toString())
    }

    private val HEALS = listOf(": healed {n}", ": heals him {n}")

    /** A word of his own pet to [player]: ready, or how long still. */
    fun note(
        player: Player,
        pet: FightingPet,
        text: String,
    ) = player.message(line(GOOD, pet.petName, text))

    private fun send(
        line: Line,
        owner: Player,
        pet: FightingPet,
        target: Pawn,
        n: Int = 0,
        tell: (Player) -> Boolean = { true },
    ) {
        if (line.ours != null && tell(owner)) owner.message(line(OURS, pet.petName, fill(line.ours, name(target), n)))
        if (target is Player && target !== owner && line.theirs != null && tell(target)) {
            target.message(line(THEIRS, his(name(owner), pet), fill(line.theirs, name(target), n)))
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
                pet == UniquePet.DURIAL321 && n == 0 -> LASH_MONSTER
                pet == UniquePet.LIL_DICK && n == 0 -> BOO_MONSTER
                pet == UniquePet.I_DSCIM_YOU && n == 0 -> SEVER_PLAIN
                n == 0 && pet in GOD_PLAIN -> GOD_PLAIN.getValue(pet)
                else -> SPECIALS[pet] ?: return
            }
        send(line, owner, pet, target, n)
    }

    fun prays(
        owner: Player,
        pet: FightingPet,
        target: Pawn,
        line: Line,
    ) = send(line, owner, pet, target) { reader -> mayTell(reader, "prayer:${owner.username}:${pet.key}:${line.ours}") }

    /** The Hopeless creature died once and gets up again. */
    val RISES = Line("Crawls back up, smaller than before!", "Crawls back up!")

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
        if (player !== owner) player.message(line(GOOD, his(name(owner), pet), DEFEATED))
    }

    fun recovered(
        owner: Player,
        petName: String,
    ) = owner.message(line(GOOD, petName, RECOVERED))

    /** Tells his owner that he lost, and where he is now. */
    fun lost(
        owner: Player,
        pet: FightingPet,
        inBackpack: Boolean,
    ) = owner.message(line(THEIRS, pet.petName, if (inBackpack) TO_BACKPACK else TO_PERDU))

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
        PRAYERS[pet]?.forEach { fight += it to 0 }
        if (pet == UniquePet.HOPELESS_CREATURE) fight += RISES to 0
        val you = fight.mapNotNull { (line, n) -> line.ours?.let { line(OURS, pet.petName, fill(it, EXAMPLE_ENEMY, n)) } }
        val opponent = fight.mapNotNull { (line, n) -> line.theirs?.let { line(THEIRS, his(owner, pet), fill(it, "", n)) } }
        return Examples(
            you + line(THEIRS, pet.petName, TO_BACKPACK) + line(GOOD, pet.petName, RECOVERED),
            opponent + line(GOOD, his(owner, pet), DEFEATED),
            BarrowsPetTalk.examineOf(pet),
        )
    }

    /** Who he fights on the pictures. */
    private const val EXAMPLE_ENEMY = "Iron Mike"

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
            FightingPet.Special.WHIP_LASH -> BarrowsPets.SPECIAL_RUN_ENERGY.toInt()
            FightingPet.Special.BIG_BOO -> BarrowsPets.BOO_ENERGY
            FightingPet.Special.BLOOD_BARRAGE, FightingPet.Special.BLOOD_ARROW -> BarrowsPets.BLOOD_HEAL
            FightingPet.Special.FIRST_AID -> BarrowsPets.SPECIAL_OWNER_HEAL
            else -> 0
        }
}
