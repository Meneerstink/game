package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.model.MovementQueue
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.PHOTO_ACTOR_ATTR
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ext.closeFilmChat
import gg.rsmod.plugins.api.ext.closeModalInterface
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.combat.removeCombatTarget
import gg.rsmod.plugins.content.skills.summoning.BarrowsPetTalk
import gg.rsmod.plugins.content.skills.summoning.BarrowsPets
import gg.rsmod.plugins.content.skills.summoning.Familiar
import gg.rsmod.plugins.content.skills.summoning.FightingPet
import gg.rsmod.plugins.content.skills.summoning.PetFilm
import gg.rsmod.plugins.content.skills.summoning.PetFilm.Kind
import gg.rsmod.plugins.content.skills.summoning.PetMessages
import gg.rsmod.plugins.content.skills.summoning.PetVoices
import gg.rsmod.plugins.content.skills.summoning.Pets
import gg.rsmod.plugins.content.skills.summoning.UniquePet

/**
 * PETTOOL-2712 (owner 2026-12-27: "wij willen zien pet attackt met een knop en wordt dan bijvoorbeeld 4 seconden filmd ... een knop moet dit
 * allemaal doen en filmen en dan in meerdere filmpjes"): the server's half of the Photo Studio tab "Pet". The client asks per film:
 *  1. `pet ready <n> <kind> <pet> <line> <seconds> [monster]`: everything is put in place - the pet out or put away, a monster in front of
 *     him - and he waits. Answer: `photopet|ready|<n>|<npc index, -1>|<x>|<z>|<look x>|<look z>|<monster size>`, or `photopet|no|<n>|<why>`.
 *  2. `pet go <n>`, when the camera is ready: `photopet|go|<n>` starts the picture, and one tick later he does it ([PetFilm]).
 *  3. `pet end`: everything as it was.
 * `pet texts <pet>` gives his chat lines for "Chat photos". `pet list` and `pet pick <pet>` fill the tab; `pet tab` opens the Summoning tab, so it is on the film.
 *
 * The stage (owner 2026-12-27: "wij willen de pet 1 keer spawnen en dan met knoppen alles kunnen doen", "meerdere prachtige plekken", "een npc
 * kunnen spawnen die de pets dan attacken"): `pet stage <pet> <place|here> [monster]` goes there, lets him out on his mark and puts the monster
 * down. It stays: after every film he and his owner are back on their marks, also after he was put away. Answer:
 * `photopet|staged|<pet>|<npc index>|<x>|<z>|<look x>|<look z>|<camera dx>|<camera dz>|<place>`. `pet foe [monster]` puts the monster down or
 * takes it away, `pet strike` ends it. The places are in data/cfg/photo-pet-places.txt ([PhotoPetPlaces]).
 */
internal object PhotoPets {
    private class Job(val number: Int, val film: PetFilm, val pet: FightingPet, val seconds: Int, val talk: Words?, val scene: PhotoStudio.Scene) {
        var monster: Npc? = null
        var ready = false
        /** Where he walks to in a film of following. */
        var goal: Tile? = null
        var show: Show? = null
    }

    private val JOB = AttributeKey<Job>()

    /** Where everybody belongs: [mark] = the pet, [me] = his owner, [foe] = the monster, [walk] = where a stroll goes, [camera] = the side to film from. */
    private class Stage(val pet: FightingPet, val scene: PhotoStudio.Scene, val name: String, val mark: Tile, val me: Tile, val foe: Tile?, val walk: Tile?, val camera: Pair<Int, Int>?) {
        /** The monster that stands there between the films, "" = none. */
        var wanted = ""
        var monster: Npc? = null
    }

    private val STAGE = AttributeKey<Stage>()

    /** A film that nobody ends (the client was closed) ends by itself: a minute and a half. */
    private const val FORGOTTEN = 150
    private const val DEFAULT_MONSTER = "Black Knight"
    private const val STROLL = 7

    fun order(player: Player, scene: PhotoStudio.Scene, args: List<String>) {
        when (args.getOrNull(0)) {
            "list" -> list(player)
            "pick" -> find(args.getOrNull(1))?.let { pick(player, it) }
            "ready" -> ready(player, scene, args.drop(1))
            "go" -> player.attr[JOB]?.takeIf { it.ready && it.number == args.getOrNull(1)?.toIntOrNull() }?.let { go(player, it) }
            "end" -> { end(player); restore(player) }
            // STUDIO-SUMMONTAB-2812 (owner 2026-12-28): "Summoning tab" of the Photo Studio.
            "tab" -> gg.rsmod.plugins.content.skills.summoning.FollowerDetailsTab.open(player)
            "texts" -> find(args.getOrNull(1))?.let { texts(player, it) }
            "stage" -> stage(player, scene, args.drop(1))
            "foe" -> foe(player, args.drop(1).joinToString(" ").trim())
            "spot" -> spot(player)
            "strike" -> { end(player); strike(player) }
        }
    }

