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
 * PETMELD-2812 (owner 2026-12-28: "ze zijn nu nog raar", "teksten zijn akkoord"): no "Your" before a name, and the
 * same effect is told once in [EFFECT_MEMORY]. The texts are his approved list (team\dossiers\PETS-MELDINGEN-2812\MELDINGEN.txt).
 */
object PetMessages {
    /**
     * PETMELD-2912 (owner 2026-12-29: "groen en rood zijn goed hele tekst die kleur", "diep paars kies ik", "helemaal akkoord" on the plates
     * PETMELDINGEN-LIJST-1/2 and PETMELDINGEN-MONSTER): the whole line in one colour with a black shadow. Purple for what your own pet does, red for
     * what is bad for you (somebody else's pet, your own defeated), green for what is good for you (rested, ready, a pet you defeated). A refusal
     * stays plain black. Short and tough, the word that matters in capitals.
     */
    const val OURS = "<col=a55aff><shad=000000>"
    const val THEIRS = "<col=ff5a4a><shad=000000>"
    const val GOOD = "<col=5ae650><shad=000000>"

    /** [text] in [colour] with [who] for `{p}`. */
    fun line(
        colour: String,
        who: String,
        text: String,
    ): String = colour + text.replace("{p}", who)

    /** Whose pet it is, for somebody else ("maar toch de naam van de pet erin bij de tegenstander"). */
    private fun his(
        owner: String,
        pet: FightingPet,
    ) = "$owner's pet ${pet.petName}"

    /**
     * `{p}` the pet, `{e}` the enemy, `{n}` the real number (points drained, hitpoints healed); null when that side has nothing to read.
     */
    class Line(
        val ours: String?,
        val theirs: String?,
    )

    /** The owner sees it himself; the player who is attacked is warned. */
    val FIGHTS = Line(null, "{p} ATTACKS you!")
    val FREEZES = Line("{p} has FROZEN {e}! Nowhere to run!", "{p} has FROZEN you! Nowhere to run!")
    const val DEFEATED = "You DEFEATED {p}!"
    const val RECOVERED = "{p} is READY to fight again!"
    const val TO_BANK = "{p} is DEFEATED! Your pet is in your bank."
    const val TO_BACKPACK = "{p} is DEFEATED! Your bank is full: back in your backpack."
    const val TO_PERDU = "{p} is DEFEATED! Your bank and backpack are full: Perdu at the Grand Exchange has your pet."
    const val SPECIAL_READY = "{p}'s special is READY! Click the special move bar."
    const val SPECIAL_WAIT = "{p}'s special is ready in {n} seconds."
    const val SPECIAL_NEXT = "{p}'s special comes with the next HIT!"
    const val SPECIAL_NEXT_FIGHT = "{p}'s special comes with the first HIT of the next fight!"

    /** Scrap's passive. */
    const val REFUSES = "{p} REFUSES to die: +{n} hitpoints!"

    /** PETS-TIERS-3012 (his seven lines, 2026-12-30): one of these when he eats, `{food}` what he ate. */
    val EATS =
        listOf(
            "One {food} GONE. {p} didn't even chew: +{n} hitpoints!",
            "{p} BURPS in your face: +{n} hitpoints!",
            "{p} says your {food} needs SALT: +{n} hitpoints!",
            "{p} ate your {food} and ALMOST your hand: +{n} hitpoints!",
            "{p} is back in BUSINESS: +{n} hitpoints!",
            "{p} STOLE your {food} before you could offer it: +{n} hitpoints!",
            "{p} ate your {food} with NO REGRETS: +{n} hitpoints!",
        )

    /** Refusals, in plain black. */
    const val NO_FOOD_IN_PVP = "{pet} can't eat during a PvP fight."
    const val FOOD_NOT_HERE = "You can only feed {pet} in a safe zone or while fighting monsters."
    const val OWN_PET = "You can't attack your own pet!"
    const val NOT_THAT = "Your pet can't attack that."
    const val ONLY_MULTI = "Your pet can only fight in a multi-way combat area."
    const val IN_FIGHT = "You can't pick up {pet} during a fight."

