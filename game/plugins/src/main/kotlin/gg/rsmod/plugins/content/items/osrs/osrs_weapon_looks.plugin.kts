package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.RenderAnimations

/*
 * OSRS-IMPORT: imported weapons whose stand / walk / run sequences are their own in OSRS (OsrsBas, built by OsrsBasImportTool). The
 * appearance block reads RenderAnimations before the item's cache param 644.
 */
RenderAnimations.register(OsrsBas.BALLISTA, Items.HEAVY_BALLISTA, Items.HEAVY_BALLISTA_OR, Items.LIGHT_BALLISTA)
RenderAnimations.register(OsrsBas.VENATOR_BOW, Items.VENATOR_BOW, Items.VENATOR_BOW_UNCHARGED)
RenderAnimations.register(OsrsBas.ABYSSAL_DAGGER, *AbyssalDagger.IDS)
RenderAnimations.register(OsrsBas.GODSWORD, *OsrsWeaponLooks.OSRS_GODSWORDS)
RenderAnimations.register(OsrsBas.NIGHTMARE_STAFF, *OsrsWeaponLooks.NIGHTMARE_STAVES)
RenderAnimations.register(OsrsBas.ZAMORAK_SPEAR, Items.BLUE_MOON_SPEAR)
RenderAnimations.register(OsrsBas.COLOSSAL_BLADE, Items.COLOSSAL_BLADE)
// SPELER-20261230-5 (owner: "holy scythe of vitur wordt niet goed vastgehouden ... vermoedelijk zijn er meer wapens met deze issue"): every
// imported weapon compared with OSRS (tools/cache667/holdcheck.py). The scythes stood in the 667 scythe set, the others in the unarmed set.
RenderAnimations.register(
    OsrsBas.SCYTHE_OF_VITUR,
    *OsrsMeleeWeapons.SCYTHE_UNCHARGED_FOR.flatMap { listOf(it.key, it.value) }.toIntArray(),
    Items.DMM2_CORRUPTED_SCYTHE_OF_VITUR_OSRS_28543,
    Items.DMM2_CORRUPTED_SCYTHE_OF_VITUR_UNCHARGED_OSRS_28545,
)
RenderAnimations.register(OsrsBas.CHAINMACE, Items.VIGGORAS_CHAINMACE, Items.VIGGORAS_CHAINMACE_U, Items.URSINE_CHAINMACE, Items.URSINE_CHAINMACE_U)
RenderAnimations.register(131, 25345, 25347, 25349, 25351, 25353) // the five Kourend banners, as the Saradomin and Zamorak banner (1421 / 1422 / 1427)
RenderAnimations.register(28, 23638, 24956, 25416) // Dragon cane, Starter staff, Staff of Bob the Cat: the staff set (813 / 1205 / 1210)
RenderAnimations.register(OsrsBas.GODSWORD, 25300) // Large spade
RenderAnimations.register(124, 23634) // Gilded spade, as the gilded 2h sword
RenderAnimations.register(2769, 25299) // Heavy casket: carried like the Giant present
// N630 (17-11): the Keris partisan stands with the partisan UPRIGHT beside the body, arm down (OSRS video howgood.mp4 8 s) = exactly the
// staff stance (render 28 = Staff of air param 644; screens\N630\stance-compare2.png); the RuneLite replacer set "Spear" (item 25979)
// confirms stand 813 / walk 1205 / run 1210 = the staff pose set. The ToA import has no param 644 -> default stance held it diagonally.
RenderAnimations.register(28, *OsrsWeaponLooks.kerisIds().toIntArray())
// N537-HOUDING (25-11): the Corrupted / Deadman weapon variants hold their weapon like the base weapon (OSRS gives a variant the base
// weapon's stance); the imports had no param 644 and stood in the unarmed set 1426. Same BAS as the base item (667 param 644 or the
// OsrsBas override above); checked man + woman next to the Wiki equipped images (work\claude-scripts\n537\fixh).
RenderAnimations.register(1582, Items.DMM2_CORRUPTED_VOIDWAKER_OSRS_28531, Items.DMM2_VOIDWAKER_DEADMAN_OSRS_29607)
RenderAnimations.register(OsrsBas.GODSWORD, Items.DMM2_CORRUPTED_ARMADYL_GODSWORD_OSRS_28537, Items.DMM2_ARMADYL_GODSWORD_DEADMAN_OSRS_29605)
// TUMEKEN-HOUDING/02: OSRS holds the shadow upright in front (TOA_SOT_READY), charged + uncharged, ToA and corrupted.
RenderAnimations.register(
    OsrsBas.TUMEKEN_SHADOW,
    *listOfNotNull(
        gg.rsmod.plugins.content.activity.toa.ToaIds.item(27275),
        gg.rsmod.plugins.content.activity.toa.ToaIds.item(27277),
    ).toIntArray(),
    Items.DMM2_CORRUPTED_TUMEKEN_S_SHADOW_OSRS_28547,
    Items.DMM2_CORRUPTED_TUMEKEN_S_SHADOW_UNCHARGED_OSRS_28549,
)
RenderAnimations.register(303, Items.DMM2_CORRUPTED_DARK_BOW_OSRS_29599, Items.DMM2_DARK_BOW_DEADMAN_OSRS_29611)
RenderAnimations.register(
    OsrsBas.NIGHTMARE_STAFF,
    Items.DMM2_CORRUPTED_VOLATILE_NIGHTMARE_STAFF_OSRS_29602,
    Items.DMM2_VOLATILE_NIGHTMARE_STAFF_DEADMAN_OSRS_29609,
)

/*
 * OSRS-ONTBREKEND-2012/11: an ornamented weapon (whip (or), claws (or), tridents (o), ...) stands, walks and runs like its base (OSRS
 * Wiki: purely cosmetic). The imported (or) entries carry no 667 render param 644, so they take the base's: its registered set, else
 * its param 644. Elder maul (or) follows the CoX maul (BAS 2530, cox_raid.plugin.kts).
 */
OsrsOrnaments2012.BASE_OF.forEach { (ornamented, base) ->
    if (world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, ornamented).params.get(644) != null) return@forEach
    val bas = if (base == OsrsOrnaments2012.ELDER_MAUL) 2530
        else RenderAnimations.forWeapon(base) ?: world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, base).params.get(644) as? Int
    bas?.let { RenderAnimations.register(it, ornamented) }
}
