package gg.rsmod.plugins.content

import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.Server
import gg.rsmod.game.model.World
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.shop.Shop
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.plugins.content.drops.DropEntry
import gg.rsmod.plugins.content.drops.DropTable
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType
import gg.rsmod.plugins.content.mechanics.removed.RemovedItems
import io.mockk.every
import io.mockk.mockk
import com.displee.cache.CacheLibrary
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.net.URLClassLoader
import java.nio.file.Paths
import kotlin.system.exitProcess
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * BOOTTEST-VOOR-LIVE-1812: the full suite was green (5263 tests) but the server did not start - two plugins bound Talk-to on
 * npc 3799 (PluginRepository 'Npc is already bound to a plugin: 3799'); no test loaded every plugin. This one constructs every
 * compiled *.plugin.kts against one real-cache World, the way the boot does (PluginRepository.scanPackageForPlugins), and fails
 * on every duplicate binding the boot would crash on.
 *
 * SPELER-20270102-12: [PluginBootProbe] does it in a JVM of its own that starts in the root of the game, like the server. In the folder of
 * the tests `./data/cfg` does not exist, so the tables of the pets were empty here and a second binding on a pet only showed up in the real boot.
 */
class PluginBootTests {
    @Test
    fun `every plugin script loads into one repository without a duplicate binding`() {
        val process =
            ProcessBuilder(
                File(System.getProperty("java.home"), "bin/java").path, "-Xmx3g", "-cp", absolute(System.getProperty("java.class.path")),
                PluginBootProbe::class.java.name, File(".").canonicalPath,
            ).directory(File("../..").canonicalFile).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readLines()
        process.waitFor()
        println(output.joinToString("\n"))
        val scripts = output.firstOrNull { it.startsWith("PLUGINBOOT ") }?.substringAfter(' ')?.substringBefore(' ')?.toIntOrNull() ?: 0
        assertTrue(scripts > 1000, "only $scripts compiled plugin scripts found (exit ${process.exitValue()}):\n" + output.takeLast(20).joinToString("\n"))
        val problems = output.filter { it.startsWith("PROBLEM ") }
        assertTrue(problems.isEmpty(), "the server boot would crash, or an OSRS item combination does nothing:\n" + problems.joinToString("\n"))
    }

    private fun absolute(path: String) = path.split(File.pathSeparatorChar).joinToString(File.pathSeparator) { File(it).absolutePath }
}

object PluginBootProbe {
    private fun dropIds(table: DropTable): List<Int> =
        table.entries.flatMap { entry ->
            when (val drop = entry.drop) {
                is DropEntry.ItemDrop -> listOf(drop.item.id)
                is DropEntry.ItemRangeDrop -> listOf(drop.item.id)
                is DropEntry.MultiDrop -> drop.items.map { it.id }
                is DropEntry.TableDrop -> dropIds(drop.table)
                else -> emptyList()
            }
        }

    /** [args]: the folder of the plugins module; the working directory is the root of the game. */
    @JvmStatic
    fun main(args: Array<String>) {
        val module = File(args[0])
        val classes = File(module, "scripts/build/classes/kotlin/main")
        if (!classes.isDirectory) fail("${classes.path} is missing: the scripts compile did not run first")
        val ctx = mockk<GameContext>(relaxed = true)
        every { ctx.playerLimit } returns 64
        every { ctx.skillCount } returns 25
        every { ctx.npcStatCount } returns Npc.Stats.DEFAULT_NPC_STAT_COUNT
        val world = World(ctx, mockk<DevContext>(relaxed = true))
        world.definitions.loadAll(CacheLibrary(System.getenv("RSPS_TEST_CACHE") ?: Paths.get("data", "cache").toFile().toString()))
        val server = mockk<Server>(relaxed = true)
        val loader = URLClassLoader(arrayOf(classes.toURI().toURL()), PluginBootTests::class.java.classLoader)
        val scripts = classes.walkTopDown()
            .filter { it.isFile && it.name.endsWith("_plugin.class") && '$' !in it.name }
            .map { it.relativeTo(classes).path.removeSuffix(".class").replace(File.separatorChar, '.').replace('/', '.') }
            .sorted().toList()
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
                    println("OTHER failure (not a binding clash, test world only): $name: ${cause.javaClass.simpleName} ${cause.message?.take(160)}")
                }
            }
        }
        println("PLUGINBOOT ${scripts.size} scripts, ${duplicates.size} duplicate bindings, $otherFailures other failures")
        duplicates.forEach { println("PROBLEM binding $it") }
        // SPELER-20270102-12: every item OSRS combines by hand also does something here (file: product, materials, item pairs).
        val missing = File(module, "src/test/resources/osrs-item-combinations.tsv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.filter { line ->
            line.split('\t')[2].split(' ').none { pair -> pair.split(':').let { (a, b) -> world.plugins.hasItemOnItem(a.toInt(), b.toInt()) } }
        }
        println("COMBI ${missing.size} missing")
        missing.forEach { println("PROBLEM combination $it") }
        // 2-1-2027: nothing may drop or sell an item the game removed (the login purge takes it away again).
        fun gone(id: Int) = world.definitions.getNullable(ItemDef::class.java, id)?.let(RemovedItems::isUnobtainable) == true
        val player = mockk<Player>(relaxed = true).also { every { it.world } returns world }
        var read = 0
        for (type in DropTableType.values()) for (id in DropTableFactory.tableIds(type)) {
            val tables = runCatching { DropTableFactory.tables(player, id, type) }.getOrNull() ?: continue
            read++
            tables.flatMap(::dropIds).filter(::gone).distinct().forEach { println("PROBLEM removed item $it in drop table $type $id") }
        }
        val shops = PluginRepository::class.java.getDeclaredField("shops").also { it.isAccessible = true }.get(world.plugins) as Map<*, *>
        shops.values.filterIsInstance<Shop>().forEach { shop ->
            shop.items.filterNotNull().filter { gone(it.item) }.forEach { println("PROBLEM removed item ${it.item} in shop ${shop.name}") }
        }
        println("REMOVED checked $read drop tables and ${shops.size} shops")
        if (read < 1000 || shops.size < 100) println("PROBLEM only $read drop tables and ${shops.size} shops could be read")
        exitProcess(0)
    }
}
