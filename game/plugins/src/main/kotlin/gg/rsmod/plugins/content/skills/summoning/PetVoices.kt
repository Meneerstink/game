package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Sfx
import java.io.File

/**
 * N88 part 3 (owner 2026-10-23: "elke osrs pet moet geluid hebben"; decisions in team\prep\N88\research\OVERZICHT.md): OSRS gives
 * its pets no voice, so a pet answers Talk-to once with Jagex's own sound of that creature or its boss (Callisto cub: Callisto's
 * roar), or of its family where the creature has none (Heron: bird_attack); Huberte also screeches on its "cute little thing" line.
 * Eight pets nothing can be sourced for stay silent. Table `data/cfg/pets/pet_voices.tsv`, written by OsrsPetImportTool `table`
 * from its VOICES (pet, variant or * for every variant, OSRS synth, local synth, Jagex name, transcript line or empty, source).
 */
object PetVoices {
    const val PATH = "./data/cfg/pets/pet_voices.tsv"

    /**
     * Full volume, like every other pet cue ([Pets]). N439: Zilyana's table voice is her soft 1500 ms shield reaction,
     * shared by appear, Talk-to and the infrequent idle call; it needs no extra attenuation.
     */
    private const val VOLUME = 255

    data class Row(val pet: String, val variant: String, val localSynth: Int, val name: String, val line: String)

    @Volatile
    private var talk: Map<Int, Int> = emptyMap()

    @Volatile
    private var lines: Map<Int, Map<String, Int>> = emptyMap()

