package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.content.skills.summoning.SkillingPets

/**
 * AUDIT-2612: the Ape Atoll Agility Course can be finished. Everybody fell off every obstacle, so the hard Western Provinces diary task
 * ("Complete a lap of the Ape Atoll agility course") could not be done by anyone. OSRS Wiki "Ape Atoll Agility Course": a small or medium
 * ninja monkey greegree is needed; 40, 40, 40, 60, 100 and 0 experience and 300 for the lap (580); the stepping stone and the last tree
 * never fail, the rest never from 75 Agility. Movements, animations and sounds: Void course/ApeAtoll.kt.
 * ADAPTED: the player is only shown as the ninja monkey (npc 1480) while he is on an obstacle.
 */
object ApeAtollCourse {
    val STAGE = AttributeKey<Int>()
    val GREEGREES = intArrayOf(Items.NINJA_MONKEY_GREEGREE, Items.NINJA_MONKEY_GREEGREE_4025)
    val XP = doubleArrayOf(40.0, 40.0, 40.0, 60.0, 100.0, 0.0)
    const val LAP_XP = 300.0
    const val EVENT = "lap:ape atoll"
    const val SAFE_LEVEL = 75
    const val MONKEY = 1480

    /** OSRS Wiki "Giant squirrel#Drop rates": 1 in 37,720 per lap (before the level part). */
    const val PET_BASE = 37_720

    const val RENDER_CLIMB = 739
    const val RENDER_SWING = 740
    const val RENDER_BARS = 1568
    const val ANIM_JUMP = 3481
    const val ANIM_BARS_JUMP = 3482
    const val ANIM_JUMP_OFF = 3484
    const val ANIM_CLIMB_TREE = 3487
    const val ANIM_SWING = 3488

    fun isNinja(player: Player): Boolean = player.equipment[EquipmentType.WEAPON.id]?.let { it.id in GREEGREES } == true

    /** The ninja monkey gets past obstacle [number] (1..6) this time. */
    fun passes(player: Player, number: Int): Boolean =
        isNinja(player) && (number == 1 || number == XP.size || agilitySuccessUntil(player, SAFE_LEVEL))

    /** Obstacle [number] is done: its experience and the stage; the last one in the right order ends the lap. */
    fun finished(player: Player, number: Int): Boolean {
        val xp = XP[number - 1]
        if (xp > 0) player.addXp(Skills.AGILITY, xp)
        if (number == 1) player.attr[STAGE] = 1 else player.advanceCourse(STAGE, number)
        if (number < XP.size) return false
        val lap = player.courseStage(STAGE) == XP.size
        player.attr[STAGE] = 0
        if (lap) {
            player.addXp(Skills.AGILITY, LAP_XP)
            SkillingPets.agilityLap(player, PET_BASE, EVENT)
        }
        return lap
    }

    /** [block] with the player shown as the ninja monkey; he is himself again however the task ends. */
    suspend fun QueueTask.asMonkey(player: Player, block: suspend QueueTask.() -> Unit) {
        val before = terminateAction
        terminateAction = {
            before?.invoke(this)
            player.setTransmogId(-1)
        }
        player.setTransmogId(MONKEY)
        try {
            block()
        } finally {
            player.setTransmogId(-1)
        }
    }
}
