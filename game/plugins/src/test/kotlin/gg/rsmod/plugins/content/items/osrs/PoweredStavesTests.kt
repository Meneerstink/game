package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** OSRS-IMPORT powered staves (tridents): charges, caps, max hits, stance and routing against the OSRS Wiki. */
class PoweredStavesTests {
    @Test
    fun `every trident has the wiki cap, charge cost, refund and max hit offset`() {
        val staves = PoweredStaves.Staff.values().associateBy { it }
        assertEquals(2_500, staves.getValue(PoweredStaves.Staff.SEAS).maxCharges)
        assertEquals(2_500, staves.getValue(PoweredStaves.Staff.SWAMP).maxCharges)
        assertEquals(20_000, staves.getValue(PoweredStaves.Staff.SEAS_E).maxCharges)
        assertEquals(20_000, staves.getValue(PoweredStaves.Staff.SWAMP_E).maxCharges)
        PoweredStaves.Staff.values().filterNot { it.leech || it.revenant || it.shadow || it.zorya || it.ayak }.forEach { staff -> // Ayak: EyeOfAyakTests
            val cost = staff.chargeCost.associate { it.id to it.amount }
            assertEquals(1, cost[Items.DEATH_RUNE], "$staff")
            assertEquals(1, cost[Items.CHAOS_RUNE], "$staff")
            assertEquals(5, cost[Items.FIRE_RUNE], "$staff")
            val swamp = staff.name.startsWith("SWAMP") // also the (o) tridents (OSRS-ONTBREKEND-2012/11)
            assertEquals(if (swamp) 1 else null, cost[Items.ZULRAHS_SCALES], "$staff scales")
            assertEquals(if (swamp) null else 10, cost[Items.COINS_995], "$staff coins")
            assertTrue(Items.COINS_995 !in staff.refunded, "coins are never refunded: $staff")
            assertEquals(if (swamp) 78 else 75, staff.requiredMagic)
            assertEquals(if (swamp) 0.25 else 0.0, staff.venomChance)
        }
        // Wiki: Seas 20 at 75 Magic, Swamp 24 at 78 Magic, never below 1.
        assertEquals(20, PoweredStaves.Staff.SEAS.baseMaxHit(75))
        assertEquals(28, PoweredStaves.Staff.SEAS.baseMaxHit(99))
        assertEquals(24, PoweredStaves.Staff.SWAMP.baseMaxHit(78))
        assertEquals(31, PoweredStaves.Staff.SWAMP_E.baseMaxHit(99))
        assertEquals(1, PoweredStaves.Staff.SEAS.baseMaxHit(3))
        // Revenant sceptres (owner 2026-09-29): 1 ether per cast, 16,000 ether cap; Thammaron's ⌊Magic/3⌋ - 8, Accursed Magic/3 - 6.
        listOf(PoweredStaves.Staff.THAMMARON, PoweredStaves.Staff.ACCURSED).forEach { staff ->
            assertTrue(staff.revenant)
            assertEquals(16_000, staff.maxCharges)
            assertEquals(mapOf(Items.REVENANT_ETHER to 1), staff.chargeCost.associate { it.id to it.amount })
        }
        assertEquals(25, PoweredStaves.Staff.THAMMARON.baseMaxHit(99))
        assertEquals(27, PoweredStaves.Staff.ACCURSED.baseMaxHit(99))
    }

    @Test
    fun `ordinary and corrupted shadows retain their own rune costs and magic requirements`() {
        listOf(PoweredStaves.Staff.SHADOW, PoweredStaves.Staff.CORRUPTED_SHADOW).forEach { staff ->
            assertEquals(mapOf(Items.SOUL_RUNE to 2, Items.CHAOS_RUNE to 5), staff.chargeCost.associate { it.id to it.amount })
            assertEquals(setOf(Items.SOUL_RUNE, Items.CHAOS_RUNE), staff.refunded)
            assertEquals(20_000, staff.maxCharges)
            assertEquals(if (staff.corrupted) 75 else 85, staff.requiredMagic)
            assertEquals(34, staff.baseMaxHit(99))
        }
    }