    private fun find(key: String?): FightingPet? = FightingPet.ALL.firstOrNull { it.key.equals(key, ignoreCase = true) && it.variant != null }

    private fun send(player: Player, text: String) = ClientHud.send(player, "photopet|$text")

    private fun plain(text: String, room: Int): String = text.replace('|', ' ').let { if (it.length <= room) it else it.take(room - 3).trimEnd() + "..." }

    /** Owner 2026-12-27: his camera goes to the same view of the next pet that comes out, so the client has to know which npc that is. */
    fun out(player: Player, npc: Npc) {
        if (PhotoStudio.mayDirect(player)) send(player, "out|${npc.index}")
    }

    private fun list(player: Player) {
        val now = Pets.current(player)?.let { FightingPet.of(it.id) }
        send(player, "list")
        FightingPet.ALL.filter { it.variant != null }.forEach { send(player, "pet|${it.key.lowercase()}|${it.petName}|${if (it === now) 1 else 0}") }
        PhotoPetPlaces.ALL.forEach { send(player, "place|${it.key}|${plain(it.category, 30)}|${plain(it.label, 60)}|${plain(it.text, 110)}") }
        send(player, "listed")
        Pets.current(player)?.let { out(player, it) }
    }

    /** What can be filmed of [pet] and what he can say in it. */
    private fun pick(player: Player, pet: FightingPet) {
        send(player, "pick|${pet.key.lowercase()}|${PetFilm.kinds(pet).joinToString(",") { it.name.lowercase() }}|${monsterFor(pet)}")
        for (kind in PetFilm.kinds(pet)) {
            if (kind == Kind.TALK) talks(pet).forEach { send(player, "line|talk|${plain(it.label, 120)}|${toSeconds(words(it.lines, 0).ticks)}") }
            else choices(pet, kind).forEach { send(player, "line|${kind.name.lowercase()}|${plain(it, 120)}") }
        }
        send(player, "picked|${pet.key.lowercase()}")
    }

    /**
     * CHATFOTO-2812: the lines of [pet] for "Chat photos"; the client puts them in the chatbox itself, so nobody has to fight. Per line
     * `photopet|text|<pet>|<you|opponent|examine>|<line>`, then `photopet|texts|<pet>|<npc>|<combat level>`. An open conversation would lie over the chatbox.
     */
    private fun texts(player: Player, pet: FightingPet) {
        if (player.attr[JOB] != null) return
        player.closeFilmChat()
        val key = pet.key.lowercase()
        val all = PetMessages.examples(PetMessages.name(player), pet)
        for ((side, lines) in listOf("you" to all.you, "opponent" to all.opponent, "examine" to listOf(all.examine))) {
            lines.forEach { send(player, "text|$key|$side|${it.replace('|', ' ')}") }
        }
        // His menu: the client knows the options of the npc, not the level he gets here.
        send(player, "texts|$key|${pet.variant!!.npc}|${pet.combatLevel}")
    }

    /** A place in his dialogue to begin: [label] as the tab shows it, [lines] from there to the end of that conversation. */
    internal class Talk(val label: String, val lines: List<BarrowsPetTalk.Line>)

    /**
     * Owner 2026-12-27: "de interact optie met de pet specifieke teksten laat me ook kiezen uit zijn dialog": every conversation he has, the ones
     * he only has when he is hurt, at home or shown something as well. Whole, so with the question a joke needs, or from a later line of his.
     */
    internal fun talks(pet: FightingPet): List<Talk> {
        val script = BarrowsPetTalk.scriptOf(pet)
        val all = script.chats.mapIndexed { i, chat -> "Chat ${i + 1}" to chat } +
            listOf(
                "Hurt" to script.hurt, "At home" to script.barrows, "Your armour" to script.wearing, "His weapon" to script.weapon, "An item" to script.prop,
                "Stranger" to listOf(script.stranger), "Be quiet" to listOf(script.hushed), "Talk again" to listOf(script.loud),
            )
        return all.flatMap { (name, chat) ->
            listOf(Talk("$name: ${chat.first().text}", chat)) + chat.indices.drop(1).filter { chat[it].pet }.map { Talk("$name, from: ${chat[it].text}", chat.drop(it)) }
        }
    }

    /** What he can say in a film: a line of his dialogue, else one above his head. */
    internal fun choices(pet: FightingPet, kind: Kind): List<String> = if (kind == Kind.TALK) talks(pet).map { it.label } else PetFilm.lines(pet, kind)

    /** Cow1337 is out for cows. */
    internal fun monsterFor(pet: FightingPet): String = if (pet == UniquePet.COW1337) "Cow" else DEFAULT_MONSTER

