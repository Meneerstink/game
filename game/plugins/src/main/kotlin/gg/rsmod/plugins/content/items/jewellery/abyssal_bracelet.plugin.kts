package gg.rsmod.plugins.content.items.jewellery

AbyssalBracelet.ITEMS.forEach { bracelet ->
    on_equipment_option(item = bracelet, option = "Check") { player.message(AbyssalBracelet.chargeMessage(AbyssalBracelet.charges(bracelet))) }
}