    @Test
    fun `the Sanguinesti staff uses 2 blood runes per charge, Magic over 3 and the 1 in 5 life leech`() {
        val sang = PoweredStaves.Staff.SANGUINESTI
        assertEquals(listOf(Items.BLOOD_RUNE to 2), sang.chargeCost.map { it.id to it.amount })
        assertEquals(setOf(Items.BLOOD_RUNE), sang.refunded, "all blood runes back")
        assertEquals(20_000, sang.maxCharges)
        assertEquals(82, sang.requiredMagic)
        assertEquals(27, sang.baseMaxHit(82), "wiki: 27 at 82 Magic")
        assertEquals(33, sang.baseMaxHit(99))
        assertEquals(41, sang.baseMaxHit(123), "wiki: 41 at level 123")
        assertTrue(sang.leech)
        assertEquals(0.2, PoweredStaves.LEECH_CHANCE)
        assertEquals(8, PoweredStaves.LEECH_BONUS_DAMAGE)
        assertEquals(17, PoweredStaves.leechHeal(35))
        assertEquals(1000, PoweredStaves.chargesAffordable(sang, 0) { if (it == Items.BLOOD_RUNE) 2_001 else 0 })
        assertEquals(Items.SANGUINESTI_STAFF_UNCHARGED, PoweredStaves.withCharges(Item(Items.SANGUINESTI_STAFF), 0).id)
        // Owner decision (e): the imported OSRS SANGUINESTI_STAFF_* spotanims (fxpilot), cast animation still the 667 Blood Blitz one.
        val look = gg.rsmod.plugins.content.combat.strategy.PoweredStaffCombatStrategy.look(sang)
        assertEquals(OsrsGfx.SANGUINESTI_STAFF_CASTING, look.castGfx.id)
        assertEquals(OsrsGfx.SANGUINESTI_STAFF_TRAVEL, look.projectile)
        assertEquals(OsrsGfx.SANGUINESTI_STAFF_IMPACT, look.impactGfx.id)
        assertEquals(OsrsGfx.SANGUINESTI_STAFF_HEAL, look.healGfx)
        // Owner 2026-09-17c (exactly like OSRS): the powered staves cast with HUMAN_CASTWAVE_STAFF 1167 (RuneLite combat-logger:
        // "Wave with staff, Sanguinesti staff, Tridents"), no longer with the 667 Blood Blitz cast this assertion used to pin.
        assertEquals(1167, look.castAnimation)
        val strategy = File("src/main/kotlin/gg/rsmod/plugins/content/combat/strategy/PoweredStaffCombatStrategy.kt").readText()
        assertTrue("bonusDamage = if (leech) PoweredStaves.LEECH_BONUS_DAMAGE else 0" in strategy)
        assertTrue("PoweredStaves.leechHeal(damage)" in strategy)
    }

