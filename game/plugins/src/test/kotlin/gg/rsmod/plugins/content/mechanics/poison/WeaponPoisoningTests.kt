package gg.rsmod.plugins.content.mechanics.poison

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.quests.foundation.extra.ScorpionCatcher
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AUDIT-2612: weapon poison on weapons and ammunition, the cleaning cloth, and Thormac's combination staves. */
class WeaponPoisoningTests {
    private val definitions = SummoningTestCache.definitions
    private val pairs by lazy {
        WeaponPoisoning.pairs(
            (0 until definitions.getCount(ItemDef::class.java)).mapNotNull { definitions.getNullable(ItemDef::class.java, it) }
                .filterNot { it.noted || it.isPlaceholder || it.lendTemplateId > 0 || it.recolourTemplateId > 0 }.associate { it.id to it.name },
        )
    }

    private fun bag(vararg items: Pair<Int, Int>) = ItemContainer(definitions, 28, ContainerStackType.NORMAL).also { bag -> items.forEach { bag.add(it.first, it.second) } }
    private fun poisoned(clean: Int, mark: String) = pairs.single { it.clean == clean && it.mark == mark }.poisoned

    @Test fun `the cache names pair every clean weapon with its poisoned form`() {
        assertEquals(1231, poisoned(Items.DRAGON_DAGGER, "p"))
        assertEquals(5698, poisoned(Items.DRAGON_DAGGER, "p++"))
        assertEquals(5621, poisoned(Items.RUNE_ARROW, "p+"))
        assertEquals(889, poisoned(Items.MITHRIL_ARROW, "p"))
        assertEquals(836, poisoned(Items.RUNE_JAVELIN, "p"))
        assertEquals(Items.OSRS_AMETHYST_JAVELIN_P, poisoned(Items.OSRS_AMETHYST_JAVELIN, "p"))
        assertEquals(Items.AMETHYST_ARROW_P_PLUS_PLUS, poisoned(Items.AMETHYST_ARROW, "p++"))
        assertTrue(pairs.size > 200, "only ${pairs.size}")
        assertTrue(pairs.none { it.clean in 15750..19999 })
    }

    @Test fun `one vial poisons one dagger or five arrows and leaves the vial`() {
        val dagger = bag(Items.WEAPON_POISON_5940 to 1, Items.DRAGON_DAGGER to 2)
        assertEquals(1, WeaponPoisoning.coat(dagger, Items.WEAPON_POISON_5940, Items.DRAGON_DAGGER, 5698))
        assertEquals(listOf(1, 1, 1, 0), listOf(5698, Items.DRAGON_DAGGER, Items.VIAL, Items.WEAPON_POISON_5940).map(dagger::getItemCount))
        val arrows = bag(Items.WEAPON_POISON to 1, Items.RUNE_ARROW to 12)
        assertEquals(5, WeaponPoisoning.coat(arrows, Items.WEAPON_POISON, Items.RUNE_ARROW, 893))
        assertEquals(listOf(5, 7, 1), listOf(893, Items.RUNE_ARROW, Items.VIAL).map(arrows::getItemCount))
    }

    @Test fun `a full bag loses nothing`() {
        val full = bag(Items.WEAPON_POISON to 1, Items.RUNE_ARROW to 12, Items.SHARK to 26)
        assertEquals(0, WeaponPoisoning.coat(full, Items.WEAPON_POISON, Items.RUNE_ARROW, 893))
        assertEquals(listOf(12, 1, 0), listOf(Items.RUNE_ARROW, Items.WEAPON_POISON, 893).map(full::getItemCount))
    }

    @Test fun `the cloth wipes the whole stack`() {
        val bag = bag(Items.CLEANING_CLOTH to 1, 893 to 40)
        assertEquals(40, WeaponPoisoning.clean(bag, 893, Items.RUNE_ARROW))
        assertEquals(listOf(40, 0, 1), listOf(Items.RUNE_ARROW, 893, Items.CLEANING_CLOTH).map(bag::getItemCount))
    }

    @Test fun `Thormac enchants every battlestaff and the Kandarin Diary makes it cheaper`() {
        ScorpionCatcher.STAVES.forEach { (plain, mystic) ->
            val name = definitions.get(ItemDef::class.java, plain).name.lowercase()
            assertEquals("mystic " + name.replace("battlestaff", "staff"), definitions.get(ItemDef::class.java, mystic).name.lowercase())
        }
        assertEquals(10, ScorpionCatcher.STAVES.size)
        assertEquals(listOf(40_000, 30_000, 20_000), listOf(false to false, true to false, true to true).map { ScorpionCatcher.enchantCost(it.first, it.second) })
    }
}
