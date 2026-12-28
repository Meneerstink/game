package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.skills.summoning.BarrowsPetTalk
import gg.rsmod.plugins.content.skills.summoning.BarrowsPetTalk.Moment
import gg.rsmod.plugins.content.skills.summoning.BarrowsPets.Brother
import gg.rsmod.plugins.content.skills.summoning.FightingPet
import gg.rsmod.plugins.content.skills.summoning.PetFilm
import gg.rsmod.plugins.content.skills.summoning.PetFilm.Kind
import gg.rsmod.plugins.content.skills.summoning.UniquePet
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** PETTOOL-2712 (owner 2026-12-27: "een knop moet dit allemaal doen en filmen en dan in meerdere filmpjes"): the films of the fighting pets. */
class PhotoPetsTests {
    @Test
    fun `every pet can be filmed coming out, following, talking, fighting and leaving, and has something to say`() {
        assertEquals(35, FightingPet.ALL.size)
        for (pet in FightingPet.ALL) {
            val kinds = PetFilm.kinds(pet)
            assertTrue(kinds.containsAll(listOf(Kind.SPAWN, Kind.FOLLOW, Kind.TALK, Kind.ATTACK, Kind.DESPAWN)), pet.petName)
            for (kind in kinds - Kind.SHOW) {
                val lines = PhotoPets.choices(pet, kind)
                assertTrue(lines.isNotEmpty(), "${pet.petName} $kind")
                // One console message carries at most 200 characters; the tab cuts what is longer than 120.
                lines.forEach { assertFalse('{' in it || '|' in it, it) }
            }
        }
    }

    @Test
    fun `every line of his dialogue can be chosen`() {
        for (pet in FightingPet.ALL) {
            val script = BarrowsPetTalk.scriptOf(pet)
            val labels = PhotoPets.choices(pet, Kind.TALK)
            assertEquals(labels.size, labels.toSet().size, "${pet.petName}: no choice twice")
            assertTrue(labels.size in 10..200, "${pet.petName}: ${labels.size} lines, the tab takes 200")
            (script.chats.flatten() + script.hurt + script.barrows + script.wearing + script.weapon + script.prop + script.stranger + script.hushed + script.loud)
                .filter { it.pet }.forEach { line -> assertTrue(labels.any { it.endsWith(": ${line.text}") }, "${pet.petName}: ${line.text}") }
        }
    }

    @Test
    fun `only who has a special move or an effect to see gets that film`() {
        val without = FightingPet.ALL.filter { Kind.SPECIAL !in PetFilm.kinds(it) }
        val gear = listOf(UniquePet.AMLODD, UniquePet.CADARN, UniquePet.CRWYS, UniquePet.IORWERTH, UniquePet.MEILYR, UniquePet.TRAHAEARN, UniquePet.ANNIHILATION, UniquePet.ZURIEL)
        assertEquals(setOf<FightingPet>(UniquePet.LIL_CHICKEN, UniquePet.DURIAL321, UniquePet.LIL_DICK, UniquePet.SMALL_MARK, UniquePet.COW1337, UniquePet.JACK) + gear, without.toSet())
        val effects = FightingPet.ALL.filter { Kind.EFFECT in PetFilm.kinds(it) }
        assertEquals(FightingPet.ALL.filter { it.effect != FightingPet.Effect.NONE || it.ice != null }.toSet(), effects.toSet(), "every effect and every passive can be forced")
        assertTrue(effects.containsAll(Brother.values().toList()) && UniquePet.GHOST_QUEEN in effects && UniquePet.ZURIEL in effects)
        // What shows nothing by itself gets a line of his own; the others speak for themselves.
        for (pet in effects) assertEquals(PetFilm.showsEffect(pet), PetFilm.effectLine(pet) == null, pet.petName)
        assertEquals("Cow", PhotoPets.monsterFor(UniquePet.COW1337))
    }

    @Test
    fun `the special is forced once, then he attacks as always`() {
        val film = PetFilm(Kind.SPECIAL)
        assertTrue(film.holds, "he waits for the camera")
        assertTrue(film.forces(Kind.SPECIAL))
        assertFalse(film.forces(Kind.EFFECT))
        film.shown()
        assertFalse(film.forces(Kind.SPECIAL))
        assertFalse(PetFilm(Kind.ATTACK).forces(Kind.SPECIAL), "an ordinary attack stays ordinary")
    }

    @Test
    fun `in a film he says the chosen line and nothing else`() {
        val owner = mockk<Player>(relaxed = true)
        every { owner.attr } returns AttributeMap()
        val pet = mockk<Npc>(relaxed = true)
        every { pet.owner } returns owner
        PetFilm.start(owner, PetFilm(Kind.SPAWN, "Hello there."))
        assertFalse(BarrowsPetTalk.shout(pet, Brother.KARIL, Moment.RANDOM))
        assertTrue(BarrowsPetTalk.shout(pet, Brother.KARIL, Moment.APPEARS))
        verify(exactly = 1) { pet.forceChat(any<String>()) }
        verify { pet.forceChat("Hello there.") }
        PetFilm.stop(owner)
        assertNull(PetFilm.of(owner))
        assertNull(PetFilm(Kind.ATTACK, "Mine!").says(Moment.FIGHTS), "the fight starts before the camera runs: the studio says it")
    }

