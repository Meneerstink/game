package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.game.action.EquipAction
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

internal class SnapshotGearProbe(private val run: Conformance.Run) {
    suspend fun QueueTask.probe(arena: Tile) {
        sample(arena, Items.MAGIC_SHORTBOW, 45, "https://oldschool.runescape.wiki/w/Magic_shortbow")
        sample(arena, Items.MAGIC_SHORTBOW_I, 50, "https://oldschool.runescape.wiki/w/Magic_shortbow_(i)")
        run.notTested("snapshot", "client frames and audible sound", "server trace only; client evidence is separate")
    }

    private suspend fun QueueTask.sample(tile: Tile, bow: Int, expectedEnergy: Int, source: String) {
        if (Conformance.stopRequested) return
        val label = "snapshot $bow"
        val start = run.world.currentCycle
        val archer = run.bot(tile, "MSA")
        val target = run.npc(1, tile.transform(5, 0), "MST").apply {
            attr[Sweeps.SWEEP_DUMMY_ATTR] = true
            lock = LockState.FULL
            setCurrentLifepoints(1_000_000)
        }
        val weaponSlot = EquipmentType.WEAPON.id
        val ammoSlot = EquipmentType.AMMO.id
        archer.setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 1)
        archer.equipment[weaponSlot] = Item(bow)
        archer.equipment[ammoSlot] = Item(Items.RUNE_ARROW, 2)
        val trace = File(run.dir, "snapshot-$bow.tsv")
        try {
            check(GearTrace.start(archer, target, emptySet(), trace).startsWith("Gear trace active:"))
            wait(2)
            AttackTab.setEnergy(archer, 100)
            archer.setVarp(AttackTab.SPECIAL_ATTACK_VARP, 1)
            archer.attack(target)
            for (tick in 1..6) {
                wait(1)
                if (!AttackTab.isSpecialEnabled(archer)) break
            }
            archer.resetInteractions()
            Combat.reset(archer)

            run.check(label, "energy remaining", AttackTab.getEnergy(archer), source to expectedEnergy)
            run.check(label, "arrow stack after two shots", archer.equipment[ammoSlot]?.amount ?: 0, source to 0)
            val replacement = Item(Items.MAGIC_LONGBOW)
            archer.inventory.add(replacement)
            val slot = archer.inventory.getItemIndex(replacement.id, skipAttrItems = false)
            run.check(label, "real weapon switch", EquipAction.equip(archer, replacement, slot),
                "setup" to EquipAction.Result.SUCCESS)
            wait(8)
        } finally {
            GearTrace.stop(archer)
            run.retire(archer)
            run.remove(target)
        }

        val rows = trace.readLines().drop(1).map { Row(it.split('\t', limit = 7)) }
        val attack = rows.singleOrNull { it.event == "ATTACK_PROCESS" && it.detail.startsWith("kind=special ") }
        val rolls = rows.filter { it.event == "ACCURACY_ROLL" && it.detail.startsWith("special=snapshot ") }
        val launches = rows.filter { it.event == "PROJECTILE_QUEUED" }
        val hits = rows.filter { it.event == "IMPACT" }
        val equip = rows.singleOrNull { it.event == "EQUIP_RESULT" }
        run.check(label, "independent accuracy rolls in arrow order", rolls.map { it.value("arrow") },
            source to listOf("1", "2"))
        run.expectTrue(label, "both roll results match the captured draws", rolls.size == 2 && rolls.all { it.validRoll() },
            rolls.joinToString { it.detail })
        run.check(label, "two projectiles", launches.map { it.value("id") }, "local Snapshot graphic" to listOf("249", "249"))
        run.check(label, "impact tick offsets at five tiles", hits.map { it.tick - (attack?.tick ?: start) },
            "78legacy Snapshot timing" to listOf(3, 4))
        run.expectTrue(label, "both impacts after the weapon switch retain the special action ID",
            attack != null && attack.action != "-" && equip != null && equip.action != attack.action && hits.size == 2 &&
                (rolls + launches + hits).all { it.action == attack.action } && hits.all { it.tick > equip.tick },
            "special=${attack?.action} equip=${equip?.action}@${equip?.tick} impacts=${hits.map { it.action to it.tick }}")
        run.window(label, start)
    }

    private class Row(private val fields: List<String>) {
        val tick get() = fields[0].toInt()
        val action get() = fields[2]
        val event get() = fields[3]
        val detail get() = fields[6]

        fun value(key: String) = detail.substringAfter("$key=", "").substringBefore(' ')

        fun validRoll(): Boolean {
            val accuracy = value("accuracy").toDoubleOrNull() ?: return false
            val roll = value("roll").toDoubleOrNull() ?: return false
            return roll >= 0.0 && roll < 1.0 && value("landed").toBooleanStrictOrNull() == (accuracy >= roll)
        }
    }
}
