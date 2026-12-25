package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getInteractingNpc
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio

/* BARROWS-PETS-2512: the six Lil' Barrows brothers fight (see BarrowsPets). Pets.load is idempotent: this file may load first. */
if (Pets.variants.isEmpty()) Pets.load()

val barrowsPetNpcs = BarrowsPets.Brother.values().mapNotNull { brother -> brother.variant?.let { brother to it.npc } }

barrowsPetNpcs.forEach { (brother, npcId) ->
    set_combat_def(npcId) {
        configs {
            attackSpeed = brother.speed
            respawnDelay = 0
            attackStyle = brother.style
        }
        stats {
            hitpoints = BarrowsPets.HITPOINTS * 10 // the DSL takes real hitpoints x10
            attack = brother.attack
            strength = brother.strength
            defence = BarrowsPets.LEVEL
            ranged = brother.ranged
            magic = brother.magic
        }
        // Like the familiars: the level is the bonus too.
        bonuses {
            attackStab = brother.attack
            attackSlash = brother.attack
            attackCrush = brother.attack
            attackMagic = brother.magic
            attackRanged = brother.ranged
            attackBonus = brother.attack
            strengthBonus = brother.strength
        }
        anims {
            attack = brother.attackAnimation
            block = brother.blockAnimation
            death = 7197 // the brothers' own (brothers.plugin.kts)
        }
    }
    on_npc_combat(npc = npcId) { npc.queue { BarrowsPets.handleCombat(this) } }
    on_npc_pre_death(npcId) { BarrowsPets.onDeath(npc) }
    // A spade or his own weapon used on him (the carrying copy stores whatever is used on it).
    for ((item, weapon) in listOf(Items.SPADE to false, brother.weapon to true)) {
        on_item_on_npc(item = item, npc = npcId) {
            val pet = player.getInteractingNpc()
            player.queue { with(BarrowsPetTalk) { shown(pet, brother, weapon) } }
        }
    }
}

on_world_init {
    // Hit and killed they sound like the brother himself; the attack cue is BarrowsPets' own.
    barrowsPetNpcs.forEach { (brother, npcId) ->
        NpcCombatAudio.rowFor(brother.source)?.let { row ->
            NpcCombatAudio.register(NpcCombatAudio.Row(id = npcId, name = brother.petName, defend = row.defend, death = row.death))
        }
    }
}
