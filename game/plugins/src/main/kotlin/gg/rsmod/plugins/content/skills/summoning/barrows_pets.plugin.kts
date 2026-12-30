package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.plugins.api.ext.getInteractingItem
import gg.rsmod.plugins.api.ext.getInteractingItemSlot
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
            hitpoints = brother.hitpoints * 10 // the DSL takes real hitpoints x10
            attack = brother.attack
            strength = brother.strength
            defence = brother.defence
            ranged = brother.ranged
            magic = brother.magic
        }
        // Like the familiars: the level is the bonus too, since PETS-TIERS-3012 his Defence as well. Magic of a pet that does not cast only defends.
        bonuses {
            attackStab = brother.attack
            attackSlash = brother.attack
            attackCrush = brother.attack
            attackMagic = if (brother.combatClass == gg.rsmod.game.model.combat.CombatClass.MAGIC) brother.magic else 1
            attackRanged = brother.ranged
            attackBonus = brother.attack
            strengthBonus = brother.strength
            defenceStab = brother.defence
            defenceSlash = brother.defence
            defenceCrush = brother.defence
            defenceMagic = brother.defence
            defenceRanged = brother.defence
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
    for (item in brother.props.filter { it !in PetFood.ITEMS }) {
        on_item_on_npc(item = item, npc = npcId) {
            val pet = player.getInteractingNpc()
            player.queue { with(BarrowsPetTalk) { shown(pet, brother, item) } }
        }
    }
}

// PETHD-2912: food for a wounded pet. One with all its hitpoints says something about its own prop, and a carrying copy takes the food along as before.
fighterNpcs.forEach { (brother, npcId) ->
    for (item in PetFood.ITEMS) {
        on_item_on_npc(item = item, npc = npcId) {
            val pet = player.getInteractingNpc()
            when (PetFood.feed(player, pet, item, player.getInteractingItemSlot())) {
                PetFood.Result.NOT_YOURS -> player.message("This isn't your pet.")
                PetFood.Result.NOT_HUNGRY ->
                    when {
                        Pets.isUpgradedNpc(npcId) -> BeastOfBurden.deposit(player, player.getInteractingItem())
                        item in brother.props -> player.queue { with(BarrowsPetTalk) { shown(pet, brother, item) } }
                        else -> player.message("${brother.petName} isn't hungry.")
                    }
                PetFood.Result.NOT_HERE, PetFood.Result.WAIT, PetFood.Result.FED -> {}
            }
        }
    }
}

on_world_init {
    // BARROWS-PETS-2 (owner 2026-12-26: "ook missen ze examine teksten"): the npcs had none.
    fighterNpcs.forEach { (brother, npcId) ->
        world.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, npcId)?.examine = BarrowsPetTalk.examineOf(brother)
    }
    // The copies with a prayer over the head are examined as the pet itself.
    UniquePet.values().flatMap { pet -> PetPrayers.forms(pet).map { pet to it } }.forEach { (pet, form) ->
        for (npcId in listOfNotNull(PetShapes.form(form), PetShapes.form("${form}_upgraded"))) {
            world.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, npcId)?.examine = BarrowsPetTalk.examineOf(pet)
        }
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
/**
 * PETSPEC-2912 (owner 2026-12-29: "filmpje wil maken ik zijn ice barrage/special ability kan triggeren met een knop"): his next attack lands and is his
 * effect or his special, in a real fight. The Pet remote in the backpack does the same.
 */
fun remote(
    player: gg.rsmod.game.model.entity.Player,
    kind: PetFilm.Kind,
) {
    val brother = Pets.current(player)?.let { BarrowsPets.fighter(it.id) }
    when {
        brother == null -> player.message("You don't have a combat pet out.")
        kind == PetFilm.Kind.EFFECT && !PetFilm.hasEffect(brother) -> player.message("${brother.petName} has no effect.")
        else -> {
            BarrowsPets.remote(player, kind)
            player.message("${brother.petName}: ${if (kind == PetFilm.Kind.EFFECT) "effect" else "special"} on the next attack.")
        }
    }
}

/** PETSPEC-2912, data/cfg/pets/pet_remotes.tsv (item, pet), written by DonatorPetTool: the button with the pet's own icon, for his films. */
val petRemotes: Map<Int, String> =
    java.io.File("./data/cfg/pets/pet_remotes.tsv").takeIf { it.isFile }?.readLines().orEmpty()
        .filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }.associate { it[0].trim().toInt() to it[1].trim() }

fun isAdmin(player: gg.rsmod.game.model.entity.Player): Boolean = player.world.privileges.isEligible(player.privilege, gg.rsmod.game.model.priv.Privilege.ADMIN_POWER)

petRemotes.keys.forEach { item ->
    on_item_option(item = item, option = "use effect") { if (isAdmin(player)) remote(player, PetFilm.Kind.EFFECT) }
    on_item_option(item = item, option = "use special") { if (isAdmin(player)) remote(player, PetFilm.Kind.SPECIAL) }
}

// The remote of the pet that is out.
on_command("petremote", gg.rsmod.game.model.priv.Privilege.ADMIN_POWER) {
    val brother = Pets.current(player)?.let { BarrowsPets.fighter(it.id) }
    val item = petRemotes.entries.firstOrNull { it.value == brother?.petName }?.key
    when {
        brother == null -> player.message("You don't have a combat pet out.")
        item == null -> player.message("There is no remote for ${brother.petName}.")
        player.inventory.contains(item) -> player.message("You already have the remote of ${brother.petName}.")
        !player.inventory.add(item, 1).hasSucceeded() -> player.message("Your backpack is full.")
        else -> player.message("${brother.petName} remote: Use effect or Use special, and his next attack is that.")
    }
}

on_command("petfx", gg.rsmod.game.model.priv.Privilege.ADMIN_POWER) {
    when (player.getCommandArgs().firstOrNull()?.lowercase()) {
        "effect" -> remote(player, PetFilm.Kind.EFFECT)
        "special" -> remote(player, PetFilm.Kind.SPECIAL)
        else -> player.message("Usage: ::petfx <effect | special>")
    }
}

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
