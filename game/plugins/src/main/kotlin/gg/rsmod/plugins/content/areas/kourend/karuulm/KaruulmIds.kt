package gg.rsmod.plugins.content.areas.kourend.karuulm

/**
 * DONOR-2312-KOUREND-MONSTERS: local ids of the Karuulm Slayer Dungeon import (OSRS cache 2686), read from the apply logs of
 * OsrsNpcImportTool kourend-karuulm (tx-20261223-155708) and OsrsFxImportTool kourend-karuulm (tx-20261223-155934). Behind each id
 * its OSRS id; the names are the OSRS seq / synth names (Joshua-F osrs-dumps).
 */
object KaruulmIds {
    const val HYDRA = 15404 // 8609
    const val WYRM = 15405 // 8610 idle
    const val WYRM_ACTIVE = 15406 // 8611
    const val DRAKE = 15407 // 8612
    const val DRAKE_DEAD = 15408 // 8613
    const val SULPHUR_LIZARD = 15409 // 8614
    const val SHADOW_WYRM = 15411 // 10399, the attacking form
    const val GUARDIAN_DRAKE = 15412 // 10400
    const val GUARDIAN_DRAKE_DEAD = 15413 // 10401
    const val COLOSSAL_HYDRA = 15414 // 10402

    const val KAAL_KET_JOR = 15415 // 8602
    const val KAAL_MEJ_SAN = 15416 // 8603
    const val KAAL_XIL_DAR = 15417 // 8604
    const val TARFOL = 15418 // 8605
    const val KORMAR = 15419 // 8606
    const val GARBEK = 15420 // 8607
    const val ORRVOR = 15421 // 8608

    const val HYDRA_RANGED = 18087 // 8261 hydra_lesser_attack_ranged
    const val HYDRA_MAGIC = 18088 // 8262 hydra_lesser_attack_magic
    const val HYDRA_SPECIAL = 18089 // 8263 hydra_lesser_attack_special
    const val HYDRA_DEATH = 18090 // 8264
    const val WYRM_UP = 18091 // 8268 wyrm_transition_up
    const val WYRM_DOWN = 18092 // 8269 wyrm_transition_down
    const val WYRM_MELEE = 18093 // 8270
    const val WYRM_MAGIC = 18094 // 8271
    const val WYRM_DEATH = 18095 // 8272
    const val DRAKE_MELEE = 18096 // 8275
    const val DRAKE_RANGED = 18097 // 8276
    const val DRAKE_DEATH = 18098 // 8277 drake_death_01: the living form falls
    const val DRAKE_DEATH_DEAD_FORM = 18099 // 8278 drake_death_02: the dead form sinks
    const val LIZARD_MELEE = 15656 // 8283
    const val LIZARD_DEATH = 15657 // 8284
    const val COLOSSAL_RANGED = 18100 // 7008
    const val COLOSSAL_MAGIC = 18101 // 7010
    const val COLOSSAL_SPECIAL = 18102 // 8759
    const val COLOSSAL_DEATH = 18103 // 8760
    const val SHADOW_WYRM_UP = 18104 // 8761
    const val GUARDIAN_DRAKE_SMASH = 18105 // 8762 superior_drake_melee_special

    const val PROJ_WYRM = 3587 // 1634
    const val PROJ_DRAKE = 3589 // 1636
    const val PROJ_VOLCANIC = 3590 // 1637
    const val GFX_VOLCANIC_MISS = 3591 // 1638
    const val PROJ_POISON = 3592 // 1644
    const val GFX_POISON_SPLASH = 3593 // 1645

    /** 1655-1661: the pool as it lies per direction the spit came from. */
    val GFX_POISON_POOLS = 3594..3600
    const val PROJ_HYDRA_MAGIC = 3601 // 1662
    const val PROJ_HYDRA_RANGED = 3602 // 1663

    // Attack and transition sounds of the wyrm and the hydra sit in their sequences; the drake's sequences carry none.
    const val SOUND_WYRM_HIT = 11151 // 4084
    const val SOUND_WYRM_DEATH = 11155 // 4105
    const val SOUND_DRAKE_SPECIAL = 11152 // 4096 drake_special_range_attack
    const val SOUND_DRAKE_HIT = 11153 // 4101
    const val SOUND_DRAKE_DEATH = 11154 // 4104
    const val SOUND_DRAKE_ATTACK = 11157 // 4130
    const val SOUND_DRAKE_RANGED = 11158 // 4136
}
