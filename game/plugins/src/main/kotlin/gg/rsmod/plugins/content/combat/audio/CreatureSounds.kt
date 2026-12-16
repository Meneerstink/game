package gg.rsmod.plugins.content.combat.audio

/**
 * LANCERING-TESTPLAN 31: combat sounds for creatures no donor row names. The ids are Jagex's own sound names
 * (reference/runelite/gameval/SoundEffectID.java, e.g. GNOME_ATTACK 453 / GNOME_HIT 455 / GNOME_DEATH 454); for the creatures
 * the table already covers (ogre, terrorbird, crocodile, wolf, troll) the same names give exactly the ids of those rows.
 * Only a slot that is still silent may be filled from here; an existing row always wins.
 */
object CreatureSounds {
    /** -1 = no sound known for that slot: it stays silent, never guessed. */
    data class Cue(val attack: Int, val hit: Int, val death: Int)

    private val byName: Map<String, Cue> =
        buildMap {
            fun put(attack: Int, hit: Int, death: Int, vararg names: String) = names.forEach { put(it, Cue(attack, hit, death)) }
            put(888, 883, 889, "vyrewatch", "vyrewatch guard") // VYREWATCH_VAMPIRE_*
            put(879, 884, 882, "vyrelord", "vyrelady", "vampyre juvinate") // VAMPIRE_*
            put(832, 834, 833, "warped terrorbird", "mounted terrorbird gnome") // TERRORBIRD_*
            put(469, 472, 471, "goblin", "hobgoblin", "revenant goblin", "revenant hobgoblin") // GOBLIN_*
            put(-1, 849, 866, "thrower troll") // TROLL_THROW_ROCK is absent from the 667 sound cache
            put(861, 849, 866, "mountain troll", "troll spectator", "undead troll", "kraka", "pee hat", "stick", "dad", "twig", "berry") // TROLL_*
            put(-1, 849, 866, "ice troll", "ice troll male", "ice troll female", "ice troll runt", "ice troll grunt") // shared troll hit and death; 2399 is absent from the 667 cache
            put(453, 455, 454, "gnome", "gnome troop", "gnome child", "gnome woman", "gnome guard") // GNOME_*
            put(909, 912, 911, "wolf", "ice wolf", "desert wolf", "big wolf", "jungle wolf") // WOLF_*
            put(605, 607, 606, "desert lizard", "cave lizard") // LIZARD_*
            put(306, 308, 307, "bird", "oomlie bird", "entrana firebird") // BIRD_*
            put(309, 311, 310, "seagull", "gull") // SEAGULL_*
            put(312, 314, 313, "mutated bloodveld") // BLOODVELD_*
            put(272, 275, 274, "aberrant spectre") // SPECTRE_*
            put(918, 923, 922, "zombie swab") // ZOMBIE_*
            put(359, 361, -1, "black chinchompa", "carnivorous chinchompa") // CHINCHOMPA_*
            put(3717, 3719, 3718, "wild dog", "revenant hellhound") // DOG_* (as our hellhound rows)
            put(838, 840, 839, "giant frog") // GIANT_TOAD_*
            put(842, 844, 843, "frog", "big frog", "plague frog") // TOAD_*
            put(386, 388, 387, "crocodile") // CROCODILE_*
            put(745, 747, 746, "loar shadow", "phrin shadow", "riyl shadow", "asyn shadow", "fiyr shadow") // SHADE_*
            put(369, 371, 370, "undead cow") // COW_*
            put(377, 379, 378, "skeletal hand") // HAND_*
            put(710, 713, 711, "warped rat") // RAT_*
            put(292, 294, 293, "warped bat") // BAT_*
            put(700, 702, 701, "bunny") // RABBIT_*
            put(449, 451, 450, "jogre", "ogre chieftain", "ogress", "ogress warrior", "ogress champion", "revenant cyclops", "revenant ork") // ogre, cyclops and ork rows
            put(534, 536, 535, "revenant imp") // IMP_*
            put(696, 698, 697, "revenant pyrefiend") // PYREFIEND_*
            put(400, 404, 403, "revenant demon") // DEMON_*
            put(389, 391, 390, "revenant dark beast") // DARK_BEAST_*
            put(408, 410, 409, "revenant dragon") // DRAGON_*
            put(-1, 789, 787, "ochre blamish snail", "blood blamish snail") // SNAIL_*
            put(3605, 3607, 3606, "poison spider") // BIG_SPIDER_*, as our poison spider row
            put(537, 539, 538, "kalphite guardian") // as our kalphite guardian row
            put(-1, 617, 616, "locust") // LOCUST_*
        }

    /** Attack sounds of human weapon swings by animation (BAXE_SLASH, MACE_CRUSH, STABSWORD_STAB). */
    val HUMAN_SWING = mapOf(395 to 2498, 401 to 2508, 412 to 2549)

    /** Human rig: these block or death animations. HUMAN_HIT 513 / HUMAN_DEATH 512, women FEMALE_HIT 506 / FEMALE_DEATH 505. */
    val HUMAN_BLOCK = setOf(403, 404, 410, 424, 425)
    val HUMAN_DEATH = setOf(836, 9055)

    fun forName(name: String): Cue? = byName[name.trim().lowercase()]

    fun names(): Set<String> = byName.keys

    fun cues(): Collection<Cue> = byName.values
}
