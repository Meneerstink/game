package gg.rsmod.plugins.content

import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.Server
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.plugin.PluginRepository
import io.mockk.every
import io.mockk.mockk
import com.displee.cache.CacheLibrary
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.net.URLClassLoader
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * BOOTTEST-VOOR-LIVE-1812: the full suite was green (5263 tests) but the server did not start - two plugins bound Talk-to on
 * npc 3799 (PluginRepository 'Npc is already bound to a plugin: 3799'); no test loaded every plugin. This one constructs every
 * compiled *.plugin.kts against one real-cache World, the way the boot does (PluginRepository.scanPackageForPlugins), and fails
 * on every duplicate binding the boot would crash on.
 */
class PluginBootTests {
    @Test
    fun `every plugin script loads into one repository without a duplicate binding`() {
        val classes = File("scripts/build/classes/kotlin/main")
        if (!classes.isDirectory) fail("${classes.path} is missing: the scripts compile did not run first")
        val ctx = mockk<GameContext>(relaxed = true)
        every { ctx.playerLimit } returns 64
        every { ctx.skillCount } returns 25
        every { ctx.npcStatCount } returns Npc.Stats.DEFAULT_NPC_STAT_COUNT
        val world = World(ctx, mockk<DevContext>(relaxed = true))
        world.definitions.loadAll(CacheLibrary(System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "..", "data", "cache").toFile().toString()))
        val server = mockk<Server>(relaxed = true)
        val loader = URLClassLoader(arrayOf(classes.toURI().toURL()), PluginBootTests::class.java.classLoader)
        val scripts = classes.walkTopDown()
            .filter { it.isFile && it.name.endsWith("_plugin.class") && '$' !in it.name }
            .map { it.relativeTo(classes).path.removeSuffix(".class").replace(File.separatorChar, '.').replace('/', '.') }
            .sorted().toList()
        assertTrue(scripts.size > 1000, "only ${scripts.size} compiled plugin scripts found")
        val duplicates = mutableListOf<String>()
        var otherFailures = 0
        for (name in scripts) {
            try {
                loader.loadClass(name)
                    .getConstructor(PluginRepository::class.java, World::class.java, Server::class.java)
                    .newInstance(world.plugins, world, server)
            } catch (e: Throwable) {
                val cause = if (e is InvocationTargetException) e.targetException else e
                val chain = generateSequence(cause) { it.cause }.mapNotNull { it.message }.joinToString(" <- ")
                // A binding on an option the cache does not have stops the real boot too (KotlinPlugin.missingOption).
                if ("already bound" in chain || "not found for" in chain) {
                    duplicates += "$name: $chain"
                } else {
                    otherFailures++
                    println("PLUGINBOOT other failure (not a binding clash, test world only): $name: ${cause.javaClass.simpleName} ${cause.message?.take(160)}")
                }
            }
        }
        println("PLUGINBOOT ${scripts.size} scripts, ${duplicates.size} duplicate bindings, $otherFailures other failures")
        assertTrue(duplicates.isEmpty(), "the server boot would crash on:\n" + duplicates.joinToString("\n"))
        // SPELER-20270102-12: every item OSRS combines by hand also does something here (file: product, materials, item pairs).
        val missing = File("src/test/resources/osrs-item-combinations.tsv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.filter { line ->
            line.split('\t')[2].split(' ').none { pair -> pair.split(':').let { (a, b) -> world.plugins.hasItemOnItem(a.toInt(), b.toInt()) } }
        }
        println("COMBI ${missing.size} missing")
        missing.forEach { println("COMBI $it") }
        assertTrue(missing.isEmpty(), "${missing.size} OSRS item combinations do nothing:\n" + missing.joinToString("\n"))
    }
}
