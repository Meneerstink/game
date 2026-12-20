package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.deadman.NigelWares
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** OSRS-ONTBREKEND-2012/03 Eye of Ayak (OSRS Wiki "Eye of Ayak"; batch punt-030405 items, batch ayak-fx look). */
class EyeOfAyakTests {
    private val root = Paths.get("..", "..")

    @Test
    fun `the eye is a powered staff with the OSRS charge, level and max hit`() {
        val eye = PoweredStaves.staffFor(OsrsRaidUpgrades.EYE_OF_AYAK)!!
        assertEquals(PoweredStaves.Staff.AYAK, eye)
        assertEquals(PoweredStaves.Staff.AYAK, PoweredStaves.staffFor(OsrsRaidUpgrades.EYE_OF_AYAK_UNCHARGED))
        assertEquals(50_000, eye.maxCharges)
        assertEquals(83, eye.requiredMagic)
        assertEquals(listOf(Items.DEATH_RUNE to 2, Items.CHAOS_RUNE to 1), eye.chargeCost.map { it.id to it.amount })
        // "floor(MagicLevel / 3) - 6": 21 at 83, 27 at 99.
        assertEquals(21, eye.baseMaxHit(83))
        assertEquals(27, eye.baseMaxHit(99))
        // Uncharge gives every rune back.
        assertEquals(listOf(Item(Items.DEATH_RUNE, 200), Item(Items.CHAOS_RUNE, 100)).map { it.id to it.amount },
            PoweredStaves.refund(eye, 100).map { it.id to it.amount })
    }

    @Test
    fun `range 6, 8 on Longrange`() {
        assertEquals(6, PoweredStaves.attackRangeFor(PoweredStaves.Staff.AYAK))
        assertEquals(8, PoweredStaves.attackRangeFor(PoweredStaves.Staff.AYAK) + PoweredStaves.LONGRANGE_EXTRA_RANGE)
        assertEquals(PoweredStaves.ATTACK_RANGE, PoweredStaves.attackRangeFor(PoweredStaves.Staff.SANGUINESTI))
        assertEquals(PoweredStaves.SHADOW_ATTACK_RANGE, PoweredStaves.attackRangeFor(PoweredStaves.Staff.SHADOW))
    }

    @Test
    fun `Soul Rend numbers and the magic defence drain`() {
        assertEquals(50, PoweredStaves.SOUL_REND_ENERGY)
        assertEquals(5, PoweredStaves.SOUL_REND_SPEED)
        assertEquals(2.0, PoweredStaves.SOUL_REND_ACCURACY)
        assertEquals(1.3, PoweredStaves.SOUL_REND_MAX_HIT)
        assertEquals(30, PoweredStaves.soulRendDefence(50, 20))
        assertEquals(0, PoweredStaves.soulRendDefence(50, 80))
        assertEquals(50, PoweredStaves.soulRendDefence(50, 0))
        assertEquals(-10, PoweredStaves.soulRendDefence(-10, 30))
    }

    @Test
    fun `items yml rows, 3-tick speed, look and Nigel`() {
        val yml = Files.readAllLines(root.resolve("data/cfg/items.yml"))
        val start = yml.indexOf("- id: ${OsrsRaidUpgrades.EYE_OF_AYAK}")
        assertTrue(start >= 0)
        val row = yml.subList(start, (start + 1 until yml.size).first { yml[it].startsWith("- id: ") }).map { it.trim() }
        listOf("name: \"Eye of Ayak\"", "weapon_type: 1", "attack_speed: 3", "attack_magic: 30", "skill_reqs: [{'skill': 6, 'level': 83}]")
            .forEach { assertTrue(it in row, "26021 misses '$it'") }
        val look = gg.rsmod.plugins.content.combat.strategy.PoweredStaffCombatStrategy.look(PoweredStaves.Staff.AYAK)
        assertEquals(OsrsGfx.AYAK_NORMAL_PROJECTILE, look.projectile)
        assertEquals(OsrsGfx.AYAK_PLAYER_NORMAL, look.castGfx.id)
        assertEquals(OsrsGfx.AYAK_NORMAL_IMPACT, look.impactGfx.id)
        assertEquals(OsrsSeq.HUMAN_EYE_OF_AYAK_NORMAL, look.castAnimation)
        assertEquals(10_000, NigelWares.Gear.EYE_OF_AYAK.price)
        assertEquals(OsrsRaidUpgrades.EYE_OF_AYAK_UNCHARGED, NigelWares.Gear.EYE_OF_AYAK.item)
        val special = String(Files.readAllBytes(Paths.get(
            "src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/eye_of_ayak.plugin.kts")))
        assertTrue("SpecialAttacks.register(PoweredStaves.SOUL_REND_ENERGY, OsrsRaidUpgrades.EYE_OF_AYAK)" in special)
        assertTrue("player.attr[PoweredStaves.SOUL_REND_CAST] = true" in special)
    }
}
