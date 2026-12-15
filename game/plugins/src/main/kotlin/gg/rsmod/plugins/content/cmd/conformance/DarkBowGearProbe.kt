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
import gg.rsmod.plugins.content.combat.strategy.ranged.weapon.Bows
import gg.rsmod.plugins.content.inter.attack.AttackTab
import java.io.File

internal class DarkBowGearProbe(private val run: Conformance.Run) {
    private val source = "OSRS Dark bow, 2026-12-15: https://oldschool.runescape.wiki/w/Dark_bow"
    private val weapon = EquipmentType.WEAPON.id
    private val ammoSlot = EquipmentType.AMMO.id

    suspend fun QueueTask.probe(arena: Tile) {
        for (bow in Bows.DARK_BOWS.sorted()) {
            sample(arena, bow, Items.RUNE_ARROW, "darkness")
            sample(arena, bow, Items.DRAGON_ARROW, "dragons", switchWeapon = bow == Items.DARK_BOW)
        }
        sample(arena, Items.DARK_BOW, Items.RUNE_ARROW, "one-arrow", arrows = 1)
        run.notTested("darkbow", "client frames, worn models and audible sound by variant",
            "server trace only; client evidence is separate")
    }

    private suspend fun QueueTask.sample(
        tile: Tile,
        bow: Int,
        ammo: Int,
        route: String,
        arrows: Int = 2,
        switchWeapon: Boolean = false,
    ) {
        if (Conformance.stopRequested) return
        val entry = "darkbow $bow $route"
        val started = run.world.currentCycle
        val archer = run.bot(tile, "DBA")
        val target = run.npc(1, tile.transform(5, 0), "DBT").apply {
            attr[Sweeps.SWEEP_DUMMY_ATTR] = true
            lock = LockState.FULL
            setCurrentLifepoints(1_000_000)
        }
        archer.setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 1)
        archer.equipment[weapon] = Item(bow)
        archer.equipment[ammoSlot] = Item(ammo, arrows)
        val replacement = Item(Items.MAGIC_SHORTBOW)
        val file = File(run.dir, "darkbow-$bow-$route.tsv")
        var saved: String
        try {
            check(GearTrace.start(archer, target, emptySet(), file).startsWith("Gear trace active:"))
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

            run.check(entry, "special energy after one attempt", AttackTab.getEnergy(archer),
                source to if (arrows == 1) 100 else 45)
            if (arrows > 1) {
                run.check(entry, "arrow stack after the special", archer.equipment[ammoSlot]?.amount ?: 0, source to 0)
            }
            if (switchWeapon) {
                archer.inventory.add(replacement)
                val slot = archer.inventory.getItemIndex(replacement.id, skipAttrItems = false)
                val result = EquipAction.equip(archer, replacement, slot)
                run.check(entry, "replacement equipped before impact", result, "setup" to EquipAction.Result.SUCCESS)
                run.check(entry, "replacement weapon", archer.equipment[weapon]?.id, "setup" to replacement.id)
            }
            wait(8)
        } finally {
            saved = GearTrace.stop(archer)
            run.retire(archer)
            run.remove(target)
        }

