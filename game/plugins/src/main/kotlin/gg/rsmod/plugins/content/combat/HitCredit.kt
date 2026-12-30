package gg.rsmod.plugins.content.combat

import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.attr.DAMAGE_CREDIT_ATTR
import gg.rsmod.game.model.entity.Player

/**
 * The player this hit counts for: the player who dealt it, or the owner of the familiar, battle pet or thrall that did (OSRS Wiki "Thrall":
 * "Damage dealt by the thrall counts as damage dealt by the player that summoned it"). Null for monsters and scripted damage.
 *
 * Audit 30-12: boss rules that only asked `hit.source is Player` let a battle pet hit the Alchemical Hydra straight through its shield and
 * the Ice demon for three times its share, and its owner got no Chambers of Xeric points for it.
 */
fun Hit.creditedPlayer(): Player? = source as? Player ?: source?.attr?.get(DAMAGE_CREDIT_ATTR)?.get() as? Player