    /** Game ticks that [line] stays up: long enough to read. */
    internal fun readTicks(line: String): Int = (3 + line.length / 30).coerceAtMost(6)

    /** What is said and how long that takes; the last line stays until the end of it. */
    internal class Words(val lines: List<BarrowsPetTalk.Line>, val ticks: Int)

    /**
     * Owner 2026-12-27: "kan er ook een andere timer voor interact bij". 0 [seconds] = the whole conversation, so that everything can be read; else
     * as many lines as fit, never half a line and always one of his own.
     */
    internal fun words(chat: List<BarrowsPetTalk.Line>, seconds: Int): Words {
        val room = if (seconds <= 0) Int.MAX_VALUE else ticks(seconds.coerceAtMost(30))
        var used = 0
        val fits = chat.takeWhile { line -> used += readTicks(line.text); used <= room }
        val said = if (fits.any { it.pet }) fits else chat.take(chat.indexOfFirst { it.pet } + 1)
        val needs = said.sumOf { readTicks(it.text) }
        return Words(said, if (seconds <= 0) needs else maxOf(needs, room))
    }

    /** `<which line>,<seconds>`, the seconds 0 or left out = the whole conversation. */
    private fun wordsOf(pet: FightingPet, line: Int?, seconds: Int?): Words = words(talks(pet).let { it.getOrElse(line ?: 0) { _ -> it.first() }.lines }, seconds ?: 0)

    private fun toSeconds(ticks: Int): Int = (ticks * 3 + 4) / 5

    private fun ticks(seconds: Int): Int = (seconds * 5 + 2) / 3

    /**
     * Owner 2026-12-27: "1 knop erbij waarbij de combat pet spawnd, lopen ook paar seconden, een npc attackt 5 seconden, daarna zijn special aan of
     * uit vinken en dan pick je hem weer up", "dan moet je ook nog seconden instellen"; 2026-12-28: "geen effect of passive die je kan forceren ook
     * kun je de diverse opties bij all in one knop niet uitzetten". Every part has a time of its own in seconds and is left out when it is null:
     * coming out, [words], [walk], [fight] (from his first attack), his [effect] or passive and his [special] move (each from the hit), and going
     * away. From the client a letter and the seconds per part that is on, `o3,t8,l4,w3,f5,e3,s3,g3` (l = which line he talks about); 0 seconds = as
     * long as it takes by itself, for talking the whole conversation. Getting up and falling apart take three; longer is standing still.
     */
    internal class Show(val out: Int? = null, val words: Words? = null, val walk: Int? = null, val fight: Int? = null, val effect: Int? = null, val special: Int? = null, val gone: Int? = null) {
        /** There is somebody to fight in it. */
        val fights: Boolean get() = fight != null || effect != null || special != null
        val empty: Boolean get() = out == null && words == null && walk == null && !fights && gone == null

        /** The longest it can take, with [ROOM] to spare: the film ends when he is ready, never before. */
        val seconds: Int
            get() = toSeconds(1 + ROOM + time(out) + (words?.ticks ?: 0) + time(walk) + (if (fights) REACH else 0) + time(fight) + listOfNotNull(effect, special).sumOf { SWING + time(it) } + time(gone))

        private fun time(seconds: Int?): Int = seconds?.let { ticks(it) } ?: 0

        companion object {
            /** Ticks: the way to the monster, to spare, until the next swing. */
            const val REACH = 14
            const val ROOM = 5
            const val SWING = 8

            fun of(text: String?, pet: FightingPet): Show {
                val parts = text.orEmpty().split(',').filter { it.isNotEmpty() }.associate { it.first() to it.drop(1).toIntOrNull() }
                fun part(letter: Char, byItself: Int, range: IntRange): Int? = parts[letter]?.let { if (it <= 0) byItself else it.coerceIn(range) }
                val kinds = PetFilm.kinds(pet)
                return Show(
                    out = part('o', 3, 3..6), words = parts['t']?.let { wordsOf(pet, parts['l'], it) }, walk = part('w', 3, 2..8), fight = part('f', 5, 2..20),
                    effect = part('e', 3, 2..6)?.takeIf { Kind.EFFECT in kinds }, special = part('s', 3, 2..6)?.takeIf { Kind.SPECIAL in kinds }, gone = part('g', 3, 3..6),
                )
            }
        }
    }

    // ---- 1. in place --------------------------------------------------------------------------------------------------------

