package gg.rsmod.plugins.content.objs.looks

// See [LookTexts]. A fallback: an object with its own code (a quest, a minigame) always comes first.
val MIRROR_EMOTES =
    intArrayOf(Anims.EMOTE_YES, Anims.EMOTE_NO, Anims.EMOTE_BOW, Anims.EMOTE_THINK, Anims.EMOTE_WAVE, Anims.EMOTE_LAUGH, Anims.EMOTE_DANCE)

on_world_init {
    world.plugins.bindObjectFallback { player, obj, opt ->
        val def = player.world.definitions.getNullable(ObjectDef::class.java, obj.getTransform(player)) ?: return@bindObjectFallback false
        val option = def.options.getOrNull(opt - 1)?.lowercase() ?: return@bindObjectFallback false
        val entry = LookTexts.find(def.id, option) ?: LookTexts.find(obj.id, option)
        if (entry != null) {
            val lines = if (entry.oneOf) listOf(entry.lines[player.world.random(entry.lines.size - 1)]) else entry.lines
            player.queue {
                lines.forEach { line ->
                    val text = line.substring(2)
                    when (line[0]) {
                        'b' -> messageBox(text)
                        'p' -> chatPlayer(text)
                        'o' -> player.forceChat(text)
                        else -> player.filterableMessage(text)
                    }
                }
            }
            return@bindObjectFallback true
        }
        when {
            option == "admire" && def.id in LookTexts.mirrors -> {
                player.animate(MIRROR_EMOTES[player.world.random(MIRROR_EMOTES.size - 1)])
                player.forceChat("Lookin' good!")
                true
            }
            option == "search" && obj.id in LookTexts.haystacks -> {
                player.queue {
                    player.animate(Anims.REACH_FORWARD)
                    player.filterableMessage("You search the ${def.name.lowercase()}...")
                    wait(2)
                    val roll = player.world.random(99)
                    if (roll < 2) {
                        player.hit(1)
                        chatPlayer("Ow! There's something sharp in there!")
                    } else if (roll < 12 && player.inventory.add(Items.NEEDLE).hasSucceeded()) {
                        chatPlayer("Wow! A needle!", "Now what are the chances of finding that?")
                    } else {
                        player.filterableMessage("You find nothing of interest.")
                    }
                }
                true
            }
            option == "investigate" && obj.id in LookTexts.trapStairs -> {
                if (player.skills.getCurrentLevel(Skills.THIEVING) < 21) {
                    player.filterableMessage("You don't find anything interesting")
                } else {
                    player.queue {
                        messageBox(
                            "Your trained senses as a thief enable you to see that there is a trap in these stairs.",
                            "You make a note of its location for future reference when using these stairs.",
                        )
                    }
                }
                true
            }
            option == "study" && obj.id in LookTexts.strangeWalls && player.tile.z >= obj.tile.z -> {
                player.filterableMessage("You cannot see anything unusual about the wall from this side.")
                true
            }
            option == "read" && obj.id in LookTexts.gravestones -> {
                val name = LookTexts.graveNames[obj.tile.x to obj.tile.z] ?: return@bindObjectFallback false
                player.filterableMessage("The grave says:")
                player.filterableMessage(" 'Here lies $name - REST IN PEACE.'")
                true
            }
            option == "search" -> {
                val noun = LookTexts.nothingNoun(def.id) ?: LookTexts.nothingNoun(obj.id) ?: return@bindObjectFallback false
                player.queue {
                    player.animate(Anims.REACH_FORWARD)
                    wait(1)
                    player.filterableMessage("You search the $noun but find nothing.")
                }
                true
            }
            else -> false
        }
    }
}
