package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.bosses.guardians.GuardiansFight
import gg.rsmod.plugins.content.bosses.sire.AbyssalSireFight
import gg.rsmod.plugins.content.bosses.smokedevil.SmokeDevilDungeon
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster
import gg.rsmod.plugins.content.unlocks.UnlockNpcRewards

/** Existing bosses only. Wiki Boss Slayer oldid15412874: one weighted category, uniform boss roll, chosen quantity, 5000 bonus XP. */
object SlayerBossTasks {
    val PENDING = AttributeKey<Boolean>(persistenceKey = "slayer_boss_pending_amount")
    data class Task(val assignment: SlayerAssignment, val names: Set<String>, val quest: String? = null,
        val skill: Int? = null, val level: Int = 1, val godWars: Boolean = false, val unlocked: (Player) -> Boolean = { true }) {
        val amount: IntRange get() = 3..if (assignment == SlayerAssignment.BARROWS_BROTHERS) 36 else 35
        fun available(player: Player): Boolean = unlocked(player) && (quest == null || QuestStatus.isCompleted(player, quest)) &&
            (skill == null || player.skills.getMaxLevel(skill) >= level) &&
            (!godWars || maxOf(player.skills.getMaxLevel(Skills.STRENGTH), player.skills.getMaxLevel(Skills.AGILITY)) >= 60)
    }
    private fun task(a: SlayerAssignment, vararg names: String, quest: String? = null, skill: Int? = null, level: Int = 1, godWars: Boolean = false) =
        Task(a, names.map { it.lowercase() }.toSet(), quest, skill, level, godWars)
    val tasks = listOf(
        task(SlayerAssignment.KING_BLACK_DRAGON, "King Black Dragon", quest = "Dragon Slayer"),
        task(SlayerAssignment.KALPHITE_QUEEN, "Kalphite Queen"),
        task(SlayerAssignment.DAGANNOTH_KINGS, "Dagannoth Rex", "Dagannoth Prime", "Dagannoth Supreme"),
        task(SlayerAssignment.GIANT_MOLE, "Giant Mole"),
        task(SlayerAssignment.BARROWS_BROTHERS, "Ahrim the Blighted", "Dharok the Wretched", "Guthan the Infested", "Karil the Tainted", "Torag the Corrupted", "Verac the Defiled", "Akrisae the Doomed", quest = "Priest in Peril"),
        task(SlayerAssignment.COMMANDER_ZILYANA, "Commander Zilyana", quest = "Death Plateau", skill = Skills.AGILITY, level = 70, godWars = true),
        task(SlayerAssignment.GENERAL_GRAARDOR, "General Graardor", quest = "Death Plateau", skill = Skills.STRENGTH, level = 70, godWars = true),
        task(SlayerAssignment.KRIL_TSUTSAROTH, "K'ril Tsutsaroth", quest = "Death Plateau", skill = Skills.CONSTITUTION, level = 70, godWars = true),
        task(SlayerAssignment.KREEARRA, "Kree'arra", quest = "Death Plateau", skill = Skills.RANGED, level = 70, godWars = true),
        task(SlayerAssignment.ALCHEMICAL_HYDRA, "Alchemical Hydra", skill = Skills.SLAYER, level = 95),
    ) + listOfNotNull(
        // Wiki Boss Slayer: Cerberus 91 and the Kraken 87 Slayer; Zulrah needs Regicide, Vorkath Dragon Slayer II. Only once they are in the game.
        task(SlayerAssignment.CERBERUS, "Cerberus", skill = Skills.SLAYER, level = 91).takeIf { BossIds.npc(5862) != null },
        task(SlayerAssignment.KRAKEN, "Kraken", skill = Skills.SLAYER, level = 87).takeIf { BossIds.npc(494) != null },
        task(SlayerAssignment.ZULRAH, "Zulrah", quest = "Regicide").takeIf { BossIds.npc(2042) != null },
        task(SlayerAssignment.VORKATH, "Vorkath").copy(unlocked = { it.attr[UnlockNpcRewards.DRAGON_SLAYER_II_UNLOCKED] == true }).takeIf { BossIds.npc(8061) != null },
        // The kill of the Grotesque Guardians is Dusk's.
        task(SlayerAssignment.ABYSSAL_SIRE, "Abyssal Sire", skill = Skills.SLAYER, level = 85).takeIf { BossIds.npc(AbyssalSireFight.NPC_SLEEPING) != null },
        task(SlayerAssignment.GROTESQUE_GUARDIANS, "Dusk", quest = "Priest in Peril", skill = Skills.SLAYER, level = 75)
            .copy(unlocked = { it.attr[GuardiansFight.UNLOCKED] == true }).takeIf { BossIds.npc(GuardiansFight.NPC_DUSK) != null },
        task(SlayerAssignment.SARACHNIS, "Sarachnis"),
        task(SlayerAssignment.THERMONUCLEAR_SMOKE_DEVIL, "Thermonuclear smoke devil", skill = Skills.SLAYER, level = 93)
            .takeIf { BossIds.npc(SmokeDevilDungeon.NPC_THERMY) != null },
    ) + Krystilia.BOSS_TASKS.map { Task(it.assignment, it.names) }

    fun current(player: Player): Task? = tasks.firstOrNull { it.assignment == player.getSlayerAssignment() }
    /** With a [master]: OSRS Wiki, Konar "is the only one who can assign the Alchemical Hydra boss task". */
    fun eligible(player: Player, master: SlayerMaster? = null): List<Task> =
        if (player.attr[Krystilia.BOSSES] != true) emptyList()
        else tasks.filter { it.available(player) && (master == null || master == SlayerMaster.KONAR || it.assignment != SlayerAssignment.ALCHEMICAL_HYDRA) }
    fun matches(assignment: SlayerAssignment, npc: Npc): Boolean = tasks.firstOrNull { it.assignment == assignment }?.names?.contains(npc.def.name.lowercase()) == true
    fun reserve(player: Player, master: SlayerMaster, task: Task, cost: Int): Boolean {
        if (cost < 0 || player.attr.has(SLAYER_ASSIGNMENT) || !SlayerTasks.canUse(player, master) || task !in eligible(player, master)) return false
        if (player.attr.has(SlayerPartners.PARTNER)) return false
        if (master !in gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable.BOSS_MASTERS) return false
        if (!player.subtractSlayerPoints(cost)) return false
        player.attr[SLAYER_ASSIGNMENT] = task.assignment.identifier
        player.attr[SLAYER_PREVIOUS_TASK] = task.assignment.identifier
        player.attr[SLAYER_MASTER] = master.id
        player.attr[SLAYER_AMOUNT] = 0
        player.attr[PENDING] = true
        player.attr.remove(Krystilia.TASK)
        player.attr.remove(Konar.AREA)
        return true
    }
    fun finish(player: Player, amount: Int): Boolean {
        val task = current(player) ?: return false
        if (player.attr[PENDING] != true || amount !in task.amount) return false
        player.attr[SLAYER_AMOUNT] = amount
        player.attr.remove(PENDING)
        return true
    }
}