    private fun ready(player: Player, scene: PhotoStudio.Scene, args: List<String>) {
        val number = args.getOrNull(0)?.toIntOrNull() ?: return
        fun no(why: String) = refuse(player, number, why)
        val kind = Kind.values().firstOrNull { it.name.equals(args.getOrNull(1), ignoreCase = true) } ?: return no("Unknown film.")
        val pet = find(args.getOrNull(2)) ?: return no("Unknown pet.")
        end(player)
        val stage = player.attr[STAGE]?.takeIf { it.pet === pet && it.me.isWithinRadius(player.tile, 24) }
        if (stage == null) strike(player)
        if (kind !in PetFilm.kinds(pet)) return no("${pet.petName} has no ${kind.name.lowercase()} to show.")
        if (!player.isAlive()) return no("You are dead.")
        if (Familiar.current(player) != null) return no("Dismiss your Summoning familiar first.")
        val pick = args.getOrNull(3)?.toIntOrNull() ?: -1
        val seconds = (args.getOrNull(4)?.toIntOrNull() ?: 4).coerceIn(1, 30)
        val monster = args.drop(5).joinToString(" ").trim().ifEmpty { monsterFor(pet) }
        val talk = if (kind == Kind.TALK) args.getOrNull(3).orEmpty().split(',').map { it.toIntOrNull() }.let { wordsOf(pet, it.getOrNull(0), it.getOrNull(1)) } else null
        val said = if (kind == Kind.TALK) null else PetFilm.lines(pet, kind).getOrNull(pick) ?: if (kind == Kind.EFFECT) PetFilm.effectLine(pet) else null
        val job = Job(number, PetFilm(kind, said), pet, seconds, talk, scene)
        if (kind == Kind.SHOW) {
            val show = Show.of(args.getOrNull(3), pet)
            if (show.empty) return no("Switch on at least one part of All in one.")
            job.show = show
        }
        player.attr[JOB] = job
        PetFilm.start(player, job.film)
        player.closeModalInterface()
        player.closeFilmChat()
        player.interruptQueues()
        player.removeCombatTarget()
        BarrowsPets.endRest(player)
        player.world.queue {
            val problem = prepare(player, job, monster)
            if (player.attr[JOB] !== job) return@queue
            if (problem != null) {
                end(player)
                refuse(player, number, problem)
                return@queue
            }
            job.ready = true
            // Where the camera has to look: at him, or at the tile where he is about to come out.
            val out = Pets.current(player)
            val spot = out?.tile ?: Familiar.placementTile(player, pet.variant!!.npc)
            // What he looks at, in half tiles (the middle of a tile or of a big monster): the camera stands beside that line.
            if (kind == Kind.FOLLOW) job.goal = stage?.walk ?: PhotoStudio.strollTile(player, STROLL)
            val foe = job.monster
            val look = foe?.tile ?: job.goal ?: player.tile
            val size = foe?.getSize() ?: 1
            // How long it takes; 0 = as long as the client likes.
            val long = job.show?.seconds ?: talk?.let { toSeconds(it.ticks + 2 + Show.ROOM) } ?: 0
            send(player, "ready|$number|${out?.index ?: -1}|${spot.x}|${spot.z}|${look.x * 2 + size}|${look.z * 2 + size}|${foe?.getSize() ?: 0}|${sideOf(stage)}|$long")
            wait(FORGOTTEN + ticks(long))
            if (player.attr[JOB] === job) {
                end(player)
                restore(player)
            }
        }
    }

    private fun sideOf(stage: Stage?): String = "${stage?.camera?.first ?: 0}|${stage?.camera?.second ?: 0}"

    private fun refuse(player: Player, number: Int, why: String) = send(player, "no|$number|${plain(why, 150)}")

    /** Null = everything stands ready, else what is wrong. */
    private suspend fun QueueTask.prepare(player: Player, job: Job, monster: String): String? {
        val spawn = job.film.kind == Kind.SPAWN || job.show?.out != null
        val stage = player.attr[STAGE]
        if (stage != null) {
            if (job.film.kind !in FIGHTS) takeAway(stage)
            marks(player, stage)
        }
        Pets.current(player)?.let { out ->
            out.removeCombatTarget()
            if (spawn || FightingPet.of(out.id) !== job.pet) {
                if (!player.inventory.hasSpace) return "Make room in your backpack first."
                Pets.pickUp(player, out)
                wait(5) // he falls apart first
            }
        }
        if (Pets.current(player) == null) {
            slotOf(player, job.pet)?.let { return bringOut(player, job, spawn, it) ?: stand(player, job, monster) }
        }
        return stand(player, job, monster)
    }

    /** Lets him come out, unless the film is about exactly that. */
    private suspend fun QueueTask.bringOut(player: Player, job: Job, spawn: Boolean, found: Found): String? {
        if (found.why != null) return found.why
        if (spawn) return null
        Pets.drop(player, player.inventory[found.slot]?.id ?: return "He is not in your backpack any more.", found.slot)
        if (Pets.current(player) == null) return "${job.pet.petName} could not come out: your chatbox says why."
        wait(6) // the glow and getting up
        return null
    }

