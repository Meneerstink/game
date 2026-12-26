package gg.rsmod.plugins.content.items.potion

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.deadman.DeadmanPlayerFixture
import gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilBank
import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Before
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** WENS-POTION-BARREL-2412: the OSRS Chugging barrel - what goes in, what a drink takes, and that no dose is lost or made. */
class ChuggingBarrelTests {
    private val f = DeadmanPlayerFixture()
    private val brew = ChuggingBarrel.kindOf(Items.SARADOMIN_BREW_4)!!
    private val restore = ChuggingBarrel.kindOf(Items.SUPER_RESTORE_4)!!

    @Before
    fun setUp() {
        (ChuggingBarrel.kinds.flatMap { it.items } + listOf(ChuggingBarrel.LOOSE, ChuggingBarrel.ASSEMBLED)).forEach { f.define(it).name = "Potion $it (4)" }
        f.define(Items.VIAL).name = "Vial"
        mockkObject(SigilBank)
        mockkObject(Potions)
        every { SigilBank.atBank(any()) } returns true
        every { Potions.refuses(any(), any()) } returns false
        every { Potions.effect(any(), any()) } returns Unit
    }

    @After
    fun tearDown() = unmockkAll()

    private fun carry(vararg items: Int) = items.forEachIndexed { i, id -> f.inventory[i] = Item(id) }

    @Test
    fun `potions and barbarian mixes go in, hunter's mixes and drinks without a vial do not`() {
        assertNotNull(ChuggingBarrel.kindOf(Items.SUPER_ATTACK_MIX_2))
        assertEquals(2, ChuggingBarrel.kindOf(Items.SUPER_ATTACK_MIX_1)!!.items.size)
        Potion.values().filter { it.potionType in SkillPotions.HUNTER_MIXES }.forEach { assertNull(ChuggingBarrel.kindOf(it.item), "$it") }
        ChuggingBarrel.kinds.forEach { k -> assertEquals((k.items.size downTo 1).toList(), k.items.map { k.doses(it) }) }
        println("BARREL| " + ChuggingBarrel.kinds.joinToString { it.sips.first().name })
    }

    @Test
    fun `filling keeps every dose and gives the vials back`() {
        carry(Items.SARADOMIN_BREW_4, Items.SARADOMIN_BREW_3, Items.SARADOMIN_BREW_1, Items.SUPER_RESTORE_4)
        ChuggingBarrel.fill(f.player, Items.SARADOMIN_BREW_3)
        assertEquals(mapOf(brew to 8), ChuggingBarrel.contents(f.player).toMap())
        assertEquals(3L, f.count(Items.VIAL))
        assertEquals(1L, f.count(Items.SUPER_RESTORE_4))
    }

    @Test
    fun `a potion holds 100 doses and the barrel five potions`() {
        f.attr[ChuggingBarrel.CONTENTS] = "${brew.key}:98"
        carry(Items.SARADOMIN_BREW_4, Items.SARADOMIN_BREW_2)
        ChuggingBarrel.fill(f.player, Items.SARADOMIN_BREW_4)
        assertEquals(100, ChuggingBarrel.contents(f.player)[brew])
        assertEquals(1L, f.count(Items.SARADOMIN_BREW_4))
        val others = ChuggingBarrel.kinds.filter { it !== brew }.take(5)
        f.attr[ChuggingBarrel.CONTENTS] = others.joinToString(",") { "${it.key}:4" }
        ChuggingBarrel.fill(f.player, Items.SARADOMIN_BREW_4)
        assertNull(ChuggingBarrel.contents(f.player)[brew])
        assertEquals(1L, f.count(Items.SARADOMIN_BREW_4))
    }

    @Test
    fun `one drink takes one dose of each in order, a refused potion keeps its dose`() {
        f.attr[ChuggingBarrel.CONTENTS] = "${restore.key}:1,${brew.key}:5"
        ChuggingBarrel.drinkFirst(f.player, brew)
        assertEquals(listOf(brew, restore), ChuggingBarrel.contents(f.player).keys.toList())
        ChuggingBarrel.drink(f.player)
        assertEquals(mapOf(brew to 4), ChuggingBarrel.contents(f.player).toMap())
        every { Potions.refuses(any(), any()) } returns true
        ChuggingBarrel.drink(f.player)
        assertEquals(4, ChuggingBarrel.contents(f.player)[brew])
        verify(exactly = 2) { Potions.effect(any(), any()) }
    }

    @Test
    fun `away from a bank nothing happens`() {
        every { SigilBank.atBank(any()) } returns false
        f.attr[ChuggingBarrel.CONTENTS] = "${brew.key}:5"
        carry(Items.SARADOMIN_BREW_4)
        ChuggingBarrel.drink(f.player)
        ChuggingBarrel.fill(f.player, Items.SARADOMIN_BREW_4)
        ChuggingBarrel.empty(f.player, brew)
        assertEquals(5, ChuggingBarrel.contents(f.player)[brew])
        assertEquals(1L, f.count(Items.SARADOMIN_BREW_4))
    }

    @Test
    fun `emptying and refilling at the bank moves exactly the stored doses`() {
        f.attr[ChuggingBarrel.CONTENTS] = "${brew.key}:11,${restore.key}:8"
        ChuggingBarrel.empty(f.player, brew)
        assertEquals(mapOf(restore to 8), ChuggingBarrel.contents(f.player).toMap())
        assertEquals(listOf(2, 1), listOf(f.bank.getItemCount(Items.SARADOMIN_BREW_4), f.bank.getItemCount(Items.SARADOMIN_BREW_3)))
        f.bank.add(Items.SUPER_RESTORE_4, 30)
        ChuggingBarrel.refill(f.player)
        assertEquals(100, ChuggingBarrel.contents(f.player)[restore])
        assertEquals(7, f.bank.getItemCount(Items.SUPER_RESTORE_4))
        assertTrue(f.bank.getItemCount(Items.VIAL) == 23)
    }
}
