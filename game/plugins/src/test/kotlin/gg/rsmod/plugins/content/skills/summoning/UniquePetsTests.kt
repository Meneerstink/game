package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.BasDef
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.collision.CollisionUpdate
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.region.ChunkSet
import gg.rsmod.plugins.api.ext.NpcChatheadFit
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.mechanics.deadman.BossDeadmanPoints
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import gg.rsmod.plugins.content.mechanics.pvp.BossNpcs
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachMonsters
import io.mockk.every
import io.mockk.mockk
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** PETS-9-2712 (owner 2026-12-27): the twelve unique pets, who may have them, what they say and what the chatbox says. */
class UniquePetsTests {
    companion object {
        private val DIR = Paths.get("..", "..", "data", "cfg", "pets").toFile()

        @BeforeClass
        @JvmStatic
        fun load() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File(DIR, "pets_667.tsv"))
            Pets.installUpgrades(Pets.parseUpgrades(File(DIR, "pet_upgrades.tsv").readLines()))
            Pets.installItemUpgrades(Pets.parseUpgrades(File(DIR, "pet_item_upgrades.tsv").readLines()))
            PetVoices.load(File(DIR, "pet_voices.tsv"))
        }

        /** Free from Perdu for everybody (owner 2026-12-29); Sushi Chef went to the Store on 2026-12-30. */
        val OPEN = listOf<FightingPet>(UniquePet.SCRAP, UniquePet.KNOCKOUT_BOB)

        /** In the game for whoever has one, nobody gets them for nothing (owner 2026-12-29 about the seven funny ones: "volledig in de rsps"). */
        val LOOSE =
            setOf<FightingPet>(
                UniquePet.SLIPPERY_STEVE, UniquePet.NANA, UniquePet.BANK_ROBBER, UniquePet.YOURE_FIRED, UniquePet.BROKE_BILLY, UniquePet.HEADLESS_BILLY, UniquePet.DEATH, UniquePet.SUSHI_CHEF,
            )

        @AfterClass
        @JvmStatic
        fun reset() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File("does-not-exist"))
        }
    }

    private val access = PetAccess.parse(File(Paths.get("..", "..", "data", "cfg", "pets").toFile(), "pet_access.tsv").readLines())

    @Test
    fun `42 of them, 6 ticks but Death`() {
        assertEquals(42, UniquePet.values().size)
        assertTrue(UniquePet.values().all { it.speed == 6 || it == UniquePet.DEATH })
    }

    @Test
    fun `every animation is in the cache`() {
        for (pet in UniquePet.values()) {
            for (anim in (pet.attackAnimations + pet.blockAnimation + pet.deathAnimation + pet.riseAnimation + pet.fallAnimation).filter { it >= 0 }) {
                assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, anim), "${pet.petName}: animation $anim")
            }
        }
    }

    /** PETS-AFVINKEN-3112: the three birds "attacked" with 8310 and 8312, how a Zamorak chick (npc 6952, bas 19) stands and walks, and never fell. */
    @Test
    fun `no pet strikes, is hit or falls with the movement somebody stands or walks with`() {
        val stances = (0 until 4000).mapNotNull { SummoningTestCache.definitions.getNullable(BasDef::class.java, it) }.flatMap { listOf(it.ready, it.walk, it.run) }.filter { it >= 0 }.toSet()
        assertTrue(8310 in stances && 8312 in stances)
        for (pet in FightingPet.ALL) {
            assertEquals(emptyList(), (pet.attackAnimations + pet.blockAnimation + pet.deathAnimation).filter { it in stances }, pet.petName)
        }
        for (bird in listOf(UniquePet.HOLY_PECKER, UniquePet.HOT_WING, UniquePet.TWEET)) {
            assertEquals(listOf(listOf(8020), listOf(8311), listOf(8012)), listOf(bird.attackAnimations, listOf(bird.blockAnimation), listOf(bird.deathAnimation)), bird.petName)
        }
    }

    @Test
    fun `every fighting pet has an access row, the brothers Legendary, the new ones closed`() {
        assertEquals(FightingPet.ALL.map { it.petName }.toSet(), access.keys)
        BarrowsPets.Brother.values().forEach { assertEquals(PetAccess.LEGENDARY, access[it.petName], it.petName) }
        UniquePet.values().forEach { assertEquals(if (it in OPEN) PetAccess.GRATIS else if (it == UniquePet.LIL_CHICKEN) PetAccess.STARTER else if (it in LOOSE) PetAccess.LOS else PetAccess.DICHT, access[it.petName], it.petName) }
    }

    @Test
    fun `Legendary gives no unique pet away, a pet without a row stays closed`() {
        val legendary = mockk<Player>(relaxed = true)
        every { legendary.attr } returns AttributeMap().also { it[CharacterCreatorRules.LEGENDARY78] = true }
        PetAccess.install(access)
        try {
            assertTrue(PetAccess.LEGENDARY.fromPerdu(legendary))
            assertEquals(BarrowsPets.Brother.values().toList<FightingPet>() + OPEN, FightingPet.ALL.filter { PetAccess.of(it).fromPerdu(legendary) })
            assertFalse(PetAccess.LOS.fromPerdu(legendary), "sold pets are not free")
            assertTrue(PetAccess.STARTER.mayBringOut(mockk(relaxed = true)) && !PetAccess.STARTER.fromPerdu(legendary), "only from the Delegate")
            assertTrue(PetAccess.LOS.mayBringOut(mockk(relaxed = true)), "sold pets need no tier")
            PetAccess.install(emptyMap())
            assertTrue(FightingPet.ALL.all { PetAccess.of(it) == PetAccess.DICHT })
        } finally {
            PetAccess.install(emptyMap())
        }
    }

    @Test
    fun `found by his row, never by the name of an npc`() {
        assertNull(FightingPet.of(gg.rsmod.plugins.api.cfg.Npcs.REVENANT_MALEDICTUS_OSRS))
        for (breach in listOf(14463, 14464, 14469, 14394, 912, 913, 914, 1919, 3375, 159, 5210)) assertNull(FightingPet.of(breach), "npc $breach")
        assertEquals(UniquePet.DURIAL321, FightingPet.find("durial321"))
        assertEquals(UniquePet.LIL_DICK, FightingPet.find("lil dick"))
        assertEquals(UniquePet.I_DSCIM_YOU, FightingPet.find("I DSCIM YOU"))
        assertEquals(BarrowsPets.Brother.AHRIM, FightingPet.find("ahrim"))
        assertNull(FightingPet.find("battlemage"), "three of those")
    }

    private fun pet(
        world: World,
        hitpoints: Int,
    ): Npc =
        mockk<Npc>(relaxed = true).also {
            every { it.world } returns world
            every { it.getMaximumLifepoints() } returns 300
            every { it.getCurrentLifepoints() } returns hitpoints
        }

    @Test
    fun `no fighting pet counts as a boss or a breach monster, whatever it is called`() {
        // Durial321 and I DSCIM YOU are also breach monsters (OPDRACHT 5): those count on their npc id, bosses also on their name.
        for (pet in BarrowsPets.Brother.values().toList<FightingPet>() + UniquePet.values()) {
            assertEquals(0, BossDeadmanPoints.perKill(pet.petName), pet.petName)
            assertFalse(pet.petName.lowercase() in BossNpcs.NAMES, pet.petName)
            for (id in listOf(pet.variant!!.npc, Pets.upgradedNpc(pet.variant!!.npc)!!)) {
                assertFalse(BreachMonsters.ROSTER.any { it.id == id }, "${pet.petName} $id")
                assertFalse(id in BossNpcs.IDS, "${pet.petName} $id")
            }
        }
    }

    @Test
    fun `the godsword and an enraged Perdu add two at most`() {
        val world = mockk<World>(relaxed = true)
        val monster = mockk<Npc>(relaxed = true)
        val player = mockk<Player>(relaxed = true)
        assertEquals(8, BarrowsPets.maxHit(pet(world, 300), UniquePet.CRAZY_GNOME, monster, special = true))
        assertEquals(6, BarrowsPets.maxHit(pet(world, 300), UniquePet.CRAZY_GNOME, player, special = true))
        assertEquals(6, BarrowsPets.maxHit(pet(world, 300), UniquePet.ENRAGED_PERDU, monster, special = true))
        assertEquals(8, BarrowsPets.maxHit(pet(world, 1), UniquePet.ENRAGED_PERDU, monster, special = true))
        assertEquals(5, BarrowsPets.maxHit(pet(world, 1), UniquePet.STRANGER, monster, special = true), "two stabs, the first his ordinary highest")
    }

    @Test
    fun `Durial321 throws an Ice Barrage one time in twelve`() {
        val world = mockk<World>(relaxed = true)
        every { world.random(BarrowsPets.DURIAL_ICE_CHANCE - 1) } returns 0
        assertEquals(CombatSpell.ICE_BARRAGE, BarrowsPets.iceSpell(world, UniquePet.DURIAL321))
        every { world.random(BarrowsPets.DURIAL_ICE_CHANCE - 1) } returns 1
        assertNull(BarrowsPets.iceSpell(world, UniquePet.DURIAL321))
        (UniquePet.values().toList() - UniquePet.DURIAL321 - UniquePet.DEATH).forEach { assertNull(BarrowsPets.iceSpell(world, it), it.petName) }
    }

    @Test
    fun `all fighting pets have a voice of their own`() {
        val shared = FightingPet.ALL.groupBy { it.voice }.filterValues { it.size > 1 }
        assertEquals(emptyMap<Int, List<FightingPet>>(), shared, "a voice each")
    }

    @Test
    fun `everybody has all his lines and nobody shares one`() {
        assertEquals(FightingPet.ALL.toSet(), BarrowsPetTalk.SCRIPTS.keys)
        for (pet in UniquePet.values()) {
            val script = BarrowsPetTalk.scriptOf(pet)
            assertTrue(script.chats.size >= 6 && script.chats.all { chat -> chat.any { it.pet } }, pet.petName)
            assertTrue(script.home.isNotEmpty() && script.worn.isNotEmpty(), pet.petName)
            assertEquals(2, pet.props.toSet().size, pet.petName)
            assertTrue(BarrowsPetTalk.examineOf(pet).isNotBlank())
            for (moment in BarrowsPetTalk.Moment.values().toList() - BarrowsPetTalk.Moment.FIGHT_JOKE) {
                val lines = BarrowsPetTalk.linesOf(pet, moment)
                assertTrue(lines.isNotEmpty() && lines.all { it.length in 2..70 }, "$pet $moment: $lines")
            }
            assertTrue(BarrowsPetTalk.linesOf(pet, BarrowsPetTalk.Moment.SKILL).any { BarrowsPetMoments.fitsSkill(it, chops = false, cooks = false) }, "$pet")
        }
        for (pet in listOf(UniquePet.SUSHI_CHEF, UniquePet.KNOCKOUT_BOB)) {
            val jokes = BarrowsPetTalk.linesOf(pet, BarrowsPetTalk.Moment.FIGHT_JOKE)
            assertTrue(jokes.size >= 12 && jokes.all { it.length in 2..70 }, "$pet jokes in a fight: $jokes")
        }
        assertTrue(BarrowsPetTalk.linesOf(UniquePet.SCRAP, BarrowsPetTalk.Moment.FIGHT_JOKE).isEmpty())
        val shouted = FightingPet.ALL.flatMap { BarrowsPetLines.of(it).values.flatten() }
        assertEquals(emptyList(), shouted.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.toList(), "shouted twice")
        val spoken =
            BarrowsPetTalk.SCRIPTS.filterKeys { it is UniquePet }.values
                .flatMap { s -> (s.chats.flatten() + s.hurt + s.barrows + s.wearing + s.stranger + s.weapon + s.prop + s.hushed + s.loud).filter { it.pet }.map { it.text } }
        assertEquals(emptyList(), spoken.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.toList(), "said twice")
    }

    @Test
    fun `the chatbox has a line for every effect and special, with the real number`() {
        val quiet = setOf(FightingPet.Effect.NONE, FightingPet.Effect.WRETCHED_STRENGTH, FightingPet.Effect.ICE)
        for (pet in FightingPet.ALL) {
            assertEquals(pet.effect !in quiet, pet in PetMessages.EFFECTS, "${pet.petName} effect")
            assertEquals(pet.special != FightingPet.Special.NONE, pet in PetMessages.SPECIALS, "${pet.petName} special")
        }
        val dick = PetMessages.EFFECTS.getValue(UniquePet.LIL_DICK)
        assertEquals("{p} STEALS 2 of Zezima's Prayer points!", PetMessages.fill(dick.ours!!, "Zezima", 2))
        assertEquals("{p} STEALS 1 of Zezima's Prayer points!", PetMessages.fill(dick.ours!!, "Zezima", 1))
        val ahrim = PetMessages.SPECIALS.getValue(BarrowsPets.Brother.AHRIM)
        assertEquals("{p} CURSES you! 10 Strength drained!", PetMessages.fill(ahrim.theirs!!, "Zezima", 10))
    }

    @Test
    fun `each is a pet with an item, a small follower of his size, a head and both Upgraded copies`() {
        val defs = SummoningTestCache.definitions
        for (pet in UniquePet.values()) {
            val name = pet.petName
            val v = assertNotNull(pet.variant, "$name is not in pets_667.tsv")
            assertEquals(name, defs.get(ItemDef::class.java, v.item).name)
            val npc = defs.get(NpcDef::class.java, v.npc)
            assertEquals(name, npc.name)
            assertEquals(1, npc.size, "$name stands on one tile")
            val source = defs.get(NpcDef::class.java, pet.source)
            assertEquals(pet.scale, npc.width, "$name is drawn in another size than his shots expect (npc ${source.id} is ${source.width})")
            assertEquals(listOf("Talk-to", "Attack", "Pick-up"), npc.options.filterNotNull().filter { it.isNotBlank() && it != "Examine" }, name)
            assertTrue(npc.chatheadModels?.isNotEmpty() == true, "$name has no head to talk with")
            val upNpc = defs.get(NpcDef::class.java, assertNotNull(Pets.upgradedNpc(v.npc), name))
            assertEquals("Upgr. $name", upNpc.name)
            assertTrue("Store" in upNpc.options && "Attack" in upNpc.options && "Pick-up" in upNpc.options, "Upgraded $name ops ${upNpc.options.toList()}")
            val upItem = assertNotNull(Pets.upgradedItems.firstOrNull { Pets.baseItemOf(it) == v.item }, "$name has no Upgraded item")
            assertEquals("Upgr. $name", defs.get(ItemDef::class.java, upItem).name)
            assertNotNull(PetVoices.idleVoiceOf(v.npc), "$name has no voice")
            for (id in listOf(v.npc, upNpc.id)) assertEquals(pet, FightingPet.of(id))
        }
    }

    @Test
    fun `every head fits the chat and Follower Details, in poses that exist`() {
        for (pet in UniquePet.values()) {
            BarrowsPetFaces.all(pet).forEach { assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, it), "${pet.petName}: pose $it") }
            val npc = pet.variant!!.npc
            for (id in listOf(npc, Pets.upgradedNpc(npc)!!)) {
                for (surface in listOf(NpcChatheadFit.DIALOGUE, NpcChatheadFit.PANEL)) {
                    val name = "${pet.petName} ${surface.name}"
                    val extents = assertNotNull(NpcChatheadFit.extents(surface, id), name)
                    val fit = NpcChatheadFit.fit(surface, extents)
                    val scale = surface.zoom.toDouble() / fit.zoom
                    val x = fit.x + surface.boxWidth / 2
                    val y = fit.y + surface.boxHeight / 2
                    assertTrue(y - extents.up * scale >= surface.frameY1 && y + extents.down * scale <= surface.frameY2, "$name: too high or too low")
                    assertTrue(x - extents.left * scale >= surface.frameX1 && x + extents.right * scale <= surface.frameX2, "$name: too far to a side")
                }
            }
        }
    }

    // ---- where he stands in a fight ----

    private fun field(vararg blocked: Tile): CollisionManager {
        val collision = CollisionManager(ChunkSet(mockk(relaxed = true)))
        collision.applyUpdate(
            CollisionUpdate.Builder().apply {
                setType(CollisionUpdate.Type.ADD)
                blocked.forEach { putTile(it, true, *Direction.NESW) }
            }.build(),
        )
        return collision
    }

    @Test
    fun `he steps out from under his owner, to a tile he can fight from`() {
        val owner = Tile(3200, 3200)
        val east = Tile(3201, 3200)
        val open = field()
        for (melee in listOf(true, false)) {
            val spot = assertNotNull(BarrowsPets.besideSpot(open, owner, east, 1, melee, range = 1))
            assertTrue(spot != owner && spot != east && maxOf(Math.abs(spot.x - east.x), Math.abs(spot.z - east.z)) == 1, "melee=$melee: $spot")
        }
        val far = assertNotNull(BarrowsPets.besideSpot(open, owner, Tile(3205, 3200), 1, melee = false, range = 7))
        assertTrue(far != owner && BarrowsPets.inSight(open, far, Tile(3205, 3200), 1, 7))
        val closedIn = field(*(-1..1).flatMap { x -> (-1..1).map { z -> Tile(3200 + x, 3200 + z) } }.filter { it != owner }.toTypedArray())
        assertNull(BarrowsPets.besideSpot(closedIn, owner, Tile(3205, 3200), 1, melee = false, range = 7), "no room: he stays")
    }

    @Test
    fun `a pet that shoots sees his target from every side, not through a rock and not on top of it`() {
        val target = Tile(3200, 3200)
        val open = field()
        for (from in listOf(Tile(3193, 3200), Tile(3207, 3200), Tile(3200, 3193), Tile(3200, 3207), Tile(3194, 3194))) {
            assertTrue(BarrowsPets.inSight(open, from, target, 1, 7), "$from")
            assertFalse(BarrowsPets.inSight(open, from, target, 1, 5), "$from is too far for 5")
        }
        assertFalse(BarrowsPets.inSight(open, target, target, 1, 7), "on top of it")
        assertFalse(BarrowsPets.inSight(field(Tile(3198, 3200)), Tile(3196, 3200), target, 1, 7), "a rock in between")
    }

    @Test
    fun `a pet that can't reach his target lets it go, unless his owner fights it`() {
        assertEquals(false, BarrowsPets.letsGo(BarrowsPets.STUCK_TICKS - 1, ownersTarget = false), "a moment behind something is no reason")
        assertEquals(true, BarrowsPets.letsGo(BarrowsPets.STUCK_TICKS, ownersTarget = false))
        assertEquals(false, BarrowsPets.letsGo(100, ownersTarget = true))
    }

    /** PETHD-2912 (owner 2026-12-29: "zijn voeten verdwijnen nu in de grond bij attack"). */
    @Test
    fun `Scrap bites, is hurt, falls and leaps with his feet above the ground`() {
        PetShapes.load(java.io.File("../../data/cfg/pets"))
        val own = listOf("scrap_bite", "scrap_hurt", "scrap_fall", "scrap_leap").map { assertNotNull(PetShapes.motion(it), it) }
        val scrap = UniquePet.SCRAP
        assertEquals(own, listOf(scrap.attackAnimation, scrap.blockAnimation, scrap.deathAnimation, scrap.riseAnimation))
        for (seq in own) assertNotNull(SummoningTestCache.definitions.getNullable(gg.rsmod.game.fs.def.AnimDef::class.java, seq), "$seq")
        assertEquals(scrap.riseAnimation, BarrowsPets.move(scrap)?.animation)
    }

    /** PETHD-2912 (owner 2026-12-29: "combat level naar 81 geef scrap ook 211 hp"). */
    @Test
    fun `everybody rests to his own hitpoints, also after logging out`() {
        val text = "1000000|w:220:Scrap|w:211:Witch|w:50:Somebody gone"
        assertEquals(mapOf("Witch" to 211), BarrowsPets.decode(text, 1_000_000, 600).wounds, "220 of 220 is no wound")
        assertEquals(100, BarrowsPets.decode("1000000|w:100:Scrap", 1_000_000, 600).wounds["Scrap"])
        assertTrue(BarrowsPets.decode("1000000|w:100:Scrap", 1_000_000 + 86_400_000L, 600).wounds.isEmpty(), "rested to his own full")
    }
}
