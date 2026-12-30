package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.content.combat.setCombatTarget
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** PETS-TIERS-3012 (owner 2026-12-30): five tiers, every battle pet his own stats, and what else he decided that night. */
class PetTiersTests {
    /** His approved list (STATSLIJST.md): name, tier, level, tiles, Attack, Strength, Defence, hitpoints, Magic, Ranged. */
    private val approved =
        """
            Scrap | 1 | 81 | 1 | 40 | 40 | 40 | 220 | 40 | 1
            Knockout Bob | 1 | 86 | 1 | 45 | 40 | 35 | 211 | 35 | 1
            Lil' Chicken | 1 | 84 | 5 | 1 | 1 | 35 | 200 | 40 | 1
            Drive-By Nana | 2 | 88 | 1 | 45 | 55 | 55 | 250 | 55 | 1
            Headless Billy | 2 | 89 | 1 | 45 | 55 | 55 | 250 | 55 | 1
            Tweet of Guthix | 2 | 90 | 1 | 50 | 50 | 50 | 240 | 50 | 1
            Broke Billy | 2 | 91 | 1 | 50 | 50 | 50 | 240 | 50 | 1
            Holy Pecker | 2 | 92 | 1 | 50 | 50 | 50 | 240 | 50 | 1
            Sushi Chef | 2 | 93 | 1 | 55 | 50 | 45 | 240 | 45 | 1
            Hot Wing | 2 | 94 | 1 | 50 | 50 | 50 | 240 | 50 | 1
            You're Fired | 2 | 95 | 7 | 1 | 1 | 45 | 230 | 50 | 1
            Slippery Steve | 2 | 96 | 1 | 55 | 50 | 45 | 240 | 45 | 1
            Bank Robber | 2 | 98 | 1 | 45 | 55 | 55 | 250 | 55 | 1
            Hopeless creature | 2 | 102 | 1 | 50 | 50 | 50 | 230 | 50 | 1
            Lil' Dick | 2 | 104 | 7 | 1 | 1 | 45 | 230 | 45 | 50
            Cow1337 | 2 | 106 | 1 | 45 | 55 | 55 | 250 | 55 | 1
            Durial321 | 3 | 115 | 1 | 65 | 60 | 55 | 270 | 55 | 1
            Battlemage Guthix | 3 | 121 | 9 | 1 | 1 | 55 | 260 | 60 | 1
            Small Mark | 3 | 122 | 9 | 1 | 1 | 55 | 250 | 60 | 1
            Battlemage Zammy | 3 | 123 | 9 | 1 | 1 | 55 | 260 | 60 | 1
            I DSCIM YOU | 3 | 124 | 1 | 65 | 60 | 55 | 270 | 55 | 1
            Battlemage Sara | 3 | 125 | 9 | 1 | 1 | 55 | 260 | 60 | 1
            Backstabber | 3 | 127 | 1 | 65 | 60 | 55 | 270 | 55 | 1
            Haunted Queen | 3 | 128 | 8 | 1 | 1 | 55 | 260 | 55 | 60
            Fear reaper | 3 | 129 | 1 | 60 | 60 | 60 | 270 | 60 | 1
            Deadman | 3 | 130 | 1 | 55 | 60 | 65 | 280 | 65 | 1
            Slow Death | 4 | 136 | 9 | 1 | 1 | 65 | 290 | 70 | 1
            Trahaearn | 4 | 137 | 9 | 1 | 1 | 65 | 290 | 65 | 70
            Cadarn | 4 | 138 | 9 | 1 | 1 | 65 | 290 | 65 | 70
            Meilyr | 4 | 139 | 9 | 1 | 1 | 65 | 290 | 65 | 70
            Crazy Gnome | 4 | 140 | 1 | 65 | 75 | 75 | 310 | 75 | 1
            Amlodd | 4 | 141 | 9 | 1 | 1 | 65 | 290 | 65 | 70
            Crwys | 4 | 142 | 9 | 1 | 1 | 65 | 290 | 65 | 70
            Annihilation | 4 | 143 | 9 | 1 | 1 | 65 | 290 | 65 | 70
            Iorwerth | 4 | 144 | 9 | 1 | 1 | 65 | 290 | 65 | 70
            Enraged Perdu | 4 | 146 | 1 | 65 | 75 | 75 | 310 | 75 | 1
            Loose Cannon | 4 | 150 | 6 | 1 | 1 | 65 | 290 | 65 | 70
            Holy Smoke | 4 | 156 | 1 | 75 | 70 | 65 | 300 | 65 | 1
            Karil the Silent | 4 | 157 | 7 | 1 | 1 | 65 | 290 | 65 | 70
            Tank Torag | 4 | 159 | 1 | 65 | 70 | 75 | 320 | 75 | 1
            Jack the Rusher | 4 | 160 | 1 | 65 | 75 | 75 | 300 | 75 | 1
            Verac the Merciless | 4 | 161 | 1 | 70 | 70 | 70 | 300 | 70 | 1
            Vampire Guthan | 4 | 162 | 1 | 70 | 70 | 70 | 290 | 70 | 1
            Blighted Ahrim | 4 | 163 | 9 | 1 | 1 | 65 | 290 | 70 | 1
            1 HP Dharok | 4 | 165 | 1 | 65 | 75 | 75 | 310 | 75 | 1
            Witch | 5 | 170 | 9 | 1 | 1 | 75 | 330 | 80 | 1
            Cold Blooded | 5 | 172 | 7 | 1 | 1 | 75 | 320 | 75 | 80
            Death | 5 | 178 | 6 | 1 | 1 | 75 | 330 | 75 | 80
        """.trimIndent().lines().map { line -> line.split('|').map { it.trim() } }

