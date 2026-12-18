package gg.rsmod.plugins.content.skills.crafting.other

import gg.rsmod.plugins.api.cfg.Items

/**
 * DONORS-HERCONTROLE-ALLES-1712 (crafting): chisel on a blamish shell -> snelm.
 * Donor 2009scape SnelmCraftPlugin.java (Crafting 15, 32.5 xp, "You craft the shell into a helmet.")
 * + Friendscape Crafting.kt crafting_snelm_*. Round shells 3345-3353, pointed shells 3355-3361.
 */
object SnelmData {
    const val LEVEL = 15
    const val EXPERIENCE = 32.5
    const val DONE = "You craft the shell into a helmet."
    const val TOO_LOW = "You need a Crafting level of at least 15 in order to do this."

    val SHELL_TO_SNELM: Map<Int, Int> =
        linkedMapOf(
            Items.BLAMISH_MYRE_SHELL to Items.MYRE_SNELM,
            Items.BLAMISH_RED_SHELL to Items.BLOODNTAR_SNELM,
            Items.BLAMISH_OCHRE_SHELL to Items.OCHRE_SNELM,
            Items.BLAMISH_BLUE_SHELL to Items.BRUISE_BLUE_SNELM,
            Items.BLAMISH_BARK_SHELL to Items.BROKEN_BARK_SNELM,
            Items.BLAMISH_MYRE_SHELL_3355 to Items.MYRE_SNELM_3337,
            Items.BLAMISH_RED_SHELL_3357 to Items.BLOODNTAR_SNELM_3339,
            Items.BLAMISH_OCHRE_SHELL_3359 to Items.OCHRE_SNELM_3341,
            Items.BLAMISH_BLUE_SHELL_3361 to Items.BRUISE_BLUE_SNELM_3343,
        )
}
