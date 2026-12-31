package gg.rsmod.plugins.content.magic.lunar

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.content.magic.SpellbookData
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** LUNAR-SPAM-1812: one shared Lunar cast delay with the Near-Reality (Zenyte) getDelay() values. */
class LunarCastDelayTests {
    private val src = File("src/main/kotlin/gg/rsmod/plugins/content/magic/lunar/lunar_spells.plugin.kts").readText()

    @Test
    fun `donor milliseconds become the nearest game tick`() {
        assertEquals(7, LunarCastDelay.ticks(SpellbookData.BAKE_PIE.spellName)) // 4000 ms
        assertEquals(5, LunarCastDelay.ticks(SpellbookData.CURE_OTHER.spellName)) // 3000 ms
        assertEquals(1, LunarCastDelay.ticks(SpellbookData.CURE_ME.spellName)) // 600 ms
        assertEquals(3, LunarCastDelay.ticks(SpellbookData.PLANK_MAKE.spellName)) // 1800 ms
        assertEquals(10, LunarCastDelay.ticks(SpellbookData.NPC_CONTACT.spellName)) // 6000 ms
        assertEquals(8, LunarCastDelay.ticks(SpellbookData.HEAL_GROUP.spellName)) // 4500 ms
        assertEquals(0, LunarCastDelay.ticks("Vengeance")) // own 30-second cooldown
    }

    @Test
    fun `a cast starts the shared delay and a second lunar spell is refused until it ends`() {
        val p = mockk<Player>(relaxed = true)
        val timers = TimerMap()
        every { p.timers } returns timers
        assertFalse(LunarCastDelay.busy(p))
        LunarCastDelay.start(p, SpellbookData.HUMIDIFY.spellName)
        assertTrue(LunarCastDelay.busy(p))
        assertEquals(8, timers[LunarCastDelay.TIMER])
    }

    @Test
    fun `castLunar checks the delay before runes and starts it on a cast`() {
        val cast = src.substringAfter("fun Player.castLunar(").substringBefore("fun spell(")
        assertTrue(cast.indexOf("LunarCastDelay.busy(this)") in 0 until cast.indexOf("MagicSpells.canCast"))
        assertTrue("LunarCastDelay.start(this, metadata.name)" in cast)
    }

    @Test
    fun `spells outside castLunar use the same delay`() {
        val swap = src.substringAfter("on_magic_spell_button(\"Spellbook Swap\")").substringBefore("on_timer(SpellbookSwap.TIMER)")
        assertTrue("LunarCastDelay.busy(player)" in swap && "LunarCastDelay.start(player, metadata.name)" in swap)
        val share = src.substringAfter("fun potionShare(").substringBefore("on_spell_on_item(")
        assertTrue("LunarCastDelay.busy(player)" in share && "LunarCastDelay.start(player, metadata.name)" in share)
        listOf("Bake Pie", "String Jewellery").forEach { name ->
            val body = src.substringAfter("on_magic_spell_button(\"$name\")").substringBefore("\n}\n")
            assertTrue("LunarCastDelay.busy(player)" in body && "repeatCast = repeatCast" in body, name)
        }
    }

    /** The 667 book bakes 430:33, 430:72 and 430:68 as 'use on an item' without a Cast option: bound as a button they did nothing. */
    @Test
    fun `Plank Make, Make Leather and Repair Rune Pouch answer the item they are cast on`() {
        for (name in listOf("PLANK_MAKE", "MAKE_LEATHER", "REPAIR_RUNE_POUCH")) {
            assertTrue("on_spell_on_item(430, SpellbookData.$name.component)" in src, name)
        }
        assertTrue("on_magic_spell_button(\"Plank Make\")" !in src && "on_magic_spell_button(\"Make Leather\")" !in src)
        val plank = src.substringAfter("on_spell_on_item(430, SpellbookData.PLANK_MAKE.component)").substringBefore("\n}\n")
        assertTrue("LunarCastDelay.busy(player)" in plank && "repeatCast = repeatCast" in plank)
        assertTrue("if (repeatCast) 6 else 5" in plank) // OSRS Wiki: second plank after 5 ticks, every next after 6
    }
}
