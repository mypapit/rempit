/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StuntComboTest {
	@Test
	void tinyWheeliesCannotFarmMarksOrRefreshAChain() {
		StuntCombo c = new StuntCombo();
		c.onStuntStart();
		c.addPoints(1);
		assertEquals(true, c.onWheelieLanded());
		c.update(2f);
		for (int i = 0; i < 10; i++) {
			c.onStuntStart();
			c.addPoints(.8f);
			assertEquals(false, c.onWheelieLanded());
		}
		assertEquals(1, c.getChain());
		assertEquals(1, c.getPending());
		c.update(.51f);
		assertEquals(1, c.getBanked());
		assertEquals(0, c.getChain());
	}

	@Test
	void singleStuntBanksAtOneTimes() {
		StuntCombo c = new StuntCombo();
		c.onStuntStart();
		c.addPoints(100);
		assertEquals(100, c.getTotal());
		c.onStuntLanded();
		assertEquals(1, c.getMultiplier());
		assertEquals(0f, c.update(1f));
		c.update(2f);
		assertEquals(100, c.getBanked());
		assertEquals(0, c.getChain());
	}

	@Test
	void chainedStuntsMultiply() {
		StuntCombo c = new StuntCombo();
		for (int i = 0; i < 3; i++) {
			c.onStuntStart();
			c.addPoints(100);
			c.update(5f); // no window decay while a stunt is active
			c.onStuntLanded();
			c.update(1f);
		}
		assertEquals(3, c.getChain());
		assertEquals(3, c.getMultiplier());
		float bonus = c.update(StuntCombo.WINDOW_SECONDS);
		assertEquals(600f, bonus, 0.001f);
		assertEquals(900, c.getBanked());
	}

	@Test
	void multiplierCapsAtFour() {
		StuntCombo c = new StuntCombo();
		for (int i = 0; i < 6; i++) {
			c.onStuntStart();
			c.addPoints(10);
			c.onStuntLanded();
		}
		assertEquals(4, c.getMultiplier());
		c.bank();
		assertEquals(240, c.getBanked());
		assertEquals(6, c.getBestChain());
	}

	@Test
	void bailLosesUnbankedPoints() {
		StuntCombo c = new StuntCombo();
		c.onStuntStart();
		c.addPoints(50);
		c.onStuntLanded();
		c.update(3f);
		assertEquals(50, c.getBanked());
		c.onStuntStart();
		c.addPoints(70);
		c.onStuntLanded();
		assertEquals(120, c.getTotal());
		assertEquals(70f, c.onBail(), 0.001f);
		assertEquals(50, c.getTotal());
		assertEquals(0, c.getChain());
	}

	@Test
	void windowExpiryEndsChain() {
		StuntCombo c = new StuntCombo();
		c.onStuntStart();
		c.addPoints(10);
		c.onStuntLanded();
		c.update(StuntCombo.WINDOW_SECONDS + 0.01f);
		c.onStuntStart();
		c.addPoints(10);
		c.onStuntLanded();
		assertEquals(1, c.getMultiplier());
	}
}
