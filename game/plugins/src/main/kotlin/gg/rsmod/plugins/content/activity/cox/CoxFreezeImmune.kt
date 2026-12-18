package gg.rsmod.plugins.content.activity.cox

/**
 * FREEZE-BEWEGING-GEREEDSCHAP/09: the CoX npcs that can never be frozen, overgenomen van the donor Zenyte (Near-Reality)
 * core/.../chambersofxeric/npc: IceDemon.java:204, JewelledCrab.java:103, Tekton.java:137, VasaNistirio.java:411 and
 * Vespula.java:259 all override isFreezeable() = false. OSRS npc ids (gameval NpcID); mapped to ours through [CoxIds.npc] and
 * registered in [gg.rsmod.plugins.api.ext.FREEZE_RESISTANT_NPCS] by cox_rooms.plugin.kts (Tekton also binds itself, TektonRoom).
 */
object CoxFreezeImmune {
    val OSRS: Set<Int> =
        setOf(
            7584, 7585, // Ice demon (RAIDS_ICEDEMON_NONCOMBAT / _COMBAT)
            7576, 7577, 7578, 7579, // Jewelled crabs (JewelledCrab WHITE/RED/GREEN/CYAN)
            7540, 7541, 7542, 7543, 7544, 7545, // Tekton (waiting .. hammering)
            7565, 7566, 7567, // Vasa Nistirio (dormant / walking / healing)
            7530, 7531, 7532, // Vespula (flying / enraged / walking)
        )

    /** Our npc ids for [OSRS]; npcs the CoX id table does not hold are skipped. */
    fun local(map: (Int) -> Int? = CoxIds::npc): Set<Int> = OSRS.mapNotNull(map).toSet()
}