    fun parse(text: List<String>): List<Row> =
        text.filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
            val c = line.split('\t')
            require(c.size >= 6) { "bad pet voice line '$line'" }
            Row(c[0], c[1], c[3].trim().toInt(), c[4], c[5])
        }

    /** The row of [rows] for follower [variant]: its own variant row, else its pet's "*" row. */
    private fun rowFor(
        rows: List<Row>,
        variant: Pets.Variant,
    ): Row? = rows.firstOrNull { it.pet == variant.pet && it.variant == variant.name } ?: rows.firstOrNull { it.pet == variant.pet && it.variant == "*" }

    /**
     * N296 (owner 2026-10-24: "alle honden-pets hetzelfde blafgeluid"): every dog pet barks with the Bloodhound's bark - the 667
     * dogs and puppies and the Hellpuppy - on Talk-to, by itself now and then and when it appears.
     */
    val DOGS = setOf("Bloodhound", "Hellpuppy", "Terrier puppy", "Terrier", "Greyhound puppy", "Greyhound", "Labrador puppy", "Labrador",
        "Dalmatian puppy", "Dalmatian", "Sheepdog puppy", "Sheepdog", "Bulldog puppy", "Bulldog")

    /** The Runecraft guardians' voice: the OSRS GotR guardian sound the Rift guardian speaks with (pet_voices.tsv, local synth). */
    const val RIFT_GUARDIAN_VOICE = 10457

    /** TzTok-Jad's own 667 melee frame sound (seq 9277), as the OSRS TzRek-Jad (pet_voices.tsv). */
    const val TZTOK_JAD_VOICE = 3858

    /**
     * N257 (owner 2026-10-24: "alle pets in de loyalty store maken geen sounds ... geluiden per soort kiezen uit bestaande geluiden,
     * bv. baby monkey -> gorilla- of apengeluiden"): the 667 pets (Loyalty store and the other Summoning-era pets) by species, each
     * with an existing 667 sound of that creature. N299 (owner 2026-10-24: after the monkey call "een soort treingeluid"): the
     * Varrock Museum calls (VM_*) are display loops - VM_MONKEY lays its calls over a 2.5 s looping drone, VM_LIZARD repeats four
     * times over 3.4 s - so the creatures' own calls instead (lengths decoded from the cache, synth_duration_probe): the jungle
     * monkey's four short calls (1.2 s, no drone), the lizard's hiss (0.4 s), the penguin call of Cold War (1.6 s).
     * N405 (owner: the spawn sound is wrong for about half the pets; every voice rendered with the client's SynthSound 2026-10-29):
     * the kitten's mew (peak 18 of 128), the jungle monkey (16) and the vulture (31) were all but inaudible - the kitten's meow,
     * the Trouble Brewing monkeys' chatter and the vulture's cry instead; the 28 silent 667 forms got their creature's own sound
     * (abyssal demon, cockatrice, basilisk, kurask, crawling hand, parrot, imp for the tooth creatures, spider for the
     * sneakerpeeper, the Runecraft guardians' voice, TzTok-Jad's melee frame sound).
     */
    val CLASSIC: Map<String, Int> =
        mapOf(
            "Pet kitten" to Sfx.KITTEN_ATTACK, "Hell-kitten" to Sfx.KITTEN_ATTACK, "Pet cat" to Sfx.PURR, "Overgrown cat" to Sfx.PURR,
            "Clockwork cat" to Sfx.PURR, "Hellcat" to Sfx.CAT_HISS, "Overgrown hellcat" to Sfx.CAT_HISS,
            "Hatchling dragon" to Sfx.BABYDRAGON_ATTACK, "Baby dragon" to Sfx.BABYDRAGON_ATTACK,
            "Baby penguin" to Sfx.PENG_PENGUIN_CALL, "Penguin" to Sfx.PENG_PENGUIN_CALL,
            "Raven chick" to Sfx.BIRD_ATTACK, "Raven" to Sfx.BIRD_ATTACK, "Vulture chick" to Sfx.VULTURE_ATTACK, "Vulture" to Sfx.VULTURE_ATTACK,
            "Saradomin chick" to Sfx.BIRD_TWITTER_1, "Zamorak chick" to Sfx.BIRD_TWITTER_1, "Guthix chick" to Sfx.BIRD_TWITTER_1,
            "Saradomin bird" to Sfx.BIRD_ATTACK, "Zamorak bird" to Sfx.BIRD_ATTACK, "Guthix bird" to Sfx.BIRD_ATTACK,
            "Saradomin owl" to Sfx.OWL_PART_1, "Zamorak hawk" to Sfx.BIRD_ATTACK, "Guthix raptor" to Sfx.BIRD_ATTACK,
            "Baby raccoon" to Sfx.RAT_SQUEAK_1, "Raccoon" to Sfx.RAT_SQUEAK_1, "Baby squirrel" to Sfx.RAT_SQUEAK_2, "Squirrel" to Sfx.RAT_SQUEAK_2,
            "Baby gecko" to Sfx.LIZARD_ATTACK, "Gecko" to Sfx.LIZARD_ATTACK, "Baby chameleon" to Sfx.LIZARD_ATTACK, "Chameleon" to Sfx.LIZARD_ATTACK,
            "Baby monkey" to Sfx.BREW_MONKEY_TALK, "Monkey" to Sfx.BREW_MONKEY_TALK,
            "Baby giant crab" to Sfx.SMALL_CRAB_ATTACK, "Giant crab" to Sfx.ROCK_CRAB_ATTACK,
            "Baby platypus" to Sfx.QUACK, "Platypus" to Sfx.QUACK,
            "Baby icefiend" to Sfx.ICEFIEND_ATTACK,
            "Ex-ex-parrot" to Sfx.PARROT1, "Broav" to Sfx.RAT_SQUEAK_2, "Phoenix eggling" to Sfx.BIRD_ATTACK,
            "Abyssal minion" to Sfx.ABYSSAL_ATTACK, "Creeping hand" to Sfx.HAND_ATTACK, "Minitrice" to Sfx.COCKATRICE_ATTACK,
            "Baby basilisk" to Sfx.BASILISK_ATTACK, "Baby kurask" to Sfx.KURASK_ATTACK, "Rune guardian" to RIFT_GUARDIAN_VOICE,
            "Tooth creature (healthy)" to Sfx.IMP_ATTACK, "Milk tooth creature" to Sfx.IMP_ATTACK,
            "Sneakerpeeper spawn" to Sfx.SMALL_SPIDER_ATTACK, "Sneakerpeeper" to Sfx.SMALL_SPIDER_ATTACK, "Tzrek-jad" to TZTOK_JAD_VOICE,
            // DONATOR-DINGEN (2026-12-24): the Barrows brothers moan like the ghosts they are.
            "Lil' Ahrim" to Sfx.GHOST_ATTACK, "Lil' Dharok" to Sfx.GHOST_ATTACK, "Lil' Guthan" to Sfx.GHOST_ATTACK,
            "Lil' Karil" to Sfx.GHOST_ATTACK, "Lil' Torag" to Sfx.GHOST_ATTACK, "Lil' Verac" to Sfx.GHOST_ATTACK,
            "Pet goblin" to Sfx.GOBLIN_ATTACK, "Pet sheep" to Sfx.SHEEPCALL1,
        )

    /** The voice of a pet species that the table rows do not give: a dog's bark, a 667 pet's species sound. */
    fun speciesVoice(variant: Pets.Variant): Int? {
        val species = if (variant.classic) variant.name else variant.pet
        return when {
            species in DOGS || variant.pet in DOGS -> Sfx.PET_DOG_BARK
            variant.classic -> CLASSIC[species]
            else -> null
        }
    }

    fun install(
        rows: List<Row>,
        variants: List<Pets.Variant>,
    ) {
        val start = rows.filter { it.line.isEmpty() }
        // A dog barks whatever its row says; then the table's own voice; then the 667 species sound. A pet whose transcript lines
        // bark themselves (the Bloodhound) keeps that, so Talk-to does not bark twice; it still barks by itself and on appearing.
        talk = variants.filter { gg.rsmod.plugins.content.npcs.TranscriptDialogue.ownVoice(it.npc) == null }.mapNotNull { v -> (Sfx.PET_DOG_BARK.takeIf { v.pet in DOGS || (v.classic && v.name in DOGS) } ?: rowFor(start, v)?.localSynth ?: speciesVoice(v))?.let { v.npc to it } }.toMap()
        val onLine = rows.filter { it.line.isNotEmpty() }
        lines =
            variants.mapNotNull { v ->
                val own = onLine.filter { it.pet == v.pet && (it.variant == "*" || it.variant == v.name) }
                if (own.isEmpty()) null else v.npc to own.associate { it.line to it.localSynth }
            }.toMap()
    }

    /** N465: the spawn sounds of the OSRS pets, written by OsrsPetImportTool `table` from its APPEARS (same columns as [PATH]). */
    const val APPEAR_PATH = "./data/cfg/pets/pet_appear.tsv"

    @Volatile
    private var appears: Map<Int, Int> = emptyMap()

    /**
     * N465 (owner 2026-10-30: "veel osrs pets gebruik je de verkeerde spawn sounds ... sommige hebben geen spawn sounds dat is
     * correct"): an OSRS pet appears with its boss's own spawn sound from [rows] (a dog barks, N296); without one it appears silently
     * and keeps its voice for Talk-to and now and then while it follows.
     */
    fun installAppear(
        rows: List<Row>,
        variants: List<Pets.Variant>,
    ) {
        appears = variants.filter { !it.classic }.mapNotNull { v -> (Sfx.PET_DOG_BARK.takeIf { v.pet in DOGS } ?: rowFor(rows, v)?.localSynth)?.let { v.npc to it } }.toMap()
    }

    fun load(
        file: File = File(PATH),
        appearFile: File = File(APPEAR_PATH),
    ): Int {
        if (!file.exists()) return 0
        install(parse(file.readLines()), Pets.variants)
        installAppear(if (appearFile.exists()) parse(appearFile.readLines()) else emptyList(), Pets.variants)
        return talk.size
    }

    /** The sound pet [npc] makes when it appears: an OSRS pet's spawn sound ([installAppear]), a 667 pet's own voice; else none. */
    fun appearVoiceOf(npc: Int): Int? {
        val base = Pets.baseNpc(npc)
        val variant = Pets.variantOfNpc(base) ?: return null
        return if (variant.classic) idleVoiceOf(base) else appears[base]
    }

    /** The Talk-to voice of follower npc [npc], or null for a silent pet / no pet. */
    fun voiceOf(npc: Int): Int? = talk[Pets.baseNpc(npc)]

    /** The sound pet [npc] makes on transcript line [text] (Huberte's "*screeches*"), or null. */
    fun lineSound(
        npc: Int,
        text: String,
    ): Int? = lines[Pets.baseNpc(npc)]?.entries?.firstOrNull { text.trim().startsWith(it.key, ignoreCase = true) }?.value

    /**
     * N256 (owner 2026-10-23: "blood hound pet blaft nu alleen als je met hem interact ... blaft bijvoorbeeld om de 10 minuten; hoe
     * zit het met de andere osrs pets"): every pet with a voice also makes it now and then by itself while it follows, after a random
     * 8 to 12 minutes ([IDLE_MIN_CYCLES]..[IDLE_MAX_CYCLES], game cycles of 0.6 s). The silent pets stay silent.
     */
    const val IDLE_MIN_CYCLES = 800
    const val IDLE_MAX_CYCLES = 1200

    private val NEXT_IDLE_CYCLE = AttributeKey<Int>()

    /** Whether the idle voice is due at [cycle], and the cycle the one after it is due ([roll] draws the wait). */
    fun idleDue(
        nextAt: Int?,
        cycle: Int,
        roll: () -> Int,
    ): Pair<Boolean, Int> =
        when {
            nextAt == null -> false to cycle + roll()
            cycle >= nextAt -> true to cycle + roll()
            else -> false to nextAt
        }

    /** The sound pet [npc] makes by itself: its Talk-to voice, else its transcript voice (the Bloodhound's bark), else none. */
    fun idleVoiceOf(npc: Int): Int? = talk[Pets.baseNpc(npc)] ?: gg.rsmod.plugins.content.npcs.TranscriptDialogue.ownVoice(Pets.baseNpc(npc))

    /**
     * N298 (owner 2026-10-24: "alle pets sounds bij spawn moeten ze geluid maken als ze die hebben"): a pet with a voice makes it
     * when it appears - dropped from the inventory, out again after a login, called or brought along after a teleport.
     * N465: an OSRS pet with its boss's spawn sound only ([appearVoiceOf]).
     */
    fun appear(
        player: Player,
        npc: Npc,
    ) {
        val sound = appearVoiceOf(npc.id) ?: return
        FamiliarAudio.play(player, sound, volume = VOLUME, at = npc.tile)
    }

    /** One follow tick of [player]'s pet [npc]: its idle voice when it is due ([idleDue]). */
    fun idle(
        player: Player,
        npc: Npc,
    ) {
        val sound = idleVoiceOf(npc.id) ?: return
        val world = player.world
        val (due, next) = idleDue(player.attr[NEXT_IDLE_CYCLE], world.currentCycle) { world.random(IDLE_MIN_CYCLES..IDLE_MAX_CYCLES) }
        player.attr[NEXT_IDLE_CYCLE] = next
        if (due) FamiliarAudio.play(player, sound, volume = VOLUME, at = npc.tile)
    }

    /**
     * Walking sounds (owner 2026-10-24, C: "beste benadering voor alle drie"): the cache has no step sound of a dog or a crab, so the
     * closest ones - the dragon's step of Dragon Slayer for the baby dragons, the rats' scuttle for the crabs, a soft footstep for
     * every dog and puppy - soft, only while the pet really walks, at most every [STEP_INTERVAL_CYCLES]. Server-side for the pet
     * only: the walk animations are shared with the monsters (seq 21 Baby red dragon, 8101 Giant crab), which stay silent.
     */
    const val STEP_VOLUME = 70
    const val STEP_INTERVAL_CYCLES = 2

    private val LAST_PET_TILE = AttributeKey<gg.rsmod.game.model.Tile>()
    private val NEXT_STEP_CYCLE = AttributeKey<Int>()

    /**
     * N335 N338 N339-N345 (owner 2026-10-24: "geen loopgeluid", "maakt geen enkel geluid"; replaces decision 1 of 2026-10-23 "lopen
     * alleen het echte loopgeluid" for these pets): OSRS pet -> the 667 walk sound of its boss or family, soft like the others.
     * Penance Queen and TzTok-Jad / Greater demon: their own walk sequences' frame sounds (5409: 8473, 9273: 4519, 63: 4494).
     */
    val OSRS_STEPS: Map<String, Int> =
        mapOf(
            "Pet Penance Queen" to 8473, // the Penance Queen's walk (owner: "gebruik die van de Penance Queen")
            "Baron" to 4494, // Duke Sucellus is a demon: the Greater demon's walk
            "Jal-Nib-Rek" to 4519, // TzHaar: TzTok-Jad's walk
            "TzRek-Jad" to 4519, // N400 (owner 2026-10-29): TzTok-Jad's own walk, soft
            "Lil' Zik" to Sfx.TBCU_SPIDER, // Lil' Nylo and the other ToB pets: many small legs
            "Little Nightmare" to Sfx.FOOT_TRAMP_1,
            "Scorpia's offspring" to Sfx.TBCU_SPIDER,
            "Nid" to Sfx.TBCU_SPIDER, // Araxxor's spiderlings
            "Soup" to Sfx.FOOT_TRAMP_1,
            "Youngllef" to Sfx.FOOT_TRAMP_1,
        )

    /** Variants of [OSRS_STEPS] pets that crawl instead: the Little Parasite. */
    private val OSRS_STEP_VARIANTS: Map<String, Int> = mapOf("Little Parasite" to Sfx.TBCU_SPIDER)

    /** The step sound of [variant]'s species, or null for a pet that walks silently. */
    fun stepSound(variant: Pets.Variant): Int? {
        val species = if (variant.classic) variant.name else variant.pet
        return when {
            species in DOGS || variant.pet in DOGS -> Sfx.FOOT_TRAMP_1
            species == "Hatchling dragon" || species == "Baby dragon" -> Sfx.DRAGONSLAYER_DRAGONWALK
            // The rats' scuttle (3101) renders at peak 13 of 128 - inaudible at the step volume; a spider's scuttle (1279, peak 109).
            species == "Baby giant crab" || species == "Giant crab" -> Sfx.TBCU_SPIDER
            // BARROWS-PETS-2512 (owner 2026-12-25: "loop geluiden"): the brothers' own armour (BarrowsPets.Brother.stepSound).
            variant.classic -> BarrowsPets.stepSound(variant)
            else -> OSRS_STEP_VARIANTS[variant.name] ?: OSRS_STEPS[variant.pet]
        }
    }

    /** One follow tick of [player]'s pet [npc]: its soft step sound when it moved since the last tick. */
    fun step(
        player: Player,
        npc: Npc,
    ) {
        val sound = Pets.variantOfNpc(npc.id)?.let { stepSound(it) } ?: return
        val last = player.attr[LAST_PET_TILE]
        player.attr[LAST_PET_TILE] = npc.tile
        if (last == null || last == npc.tile) return
        val cycle = player.world.currentCycle
        if (cycle < (player.attr[NEXT_STEP_CYCLE] ?: 0)) return
        player.attr[NEXT_STEP_CYCLE] = cycle + STEP_INTERVAL_CYCLES
        FamiliarAudio.play(player, sound, volume = STEP_VOLUME, at = npc.tile)
    }

    /** Talk-to on a pet: its voice once, from the pet, heard by the player and the players around it. */
    fun play(
        player: Player,
        npc: Npc,
    ) {
        val sound = talk[Pets.baseNpc(npc.id)] ?: return
        FamiliarAudio.play(player, sound, volume = VOLUME, at = npc.tile)
    }
}