    private suspend fun QueueTask.stand(player: Player, job: Job, name: String): String? {
        if (job.film.kind == Kind.SPAWN) return null
        job.show?.let { return beforeShow(player, job, it, name) }
        val pet = Pets.current(player)?.takeIf { FightingPet.of(it.id) === job.pet } ?: return "${job.pet.petName} is not out."
        val full = pet.getMaximumLifepoints()
        pet.setCurrentLifepoints(if (PetFilm.needsWounds(job.pet, job.film.kind)) full * 2 / 5 else full)
        if (job.film.kind != Kind.ATTACK && job.film.kind != Kind.SPECIAL && job.film.kind != Kind.EFFECT) {
            player.facePawn(pet)
            pet.facePawn(player)
            wait(1)
            return null
        }
        val stage = player.attr[STAGE]
        val standing = stage?.monster?.takeIf { stage.wanted.equals(name, ignoreCase = true) && player.world.npcs.contains(it) }
        if (standing == null) stage?.let { takeAway(it) }
        val monster = standing ?: PhotoStudio.filmMonster(player, job.scene, name, stage?.foe) ?: return "There is no room for '$name' here, or no monster with that name."
        job.monster = monster
        pet.attr[PHOTO_ACTOR_ATTR] = true
        wait(2)
        if (player.attr[JOB] !== job || Pets.current(player) !== pet) return "Stopped."
        player.faceTile(monster.tile)
        if (!BarrowsPets.command(player, monster, silent = true)) return "${job.pet.petName} can't fight here: go to another place."
        for (tick in 0 until 20) {
            if (job.film.inPlace) return null
            wait(1)
            if (player.attr[JOB] !== job) return "Stopped."
        }
        return "${job.pet.petName} can't get to the monster: stand on an open spot."
    }

    /** [Kind.SHOW]: where they walk to, and the monster waits near the end of it, so nothing has to appear while the camera runs. */
    private fun beforeShow(player: Player, job: Job, show: Show, name: String): String? {
        job.goal = show.walk?.let { PhotoStudio.strollTile(player, ticks(it)) }
        Pets.current(player)?.let { pet ->
            pet.setCurrentLifepoints(pet.getMaximumLifepoints())
            player.facePawn(pet)
            pet.facePawn(player)
        }
        if (!show.fights) return null
        // Past the end of the walk, not on the way there: they would walk right through him.
        val spot = job.goal?.let { beyond(player.tile, it) }
        job.monster = PhotoStudio.filmMonster(player, job.scene, name, spot, job.goal ?: player.tile) ?: return "There is no room for '$name' here, or no monster with that name."
        return null
    }

    /** [PAST] tiles further than [goal], seen from [start]; they are on one straight line. */
    internal fun beyond(start: Tile, goal: Tile): Tile = goal.transform(Integer.signum(goal.x - start.x) * PAST, Integer.signum(goal.z - start.z) * PAST, 0)

    private const val PAST = 4

    private class Found(val slot: Int, val why: String?)

    /** Where he is in the backpack; from the bank he is fetched, and an admin who has none gets one as with `::fightpet`. */
    private fun slotOf(player: Player, pet: FightingPet): Found? {
        val name = pet.petName
        fun slot() = (0 until player.inventory.capacity).firstOrNull { i -> player.inventory[i]?.let { isHe(it.id, pet) } == true }
        slot()?.let { return Found(it, null) }
        if (!player.inventory.hasSpace) return Found(-1, "Make room in your backpack first.")
        val banked = player.bank.rawItems.firstOrNull { it != null && it.amount > 0 && isHe(it.id, pet) }
        if (banked != null) {
            if (!player.bank.remove(banked.id, 1, assureFullRemoval = true).hasSucceeded()) return Found(-1, "$name could not be taken from your bank.")
            player.inventory.add(banked.id, 1, assureFullInsertion = true)
            return slot()?.let { Found(it, null) } ?: Found(-1, "$name could not be taken from your bank.")
        }
        val variant = pet.variant ?: return Found(-1, "Unknown pet.")
        Pets.award(player, variant.pet, variant.item, purchased = true)
        // He came out by himself, went into the backpack, or is somewhere else already (Perdu, a menagerie).
        Pets.current(player)?.let { Pets.pickUp(player, it) }
        return slot()?.let { Found(it, null) } ?: Found(-1, "You have $name already, but not with you or in your bank.")
    }

    private fun isHe(item: Int, pet: FightingPet): Boolean = FightingPet.of(Pets.variantOfItem(item)) === pet

    // ---- 2. the camera runs ---------------------------------------------------------------------------------------------------