        run.expectTrue(entry, "trace saved", saved.startsWith("Gear trace saved:"), saved)
        val rows = file.readLines().drop(1).map { Row(it.split('\t', limit = 7)) }
        val attack = rows.singleOrNull { it.event == "ATTACK_PROCESS" && it.detail.startsWith("kind=special ") }
        run.expectTrue(entry, "special has one action ID", attack != null && attack.action != "-", "action=${attack?.action}")
        val rolls = rows.filter { it.event == "ACCURACY_ROLL" && it.detail.startsWith("special=dark-bow ") }
        val launches = rows.filter { it.event == "PROJECTILE_QUEUED" }
        val impacts = rows.filter { it.event == "IMPACT" }
        if (arrows == 1) {
            run.check(entry, "refusal on the special action",
                rows.count { it.event == "REFUSED" && it.action == attack?.action }, source to 1)
            val refusal = rows.singleOrNull { it.event == "DARK_BOW_AMMO_REFUSAL" && it.action == attack?.action }
            run.check(entry, "arrow left at the refusal", refusal?.value("remaining"), source to "1")
            run.check(entry, "no roll, projectile or impact on the refused special action",
                (rolls + launches + impacts).count { it.action == attack?.action }, source to 0)
            val normal = rows.filter { it.event == "ATTACK_PROCESS" && it.detail.startsWith("kind=normal ") }
            val normalActions = normal.filter { it.action != "-" && it.action != attack?.action && it.tick >= (attack?.tick ?: started) }
            run.expectTrue(entry, "a fallback shot has its own normal attack action",
                (launches + impacts).all { event -> normalActions.any { it.action == event.action } },
                "special=${attack?.action}, normal=${normalActions.map(Row::action)}")
            run.window(entry, started)
            return
        }

        val dragon = ammo == Items.DRAGON_ARROW
        val minimum = if (dragon) 8 else 5
        val projectile = if (dragon) "1099" else "1101"
        run.check(entry, "separate rolls in arrow order", rolls.map { it.value("arrow") }, source to listOf("1", "2"))
        run.expectTrue(entry, "each roll determines the damage for its arrow",
            rolls.size == 2 && rolls.all { it.validRoll(ammo, minimum) }, rolls.joinToString { it.detail }, source)
        run.check(entry, "two special projectiles", launches.map { it.value("id") }, source to List(2) { projectile })
        run.check(entry, "impact damage matches the ordered rolls", impacts.map { it.value("damage") },
            "recorded rolls" to rolls.map { it.value("damage") })
        run.expectTrue(entry, "both impacts retain the attack action and target",
            attack != null && (rolls + launches + impacts).all { it.action == attack.action } &&
                impacts.size == 2 && impacts.all { it.actor == attack.target && it.target == attack.actor },
            "attack=${attack?.action}, impacts=${impacts.map { it.action to it.actor }}")
        run.check(entry, "impact ticks relative to launch", impacts.map { it.tick - (attack?.tick ?: started) },
            "78legacy at five tiles" to listOf(3, 4))

        if (switchWeapon) {
            val equip = rows.singleOrNull { it.event == "EQUIP_RESULT" }
            run.expectTrue(entry, "both delayed impacts follow the switch under the original attack ID",
                attack != null && equip != null && equip.action != attack.action && impacts.size == 2 &&
                    impacts.all { it.tick > equip.tick && it.action == attack.action },
                "switch=${equip?.tick} action=${equip?.action} impacts=${impacts.map { it.tick to it.action }}")
        }
        run.window(entry, started)
    }

    private class Row(private val fields: List<String>) {
        val tick get() = fields[0].toInt()
        val action get() = fields[2]
        val event get() = fields[3]
        val actor get() = fields[4]
        val target get() = fields[5]
        val detail get() = fields[6]

        fun value(key: String) = detail.substringAfter("$key=", "").substringBefore(' ')

        fun validRoll(ammo: Int, minimum: Int): Boolean {
            val accuracy = value("accuracy").toDoubleOrNull() ?: return false
            val roll = value("roll").toDoubleOrNull() ?: return false
            val landed = value("landed").toBooleanStrictOrNull() ?: return false
            val damageRoll = value("damageRoll").toIntOrNull() ?: return false
            val maxHit = value("maxHit").toIntOrNull() ?: return false
            return value("ammo") == ammo.toString() && value("minHit") == minimum.toString() &&
                roll >= 0.0 && roll < 1.0 && landed == (accuracy >= roll) &&
                damageRoll in 0..(if (landed) maxHit else 0) &&
                value("damage") == damageRoll.coerceIn(minimum, 48).toString()
        }
    }
}
