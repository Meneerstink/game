package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.SpotAnimDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurse
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Special
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** PETSPEC-2912 (owner 2026-12-29: "volg je advies voor alles ook de voorstelle"): a special for every pet, on a click, and the three that pray. */
class PetSpecialsTests {
    private var cycle = 1000
    private val world = mockk<World>(relaxed = true).also { every { it.currentCycle } answers { cycle } }

    private fun pet(hitpoints: Int = 300) =
        mockk<Npc>(relaxed = true).also {
            every { it.world } returns world
            every { it.attr } returns AttributeMap()
            every { it.owner } returns null
            every { it.tile } returns Tile(3200, 3200)
            every { it.getMaximumLifepoints() } returns 300
            every { it.getCurrentLifepoints() } returns hitpoints
        }

    private fun player() =
        mockk<Player>(relaxed = true).also {
            every { it.world } returns world
            every { it.attr } returns AttributeMap()
            every { it.username } returns "zezima"
        }

    @Test
    fun `every fighting pet has a special and says something with it`() {
        assertEquals(emptyList(), FightingPet.ALL.filter { it.special == Special.NONE }.map { it.petName })
        assertEquals(emptyList(), FightingPet.ALL.filter { it !in PetMessages.SPECIALS }.map { it.petName })
    }

    @Test
    fun `more shots never hurt more than one hit and a half on top`() {
        for (pet in FightingPet.ALL) {
            val normal = pet.maxHit
            val together = BarrowsPets.maxHit(pet(300), pet, mockk<Npc>(relaxed = true), special = true) + pet.special.shots.sumOf { (normal / it).coerceAtLeast(1) }
            assertTrue(together <= normal + maxOf(3, normal * 2 / 3) || pet.special == Special.DOUBLE_STAB, "${pet.petName}: $together of $normal")
        }
    }

    @Test
    fun `the mad cow is only mad with half his hitpoints gone`() {
        val cow = UniquePet.COW1337
        assertEquals(cow.maxHit + 1, BarrowsPets.maxHit(pet(300), cow, mockk<Npc>(relaxed = true), special = true))
        assertEquals(cow.maxHit + 2, BarrowsPets.maxHit(pet(150), cow, mockk<Npc>(relaxed = true), special = true))
    }

    @Test
    fun `crystal skin halves for five seconds`() {
        val npc = pet()
        val owner = player()
        assertEquals(9, BarrowsPets.onSkin(npc, 9))
        BarrowsPets.applySpecial(owner, npc, mockk<Npc>(relaxed = true), UniquePet.TRAHAEARN)
        assertEquals(5, BarrowsPets.onSkin(npc, 9))
        cycle += BarrowsPets.CRYSTAL_TICKS
        assertEquals(9, BarrowsPets.onSkin(npc, 9))
    }

    @Test
    fun `whoever is not hurt keeps his first aid`() {
        val owner = player()
        owner.attr[BarrowsPets.AUTO_SPECIAL] = true
        val npc = pet().also { every { it.id } returns UniquePet.MEILYR.source }
        BarrowsPets.onSpawn(owner, npc)
        assertFalse(BarrowsPets.specialDue(owner, npc, UniquePet.MEILYR), "never without the bar")
    }

    @Test
    fun `the looks of the new specials are in the cache`() {
        val defs = SummoningTestCache.definitions
        for (pet in UniquePet.values()) {
            val move = BarrowsPets.move(pet) ?: continue
            move.animation?.let { assertNotNull(defs.getNullable(AnimDef::class.java, it), "${pet.petName} animation $it") }
            for (gfx in listOf(move.graphic, move.projectile, move.impactGraphic)) if (gfx >= 0) assertNotNull(defs.getNullable(SpotAnimDef::class.java, gfx), "${pet.petName} graphic $gfx")
        }
        for (gfx in listOf(2226, 2259, 2264, 738)) assertNotNull(defs.getNullable(SpotAnimDef::class.java, gfx))
    }