    private fun go(player: Player, job: Job) {
        job.ready = false
        send(player, "go|${job.number}")
        player.world.queue {
            wait(1)
            if (player.attr[JOB] !== job) return@queue
            val pet = Pets.current(player)
            job.film.holds = false
            when (job.film.kind) {
                Kind.SPAWN -> slotOf(player, job.pet)?.takeIf { it.why == null }?.let { Pets.drop(player, player.inventory[it.slot]!!.id, it.slot) }
                Kind.DESPAWN -> pet?.let { Pets.pickUp(player, it) }
                Kind.ATTACK -> job.film.line?.let { pet?.forceChat(it) }
                Kind.SPECIAL, Kind.EFFECT -> {}
                Kind.FOLLOW -> {
                    job.goal?.let { player.resetFacePawn(); player.walkTo(it, MovementQueue.StepType.FORCED_WALK) }
                    wait(3)
                    if (player.attr[JOB] === job) job.film.line?.let { pet?.forceChat(it) }
                }
                Kind.TALK -> if (pet != null) {
                    if (!speak(player, job, pet, job.talk ?: return@queue)) return@queue
                    wait(1)
                    if (player.attr[JOB] === job) send(player, "done|${job.number}")
                }
                Kind.SHOW -> {
                    val why = show(player, job)
                    if (player.attr[JOB] !== job) return@queue
                    if (why != null) refuse(player, job.number, why) else send(player, "done|${job.number}")
                }
            }
            if (job.film.kind == Kind.SPAWN && Pets.current(player) == null && player.attr[JOB] === job) refuse(player, job.number, "${job.pet.petName} could not come out: your chatbox says why.")
        }
    }

    /** His voice and the conversation; false = stopped. The last box stays. */
    private suspend fun QueueTask.speak(player: Player, job: Job, pet: Npc, words: Words): Boolean {
        PetVoices.play(player, pet)
        var left = words.ticks
        for ((i, line) in words.lines.withIndex()) {
            BarrowsPetTalk.sayForFilm(player, pet, line)
            val stays = if (i == words.lines.lastIndex) left else readTicks(line.text)
            left -= stays
            wait(stays)
            if (player.attr[JOB] !== job) return false
        }
        return true
    }

    /** The parts that are on, in this order: he comes out, talks, walks along, fights, shows his effect and his special move and is picked up. Null = it went well. */
    private suspend fun QueueTask.show(player: Player, job: Job): String? {
        val show = job.show ?: return null
        fun going() = player.attr[JOB] === job
        if (show.out != null) {
            val found = slotOf(player, job.pet)
            if (found?.why != null) return found.why
            found?.let { Pets.drop(player, player.inventory[it.slot]!!.id, it.slot) }
        }
        val pet = Pets.current(player)?.takeIf { FightingPet.of(it.id) === job.pet } ?: return "${job.pet.petName} could not come out: your chatbox says why."
        if (show.out != null) {
            wait(ticks(show.out))
            if (!going()) return null
        }
        show.words?.let { words ->
            player.facePawn(pet)
            pet.facePawn(player)
            if (!speak(player, job, pet, words)) return null
            player.closeFilmChat()
        }
        pet.resetFacePawn()
        job.goal?.let { goal ->
            player.resetFacePawn()
            player.walkTo(goal, MovementQueue.StepType.FORCED_WALK)
            for (tick in 0..ticks(show.walk ?: 0)) {
                if (player.tile == goal) break
                wait(1)
                if (!going()) return null
            }
        }
        if (show.fights) {
            fight(player, job, show, pet)?.let { return it }
            if (!going()) return null
        }
        if (show.gone != null) {
            Pets.current(player)?.let { Pets.pickUp(player, it) }
            wait(ticks(show.gone))
        }
        return null
    }

    /** Ordinary attacks as long as [Show.fight] says, then one attack with his effect and one special move, whichever are on. */
    private suspend fun QueueTask.fight(player: Player, job: Job, show: Show, pet: Npc): String? {
        fun going() = player.attr[JOB] === job
        val monster = job.monster?.takeIf { player.world.npcs.contains(it) } ?: return "The monster is gone."
        val moves = listOfNotNull(show.effect?.let { Kind.EFFECT to it }, show.special?.let { Kind.SPECIAL to it })
        fun force(kind: Kind) {
            if (PetFilm.needsWounds(job.pet, kind)) pet.setCurrentLifepoints(pet.getMaximumLifepoints() * 2 / 5)
            if (kind == Kind.SPECIAL) job.film.specialNext() else job.film.effectNext(PetFilm.effectLine(job.pet))
        }
        pet.attr[PHOTO_ACTOR_ATTR] = true
        player.resetFacePawn()
        player.faceTile(monster.tile)
        // Without ordinary attacks his very first one is already the move.
        if (show.fight == null) force(moves.first().first)
        if (!BarrowsPets.command(player, monster, silent = true)) return "${job.pet.petName} can't fight here: go to another place."
        if (!attacked(player, job, 0, Show.REACH)) return if (going()) "${job.pet.petName} can't get to the monster: stand on an open spot." else null
        show.fight?.let { wait(ticks(it)) }
        moves.forEachIndexed { i, (kind, seconds) ->
            if (!going()) return null
            if (show.fight != null || i > 0) {
                force(kind)
                if (!attacked(player, job, job.film.attacks, Show.SWING)) return null
            }
            wait(ticks(seconds))
        }
        if (!going()) return null
        pet.removeCombatTarget()
        quiet(monster)
        return null
    }