    private var cycle = 1000
    private val asked = mutableListOf<IntRange>()
    private val world =
        mockk<World>(relaxed = true).also {
            every { it.currentCycle } answers { cycle }
            every { it.random(capture(asked)) } answers { asked.last().last }
            every { it.random(any<Int>()) } returns 0
        }

    private fun pet(
        hitpoints: () -> Int,
        max: Int = 220,
    ): Npc {
        val attr = AttributeMap()
        val timers = TimerMap()
        return mockk<Npc>(relaxed = true).also {
            every { it.world } returns world
            every { it.owner } returns null
            every { it.attr } returns attr
            every { it.timers } returns timers
            every { it.isDead() } answers { hitpoints() <= 0 }
            every { it.getMaximumLifepoints() } returns max
            every { it.getCurrentLifepoints() } answers { hitpoints() }
        }
    }

    private fun player() =
        mockk<Player>(relaxed = true).also {
            val attr = AttributeMap()
            val timers = TimerMap()
            every { it.world } returns world
            every { it.attr } returns attr
            every { it.timers } returns timers
        }

    @Test
    fun `every pet as on the approved list`() {
        assertEquals(approved.map { it[0] }.toSet(), FightingPet.ALL.map { it.petName }.toSet())
        for (row in approved) {
            val pet = FightingPet.named(row[0])!!
            val real = listOf(pet.tier, pet.combatLevel, pet.range, pet.attack, pet.strength, pet.defence, pet.hitpoints, pet.magic, pet.ranged)
            assertEquals(row.drop(1).map { it.toInt() }, real, pet.petName)
            assertEquals(if (pet == UniquePet.DEATH) 4 to 3 else PetTiers.HITS.getValue(pet.tier), pet.maxHit to pet.maxHitPlayers, pet.petName)
            assertEquals(if (pet == UniquePet.DEATH) 3 else 6, pet.speed, pet.petName)
            // Only a caster has more Magic than Defence: the others defend with it.
            if (pet.combatClass != CombatClass.MAGIC) assertEquals(pet.defence, pet.magic, pet.petName)
        }
    }

    @Test
    fun `a heavy weapon that lands does at least one, the others may do nothing`() {
        val monster = mockk<Npc>(relaxed = true)
        for (pet in FightingPet.ALL) {
            BarrowsPets.roll(pet({ 300 }, 300), pet, monster)
            assertEquals(if (pet in PetTiers.HEAVY) 1 else 0, asked.last().first, pet.petName)
        }
        assertEquals(8, PetTiers.HEAVY.size)
        BarrowsPets.roll(pet({ 300 }, 300), UniquePet.JACK, monster, share = 4)
        assertEquals(1..1, asked.last())
    }