    @Test
    fun `the starters are the weakest, Scrap brings a bone or some coins`() {
        assertEquals(PetTiers.STARTERS.toSet<FightingPet>(), FightingPet.ALL.filter { it.tier == 1 }.toSet())
        assertTrue(FightingPet.ALL.all { it.tier == 1 || (it.maxHit > UniquePet.SCRAP.maxHit && it.maxHitPlayers > UniquePet.SCRAP.maxHitPlayers) })
        val inventory = mockk<gg.rsmod.game.model.container.ItemContainer>(relaxed = true)
        val owner = player().also { every { it.inventory } returns inventory }
        every { world.random(1) } returns 0
        BarrowsPetMoments.fetch(owner)
        verify { inventory.add(gg.rsmod.plugins.api.cfg.Items.BONES, 1) }
        every { world.random(1) } returns 1
        every { world.random(BarrowsPetMoments.FETCH_COINS) } returns 7
        BarrowsPetMoments.fetch(owner)
        verify { inventory.add(gg.rsmod.plugins.api.cfg.Items.COINS_995, 7) }
    }

    @Test
    fun `who prays has the icon over his head while he fights and at no other time`() {
        val defs = SummoningTestCache.definitions
        java.io.File("../../data/cfg/pets").let {
            Pets.load(java.io.File(it, "pets.tsv"), java.io.File(it, "pet_tiers.tsv"), java.io.File(it, "pets_667.tsv"))
            Pets.installUpgrades(Pets.parseUpgrades(java.io.File(it, "pet_upgrades.tsv").readLines()))
        }
        assertEquals(PetPrayers.ICONS.keys, PetPrayers.FORMS.keys)
        for (pet in UniquePet.values()) {
            val id = assertNotNull(pet.variant, pet.petName).npc
            val npc = defs.get(gg.rsmod.game.fs.def.NpcDef::class.java, id)
            assertEquals(-1, npc.headIcon, pet.petName)
            for (form in PetPrayers.forms(pet)) for ((key, base) in listOf(form to id, "${form}_upgraded" to assertNotNull(Pets.upgradedNpc(id)))) {
                val praying = defs.get(gg.rsmod.game.fs.def.NpcDef::class.java, assertNotNull(PetShapes.form(key), key))
                val own = defs.get(gg.rsmod.game.fs.def.NpcDef::class.java, base)
                val icon = PetPrayers.GUARDS[pet]?.values?.firstOrNull { it.form == form }?.icon ?: PetPrayers.Wrath.values().sortedByDescending { it.form.length }.firstOrNull { form.endsWith("_${it.form}") }?.icon ?: PetPrayers.ICONS.getValue(pet)
                assertEquals(icon.id, praying.headIcon, key)
                assertEquals(listOf(own.name, own.size, own.width, own.options.toList()), listOf(praying.name, praying.size, praying.width, praying.options.toList()), key)
            }
            val form = PetPrayers.FORMS[pet] ?: continue
            val out = pet().also { every { it.id } returns id }
            PetPrayers.icon(out, pet, on = false)
            verify(exactly = 0) { out.setTransmogId(any()) }
            repeat(3) { PetPrayers.icon(out, pet, on = true) }
            verify(exactly = 1) { out.setTransmogId(PetShapes.form(form)!!) }
            verify(exactly = 1) { out.setCombatLevel(pet.combatLevel) }
            PetPrayers.icon(out, pet, on = false)
            verify(exactly = 1) { out.setTransmogId(id) }
        }
    }

    @Test
    fun `Death leeches Ranged`() {
        assertEquals(listOf(AncientCurse.LEECH_RANGED), PetPrayers.LEECHES[UniquePet.DEATH])
        assertTrue(PetPrayers.leech(player(), pet(), UniquePet.DEATH, enemy(ranged = 97), AncientCurse.LEECH_RANGED))
        assertFalse(PetPrayers.leech(player(), pet(), UniquePet.DEATH, enemy(ranged = 96), AncientCurse.LEECH_RANGED))
        assertFalse(UniquePet.DEATH in PetPrayers.FORMS, "no icon for her")
    }

    private fun enemy(
        ranged: Int = 99,
        magic: Int = 99,
        prayer: Int = 40,
    ) = player().also {
        val skills = mockk<SkillSet>(relaxed = true)
        every { skills.getMaxLevel(any()) } returns 99
        every { skills.getCurrentLevel(Skills.RANGED) } returns ranged
        every { skills.getCurrentLevel(Skills.DEFENCE) } returns 99
        every { skills.getCurrentLevel(Skills.MAGIC) } returns magic
        every { it.skills } returns skills
        every { it.tile } returns Tile(3201, 3200)
        every { it.getCurrentPrayerPoints() } returns prayer
    }

