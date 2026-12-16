package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.cmd.Sweeps
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.inter.attack.AttackTab
import java.io.File
import kotlin.math.floor

internal class VoidRangerGearProbe(private val run: Conformance.Run) {
    suspend fun QueueTask.probe(arena: Tile) {
        sample(arena, "regular", Items.VOID_KNIGHT_TOP, Items.VOID_KNIGHT_ROBE, expectedDamage = 1.10)
        if (Conformance.stopRequested) return
        sample(arena, "elite", Items.ELITE_VOID_KNIGHT_TOP, Items.ELITE_VOID_KNIGHT_ROBE, expectedDamage = 1.125)
        if (Conformance.stopRequested) return
        sample(arena, "mixed", Items.ELITE_VOID_KNIGHT_TOP, Items.VOID_KNIGHT_ROBE, expectedDamage = 1.10)
        if (Conformance.stopRequested) return
        sample(arena, "locked elite", Items.ELITE_VOID_TOP_L, Items.ELITE_VOID_ROBE_L, expectedDamage = 1.125,
            helm = Items.VOID_RANGER_HELM_L, gloves = Items.VOID_KNIGHT_GLOVES_L)
        if (Conformance.stopRequested) return
        sample(arena, "missing gloves", Items.ELITE_VOID_KNIGHT_TOP, Items.ELITE_VOID_KNIGHT_ROBE, expectedDamage = null, gloves = null)
    }

    private suspend fun QueueTask.sample(
        tile: Tile,
        variant: String,
        top: Int,
        robe: Int,
        expectedDamage: Double?,
        helm: Int = Items.VOID_RANGER_HELM,
        gloves: Int? = Items.VOID_KNIGHT_GLOVES,
    ) {
        val source = "https://oldschool.runescape.wiki/w/Void_Knight_equipment"
        val label = "Void ranger $variant"
        val start = run.world.currentCycle
        val archer = run.bot(tile, "VRA")
        val target = run.npc(1, tile.transform(5, 0), "VRT").apply {
            attr[Sweeps.SWEEP_DUMMY_ATTR] = true
            lock = LockState.FULL
            setCurrentLifepoints(1_000_000)
        }
        archer.setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 1)
        archer.equipment[EquipmentType.HEAD.id] = Item(helm)
        archer.equipment[EquipmentType.CHEST.id] = Item(top)
        archer.equipment[EquipmentType.LEGS.id] = Item(robe)
        gloves?.let { archer.equipment[EquipmentType.GLOVES.id] = Item(it) }
        archer.equipment[EquipmentType.WEAPON.id] = Item(Items.MAGIC_SHORTBOW)
        archer.equipment[EquipmentType.AMMO.id] = Item(Items.RUNE_ARROW, 1)
        val trace = File(run.dir, "void-ranger-${variant.replace(' ', '-')}.tsv")
        try {
            check(GearTrace.start(archer, target, emptySet(), trace).startsWith("Gear trace active:"))
            wait(2)
            archer.attack(target)
            for (tick in 1..6) {
                wait(1)
                if (archer.equipment[EquipmentType.AMMO.id] == null) break
            }
            archer.resetInteractions()
            Combat.reset(archer)
            wait(4)
        } finally {
            GearTrace.stop(archer)
            run.retire(archer)
            run.remove(target)
        }
        val rows = trace.readLines().drop(1).map { it.split('\t', limit = 7) }
        val attack = rows.singleOrNull { it[3] == "ATTACK_PROCESS" && it[6].startsWith("kind=normal ") }
        val rolls = rows.filter { it[3] == "VOID_RANGER_MODIFIER" }
        val expected = if (expectedDamage == null) emptyMap() else mapOf("accuracy" to 1.10, "damage" to expectedDamage)
        val actual = rolls.associate { value(it[6], "stat") to value(it[6], "multiplier").toDoubleOrNull() }
        run.check(label, "set multipliers on the real shot", actual, source to expected)
        run.expectTrue(label, "damage and accuracy modifiers round down", rolls.all {
            val before = value(it[6], "before").toDoubleOrNull()
            val multiplier = value(it[6], "multiplier").toDoubleOrNull()
            before != null && multiplier != null && value(it[6], "after").toDoubleOrNull() == floor(before * multiplier)
        }, rolls.joinToString { it[6] })
        run.expectTrue(label, "the attack links modifier, accuracy roll and impact", attack != null && attack[2] != "-" &&
            rolls.all { it[2] == attack[2] } && listOf("ACCURACY_ROLL", "PROJECTILE_QUEUED", "IMPACT").all { event ->
                rows.any { it[2] == attack[2] && it[3] == event }
            }, "action=${attack?.get(2)}")
        run.window(label, start)
    }

    private fun value(detail: String, key: String) = detail.substringAfter("$key=", "").substringBefore(' ')
}
