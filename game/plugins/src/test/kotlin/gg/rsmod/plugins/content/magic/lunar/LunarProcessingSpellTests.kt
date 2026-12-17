package gg.rsmod.plugins.content.magic.lunar

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.Spellbook
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.api.ext.CLIENT_SPELLBOOK_VARBIT
import gg.rsmod.plugins.api.ext.setSpellbook
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.magic.MagicSpells
import gg.rsmod.plugins.content.magic.SpellbookData
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions
import gg.rsmod.plugins.testutil.RealMapWorld
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.BeforeClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Effect-layer tests: real item definitions/containers and the real shared rune-payment route. */
class LunarProcessingSpellTests {
    private fun player(spell: SpellbookData): Player {
        val p = mockk<Player>(relaxed = true)
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns DEFINITIONS
        every { p.world } returns world
        every { p.attr } returns AttributeMap()
        every { p.timers } returns TimerMap()
        every { p.varps } returns VarpSet(VARP_IDS)
        every { p.inventory } returns ItemContainer(DEFINITIONS, INVENTORY_KEY)
        every { p.equipment } returns ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        every { p.tile } returns Tile(3200, 3200)
        every { p.getCurrentLifepoints() } returns 990
        val skills = SkillSet(maxSkills = Skills.MAGIC + 1)
        skills.setBaseLevel(Skills.MAGIC, 99)
        skills.setCurrentLevel(Skills.MAGIC, 99)
        every { p.skills } returns skills
        p.setSpellbook(Spellbook.LUNAR)
        spell.runes.forEach { p.inventory.add(it.id, it.amount * 3) }
        return p
    }

    private fun snapshot(p: Player) = p.inventory.toMap().mapValues { (_, item) -> item.id to item.amount }

    @Test
    fun `spin processes at most five with one rune payment and per-flax crafting XP`() {
        val p = player(SpellbookData.SPIN_FLAX)
        p.inventory.add(Items.FLAX, 7)
        assertEquals(5, LunarProcessingSpells.spin(p))
        assertEquals(5, p.inventory.getItemCount(Items.BOW_STRING))
        assertEquals(2, p.inventory.getItemCount(Items.FLAX))
        assertEquals(2, p.inventory.getItemCount(Items.ASTRAL_RUNE))
        assertEquals(4, p.inventory.getItemCount(Items.NATURE_RUNE))
        assertEquals(10, p.inventory.getItemCount(Items.AIR_RUNE))
        verify(exactly = 1) { p.addXp(Skills.MAGIC, 75.0, true, false) }
        verify(exactly = 1) { p.addXp(Skills.CRAFTING, 75.0, true, false) }
        assertEquals(5, p.timers.getTimers().values.single())
    }

    @Test
    fun `partial flax batch gives full magic XP but only actual crafting XP`() {
        val p = player(SpellbookData.SPIN_FLAX)
        p.inventory.add(Items.FLAX, 2)
        assertEquals(2, LunarProcessingSpells.spin(p))
        verify(exactly = 1) { p.addXp(Skills.MAGIC, 75.0, true, false) }
        verify(exactly = 1) { p.addXp(Skills.CRAFTING, 30.0, true, false) }
    }

    @Test
    fun `rapid second cast or alternating processing spells cannot award double XP`() {
        val p = player(SpellbookData.SPIN_FLAX)
        SpellbookData.TAN_LEATHER.runes.forEach { p.inventory.add(it) }
        p.inventory.add(Items.FLAX, 10)
        p.inventory.add(Items.COWHIDE)
        assertEquals(5, LunarProcessingSpells.spin(p))
        val after = snapshot(p)
        assertEquals(0, LunarProcessingSpells.spin(p))
        assertEquals(0, LunarProcessingSpells.tan(p))
        assertEquals(after, snapshot(p))
        verify(exactly = 1) { p.addXp(Skills.MAGIC, any(), true, false) }
    }

    @Test
    fun `cast after cooldown rechecks live items runes level and book`() {
        val p = player(SpellbookData.SPIN_FLAX)
        p.inventory.add(Items.FLAX, 10)
        assertEquals(5, LunarProcessingSpells.spin(p))
        p.timers.clear()
        p.setSpellbook(Spellbook.STANDARD)
        val after = snapshot(p)
        assertEquals(0, LunarProcessingSpells.spin(p))
        assertEquals(after, snapshot(p))
        p.setSpellbook(Spellbook.LUNAR)
        p.skills.setCurrentLevel(Skills.MAGIC, 75)
        assertEquals(0, LunarProcessingSpells.spin(p))
        p.skills.setCurrentLevel(Skills.MAGIC, 99)
        p.inventory.remove(Items.NATURE_RUNE, p.inventory.getItemCount(Items.NATURE_RUNE))
        assertEquals(0, LunarProcessingSpells.spin(p))
        assertEquals(5, p.inventory.getItemCount(Items.FLAX))
    }