    val EFFECTS: Map<FightingPet, Line> =
        mapOf(
            BarrowsPets.Brother.AHRIM to Line("{p} WEAKENS {e}! Strength drained!", "{p} WEAKENS you! Strength drained!"),
            BarrowsPets.Brother.GUTHAN to Line("{p} FEEDS on {e} and heals {n}!", "{p} FEEDS on you and heals {n}!"),
            BarrowsPets.Brother.KARIL to Line("{p} CRIPPLES {e}! Ranged drained!", "{p} CRIPPLES you! Ranged drained!"),
            BarrowsPets.Brother.TORAG to Line("{p} CRACKS {e}'s armour! Defence drained!", "{p} CRACKS your armour! Defence drained!"),
            BarrowsPets.Brother.VERAC to Line("{p} hits STRAIGHT THROUGH {e}'s armour!", "{p} hits STRAIGHT THROUGH your armour!"),
            UniquePet.LIL_DICK to Line("{p} STEALS {n} of {e}'s Prayer points!", "{p} STEALS {n} of your Prayer points!"),
            UniquePet.COW1337 to Line("{p} SLAUGHTERED a cow! No mercy!", null),
            UniquePet.SMALL_MARK to Line("{p} DRINKS {e}'s blood and heals {n}!", "{p} DRINKS your blood and heals {n}!"),
            UniquePet.STRANGER to Line("{p} has POISONED {e}! Rot in hell!", "{p} has POISONED you!"),
            UniquePet.HOPELESS_CREATURE to Line("{p} STEALS {e}'s food and heals {n}!", "{p} STEALS your food and heals {n}!"),
            UniquePet.FEAR_REAPER to Line("{p} TERRIFIES {e}! Attack drained!", "{p} TERRIFIES you! Attack drained!"),
            UniquePet.GHOST_QUEEN to Line("{p}'s pup FETCHES her {n} hitpoints!", "{p} STEALS {n} hitpoints!"),
            UniquePet.ZURIEL to Line("{p} SLOWS {e}'s attacks!", "{p} SLOWS your attacks!"),
            UniquePet.DEADMAN to Line("{p} heals {n} with BLOOD FURY!", "{p} heals {n} with BLOOD FURY!"),
            UniquePet.HOLY_SMOKE to Line("{p} sets {e} ON FIRE! Burn!", "{p} sets you ON FIRE!"),
            UniquePet.JACK to Line("{p} DRINKS {e}'s blood and heals {n}!", "{p} DRINKS your blood and heals {n}!"),
            UniquePet.KNOCKOUT_BOB to Line("{p} punches {e} DIZZY! More misses!", "{p} punches you DIZZY! You miss more!"),
            UniquePet.SUSHI_CHEF to Line("{p} rubs WASABI in {e}'s eyes! Burn!", "{p} rubs WASABI in your eyes!"),
        )