    /** Waits until he attacked more than [before] times, at most [ticks]. */
    private suspend fun QueueTask.attacked(player: Player, job: Job, before: Int, ticks: Int): Boolean {
        for (tick in 0 until ticks) {
            if (job.film.attacks > before) return true
            wait(1)
            if (player.attr[JOB] !== job) return false
        }
        return job.film.attacks > before
    }

    // ---- the stage --------------------------------------------------------------------------------------------------------------

    private val FIGHTS = setOf(Kind.ATTACK, Kind.SPECIAL, Kind.EFFECT)

    private fun stage(player: Player, scene: PhotoStudio.Scene, args: List<String>) {
        fun no(why: String) = send(player, "unstaged|${plain(why, 150)}")
        val pet = find(args.getOrNull(0)) ?: return no("Unknown pet.")
        val key = args.getOrNull(1) ?: "here"
        val place = if (key == "here") null else PhotoPetPlaces.own(key) ?: PhotoPetPlaces.place(key) ?: return no("That place does not exist any more.")
        val monster = args.drop(2).joinToString(" ").trim()
        end(player)
        strike(player)
        if (!player.isAlive()) return no("You are dead.")
        if (Familiar.current(player) != null) return no("Dismiss your Summoning familiar first.")
        player.closeModalInterface()
        player.interruptQueues()
        player.removeCombatTarget()
        BarrowsPets.endRest(player)
        val turn = ++turns
        player.attr[TURN] = turn
        player.world.queue {
            val middle = place?.at
            if (middle != null) {
                player.teleportTo(middle)
                wait(3) // the place is loaded
            }
            if (player.attr[TURN] != turn) return@queue
            fun spot(name: String, otherwise: Pair<Int, Int>) = (place?.spot(name) ?: otherwise).let { (x, z) -> middle!!.transform(x, z, 0) }
            val mark = if (middle == null) Familiar.placementTile(player, pet.variant!!.npc) else PhotoStudio.openNear(player, middle) ?: return@queue no("There is no room on that place.")
            val me = if (middle == null) player.tile else PhotoStudio.openNear(player, PhotoPetPlaces.beside(place!!.spot("view") ?: (1 to 0)).let { (x, z) -> middle.transform(x, z, 0) }, not = mark) ?: return@queue no("There is no room on that place.")
            val stage = Stage(pet, scene, place?.label ?: "Where I stand", mark, me, middle?.let { spot("foe", 4 to 0) }, middle?.let { spot("walk", 6 to 0) }?.let { PhotoStudio.openNear(player, it) }, place?.spot("view"))
            stage.wanted = monster
            player.attr[STAGE] = stage
            val why = bringBack(player, stage)
            if (player.attr[STAGE] !== stage) return@queue
            if (why != null) {
                strike(player)
                return@queue no(why)
            }
            if (place != null && place.light.isNotEmpty()) ClientHud.send(player, "photolight|${PhotoDirector.lightOf(place)}|1")
            if (Pets.current(player) == null) return@queue no("${pet.petName} is not out.")
            if (monster.isNotEmpty() && !putDown(player, stage)) player.message("There is no room for '$monster' here, or no monster with that name.")
            ready(player, stage)
        }
    }

    /** Tells the camera where he stands: after setting up, and again after every film (he is another npc when he was put away). */
    private fun ready(player: Player, stage: Stage) {
        val out = Pets.current(player) ?: return
        send(player, "staged|${stage.pet.key.lowercase()}|${out.index}|${stage.mark.x}|${stage.mark.z}|${stage.me.x * 2 + 1}|${stage.me.z * 2 + 1}|${sideOf(stage)}|${plain(stage.name, 60)}")
    }

    private var turns = 0
    private val TURN = AttributeKey<Int>()

