package gg.rsmod.plugins.content.items.food

import gg.rsmod.plugins.api.cfg.Items

/** OSRS Wiki Pineapple, Fruit and Rotten apple: advertised Eat does not always mean edible. */
object InedibleFoods {
    val refusals = mapOf(
        Items.PINEAPPLE to "You can't eat it whole; maybe you should cut it up.",
        // OSRS Wiki Tenti pineapple: "Like ordinary pineapples, it has an 'Eat' option, but cannot be consumed whole".
        Items.TENTI_PINEAPPLE to "You can't eat it whole; maybe you should cut it up.",
        // OSRS Wiki Shrunk ogleroot.
        Items.SHRUNK_OGLEROOT to "You attempt to take a bite out of the ogleroot. It tastes vile and you immediately spit it out.",
        Items.WATERMELON to "You can't eat it whole; maybe you should cut it up.",
        // OSRS explicitly does NOT consume or damage the player here (N11 card's harmful-food assumption was incorrect).
        Items.ROTTEN_APPLE to "Nothing interesting happens.",
    )
}