    @Test
    fun `a film of a conversation is long enough for all of it`() {
        for (pet in FightingPet.ALL) for (talk in PhotoPets.talks(pet)) {
            assertTrue(talk.label.endsWith(talk.lines.first().text), "${pet.petName}: the chosen line comes first")
            assertTrue(talk.lines.any { it.pet }, "${pet.petName}: ${talk.label}")
            val whole = PhotoPets.words(talk.lines, 0)
            assertEquals(talk.lines, whole.lines, "${pet.petName}: all of it")
            assertTrue(whole.ticks == talk.lines.sumOf { PhotoPets.readTicks(it.text) } && whole.ticks <= 75, "${pet.petName} ${whole.ticks}: ${talk.label}")
            for (seconds in listOf(3, 5, 10, 15)) {
                val some = PhotoPets.words(talk.lines, seconds)
                assertTrue(some.lines == talk.lines.take(some.lines.size) && some.lines.any { it.pet }, "${pet.petName} $seconds: ${talk.label}")
                assertTrue(some.ticks * 3 >= seconds * 5 - 5 && some.ticks >= some.lines.sumOf { PhotoPets.readTicks(it.text) }, "${pet.petName} $seconds: his own time, every line can be read")
            }
        }
    }

    @Test
    fun `the whole show has a time for every part`() {
        fun of(text: String?, pet: FightingPet = Brother.KARIL) = PhotoPets.Show.of(text, pet)
        val all = of("o4,t5,l0,w3,f5,e2,s6,g5")
        assertEquals(listOf<Int?>(4, 3, 5, 2, 6, 5), listOf(all.out, all.walk, all.fight, all.effect, all.special, all.gone))
        assertTrue(assertNotNull(all.words).lines.any { it.pet }, "talking has a time of its own")
        // Every part can be switched off by itself, and makes the film shorter.
        for (letter in "owfesg") {
            val parts = "o4,t5,l0,w3,f5,e2,s6,g5".split(',')
            val less = of(parts.filter { it[0] != letter }.joinToString(","))
            assertTrue(less.seconds < all.seconds && !less.empty, "$letter off")
            assertFalse(of(parts.first { it[0] == letter }).empty, "only $letter")
        }
        assertNull(of("o3,f5").words, "only when it is asked for")
        assertTrue(of("").empty && of(null).empty && of("l3").empty, "nothing is on")
        assertFalse(of("o3,t0,l0,w3,g3").fights, "no monster when nobody fights")
        assertTrue(of("e3").fights && of("s3").fights)
        // 0 = as long as it takes by itself.
        val auto = of("o0,w0,f0,e0,s0,g0")
        assertEquals(listOf<Int?>(3, 3, 5, 3, 3, 3), listOf(auto.out, auto.walk, auto.fight, auto.effect, auto.special, auto.gone))
        assertEquals(3, of("f8").seconds - of("f5").seconds, "longer fighting makes the film as much longer")
        assertTrue(of("o99,w99,f99,e99,s99,g99").seconds + 45 <= 120, "with the longest conversation never longer than the client records")
        assertNull(of("o3,f5,s3", UniquePet.COW1337).special, "he has no special move")
        assertNull(of("o3,f5,e3", UniquePet.LIL_CHICKEN).effect, "nor has he an effect")
        val start = gg.rsmod.game.model.Tile(3300, 3140)
        assertEquals(gg.rsmod.game.model.Tile(3309, 3140), PhotoPets.beyond(start, start.transform(5, 0, 0)), "the monster is not on their way")
        assertEquals(gg.rsmod.game.model.Tile(3300, 3131), PhotoPets.beyond(start, start.transform(0, -5, 0)))
        val film = PetFilm(Kind.SHOW)
        assertFalse(film.forces(Kind.SPECIAL), "first he fights as always")
        film.shown()
        film.specialNext()
        assertTrue(film.forces(Kind.SPECIAL))
        film.shown()
        assertFalse(film.forces(Kind.SPECIAL), "once")
        assertEquals(2, film.attacks)
        film.effectNext("Mine!")
        assertTrue(film.forces(Kind.EFFECT) && !film.forces(Kind.SPECIAL))
        assertEquals("Mine!", film.says(Moment.EFFECT))
        assertNull(film.says(Moment.RANDOM))
        for (pet in FightingPet.ALL) assertTrue(Kind.SHOW in PetFilm.kinds(pet), pet.petName)
    }

