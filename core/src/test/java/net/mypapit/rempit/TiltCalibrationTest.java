/* Rempit! © 2026 Mohammad Hafiz bin Ismail. GPL-3.0. */
package net.mypapit.rempit;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TiltCalibrationTest {
	@Test void offsetAndDeadZoneAreSymmetric() {
		TiltCalibration t = new TiltCalibration(-7, 3, 23);
		assertEquals(0, t.steer(-7), .0001f);
		for (int sign : new int[]{-1,1}) {
			assertEquals(0, t.steer(-7 + sign*3), .0001f);
			assertEquals(sign*.5f, t.steer(-7 + sign*13), .0001f);
			assertEquals(sign, t.steer(-7 + sign*23), .0001f);
			assertEquals(sign, t.steer(-7 + sign*50), .0001f);
		}
	}

	@Test void defaultsAndInvalidSavedRangesStayUsable() {
		assertEquals(.5f, TiltCalibration.DEFAULT.steer(11.25f));
		TiltCalibration t = new TiltCalibration(Float.NaN, 10, -1);
		assertEquals(0, t.centre);
		assertTrue(t.full > t.dead);
		assertTrue(Float.isFinite(t.steer(10)));
	}

	@Test void centreNeedsAStableWindow() {
		TiltCalibration.Capture steady = new TiltCalibration.Capture();
		TiltCalibration.Capture moving = new TiltCalibration.Capture();
		TiltCalibration.Capture missing = new TiltCalibration.Capture();
		for (int i = 0; i < 12; i++) {
			assertEquals(i >= 10, steady.add(8 + i%2, .05f));
			moving.add(i, .05f);
			missing.add(Float.NaN, .05f);
		}
		assertTrue(steady.stable());
		assertEquals(8.5f, steady.mean());
		assertFalse(moving.stable());
		assertFalse(missing.stable());
	}

	@Test void noSampleCannotSteerEvenWithAnOffset() {
		MotorcycleUIHelper input = new MotorcycleUIHelper();
		input.setCalibration(new TiltCalibration(15, 0, 20));
		assertEquals(0, input.getDeviceRotation());
		assertEquals(0, input.tiltSteering());
	}
}