    val SPECIALS: Map<FightingPet, Line> =
        mapOf(
            BarrowsPets.Brother.AHRIM to Line("{p} CURSES {e}! {n} Strength drained!", "{p} CURSES you! {n} Strength drained!"),
            BarrowsPets.Brother.DHAROK to Line("{p} hits {e} with ALL HIS RAGE!", "{p} hits you with ALL HIS RAGE!"),
            BarrowsPets.Brother.GUTHAN to Line("{p} HEALS himself!", "{p} HEALS himself!"),
            BarrowsPets.Brother.KARIL to Line("{p} lands a TAINTED BOLT! {n} Ranged drained!", "{p} lands a TAINTED BOLT! {n} Ranged drained!"),
            BarrowsPets.Brother.TORAG to Line("{p} HAMMERS {e}! Defence and energy drained!", "{p} HAMMERS you! Defence and energy drained!"),
            BarrowsPets.Brother.VERAC to Line("{p} SMASHES {e}'s prayers!", "{p} SMASHES your prayers!"),
            UniquePet.I_DSCIM_YOU to Line("{p} CUTS OFF {e}'s protection prayers!", "{p} CUTS OFF your protection prayers!"),
            UniquePet.CRAZY_GNOME to Line("{p} lands a HUGE godsword hit on {e}!", "{p} lands a HUGE godsword hit on you!"),
            UniquePet.ENRAGED_PERDU to Line("{p} goes BERSERK on {e}!", "{p} goes BERSERK on you!"),
            UniquePet.BATTLEMAGE_SARA to Line("{p} SMITES {e}! {n} Prayer points gone!", "{p} SMITES you! {n} Prayer points gone!"),
            UniquePet.BATTLEMAGE_ZAMMY to Line("{p} BURNS {e}! {n} Magic drained!", "{p} BURNS you! {n} Magic drained!"),
            UniquePet.BATTLEMAGE_GUTHIX to Line("{p} CLAWS {e}! {n} Defence drained!", "{p} CLAWS you! {n} Defence drained!"),
            UniquePet.STRANGER to Line("{p} stabs {e} TWICE!", "{p} stabs you TWICE!"),
            UniquePet.HOPELESS_CREATURE to Line("{p} CRUSHES {e}'s hope! Melee stats -{n}!", "{p} CRUSHES your hope! Melee stats -{n}!"),
            UniquePet.FEAR_REAPER to Line("{p} JUMPS in {e}'s face!", "{p} JUMPS in your face!"),
            UniquePet.SPOOKY_QUEEN to Line("{p} RAISES THE DEAD against {e}!", "{p} RAISES THE DEAD against you!"),
            UniquePet.GHOST_QUEEN to Line("{p} FADES AWAY! Nothing can hurt her!", "{p} FADES AWAY! You can't hurt her!"),
            UniquePet.MORRIGAN to Line("{p} BLASTS {e}! Boom!", "{p} BLASTS you! Boom!"),
            UniquePet.DEADMAN to Line("{p} strikes {e} with VOIDWAKER lightning!", "{p} strikes you with VOIDWAKER lightning!"),
            UniquePet.COLD_BLOODED to Line("{p} sends his SKELETONS after {e}!", "{p} sends his SKELETONS after you!"),
            UniquePet.HOLY_SMOKE to Line("{p} strikes {e} with HOLY LIGHTNING!", "{p} strikes you with HOLY LIGHTNING!"),
            UniquePet.LIL_CHICKEN to Line("{p} drops an EGG STORM on {e}!", "{p} drops an EGG STORM on you!"),
            UniquePet.DURIAL321 to Line("{p} WHIPS {n}% run energy out of {e}!", "{p} WHIPS {n}% run energy out of you!"),
            UniquePet.LIL_DICK to Line("{p} SCARES {n}% special energy out of {e}!", "{p} SCARES {n}% special energy out of you!"),
            UniquePet.SMALL_MARK to Line("{p} hits {e} with BLOOD BARRAGE and heals {n}!", "{p} hits you with BLOOD BARRAGE and heals {n}!"),
            UniquePet.COW1337 to Line("{p} CHARGES at {e}! Mad cow!", "{p} CHARGES at you! Mad cow!"),
            UniquePet.AMLODD to Line("{p} SNIPES {e}! He never misses!", "{p} SNIPES you! He never misses!"),
            UniquePet.CADARN to Line("{p} puts TWO ARROWS in {e}!", "{p} puts TWO ARROWS in you!"),
            UniquePet.CRWYS to Line("{p} opens RAPID FIRE on {e}!", "{p} opens RAPID FIRE on you!"),
            UniquePet.IORWERTH to Line("{p} lands a BLOOD ARROW on {e}!", "{p} lands a BLOOD ARROW on you!"),
            UniquePet.MEILYR to Line("{p} PATCHES himself up and heals {n}!", "{p} PATCHES himself up and heals {n}!"),
            UniquePet.TRAHAEARN to Line("{p} turns to CRYSTAL! Half damage for 5 seconds!", "{p} turns to CRYSTAL! Half damage for 5 seconds!"),
            UniquePet.ANNIHILATION to Line("{p} puts TWO DRAGON ARROWS in {e}!", "{p} puts TWO DRAGON ARROWS in you!"),
            UniquePet.ZURIEL to Line("{p} hits {e} with MIASMIC BARRAGE!", "{p} hits you with MIASMIC BARRAGE!"),
            UniquePet.JACK to Line("{p} REAPS everything around him!", "{p} REAPS you!"),
            UniquePet.HOLY_PECKER to Line("{p} HEALS himself!", "{p} HEALS himself!"),
            UniquePet.HOT_WING to Line("{p} hits {e} with ICE CLEAVE!", "{p} hits you with ICE CLEAVE!"),
            UniquePet.TWEET to Line("{p} CLAWS {e}! {n} Defence drained!", "{p} CLAWS you! {n} Defence drained!"),
            UniquePet.SCRAP to Line("{p} BITES {e} three times! Good boy!", "{p} BITES you three times!"),
            UniquePet.SUSHI_CHEF to Line("{p} serves {e} ALL YOU CAN EAT!", "{p} serves you ALL YOU CAN EAT!"),
            UniquePet.KNOCKOUT_BOB to Line("{p} FARTS on {e}! It's green!", "{p} FARTS on you! It's green!"),
            UniquePet.SLIPPERY_STEVE to Line("{p} goes BANANAS on {e}! Two hits!", "{p} goes BANANAS on you! Two hits!"),
            UniquePet.NANA to Line("{p} serves {e} a FACE FULL OF PAN!", "{p} serves you a FACE FULL OF PAN!"),
            UniquePet.BANK_ROBBER to Line("{p} makes a DOUBLE WITHDRAWAL from {e}!", "{p} makes a DOUBLE WITHDRAWAL from you!"),
            UniquePet.YOURE_FIRED to Line("{p} FIRES {e}! With Fire Surge!", "{p} FIRES you! With Fire Surge!"),
            UniquePet.BROKE_BILLY to Line("{p} CRIES, then BONKS {e} with his bowl!", "{p} CRIES, then BONKS you with his bowl!"),
            UniquePet.HEADLESS_BILLY to Line("{p} CRIES, then HEADBUTTS {e} by hand!", "{p} CRIES, then HEADBUTTS you by hand!"),
            UniquePet.DEATH to Line("{p} wakes HER SKELETONS for {e}!", "{p} wakes HER SKELETONS for you!"),
        )