    @Test
    fun `a cow always gets seven of Cow1337, everybody else four or three`() {
        val def = mockk<gg.rsmod.game.fs.def.NpcDef>(relaxed = true).also { every { it.name } returns "Cow" }
        val cow = mockk<Npc>(relaxed = true).also { every { it.def } returns def; every { it.owner } returns null }
        assertEquals(7, BarrowsPets.roll(pet({ 250 }, 250), UniquePet.COW1337, cow))
        assertEquals(4, BarrowsPets.maxHit(pet({ 250 }, 250), UniquePet.COW1337, mockk<Npc>(relaxed = true), special = false))
        assertEquals(3, BarrowsPets.maxHit(pet({ 250 }, 250), UniquePet.COW1337, mockk<Player>(relaxed = true), special = false))
    }

    @Test
    fun `Knockout Bob makes dizzy for three seconds, once in ninety`() {
        val owner = player()
        val target = player()
        fun hit() = BarrowsPets.applyEffect(owner, pet({ 211 }, 211), target, UniquePet.KNOCKOUT_BOB, 2)
        assertEquals(1.0, BarrowsPets.dizzyAccuracy(target))
        hit()
        assertEquals(BarrowsPets.DIZZY_TICKS, target.timers[BarrowsPets.DIZZY_TIMER])
        assertEquals(0.95, BarrowsPets.dizzyAccuracy(target))
        target.timers.remove(BarrowsPets.DIZZY_TIMER)
        hit()
        assertEquals(1.0, BarrowsPets.dizzyAccuracy(target), "not again so soon")
        target.timers.remove(BarrowsPets.DIZZY_REST_TIMER)
        hit()
        assertEquals(0.95, BarrowsPets.dizzyAccuracy(target))
    }

    @Test
    fun `a pet drinks one of a player and two of a monster, with a rest, and never for his owner`() {
        val owner = player().also {
            every { it.getCurrentLifepoints() } returns 50
            every { it.getMaximumLifepoints() } returns 99
        }
        val monster = mockk<Npc>(relaxed = true).also { every { it.timers } returns TimerMap(); every { it.attr } returns AttributeMap() }
        for (drinker in listOf(BarrowsPets.Brother.GUTHAN, UniquePet.JACK, UniquePet.DEADMAN, UniquePet.SMALL_MARK)) {
            var hitpoints = 100
            val npc = pet({ hitpoints }, 300).also { every { it.setCurrentLifepoints(any()) } answers { hitpoints = firstArg() } }
            cycle += 1000
            BarrowsPets.applyEffect(owner, npc, player(), drinker, 5)
            assertEquals(101, hitpoints, drinker.petName)
            cycle += BarrowsPets.HEAL_MONSTER_REST
            BarrowsPets.applyEffect(owner, npc, player(), drinker, 5)
            assertEquals(101, hitpoints, "sixty seconds on a player")
            BarrowsPets.applyEffect(owner, npc, monster, drinker, 5)
            assertEquals(103, hitpoints, "thirty on a monster")
            BarrowsPets.applyEffect(owner, npc, monster, drinker, 5)
            assertEquals(103, hitpoints)
        }
        var hitpoints = 100
        val npc = pet({ hitpoints }, 300).also { every { it.setCurrentLifepoints(any()) } answers { hitpoints = firstArg() } }
        BarrowsPets.applyEffect(owner, npc, monster, UniquePet.GHOST_QUEEN, 5)
        assertEquals(101, hitpoints)
        BarrowsPets.applySpecial(owner, npc, monster, BarrowsPets.Brother.GUTHAN)
        BarrowsPets.applySpecial(owner, npc, monster, UniquePet.HOLY_PECKER)
        assertEquals(112, hitpoints)
        BarrowsPets.applySpecial(owner, npc, monster, UniquePet.MEILYR)
        assertEquals(117, hitpoints)
        verify(exactly = 0) { owner.setCurrentLifepoints(any()) }
        verify(exactly = 0) { owner.skills }
    }

