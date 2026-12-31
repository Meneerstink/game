package gg.rsmod.plugins.content.mechanics.pvp

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Source contracts for every route changed by the Deadman abuse audit. Runtime timing remains an owner LIVE test. */
class DeadmanRouteGateTests {
    private val content = File("src/main/kotlin/gg/rsmod/plugins/content")

    @Test
    fun `transport and portal routes use the shared seven second action`() {
        val ship = read("areas/ardougne/captain_barnaby_ship.plugin.kts")
        assertTrue(ship.contains("SevenSecondAction.Kind.TRANSPORT"))

        val poh = read("areas/poh/player_house.plugin.kts")
        assertTrue(poh.contains("SevenSecondAction.Kind.PORTAL"))

        listOf(
            "mechanics/travel/gnome_glider.plugin.kts",
            "mechanics/travel/magic_carpet.plugin.kts",
            "mechanics/travel/jatizso_neitiznot_boat.plugin.kts",
            "mechanics/travel/rellekka_boat.plugin.kts",
            "mechanics/canoes/canoes_interfaces.plugin.kts",
            "areas/portsarim/charter.plugin.kts",
            "areas/lumbridge/fremennik_shipmaster.plugin.kts",
            // N49 / N50: the Shilo cart and the Waterbirth boat keep the gate after their trip became a WEAK task.
            "areas/karamja/travel_cart.plugin.kts",
            "mechanics/travel/waterbirth_boat.plugin.kts",
            // Night run 31-12: these left at once - the canoe to Ghorrock, the paid Swamp boaty and every boat of the object-teleport table.
            "areas/ghorrock/ghorrock.plugin.kts",
            "objs/small_objects_3112.plugin.kts",
            "mechanics/objteleports/ObjectTeleports.kt",
        ).forEach { route -> assertTrue(read(route).contains("DeadmanTimerGate.requestRoute"), route) }
    }

    @Test
    fun `magical portal census uses the normal teleport gate`() {
        assertTrue(read("areas/barbarianvillage/stronghold_of_security.plugin.kts").contains("canTeleport"))
        assertTrue(read("areas/yanille/magic_guild.plugin.kts").contains("canTeleport"))
        assertTrue(read("areas/entrana/entrana.plugin.kts").contains("canTeleport(TeleportType.FAIRY)"))
        assertTrue(read("areas/zanaris/zanaris.plugin.kts").contains("canTeleport(TeleportType.FAIRY)"))
        assertTrue(read("areas/lumbridge/lostcity_shed.plugin.kts").contains("canTeleport(TeleportType.FAIRY)"))
        // The house fairy ring opens the world dial since 2026-10-02 (FairyRings.Source.HOUSE), gated like every ring.
        val rings = read("mechanics/travel/FairyRings.kt")
        assertTrue(rings.contains("HOUSE(TeleportType.FAIRY)") && rings.contains("player.canTeleport(source.teleport)"))
        assertTrue(read("objs/levers/levers.plugin.kts").contains("canTeleport(TeleportType.LEVER)"))
        assertTrue(read("areas/wilderness/wilderness_obelisk.plugin.kts").contains("canTeleport(TeleportType.WILDERNESS_OBELISK)"))
        assertTrue(read("areas/barbarianvillage/stronghold_of_security.plugin.kts").contains("canTeleport(TeleportType.SKULL_SCEPTRE)"))
        assertTrue(read("items/teleport_items.plugin.kts").contains("canTeleport(TeleportType.GRAND_SEED_POD)"))
        val summoning = read("skills/summoning/SummoningSpecialMoves.kt")
        assertTrue(summoning.contains("CALL_TO_ARMS_SCROLL"))
        assertTrue(summoning.contains("canTeleport(TeleportType.SCROLL)"))
        // N30: spirit trees are teleports (OSRS Deadman Mode, Darkan SpiritTree.java:79-81 sendTeleportSpell): every entry
        // (world trees, POH tree 8355, trinket of fairies) ends in SpiritTrees.select -> canTeleport, never the always-7-s
        // transport route. Behaviour: HomeTeleportDeadmanGateTests (same answer as every teleport spell in every state).
        val trees = read("mechanics/travel/SpiritTrees.kt")
        assertTrue(trees.contains("player.canTeleport(type)") && !trees.contains("requestRoute"), "SpiritTrees.select uses the teleport gate")
        listOf("mechanics/travel/spirit_tree.plugin.kts", "mechanics/travel/trinket_of_fairies.plugin.kts", "areas/poh/poh_furniture.plugin.kts")
            .forEach { assertTrue(read(it).contains("SpiritTrees.") && !read(it).contains("Kind.TRANSPORT) { SpiritTrees"), it) }
        // N90/N91: home teleport (all three books) has no 2011 refusal of its own in front of the shared gate.
        val home = read("magic/teleports/home_teleport_spells.plugin.kts")
        assertTrue(home.contains("player.canTeleport(TeleportType.MODERN)"), "home teleport uses the teleport gate")
        listOf("hasMoveDestination()", "isAttacking()", "ACTIVE_COMBAT_TIMER")
            .forEach { assertTrue(!home.contains(it), "home_teleport_spells.plugin.kts must not refuse on $it") }
    }