    val SOUL_SPLIT = Line("{p} prays SOUL SPLIT! His hits heal him!", "{p} prays SOUL SPLIT! His hits heal him!")
    val LEECHES: Map<AncientCurse, Line> =
        mapOf(
            AncientCurse.LEECH_STRENGTH to Line("{p} LEECHES {e}'s Strength!", "{p} LEECHES your Strength!"),
            AncientCurse.LEECH_DEFENCE to Line("{p} LEECHES {e}'s Defence!", "{p} LEECHES your Defence!"),
            AncientCurse.LEECH_RANGED to Line("{p} LEECHES {e}'s Ranged!", "{p} LEECHES your Ranged!"),
            AncientCurse.LEECH_MAGIC to Line("{p} LEECHES {e}'s Magic!", "{p} LEECHES your Magic!"),
            AncientCurse.LEECH_ENERGY to Line("{p} LEECHES {e}'s run energy!", "{p} LEECHES your run energy!"),
        )
    val TURMOIL = Line("{p} prays TURMOIL! Harder hits for 15 seconds!", "{p} prays TURMOIL! Harder hits for 15 seconds!")

    /** Each said once in [EFFECT_MEMORY], as an effect: the prayers of the pets that pray ([PetPrayers]). */
    val PRAYERS: Map<FightingPet, List<Line>> =
        (PetPrayers.LEECHES.keys + UniquePet.DEADMAN).associateWith { pet ->
            val own =
                when (pet) {
                    UniquePet.COLD_BLOODED -> listOf(SOUL_SPLIT)
                    UniquePet.DEADMAN -> listOf(TURMOIL)
                    else -> emptyList()
                }
            own + PetPrayers.LEECHES[pet].orEmpty().map(LEECHES::getValue)
        }

