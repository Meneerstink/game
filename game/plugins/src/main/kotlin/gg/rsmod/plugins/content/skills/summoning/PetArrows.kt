package gg.rsmod.plugins.content.skills.summoning

/**
 * GEARPETS-BOOG-ANIMATIE (owner 2026-12-28: "de pijl wordt te hoog afgevuurd"): the arrow on the string of the Bow of Faerdhinen moves up and
 * forward with the draw of a full-size man - 61 up and 81 forward whatever height it is sent at - so beside a pet it hung at his head and past his
 * bow. These are the same graphics drawn at 80/128, the size of the pets ([BarrowsPets.PET_SCALE]), made by tools/importer/PetArrowTool.
 */
object PetArrows {
    const val PLAIN = 3685
    const val IORWERTH = 3686
    const val TRAHAEARN = 3687
    const val CADARN = 3688
    const val CRWYS = 3689
    const val AMLODD = 3690

    /** Knockout Bob comes and goes with the light of Sap Warrior (2214), Death comes with that of Berserker (2266). */
    const val SAP_WARRIOR = 3719

    /** The puff of smoke of the Bank Robber (86) and the ghostly cow around Cow1337 (OSRS 3603, here 3718). */
    const val SMOKE = 3721
    const val COW = 3722

    /**
     * SPELER-20261228-1 (owner 2026-12-28: "elke range en mage combat pet controleren ... omdat de pets klein zijn"): every other graphic a pet
     * shows on himself is made for a man too - a swing past his blade, a cast above his head. The same graphic at the pet's size, by its own id.
     */
    private val SMALL =
        mapOf(
            // The Judgement (drawn at the gnome's 65/128), Sever, Puncture, Power of Death, Concentrated Shot, the Voidwaker.
            2113 to 3691, 2118 to 3692, 252 to 3693, 2982 to 3694, 3000 to 3695, 3006 to 3698,
            // The Hand cannon's shot and its aimed one; the casts of the Witch, Zuriel and Ahrim; Ice Blitz; Guthan's healing.
            2138 to 3696, 2141 to 3697, 3151 to 3699, 1853 to 3700, 366 to 3701, 398 to 3702, 3075 to 3703,
            // The Powershot, the Snapshot, Turmoil; Healing Blade and Ice Cleave beside a bird.
            250 to 3704, 256 to 3705, 2226 to 3706, 2109 to 3707, 1221 to 3708,
            // GEKKEPETS-2912: Quick Smash of the Bank Robber, Fire Blast of the penguin.
            340 to 3716, 3113 to 3717,
            // PETS-TIERS-3012: Sap Warrior, Berserker.
            2214 to SAP_WARRIOR, 2266 to 3720, 86 to SMOKE, 3718 to COW,
            // Deflect Magic, Missiles and Melee of the Witch.
            2228 to 3723, 2229 to 3724, 2230 to 3725,
        )

    /** The graphic a pet shows for [graphic]. */
    fun onPet(graphic: Int): Int = SMALL[graphic] ?: graphic

    /** The copies of tools/importer/PetArrowTool, for its test: source to copy. */
    val copies: Map<Int, Int> get() = SMALL
}
