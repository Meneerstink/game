package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.FREEZE_IMMUNITY_TIMER
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.NpcSkills
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.cmd.Sweeps
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.items.osrs.AbyssalDagger
import gg.rsmod.plugins.content.items.osrs.OsrsSeq
import gg.rsmod.plugins.content.items.osrs.OsrsGfx
import gg.rsmod.plugins.content.mechanics.pvp.AttackRisk
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanRaidLobby
import gg.rsmod.plugins.content.mechanics.pvp.PvpSkull
import java.io.File

internal class MeleeSpecialGearProbe(private val run: Conformance.Run) {
    suspend fun QueueTask.dragonDagger(arena: Tile) {
        val daggers = listOf(Items.DRAGON_DAGGER, Items.DRAGON_DAGGER_P, Items.DRAGON_DAGGER_P_5680, Items.DRAGON_DAGGER_P_5698)
        for (dagger in daggers) {
            if (Conformance.stopRequested) return
            sample(arena, dagger, puncture, hitDelays = listOf(1, 2))
        }
        if (!Conformance.stopRequested) sample(Tile(3096, 3530, 0), Items.DRAGON_DAGGER, puncture, hitDelays = listOf(1, 1), pvp = true)
    }

    suspend fun QueueTask.armadylGodsword(arena: Tile) {
        val source = "https://oldschool.runescape.wiki/w/Armadyl_godsword"
        val judgement = Mechanics("judgement", source, 50, 2.0, 11989, 2113)
        sample(arena, Items.ARMADYL_GODSWORD, judgement, hitDelays = listOf(1))
        if (!Conformance.stopRequested) {
            sample(arena, Items.ARMADYL_GODSWORD_OR, judgement.copy(animation = OsrsSeq.AGS_SPECIAL_ORNATE_PLAYER),
                hitDelays = listOf(1))
        }
    }

    suspend fun QueueTask.voidwaker(arena: Tile) {
        val disrupt = Mechanics("disrupt", "https://oldschool.runescape.wiki/w/Voidwaker", 50, null,
            OsrsSeq.HUMAN_SPECIAL02_VOIDWAKER, OsrsGfx.VOIDWAKER_SPECIAL)
        sample(arena, Items.VOIDWAKER, disrupt, hitDelays = listOf(1))
        if (!Conformance.stopRequested) {
            sample(Tile(3096, 3530, 0), Items.VOIDWAKER, disrupt, hitDelays = listOf(1), pvp = true)
        }
    }

    suspend fun QueueTask.bandosGodsword(arena: Tile) {
        val warstrike = Mechanics("warstrike", "https://oldschool.runescape.wiki/w/Bandos_godsword", 50, 2.0, 11991, 2114)
        sample(arena, Items.BANDOS_GODSWORD, warstrike, hitDelays = listOf(1))
        if (!Conformance.stopRequested) {
            sample(arena, Items.BANDOS_GODSWORD_OR, warstrike.copy(animation = OsrsSeq.BGS_SPECIAL_ORNATE_PLAYER),
                hitDelays = listOf(1))
        }
        if (!Conformance.stopRequested) {
            sample(Tile(3096, 3530, 0), Items.BANDOS_GODSWORD, warstrike, hitDelays = listOf(1), pvp = true)
        }
    }

    suspend fun QueueTask.abyssalDagger(arena: Tile) {
        val source = "https://oldschool.runescape.wiki/w/Abyssal_dagger"
        val abyssalPuncture = Mechanics("abyssal-puncture", source, 25, 1.25, OsrsSeq.ABYSSAL_DAGGER_SPECIAL,
            OsrsGfx.ABYSSAL_DAGGER_SPECIAL, sharedAccuracy = true)
        for (dagger in AbyssalDagger.IDS) {
            if (Conformance.stopRequested) return
            sample(arena, dagger, abyssalPuncture, hitDelays = listOf(1, 2))
        }
        if (!Conformance.stopRequested) {
            sample(Tile(3096, 3530, 0), Items.ABYSSAL_DAGGER, abyssalPuncture, hitDelays = listOf(1, 1), pvp = true)
        }
    }