    /** A drain or theft from a monster has no number to tell: it has no run energy, no special energy, no prayer. */
    private val LASH_MONSTER = Line("{p} WHIPS {e}!", null)
    private val BOO_MONSTER = Line("{p} SCARES {e}! Boo!", null)

    /** Sever on somebody without a protection prayer. */
    private val SEVER_PLAIN = Line("{p} cuts {e} DEEP!", "{p} cuts you DEEP!")

    /** The god spells on somebody with nothing left to drain. */
    private val GOD_PLAIN =
        mapOf<FightingPet, Line>(
            UniquePet.BATTLEMAGE_SARA to Line("{p} SMITES {e}!", "{p} SMITES you!"),
            UniquePet.BATTLEMAGE_ZAMMY to Line("{p} BURNS {e}!", "{p} BURNS you!"),
            UniquePet.BATTLEMAGE_GUTHIX to Line("{p} CLAWS {e}!", "{p} CLAWS you!"),
            UniquePet.TWEET to Line("{p} CLAWS {e}!", "{p} CLAWS you!"),
        )

    /** Guthan when his master had nothing to heal; Torag and Verac against a monster (it has no run energy and no prayers). */
    private val TORAG_MONSTER = Line("{p} HAMMERS {e}! Defence drained!", null)
    private val VERAC_MONSTER = Line("{p} SMASHES into {e}!", null)

    /** Bosses with a name of their own that the Drop Viewer does not list. */
    private val NAMED =
        setOf("akkha", "ba-ba", "kephri", "zebak", "tekton", "vespula", "vasa nistirio", "great olm", "elvarg", "duke sucellus", "vardorvis", "avatar of destruction",
            "avatar of creation", "barrelchest")

    /** Somebody by his own name, a boss too; an ordinary monster is "the goblin", one without a name "the enemy". */
    fun name(pawn: Pawn): String =
        if (pawn is Player) {
            Misc.formatForDisplay(pawn.username)
        } else {
            monster((pawn as? Npc)?.let { runCatching { it.def.name }.getOrNull() })
        }

    fun monster(name: String?): String {
        // A colour of its own would end the colour of the line.
        val plain = name?.replace(Regex("<[^>]*>"), "")?.trim()
        if (plain.isNullOrEmpty() || plain == "null") return "the enemy"
        val low = plain.lowercase()
        val own = low in gg.rsmod.plugins.content.quests.tab.DropSources.BOSS_NAMES || low in NAMED || " the " in low || plain.any { it.isDigit() }
        return when {
            own -> plain
            low.startsWith("the ") -> "the " + plain.drop(4)
            // "Abyssal demon" but "Black Knight".
            plain.drop(1).none { it.isUpperCase() } -> "the " + plain.replaceFirstChar { it.lowercase() }
            else -> "the $plain"
        }
    }

    fun fill(
        text: String,
        enemy: String,
        n: Int = 0,
    ): String {
        // One point is no "points".
        val one = if (n == 1) text.replace("{n} Prayer points", "1 Prayer point").replace("{n} hitpoints", "1 hitpoint") else text
        // Unhurt he heals nothing, and says so by leaving it out.
        val real = if (n == 0) HEALS.entries.fold(one) { line, (heals, plain) -> line.replace(heals, plain) } else one
        return real.replace("{e}", enemy).replace("{n}", n.toString())
    }

    private val HEALS = mapOf(" and heals {n}" to "", "heals {n} with" to "strikes with")

    /** A word of his own pet to [player]: ready, or how long still. */
    fun note(
        player: Player,
        pet: FightingPet,
        text: String,
        n: Int = 0,
    ) = player.message(line(GOOD, pet.petName, text.replace("{n}", n.toString())))

