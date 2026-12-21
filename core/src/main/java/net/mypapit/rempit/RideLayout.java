/* Rempit! © 2026 Mohammad Hafiz bin Ismail. GPL-3.0. */
package net.mypapit.rempit;

import com.badlogic.gdx.math.Rectangle;

/** Safe-area stage coordinates shared by all steering modes and the HUD. */
final class RideLayout {
	final Rectangle throttle, brake, stunt, left, right, upperLeft, upperRight, joystick, zone;
	final Rectangle map, dash, results, pause, turn, notice;
	final float radius;
	final boolean mirrored;

	RideLayout(float x, float y, float w, float h, float density, boolean mirrored, int percent) {
		this.mirrored = mirrored;
		float u = Math.min(h, w * .75f);
		float pad = .028f * u, gap = .015f * u;
		float min = 48 * density;
		float size = Math.min(.229f * u, Math.max(min, .19f * u * Math.max(80, Math.min(120, percent)) / 100f));
		float step = size + gap;
		float side = step + size;
		float controlsX = mirrored ? x + w - pad - side : x + pad;
		float pedalX = mirrored ? x + pad : x + w - pad - size;
		float bottom = y + pad;
		throttle = square(pedalX, bottom + step, size);
		brake = square(pedalX, bottom, size);
		stunt = square(pedalX + (mirrored ? step : -step), bottom + step * .72f, size);
		left = square(controlsX, bottom, size);
		right = square(controlsX + step, bottom, size);
		upperLeft = square(controlsX, bottom + step, size);
		upperRight = square(controlsX + step, bottom + step, size);
		joystick = square(controlsX, bottom, side);
		zone = new Rectangle(mirrored ? x + .55f * w : x, y, .45f * w, .50f * h);
		radius = size * .72f;
		float top = y + h - pad;
		map = new Rectangle(x + pad, top - .30f*u, .242f*u, .30f*u);
		float pauseSize = Math.min(.17f*u, Math.max(min, .11f*u));
		pause = square(x + w - pad - pauseSize, top - pauseSize, pauseSize);
		dash = new Rectangle(pause.x - gap - .355f*u, top - .24f*u, .355f*u, .24f*u);
		float start = map.x + map.width + gap;
		float width = Math.min(.58f*u, dash.x - gap - start);
		float centre = Math.min(x + w/2, dash.x - gap - width/2);
		results = new Rectangle(centre - width/2, top - .16f*u, width, .16f*u);
		turn = square(x + w/2 - .067f*u, top - .31f*u, .134f*u);
		notice = new Rectangle(x + w/2 - .36f*u, top - .395f*u, .72f*u, .074f*u);
	}

	private static Rectangle square(float x, float y, float size) {
		return new Rectangle(x, y, size, size);
	}
}
