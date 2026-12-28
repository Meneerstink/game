package gg.rsmod.plugins.content.combat

import com.displee.cache.CacheLibrary
import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.Server
import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.message.Message
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.LAST_KNOWN_WEAPON_TYPE
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.game.service.game.ItemMetadataService
import gg.rsmod.plugins.api.WeaponType
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.CombatStyle
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.combat.strategy.MeleeCombatStrategy
import gg.rsmod.plugins.content.mechanics.removed.RemovedItems
import gg.rsmod.util.ServerProperties
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.net.URLClassLoader
import java.nio.file.Paths
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * WAPENS-667-VANAF-50-2812 (owner 28-12: "elke 667 wapen controleren en in orde maken, alleen wapens van minimaal level 50, elke wapen alle kleuren"):
 * every weapon with a wield level of 50 or more is wielded by a real [Player] and swung in each of its styles with the combat code itself.
 * The whole table is written to build/weapon-audit.tsv.
 */
class WeaponAuditTests {
    data class Swing(val anim: Int, val sound: Int?, val frameSound: Boolean, val exists: Boolean, val combatClass: String, val style: String, val block: Int)

    data class Weapon(val def: ItemDef, val level: Int, val removed: Boolean, val special: Boolean, val speed: Int, val range: Int, val swings: List<Swing>)

    companion object {
        private val world: World by lazy {
            val ctx = mockk<GameContext>(relaxed = true)
            every { ctx.playerLimit } returns 64
            every { ctx.skillCount } returns 25
            every { ctx.npcStatCount } returns Npc.Stats.DEFAULT_NPC_STAT_COUNT
            val world = World(ctx, mockk<DevContext>(relaxed = true))
            world.definitions.loadAll(CacheLibrary(System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "..", "data", "cache").toFile().toString()))
            ItemMetadataService().init(mockk(relaxed = true), world, ServerProperties().loadMap(mapOf("path" to Paths.get("..", "..", "data", "cfg", "items.yml").toString())))
            val classes = File("scripts/build/classes/kotlin/main")
            val loader = URLClassLoader(arrayOf(classes.toURI().toURL()), WeaponAuditTests::class.java.classLoader)
            classes.walkTopDown().filter { it.isFile && it.name.endsWith("_plugin.class") && '$' !in it.name }
                .map { it.relativeTo(classes).path.removeSuffix(".class").replace(File.separatorChar, '.').replace('/', '.') }
                .filter { ".combat." in it || ".items." in it || ".deadman." in it || ".weapons." in it }
                .sorted().forEach {
                    runCatching {
                        loader.loadClass(it).getConstructor(PluginRepository::class.java, World::class.java, Server::class.java)
                            .newInstance(world.plugins, world, mockk<Server>(relaxed = true))
                    }
                }
            world
        }

        private val player: Player by lazy {
            object : Player(world) {
                override fun handleMessages() = Unit

                override fun write(vararg messages: Message) = Unit

                override fun write(vararg messages: Any) = Unit

                override fun channelFlush() = Unit

                override fun channelClose() = Unit
            }
        }

        fun def(id: Int): ItemDef = world.definitions.get(ItemDef::class.java, id)

        fun weapon(id: Int): Weapon {
            val def = def(id)
            player.equipment[3] = Item(id)
            player.attr[LAST_KNOWN_WEAPON_TYPE] = max(0, def.weaponType)
            val type = WeaponType.values().find { it.id == max(0, def.weaponType) }
            val swings =
                (0..3).filter { type != null && WeaponCombatData.getAttackStyleType(type, CombatStyle.values().first { s -> s.id == it }) != null }.map { style ->
                    player.setVarp(Varps.ATTACK_STYLE, style)
                    val anim = CombatConfigs.getAttackAnimation(player)
                    val animDef = if (anim >= 0) world.definitions.getNullable(AnimDef::class.java, anim) else null
                    val combatClass = runCatching { CombatConfigs.getCombatClass(player).name }.getOrDefault("?")
                    Swing(
                        anim, MeleeCombatStrategy.attackSound(player, anim), animDef?.hasFrameSounds == true, animDef != null, combatClass,
                        runCatching { CombatConfigs.getCombatStyle(player).name }.getOrDefault("?"), CombatConfigs.getBlockAnimation(player),
                    )
                }
            player.setVarp(Varps.ATTACK_STYLE, 0)
            return Weapon(
                def, def.skillReqs?.let { m -> m.byte2ByteEntrySet().filter { it.byteKey.toInt() in COMBAT }.maxOfOrNull { it.byteValue.toInt() } } ?: 0,
                RemovedItems.isRemoved(def), SpecialAttacks.hasSpecialAttack(id), runCatching { CombatConfigs.getAttackDelay(player) }.getOrDefault(-1),
                runCatching { CombatConfigs.getCombatStrategy(player).getAttackRange(player) }.getOrDefault(-1), swings,
            )
        }

