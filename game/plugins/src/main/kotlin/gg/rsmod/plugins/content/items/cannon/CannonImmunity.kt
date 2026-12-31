package gg.rsmod.plugins.content.items.cannon

/**
 * Monsters the dwarf multicannon does not shoot at: "immunecannon = Yes" in their OSRS Wiki infobox (31-12-2026, matched on name and
 * combat level; work/run-3012n/cannon26.py). Without this list a cannon could be used on jellies, turoths, the God Wars spirituals and bosses.
 */
object CannonImmunity {
    val NPCS: Set<Int> =
        setOf(
            15106, // Akkha
            15334, // Assassin
            15109, // Ba-Ba
            14459, // Bee Swarm
            13453, // Cruor
            15566, 15567, 15568, 15569, 15570, 15571, // Demonic gorilla
            14448, 15232, // Derwen
            999, // Doomion
            15134, // Elidinis' Warden
            8324, 8325, 8326, 8327, // Elite Black Knight
            8320, 8321, 8322, 8323, // Elite Dark Mage
            8316, 8317, 8318, 8319, // Elite Dark Ranger
            8312, 8313, 8314, 8315, // Elite Dark Warrior
            15333, // Evelot
            13451, // Fumus
            13454, // Glacies
            206, 4257, 4258, 4259, 4260, // Guard
            1000, // Holthion
            14461, // Jaguar warrior
            1637, 1638, 1639, 1640, 1641, 1642, 7459, 7460, 8599, 8617, 10699, // Jelly
            14447, 15231, // Justiciar Zachariah
            15119, // Kephri
            15521, // Kraken
            15338, // Monstrous Basilisk
            15389, // Monstrous basilisk
            13447, 13448, 13449, 13450, // Nex
            998, // Othainian
            14470, // Pestilent Bloat
            14446, 15233, // Porazdir
            205, // Salarin the Twisted
            15629, 15802, // Sand Crab
            989, // Sir Carl
            988, // Sir Jerro
            6221, 6231, 6257, 6278, // Spiritual mage
            6220, 6230, 6256, 6276, // Spiritual ranger
            6219, 6229, 6255, 6277, // Spiritual warrior
            15336, // Strange Creature
            7711, // Temple guardian
            15340, // The Jormungand
            8349, 8350, 8351, 8352, 8353, 8354, 8355, 8356, 8357, 8358, 8359, 8360, 8361, 8362, 8363, 8364, 8365, 8366, // Tormented demon
            15135, // Tumeken's Warden
            1623, 1626, 1627, 1628, // Turoth
            15339, // Typhor
            13452, // Umbra
            15511, // Vorkath
            4805, 4806, 4813, 4814, 4817, 4818, 4825, 4826, 4829, 4830, 4833, 4834, 4837, 4838, 4841, 4842, 4847, 4848, 4849, 4850, 4851, 4852, 7606, 7607, 7614, 7615, 7618, 7619, 7626, 7627, 7631, 7634, 7682, 7683, 7691, 7692, 7695, 7696, 7699, 7700, 7703, 7704, 14046, 14047, 14049, 14050, // Vyrewatch
            15126, // Zebak
            15512, // Zombified Spawn
        )

    fun isImmune(npc: Int): Boolean = npc in NPCS
}
