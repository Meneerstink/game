package gg.rsmod.plugins.content.mechanics.ownership

HeldItems.KEYS.forEach { register_container_key(it) }

on_login { HeldItems.recover(player) }
