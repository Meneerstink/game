package gg.rsmod.plugins.content.skills.slayer.data

import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Requirement
import gg.rsmod.plugins.content.quests.QuestList
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.content.skills.slayer.Konar
import gg.rsmod.plugins.content.skills.slayer.Krystilia
import gg.rsmod.plugins.content.skills.slayer.SlayerBlocks
import gg.rsmod.plugins.content.skills.slayer.SlayerBossTasks
import gg.rsmod.plugins.content.skills.slayer.SlayerPartners
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment

/** Values from the revision-pinned Wiki tables in docs/SLAYER99/sources. No cache or monster stat writes. */
object SlayerTaskTable {
    private fun rows(name: String): List<List<String>> = checkNotNull(javaClass.getResourceAsStream("/slayer99/$name.tsv")) {
        "Missing Slayer task resource: $name"
    }.bufferedReader().useLines { lines -> lines.drop(1).filter { it.isNotBlank() }.map { it.split('\t') }.toList() }

    private fun range(text: String): IntRange = text.split('-').let { it[0].toInt()..it[1].toInt() }

    val variants: Map<SlayerAssignment, Set<String>> by lazy {
        rows("variants").associate { SlayerAssignment.valueOf(it[0]) to it[1].split('|').toSet() }
    }

    private val tables: Map<String, List<Assignment>> by lazy {
        rows("tasks").groupBy { it[0] }.mapValues { (_, rows) -> rows.map { c ->
            Assignment(
                assignment = SlayerAssignment.valueOf(c[1]), amount = c[2].toInt()..c[3].toInt(), weight = c[4].toDouble(),
                extendedAmount = c[5].takeIf { it.isNotEmpty() }?.let(::range),
                requirement = listOf(TableRequirement(c[6].toInt(), c[7].toInt(), c[8], c[9], c[10], c[11], c[12])),
            )
        } }
    }

    /** Wiki "Like a Boss": Konar, Duradel, Nieve (our Sumona) and Krystilia assign bosses. */
    val BOSS_MASTERS = listOf(SlayerMaster.DURADEL, SlayerMaster.LAPALOK, SlayerMaster.KURADAL, SlayerMaster.SUMONA, SlayerMaster.KONAR)

    fun forName(name: String): List<Assignment> = tables[name.uppercase()].orEmpty()

    private val bossCategory by lazy { Assignment(SlayerAssignment.BOSS, 3..35, weight = 12.0,
        requirement = listOf(object : Requirement {
            override fun hasRequirement(player: Player): Boolean = SlayerBossTasks.eligible(player).isNotEmpty()
        })) }

    fun forMaster(master: SlayerMaster): List<Assignment>? {
        val base = when (master) {
            SlayerMaster.KURADAL, SlayerMaster.LAPALOK -> tables["DURADEL"]
            // Sumona (combat 85, between Chaeldar and Duradel) is our Nieve: she had no table and so never gave a task.
            SlayerMaster.SUMONA -> tables["NIEVE"]
            else -> tables[master.name]
        } ?: return null
        return when (master) {
            SlayerMaster.KONAR -> base + bossCategory.copy(weight = 8.0) // OSRS Wiki, her assignment table
            in BOSS_MASTERS -> base + bossCategory
            else -> base
        }
    }

    fun eligible(player: Player, master: SlayerMaster): List<Assignment> =
        SlayerPartners.filter(player, slayerData.getAssignmentsForMaster(master).filter { a ->
            a.assignment.identifier !in SlayerBlocks.tasks(player, master.id) &&
                a.requirement.all { it.hasRequirement(player) } && (a.questRequirement?.hasRequirement(player) != false) &&
                (master != SlayerMaster.KONAR || Konar.offers(player, a.assignment))
        })

    fun physicalRequirements(player: Player, assignment: Assignment): Boolean = assignment.requirement.all { requirement ->
        if (requirement is TableRequirement) requirement.check(player, ignoreUnlock = true) else requirement.hasRequirement(player)
    } && assignment.questRequirement?.hasRequirement(player) != false

    fun amount(player: Player, assignment: Assignment, master: SlayerMaster): IntRange =
        if (assignment.assignment.identifier in player.attr[Krystilia.EXTENDED].orEmpty() && assignment.extendedAmount != null) assignment.extendedAmount
        else assignment.amount.takeUnless { it == 0..0 } ?: master.defaultAmount

    /** Exact category membership, including bulk definitions without a single primary assignment. */
    fun matches(assignment: SlayerAssignment, npc: Npc): Boolean {
        if (gg.rsmod.plugins.content.skills.summoning.FamiliarAudio.isFamiliarNpc(npc.id) || gg.rsmod.plugins.content.skills.summoning.BarrowsPets.canFight(npc.id)) return false
        return npc.combatDef.slayerAssignment == assignment || npc.def.name.lowercase() in variants[assignment].orEmpty() || SlayerBossTasks.matches(assignment, npc)
    }

    fun matches(player: Player, npc: Npc): Boolean {
        if ((player.attr[SLAYER_AMOUNT] ?: 0) <= 0) return false
        if (gg.rsmod.plugins.content.skills.slayer.SlayerJad.active(player)) return gg.rsmod.plugins.content.skills.slayer.SlayerJad.matches(player, npc)
        if (player.attr[Krystilia.TASK] == true) return Krystilia.matches(player, npc)
        return player.getSlayerAssignment()?.let { matches(it, npc) } == true && Konar.counts(player, npc)
    }

    private class TableRequirement(
        val slayer: Int, val combat: Int, val skills: String, val quests: String,
        val questMode: String, val questOp: String, val unlock: String,
    ) : Requirement {
        override fun hasRequirement(player: Player): Boolean = check(player, ignoreUnlock = false)
        fun check(player: Player, ignoreUnlock: Boolean): Boolean {
            if (player.skills.getMaxLevel(Skills.SLAYER) < slayer || player.combatLevel < combat) return false
            if (skills.isNotEmpty() && skills.split(';').any { pair ->
                    val (name, level) = pair.split('=')
                    player.skills.getMaxLevel(Skills::class.java.getField(name).getInt(null)) < level.toInt()
                }) return false
            if (quests.isNotEmpty()) {
                val done = quests.split('|').map { name ->
                    val quest = QuestList.ENTRIES.first { it.name == name }
                    val state = QuestStatus.state(player, quest.slot)
                    if (questMode == "started") state != QuestStatus.State.NOT_STARTED else state == QuestStatus.State.COMPLETED
                }
                if (if (questOp == "or") done.none { it } else done.any { !it }) return false
            }
            if (!ignoreUnlock && unlock.isNotEmpty() && player.attr[unlockKey(unlock)] != true) return false
            if (slayer == 63 && maxOf(player.skills.getMaxLevel(Skills.AGILITY), player.skills.getMaxLevel(Skills.STRENGTH)) < 60) return false
            return true
        }
    }

    private val taskUnlocks = mutableMapOf<String, AttributeKey<Boolean>>()
    fun unlockKey(name: String): AttributeKey<Boolean> = when (name) {
        "Watch the Birdie" -> Krystilia.AVIANSIES
        "Like a Boss" -> Krystilia.BOSSES
        else -> taskUnlocks.getOrPut(name) { AttributeKey(persistenceKey = "slayer_unlock_" + name.lowercase().replace(' ', '_')) }
    }
}
