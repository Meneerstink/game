package gg.rsmod.plugins.content.skills.crafting.leather

data class LeatherItem(
    val resultItem: Int,
    val amountRequired: Int = 1,
    val levelRequired: Int,
    val experience: Double,
    /** D'hide shields: these nails ([NAILS_PER_ITEM] per shield) and a hammer are needed too. */
    val nails: Int? = null,
) {
    companion object {
        const val NAILS_PER_ITEM = 15
    }
}
