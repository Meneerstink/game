package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.SLAYER_HELM_CREATION
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.n11.N11Fixture
import io.mockk.every
import kotlin.test.*

/** Runs the compiled production script in Gradle; the baseline fallback deliberately skips script handlers. */
class SlayerHelmetHandlersTests {
    private val parts = listOf(Items.NOSE_PEG, Items.FACE_MASK, Items.EARMUFFS, Items.SPINY_HELMET, Items.ENCHANTED_GEM, Items.BLACK_MASK)
    private fun fixture() = N11Fixture().also { f ->
        every { f.skills.getCurrentLevel(Skills.CRAFTING) } returns 55
        f.menu(Items.SLAYER_HELMET, "", "Wear", "Check", "Disassemble", "Drop")
        parts.forEach { f.inventory.add(it, 1) }
    }
    @Test fun `without Malevolent Masquerade none of the components are consumed`() {
        fixture().use { f ->
            val script = f.load("items.Slayer_helmet_plugin")
            script.javaClass.getMethod("assembleHelmet", Player::class.java).invoke(script, f.player)
            parts.forEach { assertEquals(1, f.inventory.getItemCount(it)) }
            assertEquals(0, f.inventory.getItemCount(Items.SLAYER_HELMET))
        }
    }
    @Test fun `five assembly and disassembly cycles conserve the components and stale disassembly adds nothing`() {
        fixture().use { f ->
            f.attrs[SLAYER_HELM_CREATION] = true
            val script = f.load("items.Slayer_helmet_plugin")
            val make = script.javaClass.getMethod("assembleHelmet", Player::class.java)
            val dismantle = script.javaClass.getMethod("disassemble", Player::class.java, Int::class.javaPrimitiveType, List::class.java)
            repeat(5) {
                make.invoke(script, f.player)
                assertEquals(1, f.inventory.getItemCount(Items.SLAYER_HELMET))
                f.select(f.inventory.getItemIndex(Items.SLAYER_HELMET, skipAttrItems = false))
                dismantle.invoke(script, f.player, Items.SLAYER_HELMET, parts)
                dismantle.invoke(script, f.player, Items.SLAYER_HELMET, parts)
                parts.forEach { assertEquals(1, f.inventory.getItemCount(it)) }
                assertEquals(0, f.inventory.getItemCount(Items.SLAYER_HELMET))
            }
        }
    }
    @Test fun `a full inventory retains the helmet when its components cannot fit`() {
        fixture().use { f ->
            f.attrs[SLAYER_HELM_CREATION] = true
            val script = f.load("items.Slayer_helmet_plugin")
            script.javaClass.getMethod("assembleHelmet", Player::class.java).invoke(script, f.player)
            val slot = f.inventory.getItemIndex(Items.SLAYER_HELMET, skipAttrItems = false)
            f.select(slot)
            while (f.inventory.freeSlotCount > 0) f.inventory.add(100000 + f.inventory.freeSlotCount, 1)
            script.javaClass.getMethod("disassemble", Player::class.java, Int::class.javaPrimitiveType, List::class.java).invoke(script, f.player, Items.SLAYER_HELMET, parts)
            assertEquals(Items.SLAYER_HELMET, f.inventory[slot]?.id)
            parts.forEach { assertEquals(0, f.inventory.getItemCount(it)) }
        }
    }
}