    suspend fun QueueTask.ancientGodsword(arena: Tile) {
        val sacrifice = Mechanics("blood-sacrifice", "https://oldschool.runescape.wiki/w/Ancient_godsword", 50, 2.0,
            OsrsSeq.NGS_SPECIAL_PLAYER, OsrsGfx.NGS_SPECIAL)
        sample(arena, Items.ANCIENT_GODSWORD, sacrifice, hitDelays = listOf(1))
        val wilderness = Tile(3096, 3530, 0)
        for (escape in listOf(false, true)) {
            if (Conformance.stopRequested) return
            var marked = false
            repeat(3) {
                if (!marked && !Conformance.stopRequested) {
                    marked = sample(wilderness, Items.ANCIENT_GODSWORD, sacrifice, hitDelays = listOf(1), pvp = true, escape = escape)
                }
            }
            if (Conformance.stopRequested) return
            run.expectTrue("blood-sacrifice PvP", "observed successful mark (escape=$escape)", marked, "marked=$marked")
        }
    }

    suspend fun QueueTask.vestasLongsword(arena: Tile) {
        val feint = Mechanics("feint", "https://oldschool.runescape.wiki/w/Vesta%27s_blighted_longsword", 25, 1.0,
            Anims.VESTAS_LONGSWORD_SPECIAL, graphic = null, defenceStyle = StyleType.STAB)
        sample(arena, Items.VESTAS_LONGSWORD, feint, hitDelays = listOf(1))
        if (!Conformance.stopRequested) {
            sample(Tile(3096, 3530, 0), Items.VESTAS_LONGSWORD_DEG, feint, hitDelays = listOf(1), pvp = true)
        }
    }

    suspend fun QueueTask.zamorakGodsword(arena: Tile) {
        val source = "https://oldschool.runescape.wiki/w/Zamorak_godsword"
        val cleave = Mechanics("ice-cleave", source, 50, 2.0, 7070, 1221)
        sample(arena, Items.ZAMORAK_GODSWORD, cleave, hitDelays = listOf(1))
        if (!Conformance.stopRequested) {
            sample(arena, Items.ZAMORAK_GODSWORD_OR, cleave.copy(animation = OsrsSeq.ZGS_SPECIAL_ORNATE_PLAYER), hitDelays = listOf(1))
        }
        val wilderness = Tile(3096, 3530, 0)
        for (immune in listOf(false, true)) {
            if (Conformance.stopRequested) return
            var landed = false
            repeat(3) {
                if (!landed && !Conformance.stopRequested) {
                    landed = sample(wilderness, Items.ZAMORAK_GODSWORD, cleave, hitDelays = listOf(1), pvp = true, freezeImmune = immune)
                }
            }
            if (Conformance.stopRequested) return
            run.expectTrue("ice-cleave PvP", "observed accurate hit (freeze immunity=$immune)", landed, "landed=$landed")
        }
    }

    suspend fun QueueTask.dragonClaws(arena: Tile) {
        val source = "https://oldschool.runescape.wiki/w/Dragon_claws"
        val claws = Mechanics("slice-and-dice", source, 50, 1.0, Anims.DRAGON_CLAWS_SPECIAL, graphic = null)
        val delays = listOf(1, 1, 2, 2)
        sample(arena, Items.DRAGON_CLAWS, claws, hitDelays = delays)
        if (!Conformance.stopRequested) {
            sample(Tile(3096, 3530, 0), Items.DRAGON_CLAWS, claws, hitDelays = delays, pvp = true)
        }
    }