    @Test
    fun `charges move the item between uncharged, charged and full and refunds follow the cost`() {
        val uncharged = Item(Items.UNCHARGED_TRIDENT)
        assertEquals(0, PoweredStaves.charges(uncharged))
        val some = PoweredStaves.withCharges(uncharged, 100)
        assertEquals(Items.TRIDENT_OF_THE_SEAS, some.id)
        assertEquals(100, PoweredStaves.charges(some))
        val full = PoweredStaves.withCharges(some, 2_500)
        assertEquals(Items.TRIDENT_OF_THE_SEAS_FULL, full.id)
        assertEquals(2_500, PoweredStaves.charges(full))
        val cast = PoweredStaves.withCharges(full, PoweredStaves.charges(full) - 1)
        assertEquals(Items.TRIDENT_OF_THE_SEAS, cast.id)
        assertEquals(2_499, PoweredStaves.charges(cast))
        assertEquals(Items.UNCHARGED_TRIDENT, PoweredStaves.withCharges(cast, 0).id)
        assertEquals(Items.TRIDENT_OF_THE_SWAMP_E, PoweredStaves.withCharges(Item(Items.UNCHARGED_TOXIC_TRIDENT_E), 20_000).id, "(e) has no full item")

        val inventory = mapOf(Items.DEATH_RUNE to 300, Items.CHAOS_RUNE to 1_000, Items.FIRE_RUNE to 1_000, Items.COINS_995 to 1_000_000)
        assertEquals(200, PoweredStaves.chargesAffordable(PoweredStaves.Staff.SEAS, 0) { inventory[it] ?: 0 }, "fire runes limit to 200")
        assertEquals(50, PoweredStaves.chargesAffordable(PoweredStaves.Staff.SEAS, 2_450) { inventory[it] ?: 0 }, "cap")
        assertEquals(0, PoweredStaves.chargesAffordable(PoweredStaves.Staff.SWAMP, 0) { inventory[it] ?: 0 }, "no scales")
        assertEquals(
            mapOf(Items.DEATH_RUNE to 7, Items.CHAOS_RUNE to 7, Items.FIRE_RUNE to 35, Items.ZULRAHS_SCALES to 7),
            PoweredStaves.refund(PoweredStaves.Staff.SWAMP, 7).associate { it.id to it.amount },
        )
        assertEquals(setOf(Items.DEATH_RUNE, Items.CHAOS_RUNE, Items.FIRE_RUNE), PoweredStaves.refund(PoweredStaves.Staff.SEAS_E, 3).map { it.id }.toSet())
        assertNull(PoweredStaves.staffFor(Items.MAGIC_FANG))
        assertEquals(Items.UNCHARGED_TOXIC_TRIDENT, PoweredStaves.TOXIC_UPGRADE[Items.UNCHARGED_TRIDENT])
    }

    @Test
    fun `the built-in spell is routed through the magic formula, strategy, speed and autocast rules`() {
        val formula = File("src/main/kotlin/gg/rsmod/plugins/content/combat/formula/MagicCombatFormula.kt").readText()
        assertTrue("PoweredStaves.wielded(p)?.baseMaxHit(p.skills.getCurrentLevel(Skills.MAGIC))" in formula)
        assertTrue("effectiveLevel += 9.0 + gg.rsmod.plugins.content.items.osrs.PoweredStaves.stanceMagicBonus(player)" in formula)
        val configs = File("src/main/kotlin/gg/rsmod/plugins/content/combat/CombatConfigs.kt").readText().replace("\r\n", "\n")
        assertTrue("PoweredStaves.usingBuiltInSpell(pawn)) {\n            gg.rsmod.plugins.content.combat.strategy.PoweredStaffCombatStrategy" in configs)
        assertTrue("PoweredStaves.wielded(pawn) != null -> CombatClass.MAGIC" in configs)
        assertTrue("magic && !gg.rsmod.plugins.content.items.osrs.PoweredStaves.usingBuiltInSpell(pawn)" in configs, "speed 4")
        assertTrue("PoweredStaves.staffFor(definition.id) != null) return false" in File("src/main/kotlin/gg/rsmod/plugins/content/combat/magic/Autocast.kt").readText(), "no autocast")
        assertTrue("PoweredStaves.NO_AUTOCAST_MESSAGE" in File("src/main/kotlin/gg/rsmod/plugins/content/combat/magic/Autocast.kt").readText())
        assertTrue("PoweredStaves.rollVenom(pawn, target)" in File("src/main/kotlin/gg/rsmod/plugins/content/combat/strategy/MagicCombatStrategy.kt").readText(), "manual casts roll Swamp venom")
        assertEquals(7, PoweredStaves.ATTACK_RANGE)
        assertEquals(2.0, PoweredStaves.MAGIC_XP_PER_DAMAGE)
    }

    @Test
    fun `every powered staff is heard when it casts and when the spell arrives`() {
        val strategy = gg.rsmod.plugins.content.combat.strategy.PoweredStaffCombatStrategy
        PoweredStaves.Staff.values().filterNot { it.zorya }.forEach { staff ->
            // Tumeken's shadow casts with the frame sound of its own sequence.
            assertEquals(if (staff.shadow) null else 178, strategy.castSound(staff), "$staff cast")
            assertEquals(if (staff.revenant) null else 1460, strategy.arrivalSound(staff, landHit = true), "$staff impact")
            assertEquals(227, strategy.arrivalSound(staff, landHit = false), "$staff splash")
        }
    }
}
