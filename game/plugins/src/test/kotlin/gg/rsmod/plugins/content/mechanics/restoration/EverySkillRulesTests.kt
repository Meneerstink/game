package gg.rsmod.plugins.content.mechanics.restoration

import com.displee.cache.CacheLibrary
import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.Server
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.skill.ExperienceLocks
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.timer.STAT_RESTORE
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.game.service.GameService
import gg.rsmod.game.service.Service
import gg.rsmod.game.service.xtea.XteaKeyService
import gg.rsmod.game.system.GameSystem
import gg.rsmod.game.task.QueueHandlerTask
import gg.rsmod.game.task.WorldRemoveTask
import gg.rsmod.game.task.sequential.SequentialNpcCycleTask
import gg.rsmod.game.task.sequential.SequentialPlayerCycleTask
import gg.rsmod.game.task.sequential.SequentialPlayerPostCycleTask
import gg.rsmod.game.task.sequential.SequentialSynchronizationTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.util.ServerProperties
import io.mockk.every
import io.mockk.mockk
import io.netty.channel.embedded.EmbeddedChannel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.net.URLClassLoader
import java.nio.file.Paths

/**
 * TESTPLAN-3012 parts 135-156: the rules every skill shares, asked of all 24 skills with the real player, the real restore timer and
 * the real game cycle. OSRS Wiki "Skills", "Temporary skill boost" and "Experience": a boosted or lowered level moves one level per
 * minute (100 ticks) back to the real one, Prayer (and Summoning points) never by themselves, xp stops at 200,000,000.
 */
class EverySkillRulesTests {
    private val players = mutableListOf<Client>()

    @After
    fun cleanUp() {
        players.forEach { world.unregister(it) }
        players.clear()
    }

    @Test
    fun `a boosted level drops one level per minute in every skill and stops at the real level`() {
        val p = player("every1")
        TESTED.forEach { p.skills.setCurrentLevel(it, 52) }
        tick(5) // read 5 ticks after every whole minute
        for (minute in 1..4) {
            tick(100)
            val want = maxOf(50, 52 - minute)
            TESTED.forEach { assertEquals("skill $it after $minute minutes", want, p.skills.getCurrentLevel(it)) }
        }
    }

    @Test
    fun `a lowered level comes back one level per minute in every skill and stops at the real level`() {
        val p = player("every2")
        TESTED.forEach { p.skills.setCurrentLevel(it, 48) }
        tick(5) // read 5 ticks after every whole minute
        for (minute in 1..4) {
            tick(100)
            val want = minOf(50, 48 + minute)
            TESTED.forEach { assertEquals("skill $it after $minute minutes", want, p.skills.getCurrentLevel(it)) }
        }
    }

    @Test
    fun `Prayer and Summoning points never come back by themselves`() {
        val p = player("every3")
        listOf(Skills.PRAYER, Skills.SUMMONING).forEach { p.skills.setCurrentLevel(it, 20) }
        tick(300)
        listOf(Skills.PRAYER, Skills.SUMMONING).forEach { assertEquals("skill $it", 20, p.skills.getCurrentLevel(it)) }
    }

    @Test
    fun `every skill stops at 200 million xp and stays level 99`() {
        val p = player("every4")
        for (skill in SkillSet.activeSkills()) {
            p.skills.setBaseXp(skill, SkillSet.MAX_XP - 5.0)
            p.addXp(skill, 1000.0)
            assertEquals("skill $skill", 200_000_000.0, p.skills.getCurrentXp(skill), 0.0)
            assertEquals("skill $skill", 99, p.skills.getMaxLevel(skill))
            p.addXp(skill, 1000.0)
            assertEquals("skill $skill, one more time", 200_000_000.0, p.skills.getCurrentXp(skill), 0.0)
        }
    }

    @Test
    fun `xp switched off gives nothing in the seven combat skills and leaves the other skills alone`() {
        val p = player("every5")
        val before = SkillSet.activeSkills().associateWith { p.skills.getCurrentXp(it) }
        ExperienceLocks.setCombatDisabled(p, true)
        SkillSet.activeSkills().forEach { p.addXp(it, 100.0) }
        for (skill in SkillSet.activeSkills()) {
            val gained = p.skills.getCurrentXp(skill) - before.getValue(skill)
            if (skill in 0..6) assertEquals("skill $skill", 0.0, gained, 0.0) else assertTrue("skill $skill gained $gained", gained > 0.0)
        }
    }

