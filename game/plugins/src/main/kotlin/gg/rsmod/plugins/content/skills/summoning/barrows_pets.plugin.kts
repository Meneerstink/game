package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.plugins.api.ext.getInteractingNpc
import gg.rsmod.plugins.content.combat.audio.NpcCombatAudio

/* BARROWS-PETS-2512 + PETS-9-2712: the pets that fight, the six Lil' Barrows brothers and the twelve unique ones (see FightingPet, BarrowsPets). Pets.load is idempotent: this file may load first. */
if (Pets.variants.isEmpty()) Pets.load()

val fightingPetNpcs = FightingPet.ALL.mapNotNull { brother -> brother.variant?.let { brother to it.npc } }

// BARROWS-PETS-2 (owner 2026-12-26): with a burden trinket he carries and fights, so the Upgraded copy has the same combat definition.
val fighterNpcs = fightingPetNpcs.flatMap { (brother, npcId) -> listOfNotNull(npcId, Pets.upgradedNpc(npcId)).map { brother to it } }

fighterNpcs.forEach { (brother, npcId) ->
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
            death = brother.deathAnimation
        }
    }
    on_npc_combat(npc = npcId) { npc.queue { BarrowsPets.handleCombat(this) } }
    on_npc_pre_death(npcId) { BarrowsPets.onDeath(npc) }
}

fightingPetNpcs.forEach { (brother, npcId) ->
    // For a brother a spade or his own weapon used on him (the carrying copy stores whatever is used on it).
    for (item in brother.props) {
        on_item_on_npc(item = item, npc = npcId) {
            val pet = player.getInteractingNpc()
            player.queue { with(BarrowsPetTalk) { shown(pet, brother, item) } }
        }
    }
}

on_world_init {
    // BARROWS-PETS-2 (owner 2026-12-26: "ook missen ze examine teksten"): the npcs had none.
    fighterNpcs.forEach { (brother, npcId) ->
        world.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, npcId)?.examine = BarrowsPetTalk.examineOf(brother)
    }
    // Hit and killed they sound like the brother himself; the attack cue is BarrowsPets' own.
    fighterNpcs.forEach { (brother, npcId) ->
        val row = NpcCombatAudio.rowFor(brother.source)
        val defend = brother.defendSound.takeIf { it >= 0 } ?: row?.defend ?: -1
        val death = brother.deathSound.takeIf { it >= 0 } ?: row?.death ?: -1
        NpcCombatAudio.register(NpcCombatAudio.Row(id = npcId, name = brother.petName, defend = defend, death = death))
    }
}

// PETS-9-2712 (owner 2026-12-27: "zo kan hij ze live bekijken"): every fighting pet, closed ones too. The normal way in, so it is owned like a
// bought one. `::fightpet` lists them, `::fightpet durial321` gives one, `::fightpet all` every one that is still missing,
// `::fightpet bank` the same straight into the bank, with the ones in the backpack.
on_command("fightpet", gg.rsmod.game.model.priv.Privilege.ADMIN_POWER) {
    val text = player.getCommandArgs().joinToString(" ")
    if (text.isBlank()) {
        FightingPet.ALL.forEach { player.message("${it.petName}: ${PetAccess.of(it).name.lowercase()}${if (it.variant == null) " (not in the cache yet)" else ""}") }
        player.message("Usage: ::fightpet <name | all | bank>")
        return@on_command
    }
    // Owner 28-12: "een commando waarbij ik alle combat pets in me bank kan plaatsen".
    if (text.equals("bank", ignoreCase = true)) {
        val (placed, noRoom) = Pets.toBank(player, FightingPet.ALL.mapNotNull { it.variant })
        player.message("$placed combat pets put in your bank." + if (noRoom > 0) " No room for $noRoom more." else "")
        return@on_command
    }
    val pets = if (text.equals("all", ignoreCase = true)) FightingPet.ALL else listOfNotNull(FightingPet.find(text))
    if (pets.isEmpty()) player.message("There is no fighting pet called '$text'.")
    pets.mapNotNull { it.variant }.filter { !Pets.owns(player, it.pet) }.forEach { Pets.award(player, it.pet, it.item, purchased = true) }
}