    private suspend fun QueueTask.sample(
        tile: Tile,
        weapon: Int,
        mechanics: Mechanics,
        hitDelays: List<Int>,
        pvp: Boolean = false,
        escape: Boolean = false,
        freezeImmune: Boolean = false,
    ): Boolean {
        val source = mechanics.source
        val opponent = when {
            escape -> "escaping-player"
            freezeImmune -> "freeze-immune-player"
            pvp -> "player"
            else -> "npc"
        }
        val label = "${mechanics.special} $weapon $opponent"
        val start = run.world.currentCycle
        val attacker = run.bot(tile, "MSA")
        val targetTile = tile.transform(1, 0)
        val target: Pawn = if (pvp) {
            run.bot(targetTile, "MST").apply { setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 1) }
        } else {
            run.npc(1, targetTile, "MST").apply {
                attr[Sweeps.SWEEP_DUMMY_ATTR] = true
                lock = LockState.FULL
                setCurrentLifepoints(1_000_000)
            }
        }
        attacker.setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 1)
        attacker.equipment[EquipmentType.WEAPON.id] = Item(weapon)
        val suffix = if (mechanics.special in setOf("blood-sacrifice", "ice-cleave")) "-$start" else ""
        val trace = File(run.dir, "${mechanics.special}-$weapon-$opponent$suffix.tsv")
        val targetProcessedLater = mutableMapOf<Int, Boolean>()
        fun recordPidOrder() {
            if (target is Player) {
                targetProcessedLater[run.world.currentCycle] = run.world.pid(attacker) < run.world.pid(target)
            }
        }
        val expectedAccuracy: Double?
        val expectedMaxHit: Double
        val expectedMinHit: Double?
        try {
            if (pvp) {
                attacker.inventory.add(Item(Items.COINS_995, 200_000))
                PvpSkull.applyTestSkull(attacker)
                check(DeadmanRaidLobby.alchemyRisk(attacker) >= AttackRisk.MIN_RISK) { "PvP fixture must carry the minimum alchemy risk" }
            }
            if (mechanics.special == "blood-sacrifice") {
                attacker.setCurrentLifepoints(attacker.getMaximumLifepoints() / 2)
            }
            if (target is Player && mechanics.special in setOf("blood-sacrifice", "ice-cleave")) {
                target.skills.setCurrentLevel(Skills.DEFENCE, 1)
            }
            if (freezeImmune) target.timers[FREEZE_IMMUNITY_TIMER] = 20
            check(GearTrace.start(attacker, target, emptySet(), trace).startsWith("Gear trace active:"))
            wait(2)
            val formula = MeleeCombatFormula
            expectedAccuracy = mechanics.accuracyMultiplier?.let {
                if (mechanics.special == "feint") {
                    formula.getAccuracyAgainstReducedDefence(attacker, target, 0.25, mechanics.defenceStyle)
                } else {
                    formula.getAccuracyAgainst(attacker, target, specialAttackMultiplier = it, defenceStyle = mechanics.defenceStyle)
                }
            }
            val feintBaseMax = if (mechanics.special == "feint") formula.getMaxHit(attacker, target) else null
            expectedMinHit = feintBaseMax?.times(0.2)
            expectedMaxHit = when (mechanics.special) {
                "judgement" -> formula.getGodswordSpecialMaxHit(attacker, target, 5, 4)
                "disrupt" -> formula.getMaxHitIgnoringMeleeProtection(attacker, target)
                "warstrike" -> formula.getGodswordSpecialMaxHit(attacker, target, 11, 10)
                "blood-sacrifice", "ice-cleave" -> formula.getGodswordSpecialMaxHit(attacker, target)
                "feint" -> checkNotNull(feintBaseMax) * 1.2
                "abyssal-puncture" -> formula.getMaxHit(attacker, target, specialAttackMultiplier = 0.85)
                "slice-and-dice" -> formula.getMaxHit(attacker, target).toInt().toDouble()
                else -> formula.getMaxHit(attacker, target, specialAttackMultiplier = 1.15)
            }
            AttackTab.setEnergy(attacker, 100)
            attacker.setVarp(AttackTab.SPECIAL_ATTACK_VARP, 1)
            recordPidOrder()
            attacker.attack(target)
            for (tick in 1..6) {
                wait(1)
                recordPidOrder()
                if (!AttackTab.isSpecialEnabled(attacker)) break
            }
            attacker.resetInteractions()
            Combat.reset(attacker)
            run.check(label, "energy remaining", AttackTab.getEnergy(attacker), source to (100 - mechanics.energyCost))
            if (escape) {
                wait(2)
                target.moveTo(attacker.tile.transform(5, 0))
            }
            wait(if (mechanics.special == "blood-sacrifice") 10 else 4)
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
        val rolls = rows.filter { it.event == "ACCURACY_ROLL" && it.detail.startsWith("special=${mechanics.special} ") }
        val sacrifice = rows.singleOrNull { it.event == "SACRIFICE_RESOLVE" && it.action == attack?.action }
        val primary = if (sacrifice == null) rows else rows.filter { it.tick < sacrifice.tick }
        val queued = primary.filter { it.event == "HIT_QUEUED" }
        val hits = primary.filter { it.event == "IMPACT" }
        val landed = rolls.singleOrNull()?.value("landed") == "true"
        when (mechanics.special) {
            "blood-sacrifice" -> verifySacrifice(label, source, rows.filter { it.action == attack?.action }, pvp, escape)
            "ice-cleave" -> verifyIceCleave(label, source, rows.filter { it.action == attack?.action }, landed, freezeImmune)
        }
        if (mechanics.special == "warstrike") {
            val resolved = rows.singleOrNull { it.event == "HIT_RESOLVE" && it.action == attack?.action }
            val damage = resolved?.value("damage")?.toIntOrNull()
            val drains = rows.filter { it.event == "STAT_DRAIN" && it.action == attack?.action }
            val order = if (pvp) listOf(Skills.DEFENCE, Skills.STRENGTH, Skills.PRAYER, Skills.ATTACK, Skills.MAGIC, Skills.RANGED)
                else listOf(NpcSkills.DEFENCE, NpcSkills.STRENGTH, NpcSkills.ATTACK, NpcSkills.MAGIC, NpcSkills.RANGED)
            run.expectTrue(label, "Warstrike spends damage in stat drain order", damage != null &&
                verifyWarstrikeDrain(drains, order, damage), "damage=$damage drains=${drains.joinToString { it.detail }}")
        }
        if (expectedAccuracy == null) {
            val guaranteed = rows.singleOrNull { it.event == "GUARANTEED_HIT" && it.action == attack?.action }
            val resolved = rows.singleOrNull { it.event == "HIT_RESOLVE" && it.action == attack?.action }
            val meleeMax = kotlin.math.floor(expectedMaxHit + 1e-9).toInt()
            val minimum = meleeMax / 2
            val maximum = meleeMax + minimum
            run.expectTrue(label, "guaranteed Magic hit skips the accuracy draw", guaranteed?.value("type") == "MAGIC" &&
                rows.none { it.event == "ACCURACY_ROLL" && it.action == attack?.action } &&
                resolved?.value("type") == "MAGIC" && resolved.value("outcome").startsWith("LANDED"),
                resolved?.detail.orEmpty())
            run.check(label, "50–150% of the melee max hit",
                guaranteed?.value("min")?.toIntOrNull() to guaranteed?.value("max")?.toDoubleOrNull(),
                source to (minimum to maximum.toDouble()))
            run.expectTrue(label, "damage within the guaranteed range",
                resolved?.value("damage")?.toIntOrNull()?.let { it in minimum..maximum } == true, resolved?.detail.orEmpty())
            run.expectTrue(label, "target impact graphic", rows.any {
                it.action == attack?.action && it.event == "GFX_QUEUED" && it.value("id") == OsrsGfx.VOIDWAKER_IMPACT.toString()
            }, "graphic=${OsrsGfx.VOIDWAKER_IMPACT}")
        } else {
            val successfulRoll = rolls.indexOfFirst { it.value("landed") == "true" }
            val rollCount = when {
                mechanics.sharedAccuracy -> 1
                mechanics.special == "slice-and-dice" && successfulRoll >= 0 -> successfulRoll + 1
                else -> hitDelays.size
            }
            val defence = mechanics.defenceStyle.name.lowercase()
            run.check(label, "accuracy rolls against $defence defence", rolls.map { it.value("strike") to it.value("defence") },
                source to (1..rollCount).map { it.toString() to defence })
            run.expectTrue(label, "accuracy outcomes match the draws", rolls.size == rollCount && rolls.all { it.validRoll() },
                rolls.joinToString { it.detail })
            run.check(label, "OSRS accuracy multiplier and max-hit formula",
                rolls.map { it.value("accuracy").toDoubleOrNull() to it.value("maxHit").toDoubleOrNull() },
                source to List(rollCount) { expectedAccuracy to expectedMaxHit })
            if (expectedMinHit != null) {
                val resolved = rows.singleOrNull { it.event == "HIT_RESOLVE" && it.action == attack?.action }
                val damage = resolved?.value("damage")?.toIntOrNull()
                val maximum = kotlin.math.floor(expectedMaxHit + 1e-9).toInt()
                val minimum = kotlin.math.ceil(expectedMinHit - 1e-9).toInt().coerceIn(0, maximum)
                run.check(label, "Feint passes its 20–120% damage bounds to the roll",
                    resolved?.value("min")?.toDoubleOrNull() to resolved?.value("max")?.toDoubleOrNull(),
                    source to (expectedMinHit to expectedMaxHit))
                run.expectTrue(label, "Feint damage agrees with the accuracy outcome and bounds",
                    if (rolls.singleOrNull()?.value("landed") == "true") damage != null && damage in minimum..maximum
                    else damage == 0, resolved?.detail.orEmpty())
            }
            if (mechanics.sharedAccuracy) {
                val sharedRollLanded = rolls.singleOrNull()?.value("landed")?.toBooleanStrictOrNull()
                val resolved = rows.filter { it.event == "HIT_RESOLVE" && it.action == attack?.action }
                run.expectTrue(label, "both hits use the same accuracy outcome", sharedRollLanded != null &&
                    resolved.size == hitDelays.size && resolved.all {
                        val outcome = it.value("outcome")
                        if (sharedRollLanded) outcome.startsWith("LANDED") else outcome == "MISS"
                    }, resolved.joinToString { it.detail })
            }
            if (mechanics.special == "slice-and-dice") {
                val damage = rows.singleOrNull { it.event == "SPECIAL_DAMAGE" && it.action == attack?.action }
                val splats = damage?.value("splats")?.split(',')?.mapNotNull { it.toIntOrNull() }.orEmpty()
                val patternMatches = splats.size == 4 && when (successfulRoll) {
                    0 -> splats[1] == splats[0] / 2 && splats[2] == splats[1] / 2 && splats[3] == splats[2] + 1
                    1 -> splats[0] == 0 && splats[2] == splats[1] / 2 && splats[3] == splats[2] + 1
                    2 -> splats.take(2).all { it == 0 } && splats[3] == splats[2] + 1
                    3 -> splats.take(3).all { it == 0 } && splats[3] > 0
                    else -> splats == listOf(1, 1, 0, 0) || splats.all { it == 0 }
                }
                run.expectTrue(label, "four damage splats follow the accuracy branch", patternMatches,
                    "first success=${successfulRoll + 1} splats=$splats")
            }
        }
        val expectedDelays = if (attack != null && targetProcessedLater[attack.tick] == true) {
            hitDelays.map { (it - 1).coerceAtLeast(0) }
        } else {
            hitDelays
        }
        run.check(label, "queue and impact timing",
            queued.map { it.value("delay").toInt() } to hits.map { it.tick - (attack?.tick ?: start) },
            "78legacy $opponent timing in processing order" to (expectedDelays to expectedDelays))
        run.expectTrue(label, "one action links the rolls and hits", attack != null && attack.action != "-" &&
            (rolls + queued + hits).all { it.action == attack.action }, "action=${attack?.action}")
        run.expectTrue(label, "special animation and graphic", attack != null &&
            rows.any { it.action == attack.action && it.event == "ANIMATION_QUEUED" && it.value("id") == mechanics.animation.toString() } &&
            (mechanics.graphic == null || rows.any {
                it.action == attack.action && it.event == "GFX_QUEUED" && it.value("id") == mechanics.graphic.toString()
            }),
            "animation=${mechanics.animation} graphic=${mechanics.graphic}")
        run.window(label, start)
        return landed
    }

    private fun verifyIceCleave(label: String, source: String, rows: List<Row>, landed: Boolean, immune: Boolean) {
        val freeze = rows.singleOrNull { it.event == "SPECIAL_FREEZE" }
        run.check(label, "only an accurate hit attempts the freeze", freeze != null, source to landed)
        if (!landed) return
        run.check(label, "Ice Cleave freezes on the impact tick", freeze?.tick, source to rows.singleOrNull { it.event == "IMPACT" }?.tick)
        run.check(label, "freeze lasts 32 ticks unless the target is immune",
            freeze?.value("applied") to freeze?.value("ticks"), source to (if (immune) "false" to "0" else "true" to "32"))
        run.check(label, "ice graphic appears on a frozen target",
            rows.any { it.event == "GFX_QUEUED" && it.value("id") == "2104" }, source to !immune)
    }

    private fun verifySacrifice(label: String, source: String, rows: List<Row>, pvp: Boolean, escape: Boolean) {
        val roll = rows.singleOrNull { it.event == "ACCURACY_ROLL" }
        val marked = roll?.value("landed") == "true"
        val mark = rows.singleOrNull { it.event == "SACRIFICE_MARK" }
        val result = rows.singleOrNull { it.event in setOf("SACRIFICE_RESOLVE", "SACRIFICE_CANCEL") }
        run.check(label, "only an accurate hit marks the target", mark != null, source to marked)
        if (!marked || mark == null) {
            run.check(label, "no delayed effect on a miss", result == null, source to true)
            return
        }
        run.check(label, "mark duration and escape distance", mark.value("ticks") to mark.value("escapeDistance"), source to ("8" to "5"))
        // The world queue counts the mark tick towards wait(8). See GEAR-ANCIENT-SACRIFICE-TICKS.
        run.check(label, "current server ticks from mark to outcome", result?.let { it.tick - mark.tick },
            "GEAR-ANCIENT-SACRIFICE-TICKS (OSRS: 8 ticks, $source)" to 7)
        val impact = rows.singleOrNull { it.event == "IMPACT" && result != null && it.tick >= result.tick }
        if (escape) {
            run.check(label, "moving five tiles cancels the sacrifice",
                result?.value("reason") to result?.value("distance"), source to ("out-of-range" to "5"))
            run.check(label, "no follow-up damage after escaping", impact == null, source to true)
        } else {
            run.check(label, "typeless follow-up applies 25 damage", impact?.value("damage")?.toIntOrNull(), source to 25)
            run.check(label, "blood siphon graphic on follow-up", rows.any {
                it.event == "GFX_QUEUED" && it.tick == result?.tick && it.value("id") == OsrsGfx.SPELL_BLOOD_SIPHON_IMPACT.toString()
            }, source to true)
            val hp = result?.value("targetHp")?.toIntOrNull()
            val maxHp = result?.value("targetMaxHp")?.toIntOrNull()
            val expectedHeal = if (hp != null && maxHp != null) minOf(hp, 25, maxHp * 15 / 100, if (pvp) 15 else 25) else -1
            run.check(label, "actual healing uses target HP and the mode cap",
                result?.value("healed")?.toIntOrNull(), source to expectedHeal)
        }
    }

    private fun verifyWarstrikeDrain(drains: List<Row>, order: List<Int>, damage: Int): Boolean {
        var remaining = damage
        var previousIndex = -1
        for (row in drains) {
            val skill = row.value("skill").toIntOrNull() ?: return false
            val index = order.indexOf(skill)
            val before = row.value("before").toIntOrNull() ?: return false
            val after = row.value("after").toIntOrNull() ?: return false
            if (index <= previousIndex || before <= 0 || remaining <= 0 || after != (before - remaining).coerceAtLeast(0)) return false
            remaining -= before - after
            if (row.value("remaining").toIntOrNull() != remaining) return false
            previousIndex = index
        }
        return remaining == 0 || previousIndex == order.lastIndex
    }

    private data class Mechanics(
        val special: String,
        val source: String,
        val energyCost: Int,
        val accuracyMultiplier: Double?,
        val animation: Int,
        val graphic: Int?,
        val sharedAccuracy: Boolean = false,
        val defenceStyle: StyleType = StyleType.SLASH,
    )

    private val puncture = Mechanics("puncture", "https://oldschool.runescape.wiki/w/Dragon_dagger", 25, 1.15,
        Anims.DRAGON_DAGGER_SPECIAL, Gfx.DRAGON_DAGGER_SPECIAL)

    internal class Row(private val fields: List<String>) {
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