    @Test
    fun `spellbook switching and logout clear pending route callbacks`() {
        assertTrue(read("magic/Spellbooks.kt").contains("SevenSecondAction.cancel(player"))
        val lifecycle = read("mechanics/pvp/seven_second_action.plugin.kts")
        assertTrue(lifecycle.contains("on_logout"))
        assertTrue(lifecycle.contains("on_player_pre_death"))
    }

    @Test
    fun `disconnect persistence and deliberate-action cancellation live at shared boundaries`() {
        val player = File("../src/main/kotlin/gg/rsmod/game/model/entity/Player.kt").readText()
        assertTrue(player.contains("timers.has(DEADMAN_LOGOUT_TIMER)"))
        assertTrue(player.contains("timers[DEADMAN_LOGOUT_TIMER] = 12"))

        val combat = read("combat/Combat.kt")
        // Audit X-10: the victim is held after any attack (bosses included); only the attacker's own hold still skips bosses.
        assertTrue(combat.contains("(target as? Player)?.let { holdLogout(it) }"))
        assertTrue(combat.contains("!BossNpcs.isBoss(target)"))
        assertTrue(combat.contains("DEADMAN_LOGOUT_TIMER"))

        val gameSystem = File("../src/main/kotlin/gg/rsmod/game/system/GameSystem.kt").readText()
        assertTrue(gameSystem.contains("PLAYER_ACTION_INTERRUPT_ATTR"))
        assertTrue(gameSystem.contains("interrupt()"))
    }

    @Test
    fun `an ordinary npc fight protects the player in single combat as in OSRS`() {
        // Audit C-10: the Deadman npc-boxing exception is removed; the normal single-combat rule applies.
        val combat = read("combat/combat.plugin.kts")
        assertTrue(!combat.contains("boxedByOrdinaryNpc"))
        assertTrue(!combat.contains("npc.resetInteractions()"))
        assertTrue(combat.contains("Someone is already fighting this player."))
    }

    @Test
    fun `freeze pursuit contracts cover route lock immunity and seed displacement`() {
        val pawn = File("../src/main/kotlin/gg/rsmod/game/model/entity/Pawn.kt").readText()
        val objectPath = File("../src/main/kotlin/gg/rsmod/game/action/ObjectPathAction.kt").readText()
        assertTrue(pawn.contains("timers.has(FROZEN_TIMER)"))
        assertTrue(objectPath.contains("player.timers.has(FROZEN_TIMER)"))

        val seeds = read("items/flower_seeds.plugin.kts")
        assertTrue(seeds.contains("Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH"))
        assertTrue(seeds.contains("Items.ADAMANT_SEEDS to listOf(Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH)"), "OSRS Wiki Adamant seeds: east, west, south, north")
        // canStep (2026-09-28): the tile the player is moved onto must be enterable too, not only leavable (ROOT_CAUSES 77).
        assertTrue(seeds.contains("world.collision.canStep"))
        assertTrue(seeds.contains("player.moveTo(tile.step(step))"), "seed displacement must bypass ordinary frozen walking")

        val freeze = File(content, "combat/strategy/magic/CombatSpell.kt").readText()
        listOf("SpellEffect.Freeze(8)", "SpellEffect.Freeze(16)", "SpellEffect.Freeze(24)", "SpellEffect.Freeze(32)")
            .forEach { assertTrue(freeze.contains(it), it) }
    }

    private fun read(relative: String): String = File(content, relative).readText()
}