    @Test
    fun `Soul Split heals one, one hit in three, only a hurt Cold Blooded`() {
        val hurt = pet(200)
        PetPrayers.hit(player(), hurt, UniquePet.COLD_BLOODED, enemy())
        verify(exactly = 0) { hurt.setCurrentLifepoints(any()) }
        PetPrayers.icon(hurt, UniquePet.COLD_BLOODED, on = true)
        PetPrayers.hit(player(), hurt, UniquePet.COLD_BLOODED, enemy())
        verify { hurt.setCurrentLifepoints(201) }
        val whole = pet(300)
        PetPrayers.hit(player(), whole, UniquePet.COLD_BLOODED, enemy())
        verify(exactly = 0) { whole.setCurrentLifepoints(any()) }
        val witch = pet(200)
        PetPrayers.hit(player(), witch, UniquePet.SPOOKY_QUEEN, enemy())
        verify(exactly = 0) { witch.setCurrentLifepoints(any()) }
    }

    @Test
    fun `the Witch shows Purge and takes no prayer, and beats off a hit in its own style`() {
        val enemy = enemy()
        repeat(20) { PetPrayers.hit(player(), pet(), UniquePet.SPOOKY_QUEEN, enemy) }
        verify(exactly = 0) { enemy.decreasePrayerPoints(any()) }
        assertEquals(gg.rsmod.plugins.api.PrayerIcon.RUINOUS_PURGE, PetPrayers.ICONS[UniquePet.SPOOKY_QUEEN])
        val deflects = mockk<World>(relaxed = true).also { every { it.percentChance(10.0) } returns true }
        val styles = gg.rsmod.game.model.combat.CombatClass.values().associateWith { mapOf("MAGIC" to 2228, "RANGED" to 2229, "MELEE" to 2230).getValue(it.name) }
        for ((style, graphic) in styles) {
            val witch = pet().also { every { it.id } returns assertNotNull(UniquePet.SPOOKY_QUEEN.variant).npc; every { it.world } returns deflects }
            PetPrayers.deflect(enemy, witch, style)
            verify(exactly = 1) { witch.animate(12573) }
            verify(exactly = 1) { witch.graphic(PetArrows.onPet(graphic)) }
        }
        val cold = pet().also { every { it.id } returns assertNotNull(UniquePet.COLD_BLOODED.variant).npc; every { it.world } returns deflects }
        PetPrayers.deflect(enemy, cold, styles.keys.first())
        verify(exactly = 0) { cold.animate(any<Int>()) }
        verify(exactly = 0) { enemy.damageMap }
    }

    @Test
    fun `a leech takes a level at a time and never more than three under his own`() {
        for (pet in listOf(UniquePet.COLD_BLOODED, UniquePet.SPOOKY_QUEEN)) {
            assertEquals(listOf(AncientCurse.LEECH_DEFENCE), PetPrayers.LEECHES[pet])
            assertEquals(10.0, PetPrayers.leechChance(pet))
            assertEquals(FightingPet.Effect.NONE, pet.effect, "the leech came for the drain")
        }
        assertEquals(listOf(AncientCurse.BERSERKER, AncientCurse.BERSERKER), listOf(UniquePet.COLD_BLOODED, UniquePet.DEATH).map { it.afterRise })
        assertTrue(PetPrayers.leech(player(), pet(), UniquePet.ZURIEL, enemy(magic = 98), AncientCurse.LEECH_MAGIC))
        assertFalse(PetPrayers.leech(player(), pet(), UniquePet.ZURIEL, enemy(magic = 97), AncientCurse.LEECH_MAGIC))
        assertFalse(PetPrayers.leech(player(), pet(), UniquePet.ZURIEL, enemy(magic = 105), AncientCurse.LEECH_MAGIC), "a boost stays")
    }

