/* Rempit! © 2026 Mohammad Hafiz bin Ismail. GPL-3.0. */
package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MenuScaleTest {
	@Test
	void textKeepsItsShareOfTheScreenAtEveryResolution() {
		// 720p, 1080p and 1440p phones with the same shape draw text at the same physical size.
		assertEquals(2f, RempitUiTheme.menuUnit(1280, 720), 1e-4f);
		assertEquals(3f, RempitUiTheme.menuUnit(1920, 1080), 1e-4f);
		assertEquals(4f, RempitUiTheme.menuUnit(2560, 1440), 1e-4f);
		// Extra width on 20:9 screens does not shrink the text.
		assertEquals(3f, RempitUiTheme.menuUnit(2400, 1080), 1e-4f);
	}

	@Test
	void canvasFitsInsideTheSafeArea() {
		float[][] safeAreas = { { 960, 540 }, { 1830, 1080 }, { 2310, 1080 }, { 2880, 1440 }, { 1600, 1200 }, { 1024, 768 } };
		for (float[] area : safeAreas) {
			float u = RempitUiTheme.menuUnit(area[0], area[1]);
			assertTrue(640f * u <= area[0] + 0.01f, "width at " + area[0] + "x" + area[1]);
			assertTrue(360f * u <= area[1] + 0.01f, "height at " + area[0] + "x" + area[1]);
		}
	}

	@Test
	void smallestTextAndTouchTargetsSuitAPhone() {
		// A small phone is 360 dp high in landscape, so one menu unit is at least one dp.
		assertTrue(RempitUiTheme.MIN_TEXT >= 12f);
		assertTrue(RempitUiTheme.TOUCH >= 44f);
	}
}
