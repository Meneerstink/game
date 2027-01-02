package gg.rsmod.plugins.content.mechanics.objteleports

/**
 * Npcs that stand in the world with an option of a minigame or activity we do not have (owner klikvraag 31-12-2026: 'Nette melding').
 * Found with `optdump` on 01-01-2027: every option here answered "Nothing interesting happens". When the content is built, its row goes.
 */
object UnavailableNpcs {
    const val MINIGAME = "This minigame is not open yet."
    const val PATCH = "This farming patch is not available yet."
    const val OTHER = "This is not available yet."

    private val MINIGAMES: Map<Int, List<String>> = linkedMapOf(
        5029 to listOf("Get-rewards", "Reset-wave"), 5030 to listOf("Tutorial"), // Barbarian Assault
        2266 to listOf("Quick-start"), // Rogues' Den
        6070 to listOf("Exchange", "Quick-start"), 6073 to listOf("Check-gates"), // Puro-Puro
        4360 to listOf("Join-Crew"), 4361 to listOf("Join-Crew"), 4362 to listOf("Trade", "Join-Team"), 4363 to listOf("Catch"), // Trouble Brewing
        15816 to listOf("Help"), 15817 to listOf("Exchange"), 15819 to listOf("Check Scores"), 15998 to listOf("Talk"), // Wintertodt
        15681 to listOf("Rewards"), // Tithe Farm
        621 to listOf("Tackle"), 625 to listOf("Tackle"), 629 to listOf("Tackle"), 633 to listOf("Pass-to"), // Gnome Ball
        3103 to listOf("Trade-with"), // Mage Training Arena
        13619 to listOf("Claim-rewards", "Energise"), // All Fired Up
    )

    /** The gardeners of the Farming Guild and of the Kourend spirit tree: their patches do not grow here. */
    private val PATCHES: Map<Int, List<String>> = linkedMapOf(
        15634 to listOf("Pay"), 15860 to listOf("Pay (Fruit tree)"), 15861 to listOf("Pay (tree patch)"), 15862 to listOf("Pay"),
        15863 to listOf("Pay (Redwood tree)"), 15864 to listOf("Pay (Spirit tree)"), 15903 to listOf("Pay (Celastrus tree)"),
    )

    private val OTHERS: Map<Int, List<String>> = linkedMapOf(
        5049 to listOf("Fly"), 5064 to listOf("Fly"), 5066 to listOf("Fly"), // hot air balloons
        15305 to listOf("Set-difficulty"), 15770 to listOf("Spellbook"), 15787 to listOf("Collect"), 15897 to listOf("Collect"),
        15857 to listOf("Trade", "Get bird"), 5424 to listOf("Tuxedo-time"),
        7867 to listOf("Catch"), // the pirate impling of Rocking Out
        5787 to listOf("Buy-sphere"), 6400 to listOf("Buy-sphere"),
        // SPELER-20270102 (2-1-2027, the optall dump): the last npc options that did nothing. Every one belongs to a quest that is not in this world.
        2345 to listOf("Prod"), 2346 to listOf("Prod"), 2347 to listOf("Prod"), 2348 to listOf("Prod"), // Sheep Herder
        3472 to listOf("Board"), // the ogre boat of Zogre Flesh Eaters
        1015 to listOf("Take"), 3112 to listOf("Pickpocket"), // the iron pickaxe, Sandy
        6482 to listOf("Pickpocket"), 6483 to listOf("Pickpocket"), 6484 to listOf("Pickpocket"), 6485 to listOf("Pickpocket"),
        6486 to listOf("Pickpocket"), 6487 to listOf("Pickpocket"), 2123 to listOf("Pickpocket"), 2125 to listOf("Pickpocket"),
        1838 to listOf("Fire-into-rock"), 1214 to listOf("Pick"), 2795 to listOf("Sober-Up"), 1981 to listOf("Trade"),
        7740 to listOf("Search"), 7742 to listOf("Pick-up", "Stroke"), 3077 to listOf("Search"),
        14057 to listOf("Trade"), 14058 to listOf("Trade"), 14061 to listOf("Trade"), 14062 to listOf("Trade"), 14065 to listOf("Trade"), 14066 to listOf("Trade"),
        5895 to listOf("Inspect"), 5896 to listOf("Inspect"), 5897 to listOf("Inspect"), 4433 to listOf("Pick-pocket"),
        13620 to listOf("Claim-rewards", "Energise"), 2859 to listOf("Fish"), 7578 to listOf("Tuxedo-time"), 8074 to listOf("Information"),
    )

    val OPTIONS: Map<Int, List<String>> = MINIGAMES + PATCHES + OTHERS

    fun messageFor(npc: Int): String = when (npc) {
        in MINIGAMES -> MINIGAME
        in PATCHES -> PATCH
        else -> OTHER
    }
}