    @Test
    fun `every place has a camera, room for his owner and a monster at a distance`() {
        val places = PhotoPetPlaces.places(java.io.File("../../data/cfg/photo-pet-places.txt"))
        assertTrue(places.size >= 10, "${places.size} places")
        assertEquals(places.size, places.map { it.key }.toSet().size)
        for (p in places) {
            val at = assertNotNull(p.at, p.key)
            assertTrue(at.x > 0 && p.key.matches(Regex("[a-z0-9-]+")), "${p.key}: the key is in the name of the photo")
            val (cx, cz) = assertNotNull(p.spot("view"), p.key)
            assertTrue(cx != 0 || cz != 0, p.key)
            val (mx, mz) = PhotoPetPlaces.beside(cx to cz)
            assertTrue(Math.abs(mx) + Math.abs(mz) == 1, "${p.key}: his owner stands right beside him, not at a corner")
            assertTrue(mx * cx + mz * cz >= Math.hypot(cx.toDouble(), cz.toDouble()) * 0.7, "${p.key}: he looks to the side of the camera")
            val (fx, fz) = assertNotNull(p.spot("foe"), p.key)
            assertTrue(Math.hypot(fx.toDouble(), fz.toDouble()) in 3.5..7.0, "${p.key}: the monster stands a little way off")
            assertNotNull(p.spot("walk"), p.key)
        }
    }

    @Test
    fun `a spot of his own gets room for owner and monster around the camera he had`() {
        for (degrees in 0 until 360 step 15) {
            val cx = Math.round(Math.cos(Math.toRadians(degrees.toDouble())) * 10).toInt()
            val cz = Math.round(Math.sin(Math.toRadians(degrees.toDouble())) * 10).toInt()
            val own = assertNotNull(PhotoPetPlaces.own("at:3270:3140:0:$cx:$cz"))
            assertEquals(gg.rsmod.game.model.Tile(3270, 3140), own.at)
            assertEquals(cx to cz, own.spot("view"))
            val (mx, mz) = PhotoPetPlaces.beside(own.spot("view")!!)
            assertTrue(Math.abs(mx) + Math.abs(mz) == 1 && mx * cx + mz * cz > 0, "$degrees: his owner is on the side of the camera")
            val (fx, fz) = own.spot("foe")!!
            assertTrue(Math.hypot(fx.toDouble(), fz.toDouble()) in 3.5..7.0, "$degrees")
            assertTrue(own.light.isEmpty(), "his own light stays")
        }
        listOf("here", "oasis", "at:1:2", "at:3270:3140:9:1:1", "at:3270:3140:0:x:1").forEach { assertNull(PhotoPetPlaces.own(it), it) }
    }

    @Test
    fun `on the stage he comes out on his mark`() {
        val owner = mockk<Player>(relaxed = true)
        every { owner.attr } returns AttributeMap()
        PetFilm.mark(owner, gg.rsmod.game.model.Tile(3272, 2851))
        assertEquals(gg.rsmod.game.model.Tile(3272, 2851), PetFilm.markOf(owner))
        every { owner.tile } returns gg.rsmod.game.model.Tile(3273, 2851)
        assertTrue(PetFilm.onStage(owner), "no monster of the map picks a fight on the stage")
        every { owner.tile } returns gg.rsmod.game.model.Tile(3293, 2851)
        assertTrue(!PetFilm.onStage(owner), "he walked away: everything as always")
        PetFilm.mark(owner, null)
        assertTrue(!PetFilm.onStage(owner))
        assertNull(PetFilm.markOf(owner))
    }

    /** Owner 2026-12-27: the pets we are working on now and those of later are in the tool by themselves. */
    @Test
    fun `every fighting pet is in the tool, also one that is still closed`() {
        val rows = java.io.File("../../data/cfg/pets/pet_access.tsv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.substringBefore('\t').trim() }
        val names = FightingPet.ALL.map { it.petName }
        assertTrue(rows.filter { it in names }.toSet() == names.toSet(), "missing in the tool or in pet_access.tsv: ${names - rows.toSet()}")
        val follower = java.io.File("../../data/cfg/pets").listFiles()!!.filter { it.name.startsWith("pets") && it.name.endsWith(".tsv") }.joinToString("\n") { it.readText() }
        for (pet in FightingPet.ALL) {
            assertTrue(pet.petName in follower, "${pet.petName} has no row as a pet: the tool leaves him out")
            val kinds = PetFilm.kinds(pet)
            assertTrue(kinds.containsAll(listOf(Kind.SPAWN, Kind.FOLLOW, Kind.TALK, Kind.ATTACK, Kind.DESPAWN)), pet.petName)
            for (kind in kinds.filter { PetFilm.momentOf(it) != null || it == Kind.TALK }) {
                assertTrue(PhotoPets.choices(pet, kind).isNotEmpty(), "${pet.petName}: nothing to say in a film of $kind")
            }
        }
    }
}
