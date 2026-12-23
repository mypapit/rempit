package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.mypapit.rempit.RiderOutfit.Dye;
import net.mypapit.rempit.RiderOutfit.Garment;
import org.junit.jupiter.api.Test;

class RiderOutfitTest {
	@Test
	void everyColourOfEveryGarmentSurvivesPacking() {
		for (Garment g : Garment.values()) {
			for (Dye d : Dye.values()) {
				RiderOutfit outfit = RiderOutfit.STOCK.with(g, d);
				RiderOutfit copy = RiderOutfit.unpack(outfit.pack());
				assertEquals(outfit, copy);
				for (Garment other : Garment.values()) {
					assertEquals(other == g ? d : other.stock, copy.get(other));
				}
			}
		}
	}

	@Test
	void packedValueFitsTwoBytes() {
		RiderOutfit outfit = RiderOutfit.STOCK;
		for (Garment g : Garment.values()) outfit = outfit.with(g, Dye.PINK);
		assertTrue(outfit.pack() >= 0 && outfit.pack() <= 0xFFFF);
	}

	@Test
	void unknownColoursFallBackToStock() {
		assertEquals(RiderOutfit.STOCK, RiderOutfit.unpack(0xFFFF));
		assertEquals(RiderOutfit.STOCK, RiderOutfit.unpack(-1));
	}

	/** Saved choices and the other phone rely on these numbers. */
	@Test
	void packedNumbersDoNotChange() {
		assertEquals(0x1110, RiderOutfit.STOCK.pack());
		assertEquals(0x1712, RiderOutfit.STOCK.with(Garment.SHIRT, Dye.RED).with(Garment.HELMET, Dye.BLUE).pack());
	}

	@Test
	void twoRidersNeverWearShirtsThatLookAlike() {
		for (Dye mine : Dye.values()) {
			for (Dye theirs : Dye.values()) {
				RiderOutfit own = RiderOutfit.STOCK.with(Garment.SHIRT, mine).with(Garment.HELMET, Dye.PINK);
				RiderOutfit result = own.apartFrom(RiderOutfit.STOCK.with(Garment.SHIRT, theirs));
				assertFalse(result.get(Garment.SHIRT).looksLike(theirs), mine + " " + theirs);
				assertEquals(own, result.with(Garment.SHIRT, mine));
				if (!mine.looksLike(theirs)) assertEquals(own, result);
			}
		}
	}
}
