package gg.rsmod.plugins.content.skills.thieving

import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.plugins.content.combat.isBeingAttacked

fun lootCoffin(player: Player, coffin: GameObject) {
    val open = DynamicObject(coffin, OgreCoffins.COFFINS.getValue(coffin.id))
    world.queue {
        world.remove(coffin)
        world.spawn(open)
        wait(OgreCoffins.OPEN_TICKS)
        world.remove(open)
        world.spawn(DynamicObject(coffin))
    }
    val found = OgreCoffins.roll(world)
    found.forEach { giveOrDrop(player, it) }
    player.message(if (found.isEmpty()) "You find nothing in the coffin." else "You find something.")
}

fun pickCoffin(player: Player) {
    val coffin = player.getInteractingGameObj()
    if (player.isBeingAttacked()) {
        player.message("You're in mortal danger, thieving is the last thing on your mind.")
        return
    }
    if (player.skills.getCurrentLevel(Skills.THIEVING) < OgreCoffins.LEVEL) {
        player.message("You need a Thieving level of ${OgreCoffins.LEVEL} to pick this lock.")
        return
    }
    player.queue {
        player.animate(Anims.REACH_DOWN)
        player.message("You attempt to pick the lock.")
        wait(2)
        if (!world.isSpawned(coffin)) return@queue
        val lockpick = player.inventory.contains(Items.LOCKPICK)
        if (OgreCoffins.picks(gg.rsmod.plugins.content.skills.summoning.SummoningBoosts.effectiveLevel(player, Skills.THIEVING), lockpick, world.random(255))) {
            player.message("You manage to pick the lock.")
            player.addXp(Skills.THIEVING, OgreCoffins.XP, checkBrawlingGloves = true)
            lootCoffin(player, coffin)
        } else {
            player.message("You fail to pick the lock - your fingers get numb from fumbling with the lock.")
            player.addXp(Skills.THIEVING, OgreCoffins.FAIL_XP, checkBrawlingGloves = true)
            player.skills.decrementCurrentLevel(Skills.THIEVING, world.random(1..4), capped = false)
        }
    }
}

fun unlockCoffin(player: Player) {
    val coffin = player.getInteractingGameObj()
    if (!world.isSpawned(coffin)) return
    if (player.inventory.remove(Items.OGRE_COFFIN_KEY).hasSucceeded()) {
        player.animate(Anims.REACH_DOWN)
        player.message("You use the key to unlock the coffin.")
        lootCoffin(player, coffin)
    } else {
        player.message("The coffin is locked.")
    }
}

OgreCoffins.COFFINS.keys.forEach { coffin ->
    on_obj_option(obj = coffin, option = "open") { unlockCoffin(player) }
    on_obj_option(obj = coffin, option = "pick-lock") { pickCoffin(player) }
    on_item_on_obj(obj = coffin, item = Items.OGRE_COFFIN_KEY) { unlockCoffin(player) }
}
