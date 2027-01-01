package gg.rsmod.plugins.content.items.store

import gg.rsmod.game.model.Trace
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.messageBox
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.items.lamps.ExperienceLamps
import gg.rsmod.plugins.content.items.lamps.LampInterfaceState
import gg.rsmod.plugins.content.items.lamps.LampUi
import gg.rsmod.plugins.content.items.store.StoreBoxConfig.Lamp
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestWorld
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlin.random.Random

/**
 * STORE-INHOUD-2912: the five experience lamps of the 78 Store. They use the skill window of every other lamp ([LampUi]); the amounts and
 * which skills count come from [StoreBoxConfig]. Exact experience, no XP rate, like every lamp here (N376).
 */
object StoreLamps {
    /** The day (UTC, epoch day) he last read a Deadman's Diary: once a day for the player, so two diaries simply last twice as long. */
    val DIARY_DAY = AttributeKey<Int>(persistenceKey = "store_diary_day")

    const val COMBAT_ONLY = "This one only works on a combat skill."
    const val SKILLING_ONLY = "This one only works on a skilling skill."
    const val READ_TODAY = "You have already read your diary today. The next page is for tomorrow."

    private val COMBAT =
        setOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE, Skills.CONSTITUTION, Skills.RANGED, Skills.MAGIC, Skills.PRAYER, Skills.SUMMONING)

    fun allowed(
        lamp: Lamp,
        skill: Int,
    ): Boolean =
        when (lamp.skills) {
            "combat" -> skill in COMBAT
            "skilling" -> skill !in COMBAT
            else -> true
        }

    /** The experience of one use, or null when a level lamp no longer works on this skill. */
    internal fun experience(
        lamp: Lamp,
        level: Int,
        xp: Double,
        random: Random,
    ): Double? {
        if (lamp.maxLevel > 0) return if (level > lamp.maxLevel) null else SkillSet.getXpForLevel(level + 1) - xp
        if (lamp.draw.isEmpty()) return lamp.xp.toDouble()
        var roll = random.nextInt(100)
        return lamp.draw.first { (chance, _) -> (roll < chance).also { roll -= chance } }.second.toDouble()
    }

    private fun today(): Int = LocalDate.now(ZoneOffset.UTC).toEpochDay().toInt()

    fun use(
        player: Player,
        item: Int,
    ) {
        val lamp = StoreBoxConfig.current?.lamps?.get(item) ?: return player.message(SHUT)
        if (lamp.days > 0 && player.attr[DIARY_DAY] == today()) return player.message(READ_TODAY)
        player.attr[LampInterfaceState.RUBBED_LAMP] = item
        LampUi.open(player)
    }

    /** The confirm button of the skill window; false when [item] is not one of these five. */
    fun confirm(
        player: Player,
        item: Int,
        skill: Int,
        random: Random = Random.Default,
        day: Int = today(),
        config: StoreBoxConfig? = StoreBoxConfig.current,
    ): Boolean {
        if (item !in StoreItems.LAMPS) return false
        val lamp = config?.lamps?.get(item)
        if (lamp == null) {
            player.message(SHUT)
            return true
        }
        if (!allowed(lamp, skill)) {
            player.queue { messageBox(if (lamp.skills == "combat") COMBAT_ONLY else SKILLING_ONLY) }
            return true
        }
        if (lamp.days > 0 && player.attr[DIARY_DAY] == day) {
            player.message(READ_TODAY)
            return true
        }
        val name = Skills.getSkillName(player.world, skill)
        val current = player.skills.getCurrentXp(skill)
        if (current >= SkillSet.MAX_XP) {
            player.queue { messageBox("Your $name cannot get any more experience.") }
            return true
        }
        val experience = experience(lamp, player.skills.getMaxLevel(skill), current, random)
        if (experience == null) {
            player.queue { messageBox("This only works on a skill up to and including level ${lamp.maxLevel}.") }
            return true
        }
        if (!takeOne(player, lamp)) return true
        if (lamp.days > 0) player.attr[DIARY_DAY] = day
        player.attr.remove(LampInterfaceState.RUBBED_LAMP)
        val gained = String.format(Locale.US, "%,d", ExperienceLamps.grant(player, skill, experience))
        lamp.sounds.forEachIndexed { i, sound -> player.playSound(sound, delay = i * SOUND_GAP) }
        if (experience >= lamp.broadcast) {
            val who = gg.rsmod.util.Misc.formatForDisplay(player.username)
            val line = "<col=${DeadmanChestWorld.BROADCAST_COLOUR}>$who got $gained $name experience out of ${StoreItems.ALL.getValue(item).first}!</col>"
            player.world.players.forEach { it.message(line) }
        }
        Trace.log(Trace.Cat.ITEM) { "store: ${player.username} used ${StoreItems.ALL.getValue(item).first}: $gained xp in $name" }
        player.persistNow()
        player.queue { messageBox("You have been awarded $gained $name experience!") }
        return true
    }

    /** Uses up the lamp, or one day of a diary; false when he does not hold it any more. */
    private fun takeOne(
        player: Player,
        lamp: Lamp,
    ): Boolean {
        val slot = player.inventory.rawItems.indexOfFirst { it?.id == lamp.item }
        if (slot < 0) return false
        val held = player.inventory[slot]!!
        val left = (held.attr[ItemAttribute.CHARGES] ?: lamp.days) - 1
        if (lamp.days > 0 && left > 0) {
            held.attr[ItemAttribute.CHARGES] = left
            player.message("Your diary has $left ${if (left == 1) "page" else "pages"} left.")
            return true
        }
        return player.inventory.remove(lamp.item, 1, assureFullRemoval = true, beginSlot = slot).hasSucceeded()
    }

    const val SHUT = "Nothing happens. Please try again later."

    /** Client ticks before the second sound, so the long ones do not play over each other. */
    private const val SOUND_GAP = 90
}