    @Test
    fun `short cast delay persists through logout and still ticks offline`() {
        val p = player(SpellbookData.SPIN_FLAX)
        p.inventory.add(Items.FLAX, 10)
        assertEquals(5, LunarProcessingSpells.spin(p))
        val saved = p.timers.toPersistentTimers().single()
        assertEquals("spell_lunar_processing_delay", saved.identifier)
        assertEquals(5, saved.timeLeft)
        assertTrue(saved.tickOffline)
        // The deserializer reconstructs keys by persistence fields, not object identity.
        val reconstructed = gg.rsmod.game.model.timer.TimerKey(saved.identifier, tickOffline = saved.tickOffline)
        assertTrue(p.timers.has(reconstructed))
    }

    @Test
    fun `empty or noted-only inventory costs no runes XP or cooldown`() {
        val p = player(SpellbookData.SPIN_FLAX)
        p.inventory.add(Item(Items.FLAX).toNoted(DEFINITIONS))
        val before = snapshot(p)
        assertEquals(0, LunarProcessingSpells.spin(p))
        assertEquals(before, snapshot(p))
        assertTrue(p.timers.getTimers().isEmpty())
        verify(exactly = 0) { p.addXp(any(), any(), any(), any()) }
    }

    @Test
    fun `full inventory converts in place and conserves occupied slots`() {
        val p = player(SpellbookData.SPIN_FLAX)
        p.inventory.add(Items.FLAX, 25)
        assertTrue(p.inventory.isFull)
        val slots = p.inventory.toMap().keys
        assertEquals(5, LunarProcessingSpells.spin(p))
        assertEquals(slots, p.inventory.toMap().keys)
        assertEquals(20, p.inventory.getItemCount(Items.FLAX))
        assertEquals(5, p.inventory.getItemCount(Items.BOW_STRING))
    }

    @Test
    fun `soft hard preference survives a new attribute key and is independent per player`() {
        val p = player(SpellbookData.TAN_LEATHER)
        val other = player(SpellbookData.TAN_LEATHER)
        assertFalse(LunarProcessingSpells.hardLeather(p))
        LunarProcessingSpells.setHardLeather(p, true)
        assertTrue(LunarProcessingSpells.hardLeather(p))
        assertEquals(true, p.attr[gg.rsmod.game.model.attr.AttributeKey<Boolean>("spell_tan_hard_leather")])
        assertFalse(LunarProcessingSpells.hardLeather(other))
        p.inventory.add(Items.COWHIDE)
        assertEquals(1, LunarProcessingSpells.tan(p))
        assertEquals(1, p.inventory.getItemCount(Items.HARD_LEATHER))
        assertEquals(0, p.inventory.getItemCount(Items.LEATHER))
        verify(exactly = 1) { p.addXp(Skills.MAGIC, 81.0, true, false) }
        verify(exactly = 0) { p.addXp(Skills.CRAFTING, any(), any(), any()) }
        assertEquals(3, p.timers.getTimers().values.single())
    }

    @Test
    fun `tan covers both snake hides and every native dragonhide without a fee`() {
        val raw = listOf(Items.SNAKE_HIDE, Items.SNAKE_HIDE_7801, Items.GREEN_DRAGONHIDE,
            Items.BLUE_DRAGONHIDE, Items.RED_DRAGONHIDE, Items.BLACK_DRAGONHIDE)
        val products = listOf(Items.SNAKESKIN, Items.SNAKESKIN, Items.GREEN_DRAGON_LEATHER,
            Items.BLUE_DRAGON_LEATHER, Items.RED_DRAGON_LEATHER, Items.BLACK_DRAGON_LEATHER)
        raw.zip(products).forEach { (hide, leather) ->
            val p = player(SpellbookData.TAN_LEATHER)
            p.inventory.add(hide)
            assertEquals(1, LunarProcessingSpells.tan(p), "hide=$hide")
            assertEquals(1, p.inventory.getItemCount(leather))
            assertEquals(0, p.inventory.getItemCount(hide))
            assertEquals(0, p.inventory.getItemCount(Items.COINS_995))
        }
    }

    @Test
    fun `tan stops at five and does not use noted hides`() {
        val p = player(SpellbookData.TAN_LEATHER)
        p.inventory.add(Items.COWHIDE, 6)
        val noted = Item(Items.BLACK_DRAGONHIDE).toNoted(DEFINITIONS).id
        p.inventory.add(noted, 10)
        assertEquals(5, LunarProcessingSpells.tan(p))
        assertEquals(5, p.inventory.getItemCount(Items.LEATHER))
        assertEquals(1, p.inventory.getItemCount(Items.COWHIDE))
        assertEquals(10, p.inventory.getItemCount(noted))
    }

