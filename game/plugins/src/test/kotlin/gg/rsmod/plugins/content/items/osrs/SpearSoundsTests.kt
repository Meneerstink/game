package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import kotlin.test.Test
import kotlin.test.assertEquals

/** HERC-SPEER-GELUID: donor scimgg coreAudioRules.ts OSRS captures (Zamorakian spear 11824, Dragon hunter lance 22978). */
class SpearSoundsTests {
    @Test
    fun `zamorakian spear plays the captured staff sounds`() {
        assertEquals(2562, OsrsWeaponSounds.melee(Items.ZAMORAKIAN_SPEAR, StyleType.STAB))
        assertEquals(2556, OsrsWeaponSounds.melee(Items.ZAMORAKIAN_SPEAR, StyleType.SLASH))
        assertEquals(2555, OsrsWeaponSounds.melee(Items.ZAMORAKIAN_SPEAR, StyleType.CRUSH))
    }

    @Test
    fun `dragon hunter lance plays the captured sounds`() {
        assertEquals(2562, OsrsWeaponSounds.melee(Items.DRAGON_HUNTER_LANCE, StyleType.STAB))
        assertEquals(2524, OsrsWeaponSounds.melee(Items.DRAGON_HUNTER_LANCE, StyleType.SLASH))
        assertEquals(2555, OsrsWeaponSounds.melee(Items.DRAGON_HUNTER_LANCE, StyleType.CRUSH))
    }

    @Test
    fun `plain spears keep the xrsps stabsword set`() {
        assertEquals(Sfx.STABSWORD_STAB, OsrsWeaponSounds.melee(Items.RUNE_SPEAR, StyleType.STAB))
        assertEquals(Sfx.STABSWORD_SLASH, OsrsWeaponSounds.melee(Items.DRAGON_SPEAR, StyleType.SLASH))
    }
}