    /** He stands on his mark and looks at his owner; null = it went well. */
    private suspend fun QueueTask.bringBack(player: Player, stage: Stage): String? {
        marks(player, stage)
        Pets.current(player)?.let { out ->
            if (FightingPet.of(out.id) !== stage.pet) {
                if (!player.inventory.hasSpace) return "Make room in your backpack first."
                Pets.pickUp(player, out)
                wait(5)
            }
        }
        if (Pets.current(player) == null) {
            val found = slotOf(player, stage.pet)
            if (found != null) {
                if (found.why != null) return found.why
                Pets.drop(player, player.inventory[found.slot]?.id ?: return "He is not in your backpack any more.", found.slot)
                if (Pets.current(player) == null) return "${stage.pet.petName} could not come out: your chatbox says why."
                wait(4)
            }
        }
        Pets.current(player)?.let { player.facePawn(it); it.facePawn(player) }
        wait(1)
        return null
    }

    /** His owner and the pet that is out go back to where they belong. */
    private fun marks(player: Player, stage: Stage) {
        PetFilm.mark(player, stage.mark)
        if (player.tile != stage.me) {
            player.resetFacePawn()
            player.teleportTo(stage.me)
        }
        Pets.current(player)?.takeIf { FightingPet.of(it.id) === stage.pet && it.tile != stage.mark && !it.isDead() }?.let {
            it.removeCombatTarget()
            it.teleportNpc(stage.mark)
        }
    }

    /** After the last film: he comes out again when that one put him away, and the monster stands there again. */
    private fun restore(player: Player) {
        val stage = player.attr[STAGE] ?: return
        player.world.queue {
            wait(2)
            if (player.attr[STAGE] !== stage || player.attr[JOB] != null) return@queue
            if (!stage.me.isWithinRadius(player.tile, 24)) return@queue strike(player) // he left
            val why = bringBack(player, stage)
            if (player.attr[STAGE] !== stage || player.attr[JOB] != null) return@queue
            if (why != null) {
                strike(player)
                return@queue send(player, "unstaged|${plain(why, 150)}")
            }
            if (stage.wanted.isNotEmpty() && stage.monster == null) putDown(player, stage)
            ready(player, stage)
        }
    }

    private fun putDown(player: Player, stage: Stage): Boolean {
        takeAway(stage)
        stage.monster = PhotoStudio.filmMonster(player, stage.scene, stage.wanted, stage.foe)
        return stage.monster != null
    }

    private fun takeAway(stage: Stage) {
        stage.monster?.let { PhotoStudio.removeMonster(stage.scene, it) }
        stage.monster = null
    }

    /** The standing monster forgets the fight. */
    private fun quiet(monster: Npc) {
        monster.removeCombatTarget()
        monster.resetFacePawn()
        monster.setCurrentLifepoints(monster.getMaximumLifepoints())
    }

    /** The button "Monster": the one that is asked for comes, or the one that stands there goes. */
    private fun foe(player: Player, name: String) {
        val stage = player.attr[STAGE] ?: return player.message("Set up your pet first.")
        if (player.attr[JOB] != null) return
        val same = stage.monster != null && stage.wanted.equals(name, ignoreCase = true)
        takeAway(stage)
        stage.wanted = if (same) "" else name
        if (stage.wanted.isNotEmpty() && !putDown(player, stage)) {
            player.message("There is no room for '$name' here, or no monster with that name.")
            stage.wanted = ""
        }
        send(player, "foe|${stage.wanted}")
    }

    /** "Save this spot": where he stands, unless that is a room that only exists now. */
    private fun spot(player: Player) {
        if (player.world.instanceAllocator.getMap(player.tile) != null) return send(player, "nospot|This is a room of your own that is gone later: choose a spot outside.")
        send(player, "spot|${player.tile.x}|${player.tile.z}|${player.tile.height}")
    }

    private fun strike(player: Player) {
        PetFilm.mark(player, null)
        val stage = player.attr[STAGE] ?: return
        player.attr.remove(STAGE)
        takeAway(stage)
        send(player, "unstaged|")
    }

    fun logout(player: Player) {
        PetFilm.stop(player)
        PetFilm.mark(player, null)
        player.attr.remove(STAGE)
        player.attr.remove(TURN)
        player.attr.remove(JOB)
    }

    // ---- 3. everything as it was ------------------------------------------------------------------------------------------------

    private fun end(player: Player) {
        val job = player.attr[JOB] ?: return
        player.attr.remove(JOB)
        PetFilm.stop(player)
        job.monster?.let { if (player.attr[STAGE]?.monster === it) quiet(it) else PhotoStudio.removeMonster(job.scene, it) }
        if (job.film.kind == Kind.TALK || job.show?.words != null) player.closeFilmChat()
        player.resetFacePawn()
        Pets.current(player)?.let { pet ->
            pet.removeCombatTarget()
            pet.resetFacePawn()
            pet.attr.remove(PHOTO_ACTOR_ATTR)
            if (!pet.isDead()) pet.setCurrentLifepoints(pet.getMaximumLifepoints())
        }
        BarrowsPets.endRest(player)
    }
}
