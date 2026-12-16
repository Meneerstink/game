package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.cmd.Sweeps
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.inter.attack.AttackTab
import java.io.File

internal class DragonDaggerGearProbe(private val run: Conformance.Run) {
    suspend fun QueueTask.probe(arena: Tile) {
        val daggers = listOf(Items.DRAGON_DAGGER, Items.DRAGON_DAGGER_P, Items.DRAGON_DAGGER_P_5680, Items.DRAGON_DAGGER_P_5698)
        for (dagger in daggers) {
            if (Conformance.stopRequested) return
            sample(arena, dagger, pvp = false)
        }
        if (!Conformance.stopRequested) sample(Tile(3096, 3530, 0), Items.DRAGON_DAGGER, pvp = true)
    }

    private suspend fun QueueTask.sample(tile: Tile, dagger: Int, pvp: Boolean) {
        val source = "https://oldschool.runescape.wiki/w/Dragon_dagger"
        val opponent = if (pvp) "player" else "npc"
        val label = "puncture $dagger $opponent"
        val start = run.world.currentCycle
        val attacker = run.bot(tile, "DDA")
        val targetTile = tile.transform(1, 0)
        val target: Pawn = if (pvp) {
            run.bot(targetTile, "DDT").apply { setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 1) }
        } else {
            run.npc(1, targetTile, "DDT").apply {
                attr[Sweeps.SWEEP_DUMMY_ATTR] = true
                lock = LockState.FULL
                setCurrentLifepoints(1_000_000)
            }
        }
        attacker.setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 1)
        attacker.equipment[EquipmentType.WEAPON.id] = Item(dagger)
        val trace = File(run.dir, "puncture-$dagger-$opponent.tsv")
        try {
            check(GearTrace.start(attacker, target, emptySet(), trace).startsWith("Gear trace active:"))
            wait(2)
            AttackTab.setEnergy(attacker, 100)
            attacker.setVarp(AttackTab.SPECIAL_ATTACK_VARP, 1)
            attacker.attack(target)
            for (tick in 1..6) {
                wait(1)
                if (!AttackTab.isSpecialEnabled(attacker)) break
            }
            attacker.resetInteractions()
            Combat.reset(attacker)
            run.check(label, "energy remaining", AttackTab.getEnergy(attacker), source to 75)
            wait(4)
        } finally {
            GearTrace.stop(attacker)
            run.retire(attacker)
            when (target) {
                is Client -> run.retire(target)
                is Npc -> run.remove(target)
            }
        }

        val rows = trace.readLines().drop(1).map { Row(it.split('\t', limit = 7)) }
        val attack = rows.singleOrNull { it.event == "ATTACK_PROCESS" && it.detail.startsWith("kind=special ") }
        val rolls = rows.filter { it.event == "ACCURACY_ROLL" && it.detail.startsWith("special=puncture ") }
        val queued = rows.filter { it.event == "HIT_QUEUED" }
        val hits = rows.filter { it.event == "IMPACT" }
        val delays = if (pvp) listOf(1, 1) else listOf(1, 2)
        run.check(label, "two accuracy rolls against slash defence", rolls.map { it.value("strike") to it.value("defence") },
            source to listOf("1" to "slash", "2" to "slash"))
        run.expectTrue(label, "both accuracy outcomes match their draws", rolls.size == 2 && rolls.all { it.validRoll() },
            rolls.joinToString { it.detail })
        run.check(label, "queue and impact timing",
            queued.map { it.value("delay").toInt() } to hits.map { it.tick - (attack?.tick ?: start) },
            "Puncture $opponent timing" to (delays to delays))
        run.expectTrue(label, "one action links the rolls and hits", attack != null && attack.action != "-" &&
            (rolls + queued + hits).all { it.action == attack.action }, "action=${attack?.action}")
        run.expectTrue(label, "special animation and graphic", attack != null &&
            rows.any { it.action == attack.action && it.event == "ANIMATION_QUEUED" && it.value("id") == Anims.DRAGON_DAGGER_SPECIAL.toString() } &&
            rows.any { it.action == attack.action && it.event == "GFX_QUEUED" && it.value("id") == Gfx.DRAGON_DAGGER_SPECIAL.toString() },
            "animation=${Anims.DRAGON_DAGGER_SPECIAL} graphic=${Gfx.DRAGON_DAGGER_SPECIAL}")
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
