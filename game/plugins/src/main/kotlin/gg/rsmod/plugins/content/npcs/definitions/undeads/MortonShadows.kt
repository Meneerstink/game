package gg.rsmod.plugins.content.npcs.definitions.undeads

/**
 * NPC-ZONDER-ANIMATIE-1312/03-04: the Mort'ton Shadows (Loar/Phrin/Riyl/Asyn/Fiyr Shadow 1240/1243/1245/1247/1249) have no
 * attack, block or death sequence of their own (OSRS gameval SHADESHADOW_* = walk 1289, ready 1290, sink 1291, rise 1292 only;
 * Darkan npcAnimations.txt: 1240 -> [1289, 1290, 1292]). In combat the shadow becomes its Shade (id + 1) and fights with the
 * shade's sequences; out of combat it sinks back into a shadow with full hitpoints.
 * Taken over from Darkan world-server-dev Shade.java:83-89 (processNPC: `if (getId() == baseId && inCombat(10000))
 * { transformIntoNPC(baseId + 1); anim(1288); } else if (getId() != baseId && !inCombat(10000)) { transformIntoNPC(baseId);
 * resetHP(); }`). The temple-wall part of Shade.java (Shades of Mort'ton repair minigame) is not ported here.
 */
object MortonShadows {
    /** Shadow id -> its Shade (Darkan baseId + 1; 667 cache: 1241 Loar Shade, 1244 Phrin Shade, ...). */
    val SHADE_OF: Map<Int, Int> = mapOf(1240 to 1241, 1243 to 1244, 1245 to 1246, 1247 to 1248, 1249 to 1250)

    /** OSRS gameval SHADE_RISE = 1288 (Darkan anim(1288) on the transform). */
    const val ANIM_RISE = 1288

    /** Darkan inCombat(10000): 10 s without attacking or being attacked = out of combat (17 ticks = 10.2 s). */
    const val OUT_OF_COMBAT_TICKS = 17

    enum class Step { NONE, BECOME_SHADE, BECOME_SHADOW }

    /**
     * [transformed] = the npc shows its shade now; [lastCombatTick] = last tick it attacked or was attacked (-1 = never).
     */
    fun step(transformed: Boolean, lastCombatTick: Int, now: Int): Step {
        val inCombat = lastCombatTick >= 0 && now - lastCombatTick < OUT_OF_COMBAT_TICKS
        return when {
            !transformed && inCombat -> Step.BECOME_SHADE
            transformed && !inCombat -> Step.BECOME_SHADOW
            else -> Step.NONE
        }
    }
}
