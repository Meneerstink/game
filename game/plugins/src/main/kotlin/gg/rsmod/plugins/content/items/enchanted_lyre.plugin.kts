package gg.rsmod.plugins.content.items

import gg.rsmod.plugins.content.quests.foundation.bracket.FremennikTrials

// DIARIES-OSRS 61-65: the charged lyres; the plain and the unnumbered one are played through The Fremennik Trials' plugin.
EnchantedLyre.CHARGED.forEach { lyre -> on_item_option(lyre, "Play") { player.queue { EnchantedLyre.play(this, lyre) } } }

// The altar: a lyre = the Fossegrimen talks; a noted fish or a raw bass = an offering for the permanent enchantment / the charmed one.
listOf(Items.LYRE, Items.ENCHANTED_LYRE, Items.RAW_BASS, Items.RAW_SHARK_NOTED, Items.RAW_MANTA_RAY_NOTED, Items.RAW_SEA_TURTLE_NOTED, Items.RAW_BASS_NOTED).forEach { item ->
    on_item_on_obj(obj = Objs.STRANGE_ALTAR, item = item) {
        if (FremennikTrials.isFinished(player)) player.queue { EnchantedLyre.talk(this) } else player.message("The Fossegrimen wants a fish, and a lyre to bless.")
    }
}
