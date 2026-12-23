package gg.rsmod.plugins.content.areas.kourend.karuulm

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.NpcSpecies
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio
import gg.rsmod.plugins.content.combat.formula.ElementalWeakness
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Herbs
import gg.rsmod.plugins.content.drops.global.Seeds
import gg.rsmod.plugins.content.skills.slayer.SlayerSuperiors

// DONOR-2312-KOUREND-MONSTERS: wyrm, drake, hydra and the sulphur lizard of the Karuulm Slayer Dungeon. Stats: OSRS Wiki 23-12-2026.
// The superiors' stats and definitions are in SlayerSuperiors; their fight is KaruulmCombat.

set_combat_def(KaruulmIds.WYRM) {
    configs {
        attackSpeed = 4
        respawnDelay = 15
        attackStyle = StyleType.SLASH
        waitFullDeathAnimation = true
        poisonImmune = true
        venomImmune = true
    }
    species { +NpcSpecies.DRAGON }
    stats {
        hitpoints = 1200
        attack = 85
        strength = 60
        defence = 80
        magic = 80
        ranged = 80
    }
    bonuses {
        strengthBonus = 30
        magicDamageBonus = 30
        defenceStab = 10
        defenceSlash = 50
        defenceCrush = 50
        defenceMagic = 50
        defenceRanged = 20
    }
    anims {
        attack = KaruulmIds.WYRM_MELEE
        death = KaruulmIds.WYRM_DEATH
    }
    slayer {
        assignment = SlayerAssignment.WYRMS
        level = 62
        experience = 133.3
    }
}

set_combat_def(KaruulmIds.DRAKE) {
    configs {
        attackSpeed = 4
        respawnDelay = 20
        attackStyle = StyleType.RANGED
        poisonImmune = true
        venomImmune = true
    }
    species { +NpcSpecies.DRAGON }
    aggro { radius = 6 }
    stats {
        hitpoints = 2250
        attack = 140
        strength = 118
        defence = 120
        magic = 112
        ranged = 140
    }
    bonuses {
        strengthBonus = 12
        attackRanged = 40
        rangedStrengthBonus = 40
        defenceStab = 5
        defenceSlash = 60
        defenceCrush = 60
        defenceMagic = 20
        defenceRanged = 100
    }
    anims {
        attack = KaruulmIds.DRAKE_MELEE
        death = KaruulmIds.DRAKE_DEATH
    }
    slayer {
        assignment = SlayerAssignment.DRAKES
        level = 84
        experience = 256.2
    }
}

set_combat_def(KaruulmIds.HYDRA) {
    configs {
        attackSpeed = 6
        respawnDelay = 25
        attackStyle = StyleType.RANGED
        waitFullDeathAnimation = true
    }
    species { +NpcSpecies.DRAGON }
    aggro { radius = 6 }
    stats {
        hitpoints = 3000
        attack = 1
        strength = 1
        defence = 100
        magic = 210
        ranged = 210
    }
    bonuses {
        defenceStab = 160
        defenceSlash = 160
        defenceCrush = 160
        defenceMagic = 160
        defenceRanged = 0
    }
    anims {
        attack = KaruulmIds.HYDRA_RANGED
        death = KaruulmIds.HYDRA_DEATH
    }
    slayer {
        assignment = SlayerAssignment.HYDRAS
        level = 95
        experience = 322.5
    }
}

set_combat_def(KaruulmIds.SULPHUR_LIZARD) {
    configs {
        attackSpeed = 4
        respawnDelay = 25
        attackStyle = StyleType.CRUSH
    }
    aggro { radius = 4 }
    stats {
        hitpoints = 500
        attack = 50
        strength = 45
        defence = 30
        magic = 1
        ranged = 1
    }
    bonuses {
        defenceStab = 15
        defenceSlash = 25
        defenceCrush = 25
        defenceMagic = 0
        defenceRanged = 15
    }
    anims {
        attack = KaruulmIds.LIZARD_MELEE
        death = KaruulmIds.LIZARD_DEATH
    }
    slayer {
        assignment = SlayerAssignment.DESERT_LIZARD
        level = 44
        experience = 50.0
    }
}