    @Test
    fun `tier 4 leeches by his choice, once in 90 seconds, and heals no Iorwerth`() {
        val defence = listOf(UniquePet.AMLODD, UniquePet.CADARN, UniquePet.CRWYS, UniquePet.IORWERTH, UniquePet.MEILYR, UniquePet.TRAHAEARN, UniquePet.ANNIHILATION)
        val wanted =
            defence.associateWith { listOf(AncientCurse.LEECH_DEFENCE) } +
                mapOf(
                    UniquePet.ENRAGED_PERDU to listOf(AncientCurse.LEECH_STRENGTH), UniquePet.CRAZY_GNOME to listOf(AncientCurse.LEECH_STRENGTH),
                    UniquePet.MORRIGAN to listOf(AncientCurse.LEECH_RANGED), UniquePet.ZURIEL to listOf(AncientCurse.LEECH_MAGIC, AncientCurse.LEECH_ENERGY),
                )
        assertEquals<Map<out FightingPet, List<AncientCurse>>>(wanted, PetPrayers.LEECHES.filterKeys { it.tier == 4 })
        assertEquals(setOf<FightingPet>(UniquePet.COLD_BLOODED, UniquePet.SPOOKY_QUEEN, UniquePet.DEATH), PetPrayers.LEECHES.keys.filter { it.tier != 4 }.toSet())
        for (pet in wanted.keys) assertEquals(100.0 / 15, PetPrayers.leechChance(pet), pet.petName)
        val timers = gg.rsmod.game.model.timer.TimerMap()
        val target = enemy().also { every { it.timers } returns timers }
        assertTrue(PetPrayers.leech(player(), pet(), UniquePet.AMLODD, target, AncientCurse.LEECH_DEFENCE))
        assertEquals(BarrowsPets.DRAIN_REST, timers[BarrowsPets.DRAIN_REST_TIMER])
        assertFalse(PetPrayers.leech(player(), pet(), UniquePet.CADARN, target, AncientCurse.LEECH_DEFENCE), "whichever pet it is")
        assertFalse(PetPrayers.leech(player(), pet(), UniquePet.DEATH, target, AncientCurse.LEECH_RANGED))
        assertEquals(Special.BLOOD_ARROW to FightingPet.Effect.NONE, UniquePet.IORWERTH.special to UniquePet.IORWERTH.effect)
    }

    @Test
    fun `Death and Cold Blooded take a fifth less with the right icon, which turns after three seconds`() {
        java.io.File("../../data/cfg/pets").let { PetShapes.load(it) }
        val melee = gg.rsmod.game.model.combat.CombatClass.MELEE
        val magic = gg.rsmod.game.model.combat.CombatClass.MAGIC
        for (pet in listOf(UniquePet.COLD_BLOODED, UniquePet.DEATH)) {
            var roll = 4
            val attr = AttributeMap()
            val place = mockk<World>(relaxed = true).also {
                every { it.currentCycle } answers { cycle }
                every { it.random(4) } answers { roll }
            }
            val npc = pet().also {
                every { it.id } returns assertNotNull(pet.variant).npc
                every { it.world } returns place
                every { it.attr } returns attr
            }
            val shown = mutableListOf<Int>()
            every { npc.setTransmogId(capture(shown)) } returns Unit
            fun tick() = PetPrayers.icon(npc, pet, on = true)
            fun form(style: gg.rsmod.game.model.combat.CombatClass) = PetShapes.form(PetPrayers.GUARDS.getValue(pet).getValue(style).form)
            tick()
            assertEquals(10, PetPrayers.struck(npc, melee, 10), "the first one he does not see coming")
            tick()
            assertEquals(form(melee), shown.last())
            assertEquals(8, PetPrayers.struck(npc, melee, 10))
            assertEquals(listOf(2, 3), listOf(4, 0).map { roll = it; PetPrayers.struck(npc, melee, 3) }, "2.4 on average")
            assertEquals(10, PetPrayers.struck(npc, magic, 10), "the wrong icon")
            cycle += PetPrayers.GUARD_TURNS - 1
            tick()
            assertEquals(form(melee), shown.last())
            cycle++
            tick()
            assertEquals(form(magic), shown.last())
            assertEquals(8, PetPrayers.struck(npc, magic, 10))
            assertEquals(10, PetPrayers.struck(npc, melee, 10))
            cycle += PetPrayers.GUARD_MEMORY + 1
            tick()
            // Nobody attacks him: Cold Blooded goes back to Soul Split, Death keeps against the last one.
            assertEquals(if (pet == UniquePet.COLD_BLOODED) PetShapes.form("cold_blooded_prays") else form(melee), shown.last())
            PetPrayers.icon(npc, pet, on = false)
            assertEquals(npc.id, shown.last())
            assertEquals(10, PetPrayers.struck(npc, magic, 10))
        }
        assertEquals(10, PetPrayers.struck(pet().also { every { it.id } returns assertNotNull(UniquePet.SPOOKY_QUEEN.variant).npc }, melee, 10))
    }

