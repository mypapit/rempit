/* Rempit! © 2026 Mohammad Hafiz bin Ismail. GPL-3.0. */
package net.mypapit.rempit;

import com.badlogic.gdx.math.Rectangle;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RideLayoutTest {
	@Test void landscapePresetsRespectInsetsAndSeparateActions() {
		for (int[] screen : new int[][]{{960,540,0,0,0,0}, {1920,1080,90,8,22,30}, {2400,1080,8,0,8,72},
				{720,540,0,0,0,0}, {1440,1080,80,8,20,30}}) {
			int x = screen[2], y = screen[5], w = screen[0]-x-screen[4], h = screen[1]-y-screen[3];
			Rectangle safe = new Rectangle(x,y,w,h);
			for (int percent : new int[]{80,100,120}) for (boolean mirror : new boolean[]{false,true}) {
				RideLayout l = new RideLayout(x,y,w,h,h/360f,mirror,percent);
				Rectangle[] items = {l.throttle,l.brake,l.stunt,l.left,l.right,l.upperLeft,l.upperRight,
						l.map,l.dash,l.pause,l.results,l.turn,l.notice};
				for (Rectangle r : items) {
					assertTrue(safe.contains(r), r::toString);
					for (Rectangle other : items) if (other != r) assertFalse(r.overlaps(other), r::toString);
				}
				for (Rectangle area : new Rectangle[]{l.zone,l.joystick}) {
					// Rectangle.contains(Rectangle) excludes shared edges. The stick starts on the safe edge.
					assertTrue(safe.contains(area.x, area.y), area::toString);
					assertTrue(safe.contains(area.x + area.width, area.y + area.height), area::toString);
					assertFalse(area.overlaps(l.stunt));
					assertFalse(area.overlaps(l.throttle));
					assertFalse(area.overlaps(l.brake));
				}
				assertEquals(mirror, l.throttle.x < l.zone.x);
				assertTrue(l.left.x < l.right.x);
				assertTrue(l.throttle.width >= 48*(h/360f));
			}
		}
	}

	@Test void scalingMovesOnlyTouchTargets() {
		RideLayout small = new RideLayout(0,0,960,540,1,false,80);
		RideLayout large = new RideLayout(0,0,960,540,1,true,120);
		assertTrue(small.throttle.width < large.throttle.width);
		assertTrue(small.radius < large.radius);
		assertEquals(small.dash,large.dash);
		assertEquals(small.pause,large.pause);
	}
}