    @Test
    fun `recharge changes all eligible inventory jewellery once even in a full inventory`() {
        val p = player(SpellbookData.RECHARGE_DRAGONSTONE)
        p.inventory.add(Items.AMULET_OF_GLORY, 6)
        p.inventory.add(Items.AMULET_OF_GLORY_T1)
        p.inventory.add(Items.SKILLS_NECKLACE_3)
        p.inventory.add(Items.COMBAT_BRACELET_2)
        p.inventory.add(Items.AMULET_OF_GLORY_6)
        p.inventory.add(Items.RING_OF_WEALTH)
        val noted = Item(Items.COMBAT_BRACELET).toNoted(DEFINITIONS).id
        p.inventory.add(noted, 2)
        p.equipment.add(Items.AMULET_OF_GLORY)
        p.inventory.add(Items.FLAX, p.inventory.capacity - p.inventory.toMap().size)
        assertEquals(p.inventory.capacity, p.inventory.toMap().size)

        assertEquals(9, LunarProcessingSpells.recharge(p))
        assertEquals(6, p.inventory.getItemCount(Items.AMULET_OF_GLORY_4))
        assertEquals(1, p.inventory.getItemCount(Items.AMULET_OF_GLORY_T4))
        assertEquals(1, p.inventory.getItemCount(Items.SKILLS_NECKLACE_4))
        assertEquals(1, p.inventory.getItemCount(Items.COMBAT_BRACELET_4))
        assertEquals(1, p.inventory.getItemCount(Items.AMULET_OF_GLORY_6))
        assertEquals(1, p.inventory.getItemCount(Items.RING_OF_WEALTH))
        assertEquals(2, p.inventory.getItemCount(noted))
        assertEquals(1, p.equipment.getItemCount(Items.AMULET_OF_GLORY))
        assertEquals(2, p.inventory.getItemCount(Items.SOUL_RUNE))
        val after = snapshot(p)
        assertEquals(0, LunarProcessingSpells.recharge(p))
        assertEquals(after, snapshot(p))
        verify(exactly = 1) { p.addXp(Skills.MAGIC, 97.5, true, false) }
        assertEquals(LunarProcessingSpells.RECHARGE_TICKS, p.timers.getTimers().values.single())
    }

    @Test
    fun `N72-04 Zenyte cast effects are played once per successful cast`() {
        assertEquals(listOf(4413, 729, 3615), listOf(LunarProcessingSpells.SPIN_ANIM, LunarProcessingSpells.SPIN_GFX, LunarProcessingSpells.SPIN_SOUND))
        assertEquals(listOf(712, 322, 2879), listOf(LunarProcessingSpells.TAN_ANIM, LunarProcessingSpells.TAN_GFX, LunarProcessingSpells.TAN_SOUND))
        assertEquals(listOf(712, 282, 139), listOf(LunarProcessingSpells.RECHARGE_ANIM, LunarProcessingSpells.RECHARGE_GFX, LunarProcessingSpells.RECHARGE_SOUND))
        val p = player(SpellbookData.SPIN_FLAX)
        p.inventory.add(Items.FLAX, 3)
        assertEquals(3, LunarProcessingSpells.spin(p))
        verify(exactly = 1) { p.animate(4413, any(), any(), any()) }
        verify(exactly = 1) { p.graphic(729, 92, any(), any()) }
        val empty = player(SpellbookData.SPIN_FLAX)
        assertEquals(0, LunarProcessingSpells.spin(empty))
        verify(exactly = 0) { empty.animate(any<Int>(), any(), any(), any()) }
    }

    @Test
    fun `recharge with too few runes leaves slots and XP untouched`() {
        val p = player(SpellbookData.RECHARGE_DRAGONSTONE)
        p.inventory.add(Items.AMULET_OF_GLORY)
        p.inventory.remove(Items.WATER_RUNE, p.inventory.getItemCount(Items.WATER_RUNE))
        val before = snapshot(p)
        assertEquals(0, LunarProcessingSpells.recharge(p))
        assertEquals(before, snapshot(p))
        verify(exactly = 0) { p.addXp(any(), any(), any(), any()) }
    }

    @Test
    fun `utility restrictions lock and death refuse before mutating inventory`() {
        val p = player(SpellbookData.TAN_LEATHER)
        p.inventory.add(Items.COWHIDE)
        val before = snapshot(p)
        every { p.isLocked() } returns true
        assertEquals(0, LunarProcessingSpells.tan(p))
        every { p.isLocked() } returns false
        every { p.getCurrentLifepoints() } returns 0
        assertEquals(0, LunarProcessingSpells.tan(p))
        every { p.getCurrentLifepoints() } returns 990
        try {
            ActivityRestrictions.register { who, _ -> if (who === p) "No utility spells here." else null }
            assertEquals(0, LunarProcessingSpells.tan(p))
        } finally { ActivityRestrictions.clearForTests() }
        assertEquals(before, snapshot(p))
        verify(exactly = 0) { p.addXp(any(), any(), any(), any()) }
    }

    companion object {
        private val DEFINITIONS: DefinitionSet get() = RealMapWorld.world.definitions
        private lateinit var VARP_IDS: Set<Int>

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            MagicSpells.loadSpellRequirements()
            VARP_IDS = (listOf(Varbits.SPELLBOOK, CLIENT_SPELLBOOK_VARBIT, MagicSpells.INF_RUNES_VARBIT)
                .map { DEFINITIONS.get(VarbitDef::class.java, it).varp } + Combat.SELECTED_AUTOCAST_VARP).toSet()
        }
    }
}
