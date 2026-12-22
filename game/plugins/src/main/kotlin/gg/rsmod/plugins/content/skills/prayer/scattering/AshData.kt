package gg.rsmod.plugins.content.skills.prayer.scattering

import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.cfg.Items

enum class AshData(
    val ash: Int,
    val gfx: Int,
    val experience: Double,
) {
    IMPIOUS_ASHES(ash = Items.IMPIOUS_ASHES, gfx = Gfx.SCATTER_IMPIOUS_ASHES, experience = 4.0),
    ACCURSED_ASHES(ash = Items.ACCURSED_ASHES, gfx = Gfx.SCATTER_ACCURSED_ASHES, experience = 12.5),
    INFERNAL_ASHES(ash = Items.INFERNAL_ASHES, gfx = Gfx.SCATTER_INFERNAL_ASHES, experience = 62.5),
    OSRS_INFERNAL_ASHES(ash = Items.INFERNAL_ASHES_22312, gfx = Gfx.SCATTER_INFERNAL_ASHES, experience = 110.0),
    // DROPS-OSRS-DIFF-REST2/02: XP from Tarnish AshData.java:9,11 / Zenyte Bones.java:50,52 (OSRS Wiki: Vile 25, Abyssal 85).
    VILE_ASHES(ash = Items.VILE_ASHES, gfx = Gfx.SCATTER_ACCURSED_ASHES, experience = 25.0),
    ABYSSAL_ASHES(ash = Items.ABYSSAL_ASHES, gfx = Gfx.SCATTER_INFERNAL_ASHES, experience = 85.0),
    // DROPS-ASHES-REST-1712 (18-12): XP from Tarnish AshData.java:7,9 (Fiendish 10, Malicious 65; OSRS Wiki).
    FIENDISH_ASHES(ash = Items.FIENDISH_ASHES, gfx = Gfx.SCATTER_IMPIOUS_ASHES, experience = 10.0),
    MALICIOUS_ASHES(ash = Items.MALICIOUS_ASHES, gfx = Gfx.SCATTER_INFERNAL_ASHES, experience = 65.0),
    ;

    companion object {
        val values = enumValues<AshData>()
        val ashDefinitions = values.associateBy { it.ash }
    }
}
