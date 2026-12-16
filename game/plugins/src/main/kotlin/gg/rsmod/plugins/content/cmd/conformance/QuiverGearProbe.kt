package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.ATTACK_DELAY
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.cmd.Sweeps
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.strategy.ranged.RangedAmmo
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.items.osrs.DizanasQuiver
import java.io.File

internal class QuiverGearProbe(private val run: Conformance.Run) {
    private val source = "OSRS Wiki Dizana's quiver, 2026-12-14: https://oldschool.runescape.wiki/w/Dizana%27s_quiver"
    private val blessedSource = "OSRS Wiki Blessed Dizana's quiver, 2026-12-14: https://oldschool.runescape.wiki/w/Blessed_Dizana%27s_quiver"
    private val variants = listOf(
        Variant(Items.DIZANAS_QUIVER_UNCHARGED, 28947, Sunfire.EMPTY),
        Variant(Items.DIZANAS_QUIVER_L_UNCHARGED, 28949, Sunfire.EMPTY),
        Variant(Items.DIZANAS_QUIVER, 28951, Sunfire.CHARGED),
        Variant(Items.DIZANAS_QUIVER_L, 28953, Sunfire.CHARGED),
        Variant(Items.BLESSED_DIZANAS_QUIVER, 28955, Sunfire.BLESSED),
        Variant(Items.BLESSED_DIZANAS_QUIVER_L, 28957, Sunfire.BLESSED),
    )
    private lateinit var archer: Client
    private lateinit var dummy: Npc

    suspend fun QueueTask.probe(arena: Tile) {
        archer = run.bot(arena, "DZA")
        dummy = run.npc(1, arena.transform(1, 0), "DZD")
        dummy.attr[Sweeps.SWEEP_DUMMY_ATTR] = true
        dummy.lock = LockState.FULL
        dummy.setCurrentLifepoints(1_000_000)
        archer.setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 1)
        archer.equipment[EquipmentType.WEAPON.id] = Item(Items.MAGIC_SHORTBOW)
        wait(2)
        for (variant in variants) {
            if (Conformance.stopRequested) break
            val entry = "dizana ${variant.localId} (OSRS ${variant.osrsId})"
            val reference = if (variant.sunfire == Sunfire.BLESSED) blessedSource else source
            val file = File(run.dir, "dizana-${variant.localId}.tsv")
            val start = run.world.currentCycle
            check(GearTrace.start(archer, dummy, emptySet(), file).startsWith("Gear trace active:"))
            try {
                for (fromQuiver in listOf(false, true)) {
                    if (Conformance.stopRequested) break
                    sample(entry, variant, reference, fromQuiver)
                }
            } finally {
                GearTrace.stop(archer)
            }
            run.window(entry, start)
            run.notTested(entry, "client model, interface and sound", "headless trace; client evidence is separate")
        }
    }

    private suspend fun QueueTask.sample(entry: String, variant: Variant, reference: String, fromQuiver: Boolean) {
        val slotAmmo = if (fromQuiver) Items.ADAMANT_BOLTS else Items.ADAMANT_ARROW
        val expectedAmmo = if (fromQuiver) Items.RUNE_ARROW else slotAmmo
        val route = if (fromQuiver) "stored arrows with incompatible bolts equipped" else "equipped arrows before stored arrows"
        val cape = EquipmentType.CAPE.id
        val ammo = EquipmentType.AMMO.id
        val charges = if (variant.sunfire == Sunfire.CHARGED) 100 else 0
        val shots = if (charges > 0) 24 else 4
        val quiver = DizanasQuiver.charge(Item(variant.localId), charges).result
        val filled = DizanasQuiver.fill(quiver, Item(Items.RUNE_ARROW, 100))
        check(filled is DizanasQuiver.FillResult.Filled) { "Could not set up stored arrows: $filled" }
        archer.equipment[cape] = filled.quiver
        archer.equipment[ammo] = Item(slotAmmo, 100)
        val resolved = RangedAmmo.fired(archer)
        run.check(entry, "$route: fired item and slot", resolved?.let { it.item.id to it.fromQuiver },
            source to (expectedAmmo to fromQuiver))
        val bonus = variant.sunfire != Sunfire.EMPTY
        run.check(entry, "$route: Sunfire accuracy/strength", DizanasQuiver.accuracyBonus(archer) to DizanasQuiver.strengthBonus(archer),
            reference to (if (bonus) (10 to 1) else (0 to 0)))

        val firstEvent = run.recording.events.size
        repeat(shots) {
            if (Conformance.stopRequested) return
            shot()
        }
        val launched = run.recording.events.asSequence().drop(firstEvent).count { it.kind == "proj" && "to=DZD " in it.text }
        run.check(entry, "$route: projectile count", launched, "one launch per attack input" to shots)

        val slotSpent = 100 - (archer.equipment[ammo]?.amount ?: 0)
        val storedSpent = 100 - (DizanasQuiver.storedAmmo(archer.equipment[cape])?.amount ?: 0)
        val firedSpent = if (fromQuiver) storedSpent else slotSpent
        val otherSpent = if (fromQuiver) slotSpent else storedSpent
        run.check(entry, "$route: other stack unchanged", otherSpent, source to 0)
        run.check(entry, "$route: fired stack consumption", firedSpent, "one arrow per shot without Ava's upgrade" to shots)
        val left = archer.equipment[cape]?.let(DizanasQuiver::charges)
        if (charges == 0) {
            run.check(entry, "$route: charges after attacks", left, reference to 0)
            run.check(entry, "$route: quiver variant after attacks", archer.equipment[cape]?.id, reference to variant.localId)
        } else {
            val spent = left?.let { charges - it }
            run.expectTrue(entry, "$route: live charge consumption", launched == shots && spent != null && spent in 1..launched,
                "spent=$spent shots=$launched", "$source (live smoke; deterministic threshold in DizanasQuiverTests)")
        }
    }

    private suspend fun QueueTask.shot() {
        val firstEvent = run.recording.events.size
        archer.timers.remove(ATTACK_DELAY)
        archer.attack(dummy)
        for (tick in 1..6) {
            wait(1)
            if (run.recording.events.asSequence().drop(firstEvent).any { it.kind == "proj" && "to=DZD " in it.text }) break
        }
        archer.resetInteractions()
        Combat.reset(archer)
        wait(3)
    }

    private data class Variant(val localId: Int, val osrsId: Int, val sunfire: Sunfire)

    private enum class Sunfire { EMPTY, CHARGED, BLESSED }
}