    private fun player(name: String): Client {
        val client = Client(EmbeddedChannel(), world)
        client.loginUsername = name
        client.username = name
        client.tile = Tile(3158, 3497)
        SkillSet.activeSkills().forEach { client.skills.setBaseLevel(it, 50) }
        client.setCurrentLifepoints(50)
        client.gameSystem = mockk<GameSystem>(relaxed = true)
        assertTrue("registered $name", world.register(client))
        world.plugins.executeLogin(client) // starts the timer of the boosted combat stats
        client.timers[STAT_RESTORE] = RestorationRates.STEP // runetek5.plugin.kts starts it at login
        players += client
        return client
    }

    private fun tick(n: Int) {
        repeat(n) {
            tasks.forEach { it.execute(world, service) }
            worldCycle.invoke(world)
        }
    }

    companion object {
        /** Everything but Constitution (life points have their own clock), Prayer and Summoning (points). */
        val TESTED = SkillSet.activeSkills() - setOf(Skills.CONSTITUTION, Skills.PRAYER, Skills.SUMMONING)

        private val SCRIPTS =
            listOf(
                "gg.rsmod.plugins.content.mechanics.restoration.Stat_restoration_plugin" to
                    "src/main/kotlin/gg/rsmod/plugins/content/mechanics/restoration/stat_restoration.plugin.kts",
            )

        private val service = mockk<GameService>(relaxed = true)

        private val tasks =
            listOf(
                QueueHandlerTask(),
                SequentialPlayerCycleTask(),
                WorldRemoveTask(),
                SequentialNpcCycleTask(),
                SequentialSynchronizationTask(),
                SequentialPlayerPostCycleTask(),
            )

        val world: World by lazy {
            val ctx = mockk<GameContext>(relaxed = true)
            every { ctx.playerLimit } returns 64
            every { ctx.skillCount } returns 25
            every { ctx.npcStatCount } returns Npc.Stats.DEFAULT_NPC_STAT_COUNT
            every { ctx.home } returns Tile(3222, 3218)
            every { ctx.cycleTime } returns 600
            val world = World(ctx, mockk<DevContext>(relaxed = true))
            world.privileges.load(
                ServerProperties().loadMap(
                    mapOf("privileges" to arrayListOf(linkedMapOf("id" to 0, "name" to "player", "powers" to listOf<String>()))),
                ),
            )
            world.coroutineDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
            world.filestore = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            world.definitions.loadAll(world.filestore)
            val xteas = XteaKeyService()
            xteas.init(mockk(relaxed = true), world, ServerProperties().loadMap(mapOf("path" to Paths.get("..", "..", "data", "xteas").toString())))
            @Suppress("UNCHECKED_CAST")
            val services = World::class.java.getDeclaredField("services").apply { isAccessible = true }.get(world) as MutableList<Service>
            services += xteas
            World::class.java.declaredMethods.first { it.name.startsWith("loadUpdateBlocks") }.apply { isAccessible = true }
                .invoke(world, Paths.get("..", "..", "data", "blocks.yml").toFile())
            bindScripts(world)
            world
        }

        private val worldCycle: java.lang.reflect.Method by lazy {
            World::class.java.declaredMethods.first { it.name.startsWith("cycle") && it.parameterCount == 0 }.apply { isAccessible = true }
        }

        private fun bindScripts(world: World) {
            val classes = File("scripts/build/classes/kotlin/main")
            val loader = URLClassLoader(arrayOf(classes.toURI().toURL()), EverySkillRulesTests::class.java.classLoader)
            SCRIPTS.forEach { (script, source) ->
                val compiled = File(classes, script.replace('.', '/') + ".class")
                if (!compiled.exists()) { // 09-12: no mtime check - Gradle keeps these classes current by content (test dependsOn scripts:compileKotlin); a fresh source copy (rgradle, nightly) made every class look older
                    fail("${compiled.path} is missing for $source: the scripts compile did not run first")
                }
                loader.loadClass(script)
                    .getConstructor(PluginRepository::class.java, World::class.java, Server::class.java)
                    .newInstance(world.plugins, world, mockk<Server>(relaxed = true))
            }
        }
    }
}
