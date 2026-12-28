package gg.rsmod.plugins.content.areas.wilderness.npcs

/** N522 report section 5; compiled plugin, real cache definitions and actual Drop Viewer fractions. */
class WildernessRogueTests : WildernessNpcContractTests(listOf(187, 15097)) {
    @kotlin.test.Test fun `high agility does not introduce the legacy lucky triple or quadruple into the OSRS Rogue`() {
        val f = WildernessNpcTestSupport.Fixture()
        io.mockk.every { f.player.skills.getCurrentLevel(any()) } returns 99
        io.mockk.every { f.world.random(7) } returns 1
        val logic = gg.rsmod.plugins.content.skills.thieving.pickpocketing.Pickpocketing
        val method = logic.javaClass.getDeclaredMethod("getMultiplier",gg.rsmod.game.model.entity.Player::class.java,
            gg.rsmod.plugins.content.skills.thieving.pickpocketing.PickpocketTarget::class.java).apply { isAccessible = true }
        kotlin.test.assertEquals(1,method.invoke(logic,f.player,gg.rsmod.plugins.content.skills.thieving.pickpocketing.PickpocketTarget.Rogue))
    }
    @kotlin.test.Test fun `only native level15 has the source correct pickpocket table and Rocky entitlement`() {
        val target = gg.rsmod.plugins.content.skills.thieving.pickpocketing.PickpocketTarget.Rogue
        kotlin.test.assertEquals(listOf(187),target.objectIds)
        kotlin.test.assertEquals(listOf(target), gg.rsmod.plugins.content.skills.thieving.pickpocketing.PickpocketTarget.values().filter { 187 in it.objectIds }, "one Pickpocket binding for native Rogue")
        kotlin.test.assertTrue(gg.rsmod.plugins.content.skills.thieving.pickpocketing.PickpocketTarget.values().none { 15096 in it.objectIds || 15097 in it.objectIds })
        kotlin.test.assertEquals(32,target.level)
        kotlin.test.assertEquals(36.5,target.xp)
        kotlin.test.assertEquals(2..2,target.damage) // OSRS stun damage 2: a hit counts whole hitpoints (99)
        kotlin.test.assertTrue(gg.rsmod.plugins.content.skills.thieving.pickpocketing.PickpocketTarget.values().all { it.damage.last <= 5 }, "OSRS Wiki: no pickpocket stun does more than 5")
        kotlin.test.assertEquals(8,target.stunnedTicks)
        kotlin.test.assertEquals(257211,gg.rsmod.plugins.content.skills.summoning.SkillingPets.PICKPOCKET[target])
        val f = WildernessNpcTestSupport.Fixture()
        val b = gg.rsmod.plugins.content.drops.DropTableBuilder(f.player,java.security.SecureRandom()).apply(target.drops)
        val t = b.tables.getValue("main")
        kotlin.test.assertEquals(144,t.totalSlots)
        kotlin.test.assertEquals(144,t.entries.last().index)
        val coins = t.entries.first().drop as gg.rsmod.plugins.content.drops.DropEntry.ItemRangeDrop
        kotlin.test.assertEquals(123,t.entries.first().index)
        kotlin.test.assertEquals(25..40,coins.quantityRange)
    }
}
