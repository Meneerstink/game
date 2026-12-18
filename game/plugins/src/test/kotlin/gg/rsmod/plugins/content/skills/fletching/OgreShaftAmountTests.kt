package gg.rsmod.plugins.content.skills.fletching

import gg.rsmod.plugins.content.skills.fletching.whittling.WhittleItem
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * OGRE-SHAFT-AANTAL-1812: OSRS Wiki "Ogre arrow shaft" = 2-6 shafts per achey log; donor 2009scape
 * CraftItemWithLogScript.kt#L52 (OGRE_ARROW_SHAFT -> RandomFunction.random(2, 6)). Other whittle rows keep a fixed amount.
 */
class OgreShaftAmountTests {
    @Test
    fun `ogre arrow shafts give 2 to 6 per achey log`() {
        assertEquals(2..6, WhittleItem.OGRE_ARROW_SHAFT.amountRange)
        assertEquals(6.4, WhittleItem.OGRE_ARROW_SHAFT.experience)
    }

    @Test
    fun `other whittle rows keep their fixed amount`() {
        assertEquals(15..15, WhittleItem.ARROW_SHAFT_15.amountRange)
        assertEquals(1..1, WhittleItem.UNSTRUNG_COMP_BOW.amountRange)
        WhittleItem.values().filter { it != WhittleItem.OGRE_ARROW_SHAFT }.forEach {
            assertEquals(it.amount..it.amount, it.amountRange, it.name)
        }
    }
}