        private val COMBAT = setOf(0, 2, 4, 6)

        /** Every weapon of the game, whatever its level (28-12: the bug classes of the week, looked for on every item). */
        val all: List<Weapon> by lazy {
            (0 until world.definitions.getCount(ItemDef::class.java)).map { def(it) }
                .filter { d -> d.equipSlot == 3 && !d.noted && d.inventoryMenu.any { it == "Wield" || it == "Wear" || it == "Equip" } }
                .map { weapon(it.id) }
        }

        val weapons: List<Weapon> by lazy { all.filter { it.level >= 50 } }
    }

    @Test
    fun `write the table`() {
        val out = File("build/weapon-audit.tsv")
        out.parentFile.mkdirs()
        out.printWriter().use { w ->
            w.println("id\tname\tlevel\tremoved\tspecial\ttype\tclienttype\tspeed\trange\tequipType\tattackAudio\tbonuses\tstand\tswings")
            all.forEach {
                w.println(
                    listOf(
                        it.def.id, it.def.name, it.level, it.removed, it.special, it.def.weaponType, it.def.params[686] ?: "-", it.speed, it.range, it.def.equipType,
                        it.def.attackAudio, it.def.bonuses.joinToString(","), it.def.params[644] ?: "-",
                        it.swings.joinToString(" ") { s -> "${s.anim}/${s.sound ?: "-"}/${if (s.frameSound) "f" else "-"}${if (s.exists) "" else "!"}/${s.combatClass}/${s.style}/${s.block}" },
                    ).joinToString("\t"),
                )
            }
        }
        assertTrue(weapons.size > 300, "${weapons.size}")
    }

    @Test
    fun `no weapon of level 50 or more hits with a fist or a foot`() {
        val bare = weapons.filter { w -> w.swings.isEmpty() || w.swings.any { it.anim == 422 || it.anim == 423 || it.anim < 0 || !it.exists } }
        assertEquals(emptyList(), bare.map { "${it.def.id} ${it.def.name} type ${it.def.weaponType}: ${it.swings.map { s -> s.anim }}" })
    }

    /** RuneLite Weapon Animation Replacer (OSRS) and the 667 donor Darkan data/items/config.json, per style box. */
    @Test
    fun `weapons with their own swing use it`() {
        val expected =
            mapOf(
                4718 to listOf(2067, 2067, 2066, 2067), 4889 to listOf(2067, 2067, 2066, 2067), 4726 to listOf(2080, 2081, 2082, 2080),
                4734 to listOf(2075, 2075, 2075), 4747 to listOf(2068, 2068, 2068), 4710 to listOf(2078, 2078, 2078), 4153 to listOf(15805, 15805, 15805),
                6528 to listOf(13691, 13691, 13691), 6522 to listOf(2614, 2614, 2614), 1215 to listOf(376, 376, 377, 376),
                11716 to listOf(12006, 12005, 12009, 12006), 11730 to listOf(7041, 7041, 7048, 7049), 20671 to listOf(13049, 13049, 13048, 13049),
                1377 to listOf(395, 395, 401, 395), 1249 to listOf(428, 440, 429, 428), 21364 to listOf(3236, 3236, 3236), 21365 to listOf(3128, 3128, 3128),
                15502 to listOf(15072, 15071, 414), 22207 to listOf(15072, 15071, 414), 4159 to listOf(428, 440, 429, 428),
            )
        assertEquals(expected, expected.mapValues { (id, _) -> weapon(id).swings.map { it.anim } })
        // The own swing of one weapon is not the swing of its whole type: rune battleaxe and dragon 2h sword.
        assertEquals(listOf(395, 395, 401, 395), weapon(1373).swings.map { it.anim })
        assertTrue(weapon(7158).swings.none { it.anim in 7041..7049 })
        for (id in listOf(4755, 4985)) assertEquals(setOf(2062), weapon(id).swings.map { it.anim }.toSet())
        assertEquals(setOf(5865), weapon(10887).swings.map { it.anim }.toSet())
        for (id in listOf(21364, 21365, 21581)) assertEquals(setOf("RANGED"), weapon(id).swings.map { it.combatClass }.toSet())
    }
}
