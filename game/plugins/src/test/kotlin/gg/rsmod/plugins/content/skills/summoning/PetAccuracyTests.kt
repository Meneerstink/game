package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.plugins.api.NpcSkills
import gg.rsmod.plugins.api.PrayerIcon
import gg.rsmod.plugins.api.ext.NPC_ATTACK_BONUS_INDEX
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class PetAccuracyTests {
    @Test
    fun `all base and upgraded followers get the approved bonuses`() {
        val dir = File("../../data/cfg/pets")
        Pets.load(File(dir, "pets.tsv"), File(dir, "pet_tiers.tsv"), File(dir, "pets_667.tsv"))
        val upgrades = Pets.parseUpgrades(File(dir, "pet_upgrades.tsv").readLines())
        Pets.installUpgrades(upgrades)
        try {
            val pets = FightingPet.ALL
            assertEquals(48, pets.size)
            assertEquals(96, pets.flatMap(FightingPet::fighterNpcIds).toSet().size)
            for (pet in pets) {
                val base = assertNotNull(pet.variant).npc
                val upgraded = assertNotNull(upgrades[base], pet.petName)
                assertEquals(listOf(base, upgraded), pet.fighterNpcIds(), pet.petName)
                val accuracy = listOf(110, 110, 110, 115, 120)[pet.tier - 1]
                val defenceOffsets = when (pet.key) {
                    "DHAROK", "TORAG", "VERAC", "GUTHAN", "DEADMAN" -> listOf(10, 15, -5, -25, 5)
                    "AHRIM", "ZURIEL", "SPOOKY_QUEEN", "BATTLEMAGE_SARA", "BATTLEMAGE_ZAMMY", "BATTLEMAGE_GUTHIX", "JACK", "DEATH" ->
                        listOf(-5, -5, -5, 30, -15)
                    "KARIL", "AMLODD", "CADARN", "CRWYS", "IORWERTH", "MEILYR", "TRAHAEARN", "ANNIHILATION", "MORRIGAN" ->
                        listOf(-10, -10, -5, 20, 5)
                    else -> listOf(0, 0, 0, 0, 0)
                }
                val melee = if (pet.combatClass == CombatClass.MELEE) accuracy else pet.attack
                val magic = if (pet.combatClass == CombatClass.MAGIC) accuracy else 1
                val ranged = if (pet.combatClass == CombatClass.RANGED) accuracy else pet.ranged
                for (id in pet.fighterNpcIds()) {
                    val definition = assertNotNull(FightingPet.of(id)).combatDefinition()
                    assertEquals(listOf(melee, melee, melee, magic, ranged), definition.bonuses.take(5), "${pet.petName} #$id attack")
                    assertEquals(melee, definition.bonuses[NPC_ATTACK_BONUS_INDEX], "${pet.petName} #$id general attack")
                    assertEquals(defenceOffsets.map { pet.defence + it }, definition.bonuses.subList(5, 10), "${pet.petName} #$id defence")
                    assertEquals(pet.magic, definition.stats[NpcSkills.MAGIC], "${pet.petName} #$id Magic level")
                }
            }
        } finally {
            Pets.load(File(dir, "pets.tsv"), File(dir, "pet_tiers.tsv"), File(dir, "does-not-exist"))
        }
    }

    /** PET-XP-DUIDELIJK (owner 31-12): what a pet trains is told when it comes out. */
    @Test
    fun `every combat pet says which skills it trains`() {
        assertEquals(" your Magic and Hitpoints.",
            assertNotNull(BarrowsPets.experienceLine(BarrowsPets.Brother.AHRIM, locked = false)).substringAfter(" trains"))
        for (pet in FightingPet.ALL) {
            assertNotNull(BarrowsPets.experienceLine(pet, locked = false), pet.petName)
            assertEquals(BarrowsPets.XP_LOCKED, BarrowsPets.experienceLine(pet, locked = true))
        }
    }

    @Test
    fun `pet combat formula matches the four approved defence rolls`() {
        // NPC fixtures emulate the four reference rolls without gear, prayers or PvP modifiers.
        val targets = listOf(target(60, 0), target(200, 60), target(98, 100), target(98, 250))
        val vectors = mapOf(
            UniquePet.SCRAP to listOf(0.74094, 0.16449, 0.24292, 0.12688),
            UniquePet.HOLY_PECKER to listOf(0.78484, 0.19806, 0.29250, 0.15277),
            UniquePet.DURIAL321 to listOf(0.82845, 0.24841, 0.36686, 0.19161),
            BarrowsPets.Brother.TORAG to listOf(0.83325, 0.25555, 0.37740, 0.19712),
            UniquePet.SPOOKY_QUEEN to listOf(0.86512, 0.31593, 0.46658, 0.24370),
            BarrowsPets.Brother.AHRIM to listOf(0.84380, 0.27281, 0.40290, 0.21044),
            BarrowsPets.Brother.KARIL to listOf(0.84380, 0.27281, 0.40290, 0.21044),
        )
        for ((pet, expected) in vectors) {
            val attacker = npc(pet.combatDefinition())
            for ((index, target) in targets.withIndex()) {
                assertEquals(expected[index], pet.formula.getAccuracy(attacker, target), 0.00005, "${pet.petName}, target ${index + 1}")
            }
        }
    }

    @Test
    fun `on a strong monster a pet lands his least share, on a player and behind a prayer nothing changes`() {
        assertEquals(0.25, BarrowsPets.onMonster(0.12, 1, monster = true))
        assertEquals(0.25, BarrowsPets.onMonster(0.12, 3, monster = true))
        assertEquals(0.30, BarrowsPets.onMonster(0.21, 4, monster = true))
        assertEquals(0.35, BarrowsPets.onMonster(0.29, 5, monster = true))
        assertEquals(0.88, BarrowsPets.onMonster(0.88, 5, monster = true))
        assertEquals(0.12, BarrowsPets.onMonster(0.12, 5, monster = false))
        assertEquals(0.0, BarrowsPets.onMonster(0.0, 5, monster = true))
    }

    private fun target(level: Int, bonus: Int): Npc {
        val stats = List(5) { level }
        val bonuses = List(18) { if (it in BonusSlot.DEFENCE_STAB.id..BonusSlot.DEFENCE_RANGED.id) bonus else 0 }
        return npc(NpcCombatDef.DEFAULT.copy(stats = stats, bonuses = bonuses))
    }

    private fun npc(definition: NpcCombatDef): Npc {
        val npc = mockk<Npc>(relaxed = true)
        val stats = Npc.Stats(5).apply {
            definition.stats.forEachIndexed { index, level ->
                setMaxLevel(index, level)
                setCurrentLevel(index, level)
            }
        }
        every { npc.stats } returns stats
        every { npc.equipmentBonuses } returns IntArray(18) { definition.bonuses.getOrElse(it) { 0 } }
        every { npc.combatDef } returns definition
        every { npc.attr } returns AttributeMap()
        every { npc.entityType } returns EntityType.NPC
        every { npc.prayerIcon } returns PrayerIcon.NONE.id
        return npc
    }
}