ElementalWeakness.idOverrides[KaruulmIds.WYRM] = ElementalWeakness.Weakness(ElementalWeakness.Element.EARTH, 50)
ElementalWeakness.idOverrides[KaruulmIds.SHADOW_WYRM] = ElementalWeakness.Weakness(ElementalWeakness.Element.EARTH, 50)
ElementalWeakness.idOverrides[KaruulmIds.DRAKE] = ElementalWeakness.Weakness(ElementalWeakness.Element.WATER, 50)
ElementalWeakness.idOverrides[KaruulmIds.GUARDIAN_DRAKE] = ElementalWeakness.Weakness(ElementalWeakness.Element.WATER, 50)
ElementalWeakness.idOverrides[KaruulmIds.HYDRA] = ElementalWeakness.Weakness(ElementalWeakness.Element.EARTH, 40)
ElementalWeakness.idOverrides[KaruulmIds.COLOSSAL_HYDRA] = ElementalWeakness.Weakness(ElementalWeakness.Element.EARTH, 40)

// The wyrm's and hydra's attack sounds are inside their OSRS sequences; the drake's are played with the attack (KaruulmCombat).
intArrayOf(KaruulmIds.WYRM, KaruulmIds.SHADOW_WYRM).forEach {
    NpcCombatAudio.register(NpcCombatAudio.Row(id = it, name = "Wyrm", defend = listOf(NpcCombatAudio.Sound(id = KaruulmIds.SOUND_WYRM_HIT)), death = listOf(NpcCombatAudio.Sound(id = KaruulmIds.SOUND_WYRM_DEATH))))
}
intArrayOf(KaruulmIds.DRAKE, KaruulmIds.GUARDIAN_DRAKE).forEach {
    NpcCombatAudio.register(NpcCombatAudio.Row(id = it, name = "Drake", defend = listOf(NpcCombatAudio.Sound(id = KaruulmIds.SOUND_DRAKE_HIT)), death = listOf(NpcCombatAudio.Sound(id = KaruulmIds.SOUND_DRAKE_DEATH))))
}

on_npc_combat(*KaruulmCombat.ids) {
    npc.queue { KaruulmCombat.handleSpecialCombat(this) }
}

// A wyrm sleeps as its idle form until it is hit; every life starts asleep.
on_npc_spawn(KaruulmIds.WYRM) {
    npc.setTransmogId(-1)
    val wyrm = npc
    wyrm.hitModifier = { hit ->
        if (hit.source is Player) KaruulmCombat.wakeWyrm(wyrm)
    }
}

// The drake collapses (8277) and lies there as its dead form (8613) while it finishes (8278).
on_npc_pre_death(KaruulmIds.DRAKE, KaruulmIds.GUARDIAN_DRAKE) {
    val drake = npc
    val dead = if (drake.id == KaruulmIds.DRAKE) KaruulmIds.DRAKE_DEAD else KaruulmIds.GUARDIAN_DRAKE_DEAD
    world.queue {
        wait(world.definitions.get(gg.rsmod.game.fs.def.AnimDef::class.java, KaruulmIds.DRAKE_DEATH).cycleLength.coerceAtLeast(1))
        if (!drake.isDead()) return@queue
        drake.setTransmogId(dead)
        drake.animate(KaruulmIds.DRAKE_DEATH_DEAD_FORM)
    }
}
on_npc_spawn(KaruulmIds.DRAKE) { npc.setTransmogId(-1) }

KaruulmDrops.register()

DropTableFactory.register(
    DropTableFactory.build {
        guaranteed { obj(Items.BONES) }
        table("Mystic gloves") {
            total(512)
            obj(Items.MYSTIC_GLOVES_4115)
            nothing(511)
        }
        main {
            total(256) // x/128, doubled for the 21.5 iron ore
            obj(Items.FIRE_RUNE, quantityRange = 10..25, slots = 52)
            obj(Items.FIRE_RUNE, quantityRange = 40..60, slots = 8)
            obj(Items.NATURE_RUNE, quantityRange = 5..10, slots = 8)
            table(Herbs.minorHerbTable, slots = 20)
            table(Seeds.uncommonSeedTable, slots = 18)
            obj(Items.IRON_ORE_NOTED, quantityRange = 5..10, slots = 43)
            obj(Items.COAL_NOTED, quantityRange = 5..10, slots = 26)
            obj(Items.IRON_BAR_NOTED, quantityRange = 6..10, slots = 8)
            obj(Items.STEEL_BAR_NOTED, quantityRange = 3..5, slots = 8)
            obj(Items.TIN_ORE_NOTED, quantityRange = 10..15, slots = 8)
            obj(Items.COPPER_ORE_NOTED, quantityRange = 10..15, slots = 6)
            obj(Items.SILVER_ORE_NOTED, quantityRange = 5..10, slots = 6)
            obj(Items.SILVER_BAR_NOTED, quantityRange = 3..5, slots = 4)
            obj(Items.MITHRIL_ORE_NOTED, quantityRange = 3..5, slots = 2)
            obj(Items.RAINBOW_FISH, slots = 26)
            table(Gems.gemTable, slots = 12)
            nothing(1)
        }
        table("Medium clue") {
            total(128)
            obj(Items.CLUE_SCROLL_MEDIUM)
            nothing(127)
        }
    },
    KaruulmIds.SULPHUR_LIZARD,
)