    @Test
    fun `below sixty hitpoints the three of tier 5 pray one Wrath, chosen once`() {
        java.io.File("../../data/cfg/pets").let { PetShapes.load(it) }
        for ((pet, form) in listOf(UniquePet.COLD_BLOODED to "cold_blooded_prays", UniquePet.SPOOKY_QUEEN to "spooky_queen_prays", UniquePet.DEATH to "death_prays")) {
            var hitpoints = 60
            var pick = 1
            val attr = AttributeMap()
            val chooses = mockk<World>(relaxed = true).also { every { it.random(2) } answers { pick } }
            val npc = pet().also {
                every { it.world } returns chooses
                every { it.attr } returns attr
                every { it.getCurrentLifepoints() } answers { hitpoints }
            }
            PetPrayers.icon(npc, pet, on = true)
            verify(exactly = 0) { npc.setTransmogId(PetShapes.form("${form}_wrath")!!) }
            hitpoints = 59
            repeat(5) {
                PetPrayers.icon(npc, pet, on = true)
                pick = 2
            }
            verify(exactly = 1) { npc.setTransmogId(PetShapes.form("${form}_wrath")!!) }
            verify(exactly = 0) { npc.setTransmogId(PetShapes.form("${form}_retribution")!!) }
            hitpoints = 50
            PetPrayers.hit(player(), npc, pet, enemy())
            verify(exactly = 0) { npc.setCurrentLifepoints(any()) }
            hitpoints = 75
            PetPrayers.icon(npc, pet, on = true)
            hitpoints = 40
            PetPrayers.icon(npc, pet, on = true)
            verify(exactly = 1) { npc.setTransmogId(PetShapes.form("${form}_retribution")!!) }
        }
        assertEquals(emptyList(), UniquePet.values().filter { it.tier != 5 }.flatMap { PetPrayers.forms(it) })
        assertEquals(listOf(60, 2, 3, 2, 2), listOf(PetPrayers.WRATH_BELOW, PetPrayers.WRATH_ONE_IN, PetPrayers.WRATH_MONSTERS, PetPrayers.WRATH_PLAYERS, PetPrayers.WRATH_TILES))
    }

    @Test
    fun `Leech Energy takes two run energy of a player and nothing of a monster`() {
        assertEquals(listOf(AncientCurse.LEECH_MAGIC, AncientCurse.LEECH_ENERGY), PetPrayers.LEECHES[UniquePet.ZURIEL])
        val runner = enemy().also { every { it.runEnergy } returns 50.0 }
        assertTrue(PetPrayers.leech(player(), pet(), UniquePet.ZURIEL, runner, AncientCurse.LEECH_ENERGY))
        verify { runner.runEnergy = 48.0 }
        assertFalse(PetPrayers.leech(player(), pet(), UniquePet.ZURIEL, mockk<Npc>(relaxed = true), AncientCurse.LEECH_ENERGY))
    }

    @Test
    fun `Turmoil lasts the first fifteen seconds of a fight`() {
        val owner = player()
        val npc = pet()
        val monster = mockk<Npc>(relaxed = true)
        assertEquals(1, PetPrayers.turmoil(owner, npc, UniquePet.DEADMAN, monster))
        repeat(PetPrayers.TURMOIL_CYCLES / 6 + 1) {
            cycle += 6
            PetPrayers.turmoil(owner, npc, UniquePet.DEADMAN, monster)
        }
        assertEquals(0, PetPrayers.turmoil(owner, npc, UniquePet.DEADMAN, monster))
        cycle += PetMessages.FIGHT_MEMORY + 1
        assertEquals(1, PetPrayers.turmoil(owner, npc, UniquePet.DEADMAN, monster), "a new fight")
        assertEquals(0, PetPrayers.turmoil(owner, npc, UniquePet.JACK, monster))
    }
}