    /** What each special adds to the highest hit at full and with one hitpoint left, and what its later hits do at most: his choice per pet. */
    @Test
    fun `the specials of 30 December, every three minutes`() {
        assertEquals(300, BarrowsPets.SPECIAL_CYCLES)
        val monster = mockk<Npc>(relaxed = true)
        val extras = FightingPet.ALL.associate { pet ->
            pet.petName to listOf(300, 1).map { now -> BarrowsPets.maxHit(pet({ now }, 300), pet, monster, special = true) - pet.maxHit }
        }.filterValues { it != listOf(0, 0) }
        val one = listOf("Drive-By Nana", "You're Fired", "Deadman", "Fear reaper", "Holy Smoke", "Loose Cannon", "Iorwerth").associateWith { listOf(1, 1) }
        val two = listOf("Broke Billy", "Headless Billy", "Crazy Gnome").associateWith { listOf(2, 2) }
        assertEquals(one + two + mapOf("Cow1337" to listOf(1, 2), "1 HP Dharok" to listOf(0, 2), "Enraged Perdu" to listOf(0, 2)), extras)
        val later = FightingPet.ALL.filter { it.special.shots.isNotEmpty() }.associate { pet -> pet.petName to pet.special.shots.map { (pet.maxHit / it).coerceAtLeast(1) } }
        assertEquals(
            mapOf(
                "Scrap" to listOf(1, 1), "Lil' Chicken" to listOf(1, 1), "Sushi Chef" to listOf(1), "Slippery Steve" to listOf(2), "Bank Robber" to listOf(2),
                "Cadarn" to listOf(1), "Annihilation" to listOf(1), "Crwys" to listOf(1, 1),
            ),
            later,
        )
        assertEquals(listOf(2, 2, 2, 1, 3), listOf(BarrowsPets.SPECIAL_DRAIN, BarrowsPets.GOD_DRAIN, BarrowsPets.PRAYER_DRAIN, BarrowsPets.DESPAIR_DRAIN, BarrowsPets.BLOOD_HEAL))
        assertEquals(listOf(3, 8, 5), listOf(PetShapes.FADE_TICKS, BarrowsPets.CRYSTAL_TICKS, BarrowsPets.BOO_ENERGY))
        assertEquals(5.0, BarrowsPets.SPECIAL_RUN_ENERGY)
        assertEquals(listOf(15, 13, 13, 24), listOf(BarrowsPets.ICE_CHANCE) + listOf(UniquePet.DURIAL321, UniquePet.COLD_BLOODED, UniquePet.DEATH).map { BarrowsPets.iceChance(it) })
    }

    /** Only these may always be said; every other line counts for the two and a half minutes. */
    @Test
    fun `what a pet may always say`() {
        assertEquals(
            setOf("APPEARS", "PUT_AWAY", "DEFEATED", "OWNER_DIES", "OWNER_DIES_PLAYER", "OWNER_DIES_WEAK", "BOTH_LOW", "OWNER_LOW"),
            BarrowsPetTalk.Moment.values().filter { it.urgent }.map { it.name }.toSet(),
        )
        assertEquals(50, BarrowsPetTalk.Moment.OWNER_LOW.again)
    }