on_npc_death(KaruulmIds.WYRM, KaruulmIds.DRAKE, KaruulmIds.SULPHUR_LIZARD) {
    DropTableFactory.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}
on_npc_death(KaruulmIds.HYDRA) {
    val killer = npc.killer() ?: return@on_npc_death
    val items = DropTableFactory.getDrop(killer, npc.id, rate = DropTableFactory.killRate(killer, npcId = npc.id)) ?: return@on_npc_death
    DropTableFactory.giveDrop(world, killer, npc.id, npc.tile, KaruulmDrops.inOrder(killer, items))
}

// ------------------------------------------------------------------------------------------------------------------------ spawns
// OSRS map data (x, z).

fun spawns(id: Int, height: Int, radius: Int, vararg xz: Int) {
    for (i in xz.indices step 2) spawn_npc(npc = id, x = xz[i], z = xz[i + 1], height = height, walkRadius = radius)
}

spawns(
    KaruulmIds.WYRM, 0, 4,
    1260, 10192, 1262, 10184, 1264, 10197, 1268, 10179, 1268, 10191, 1270, 10186, 1275, 10181, 1275, 10189, 1280, 10186,
    1252, 10159, 1255, 10147, 1259, 10154, 1259, 10159, 1266, 10152, 1267, 10157, 1273, 10158,
)
spawns(
    KaruulmIds.DRAKE, 1, 4,
    1307, 10232, 1310, 10239, 1317, 10234, 1342, 10235, 1301, 10240, 1308, 10253, 1309, 10246, 1319, 10241, 1341, 10243,
    1348, 10242, 1347, 10229, 1349, 10236, 1356, 10239,
)
spawns(
    KaruulmIds.HYDRA, 0, 4,
    1303, 10235, 1307, 10231, 1310, 10235, 1315, 10235, 1302, 10240, 1304, 10260, 1304, 10267, 1305, 10247, 1309, 10266,
    1310, 10261, 1311, 10246, 1311, 10271, 1316, 10240, 1317, 10245, 1324, 10267, 1326, 10261, 1329, 10267,
)
spawns(
    KaruulmIds.SULPHUR_LIZARD, 1, 4,
    1327, 10172, 1333, 10171, 1326, 10179, 1326, 10183, 1330, 10183, 1331, 10178, 1334, 10189, 1335, 10178, 1335, 10186,
    1336, 10182, 1340, 10180, 1340, 10185, 1346, 10182,
)
spawns(
    Npcs.HELLHOUND, 2, 4,
    1330, 10194, 1334, 10192, 1334, 10200, 1336, 10212, 1339, 10209, 1340, 10198, 1340, 10202, 1344, 10199, 1345, 10204,
    1349, 10197, 1351, 10194, 1354, 10198,
)
spawns(
    Npcs.GREATER_DEMON, 1, 4,
    1287, 10207, 1277, 10195, 1283, 10210, 1284, 10199, 1273, 10199, 1278, 10207, 1279, 10213, 1272, 10204, 1279, 10200,
)
spawns(
    Npcs.FIRE_GIANT, 2, 4,
    1281, 10205, 1273, 10212, 1277, 10215, 1269, 10211, 1274, 10197, 1272, 10194, 1275, 10209, 1280, 10214, 1282, 10200,
    1287, 10210, 1277, 10203, 1282, 10209, 1286, 10203,
)
spawns(KaruulmIds.KAAL_KET_JOR, 0, 0, 1310, 10209)
spawns(KaruulmIds.KAAL_MEJ_SAN, 0, 0, 1305, 10204)
spawns(KaruulmIds.KAAL_XIL_DAR, 0, 0, 1315, 10204)
spawns(KaruulmIds.TARFOL, 0, 0, 1314, 10259)
spawns(KaruulmIds.KORMAR, 1, 0, 1328, 10240)
spawns(KaruulmIds.GARBEK, 0, 0, 1276, 10162)
spawns(KaruulmIds.ORRVOR, 0, 0, 1348, 10243)