    /** He ate [food] (its name) and got [healed] hitpoints. */
    fun ate(
        player: Player,
        pet: FightingPet,
        food: String,
        healed: Int,
    ) = note(player, pet, fed(EATS[player.world.random(EATS.size - 1)], food, healed))

    internal fun fed(
        text: String,
        food: String,
        healed: Int,
    ): String = fill(text.replace("{food}", dish(food)), "", healed)

    /** "Shark" is a shark, "2/3 cake" and "Half a meat pie" are still cake and meat pie: the lines put "one" or "your" before it. */
    internal fun dish(name: String): String = name.trim().lowercase().replace(Regex("^(\\d+/\\d+|half an?|slice of) "), "")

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
    const val EFFECT_MEMORY = 150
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
    val RISES = Line("{p} gets back UP! Smaller, but angry!", "{p} gets back UP! Finish it!")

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
        went: Pets.Award,
    ) = owner.message(
        line(
            THEIRS,
            pet.petName,
            when (went) {
                Pets.Award.BANK -> TO_BANK
                Pets.Award.BACKPACK -> TO_BACKPACK
                else -> TO_PERDU
            },
        ),
    )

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
        if (pet.iceCycles > 0 || pet.effect == FightingPet.Effect.ICE || pet.ice.isNotEmpty() || pet == BarrowsPets.Brother.AHRIM) fight += FREEZES to 0
        SPECIALS[pet]?.let { fight += it to exampleOfSpecial(pet) }
        PRAYERS[pet]?.forEach { fight += it to 0 }
        if (pet == UniquePet.HOPELESS_CREATURE) fight += RISES to 0
        val you = fight.mapNotNull { (line, n) -> line.ours?.let { line(OURS, pet.petName, fill(it, EXAMPLE_ENEMY, n)) } }
        val opponent = fight.mapNotNull { (line, n) -> line.theirs?.let { line(THEIRS, his(owner, pet), fill(it, "", n)) } }
        return Examples(
            you + listOfNotNull(line(GOOD, pet.petName, fill(REFUSES, "", BarrowsPets.REFUSE_HEAL)).takeIf { pet == UniquePet.SCRAP }) + line(THEIRS, pet.petName, TO_BANK) + line(GOOD, pet.petName, RECOVERED),
            opponent + line(GOOD, his(owner, pet), DEFEATED),
            BarrowsPetTalk.examineOf(pet),
        )
    }

    /** Who he fights on the pictures. */
    private const val EXAMPLE_ENEMY = "Iron Mike"

    private fun exampleOfEffect(pet: FightingPet): Int =
        when (pet.effect) {
            FightingPet.Effect.HOPELESS -> BarrowsPets.FEEDS
            FightingPet.Effect.LEECH_PRAYER -> BarrowsPets.PRAYER_STOLEN
            FightingPet.Effect.INFESTATION, FightingPet.Effect.LEECH_BLOOD -> BarrowsPets.HEAL_PLAYER
            FightingPet.Effect.FETCH -> BarrowsPets.FETCHED
            else -> pet.maxHitPlayers
        }

    private fun exampleOfSpecial(pet: FightingPet): Int =
        when (pet.special) {
            FightingPet.Special.DRAIN -> BarrowsPets.SPECIAL_DRAIN
            FightingPet.Special.GOD_DRAIN -> if (pet.drains == Skills.PRAYER) BarrowsPets.PRAYER_DRAIN else BarrowsPets.GOD_DRAIN
            FightingPet.Special.DESPAIR -> BarrowsPets.DESPAIR_DRAIN
            FightingPet.Special.WHIP_LASH -> BarrowsPets.SPECIAL_RUN_ENERGY.toInt()
            FightingPet.Special.BIG_BOO -> BarrowsPets.BOO_ENERGY
            FightingPet.Special.BLOOD_BARRAGE -> BarrowsPets.BLOOD_HEAL
            FightingPet.Special.FIRST_AID -> BarrowsPets.AID_HEAL
            else -> 0
        }
}
