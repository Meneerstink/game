package gg.rsmod.plugins.content.areas.wilderness.npcs

/** N522 report section 9; compiled plugin, real cache definitions and actual Drop Viewer fractions. */
class WildernessElderChaosDruidTests : WildernessNpcContractTests(listOf(15102)) {
    @kotlin.test.Test fun `fleeing top damager is the pull candidate and attackers distant players and anchored players are excluded`() {
        val f = WildernessNpcTestSupport.Fixture()
        val n = f.npc(15102)
        fun player(x: Int, damage: Int, attacking: Boolean): gg.rsmod.game.model.entity.Player {
            val p = io.mockk.mockk<gg.rsmod.game.model.entity.Player>(relaxed = true)
            io.mockk.every { p.attr } returns gg.rsmod.game.model.attr.AttributeMap()
            io.mockk.every { p.isOnline } returns true
            io.mockk.every { p.isDead() } returns false
            io.mockk.every { p.tile } returns gg.rsmod.game.model.Tile(x, 3800)
            if (attacking) p.attr[gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR] = java.lang.ref.WeakReference(n)
            n.damageMap.add(p, damage)
            return p
        }
        val fleeing = player(3219, 100, false)
        val attacking = player(3201, 200, true)
        val outside = player(3221, 1000, false)
        val lower = player(3202, 50, false)
        kotlin.test.assertSame(fleeing, WildernessNpcMechanics.pullCandidate(n, listOf(lower, attacking, outside, fleeing)) { false })
        kotlin.test.assertSame(lower, WildernessNpcMechanics.pullCandidate(n, listOf(lower, attacking, outside, fleeing)) { it === fleeing })
        kotlin.test.assertFalse(f.player.timers.has(gg.rsmod.game.model.timer.TELEBLOCK_TIMER), "unknown NPC duration/frequency is never replaced with player TB defaults")
    }

    @kotlin.test.Test fun `herb amounts have the sourced 15 20 15 5 distribution rather than uniform quantities`() {
        val f = WildernessNpcTestSupport.Fixture()
        val view = f.view(15102)
        val guam = view.filter { it.item == gg.rsmod.plugins.api.cfg.Items.GRIMY_GUAM }.associate { it.quantity to it.normal }
        listOf(1 to 15, 2 to 20, 3 to 15, 4 to 5).forEach { (amount, weight) ->
            kotlin.test.assertEquals(weight / (129.0 * 4), guam.getValue(amount.toString()), 1e-12)
        }
    }

    /** N522/21: Kronos ElderChaosDruid.java Wind Wave + pull values. */
    @kotlin.test.Test fun `kronos wind wave and pull values`() {
        val m = WildernessNpcMechanics
        kotlin.test.assertEquals(1167, m.DRUID_CAST_SEQ)
        kotlin.test.assertEquals(17, m.DRUID_MAX_HIT)
        kotlin.test.assertEquals(8, m.DRUID_RANGE)
        kotlin.test.assertEquals(3117, m.DRUID_PROJ, "OSRS 159 as CombatSpell.WIND_WAVE")
        kotlin.test.assertEquals(3116, m.DRUID_CAST_GFX)
        kotlin.test.assertEquals(3118, m.DRUID_IMPACT_GFX)
        kotlin.test.assertEquals(222, m.DRUID_CAST_SOUND)
        kotlin.test.assertEquals(223, m.DRUID_IMPACT_SOUND)
        kotlin.test.assertEquals(56, m.druidProjectileDuration(1))
        kotlin.test.assertEquals(126, m.druidProjectileDuration(8))
        kotlin.test.assertEquals(1, m.druidHitDelay(1))
        kotlin.test.assertEquals(3, m.druidHitDelay(8))
        kotlin.test.assertEquals(409, m.DRUID_PULL_GFX)
        kotlin.test.assertEquals("You dare run from us!", m.DRUID_PULL_TEXT)
    }

    @kotlin.test.Test fun `druid pulls 80 percent within 6 tiles only when the player stopped attacking and not again for 15 ticks`() {
        val f = WildernessNpcTestSupport.Fixture()
        val n = f.npc(15102)
        val world = n.world
        val now = world.currentCycle
        var at = gg.rsmod.game.model.Tile(n.tile.x + 5, n.tile.z, n.tile.height)
        val p = io.mockk.mockk<gg.rsmod.game.model.entity.Player>(relaxed = true)
        val attr = gg.rsmod.game.model.attr.AttributeMap()
        io.mockk.every { p.attr } returns attr
        io.mockk.every { p.tile } answers { at }
        val m = WildernessNpcMechanics
        kotlin.test.assertTrue(m.druidMayPull(n, p, 79))
        kotlin.test.assertFalse(m.druidMayPull(n, p, 80), "the other 20%")
        at = gg.rsmod.game.model.Tile(n.tile.x + 7, n.tile.z, n.tile.height)
        kotlin.test.assertFalse(m.druidMayPull(n, p, 0), "beyond 6 tiles")
        at = gg.rsmod.game.model.Tile(n.tile.x + 5, n.tile.z, n.tile.height)
        attr[gg.rsmod.plugins.content.items.osrs.GraniteMaul.LAST_ATTACK_CYCLE] = now - 4
        kotlin.test.assertFalse(m.druidMayPull(n, p, 0), "attacked within 5 ticks")
        attr[gg.rsmod.plugins.content.items.osrs.GraniteMaul.LAST_ATTACK_CYCLE] = now - 5
        kotlin.test.assertTrue(m.druidMayPull(n, p, 0))
        attr[m.DRUID_PULL_READY] = now + m.DRUID_PULL_COOLDOWN
        kotlin.test.assertFalse(m.druidMayPull(n, p, 0), "15-tick pull cooldown")
        kotlin.test.assertEquals(15, m.DRUID_PULL_COOLDOWN)
    }
}
