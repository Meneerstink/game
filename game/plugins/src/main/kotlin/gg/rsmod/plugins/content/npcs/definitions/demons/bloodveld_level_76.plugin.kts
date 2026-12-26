package gg.rsmod.plugins.content.npcs.definitions.demons

import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Gems
import gg.rsmod.plugins.content.drops.global.Herbs

val ids = intArrayOf(Npcs.BLOODVELD, Npcs.BLOODVELD_1619, Npcs.BLOODVELD_6215)

val table = DropTableFactory
val bloodveldTable =
    table.build {
        guaranteed {
            obj(Items.VILE_ASHES)
        }
        main {
            // DROPS-OSRS-DIFF-REST2: OSRS Wiki 'Bloodveld' (?action=raw, 17-12-2026), 128 slots, sum = 128. Was the 667 table (total 124):
            // rune full helm 1/124, gold ring, jangerberry seed, noted bones, the full rare table 2/124 and the gem table 8/124.
            // OSRS drops Vile ashes always (since A Kingdom Divided, 2021) instead of bones: imported 17-12 (DROPS-OSRS-DIFF-REST2/02).
            total(128)
            // Weapons and armour 14/128
            obj(Items.STEEL_HATCHET, quantity = 1, slots = 4)
            obj(Items.STEEL_FULL_HELM, quantity = 1, slots = 4)
            obj(Items.STEEL_SCIMITAR, quantity = 1, slots = 2)
            obj(Items.BLACK_BOOTS, quantity = 1, slots = 1)
            obj(Items.MITHRIL_SQ_SHIELD, quantity = 1, slots = 1)
            obj(Items.MITHRIL_CHAINBODY, quantity = 1, slots = 1)
            obj(Items.RUNE_MED_HELM, quantity = 1, slots = 1)
            // Runes 17/128
            obj(Items.FIRE_RUNE, quantity = 60, slots = 8)
            obj(Items.BLOOD_RUNE, quantity = 3, slots = 3)
            obj(Items.BLOOD_RUNE, quantity = 10, slots = 5)
            obj(Items.BLOOD_RUNE, quantity = 30, slots = 1)
            // Herbs 1/128
            table(Herbs.minorHerbTable, slots = 1)
            // Coins 77/128 (Wiki: 'The overall chance of rolling a coin drop is 77/128')
            obj(Items.COINS_995, quantity = 10, slots = 7)
            obj(Items.COINS_995, quantity = 40, slots = 29)
            obj(Items.COINS_995, quantity = 120, slots = 30)
            obj(Items.COINS_995, quantity = 200, slots = 10)
            obj(Items.COINS_995, quantity = 450, slots = 1)
            // Other 15/128. Wiki: 'Players will receive big bones together with an extra drop of regular bones' (Bones 10/128 = 7 + 3).
            objs(Item(Items.BIG_BONES), Item(Items.BONES), slots = 7)
            objs(Item(Items.BIG_BONES, 3), Item(Items.BONES), slots = 3)
            obj(Items.GOLD_ORE, quantity = 1, slots = 2)
            obj(Items.MEAT_PIZZA, quantity = 1, slots = 3)
            // Gem drop table 1/32 (holds the talismans and the mega-rare table)
            table(Gems.gemTable, slots = 4)
        }
        table("Charms") {
            total(1000)
            obj(Items.GOLD_CHARM, quantity = 1, slots = 90)
            obj(Items.GREEN_CHARM, quantity = 1, slots = 31)
            obj(Items.CRIMSON_CHARM, quantity = 1, slots = 50)
            obj(Items.BLUE_CHARM, quantity = 1, slots = 10)
            nothing(slots = 819)
        }
    }

table.register(bloodveldTable, *ids)

on_npc_pre_death(Npcs.BLOODVELD_1619) {
    val p = npc.killer() ?: return@on_npc_pre_death
    p.playSound(Sfx.BLOODVELD_DEATH)
}

on_npc_death(*ids) {
    table.getDrop(world, npc.killer() ?: return@on_npc_death, npc.id, npc.tile)
}

ids.forEach {
    set_combat_def(it) {
        configs {
            attackSpeed = 4
            respawnDelay = 21
            attackStyle = StyleType.MAGIC_MELEE
        }
        stats {
            hitpoints = if (it == Npcs.BLOODVELD_6215) 1340 else 1200 // AUDIT-2612: OSRS Wiki, God Wars Dungeon
            attack = 75
            strength = 45
            defence = 30
            magic = 1
            ranged = 1
        }
        bonuses {
        }
        anims {
            attack = Anims.BLOODVELD_ATTACK
            death = Anims.BLOODVELD_DEATH
            block = Anims.BLOODBELD_BLOCK
        }
        slayer {
            assignment = SlayerAssignment.BLOODVELD
            level = 50
            experience = if (it == Npcs.BLOODVELD_6215) 134.0 else 120.0
        }
    }
}