    @Test
    fun `the weaker effects of 30 December`() {
        val rates = FightingPet.ALL.associateWith { BarrowsPets.effectOneIn(it.effect) }.filterValues { it > 0 }
        val wanted = mapOf(
            8 to setOf("Vampire Guthan", "Jack the Rusher", "Deadman", "Small Mark", "Blighted Ahrim", "Karil the Silent", "Tank Torag", "Fear reaper"),
            10 to setOf("Haunted Queen", "Lil' Dick", "Holy Smoke", "Sushi Chef", "Backstabber", "Knockout Bob"), 12 to setOf("Slow Death"),
        )
        assertEquals(wanted, rates.entries.groupBy({ it.value }, { it.key.petName }).mapValues { it.value.toSet() })
        val owner = player()
        val target = player().also { every { it.getCurrentPrayerPoints() } returns 40 }
        repeat(2) { BarrowsPets.applyEffect(owner, pet({ 200 }), target, UniquePet.LIL_DICK, 3) }
        verify(exactly = 1) { target.decreasePrayerPoints(1) }
        assertEquals(50, target.timers[BarrowsPets.PRAYER_REST_TIMER])
        BarrowsPets.applyEffect(owner, pet({ 200 }), target, UniquePet.SUSHI_CHEF, 3)
        assertEquals(1, gg.rsmod.plugins.content.items.osrs.Burns.totalDamage(target))
        assertEquals(listOf(1, 150, 25), listOf(BarrowsPets.EFFECT_POISON, BarrowsPets.POISON_REST, PetPrayers.TURMOIL_CYCLES))
    }

    @Test
    fun `Scrap refuses to die once in a fight`() {
        var hitpoints = 21
        val said = mutableListOf<String>()
        val owner = player().also {
            every { it.write(*anyVararg()) } answers {
                args.flatMap { a -> (a as? Array<*>)?.toList() ?: listOf(a) }.filterIsInstance<gg.rsmod.game.message.impl.MessageGameMessage>().forEach { m -> said += m.message }
            }
        }
        val scrap = pet({ hitpoints }).also { every { it.setCurrentLifepoints(any()) } answers { hitpoints = firstArg() } }
        val enemy = mockk<Npc>(relaxed = true)
        fun tick() = BarrowsPets.refuseToDie(owner, scrap, UniquePet.SCRAP)
        tick()
        assertEquals(21, hitpoints, "nobody is fighting him")
        scrap.setCombatTarget(enemy)
        hitpoints = 22
        tick()
        assertEquals(22, hitpoints, "a tenth is not less than a tenth")
        hitpoints = 21
        tick()
        assertEquals(31, hitpoints)
        assertTrue(said.single().endsWith("Scrap REFUSES to die: +10 hitpoints!"), "$said")
        repeat(40) {
            hitpoints = 5
            cycle += 5
            tick()
            assertEquals(5, hitpoints, "once in this fight")
        }
        cycle += PetMessages.FIGHT_MEMORY + 1
        tick()
        assertEquals(15, hitpoints, "a new fight")
        hitpoints = 0
        cycle += PetMessages.FIGHT_MEMORY + 1
        tick()
        assertEquals(0, hitpoints, "dead is dead")
        assertEquals(FightingPet.Effect.NONE, UniquePet.SCRAP.effect)
    }

    @Test
    fun `he fights with a target of his own or with somebody after him, and not a moment longer`() {
        val witch = pet({ 330 }, 330)
        assertFalse(BarrowsPets.fighting(witch))
        witch.setCombatTarget(mockk<Npc>(relaxed = true))
        assertTrue(BarrowsPets.fighting(witch))
        val hit = pet({ 330 }, 330)
        hit.timers[ACTIVE_COMBAT_TIMER] = 17
        assertFalse(BarrowsPets.fighting(hit), "whoever hit him is gone")
    }

    @Test
    fun `tier 2 comes and goes as on his plate`() {
        assertEquals(
            listOf(3640 to 2340, 4275 to 2105, 2109 to 4029, 803 to 804, 5694 to 5695),
            listOf(UniquePet.BROKE_BILLY, UniquePet.HEADLESS_BILLY, UniquePet.SLIPPERY_STEVE, UniquePet.BANK_ROBBER, UniquePet.YOURE_FIRED).map { it.riseAnimation to it.fallAnimation },
        )
        assertEquals(12569 to 12569, UniquePet.KNOCKOUT_BOB.riseAnimation to UniquePet.KNOCKOUT_BOB.fallAnimation)
        // Defeated they fall as before.
        for (pet in listOf(UniquePet.BROKE_BILLY, UniquePet.KNOCKOUT_BOB, UniquePet.SUSHI_CHEF, UniquePet.COW1337)) assertEquals(836, pet.deathAnimation, pet.petName)
    }
}
