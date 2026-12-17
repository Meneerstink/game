package gg.rsmod.plugins.content.magic.lunar

import gg.rsmod.plugins.content.magic.MagicSpells.on_magic_spell_button

/** N72/04 (17-12): the OSRS Lunar processing spells on 430:80..82 (cache: SpellbookCompletionCacheTool --lunar-processing).
 * Effects and messages follow Zenyte SpinFlax/TanLeather/RechargeDragonstone; Tan Leather op 2 "Setup" toggles
 * cowhide -> hard/soft leather like Zenyte TanLeather.java:31-35.
 */
on_magic_spell_button("Spin Flax") { LunarProcessingSpells.spin(player) }

on_magic_spell_button("Tan Leather") {
    if (player.getInteractingOption() == 2) {
        val hard = !LunarProcessingSpells.hardLeather(player)
        LunarProcessingSpells.setHardLeather(player, hard)
        player.message("You will now tan cowhides into ${if (hard) "hard leather" else "soft leather"}.")
        return@on_magic_spell_button
    }
    LunarProcessingSpells.tan(player)
}

on_magic_spell_button("Recharge Dragonstone") { LunarProcessingSpells.recharge(player) }
