package gg.rsmod.plugins.content.inter.pricecheck

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * INTERFACES-OSRS-GROOTTE/33: the texts of the OSRS Guide Prices window (ge_pricechecker 464 port) - [proc,ge_pricechecker_redraw]
 * 787 per slot and the bottom line of OpenRune GuidePriceScript (updateTotalPrice / updateSearchPrice).
 */
class PriceCheckerOsrsTests {
    @Test fun `one item shows its price only`() {
        assertEquals("1,234", PriceChecker.slotText(1, 1234))
    }

    @Test fun `a stack shows count times price and the total`() {
        assertEquals("1,000 x 150<br>= 150,000", PriceChecker.slotText(1000, 150))
    }

    @Test fun `a stack whose total overflows a long drops the total`() {
        assertEquals("2,147,483,647 x 9,223,372,036,854,775,807", PriceChecker.slotText(Int.MAX_VALUE, Long.MAX_VALUE))
    }

    @Test fun `bottom line total and search texts`() {
        assertEquals("Total guide price:<br><col=ffffff>3,500,000</col>", PriceChecker.totalText(3_500_000))
        assertEquals("Abyssal whip:<br><col=ffffff>1,500,000 coins</col>", PriceChecker.searchText("Abyssal whip", 1_500_000))
    }
}
