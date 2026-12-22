package net.mypapit.rempit;

import java.util.ArrayList;
import java.util.List;
import net.mypapit.rempit.scenery.Scenery;
import net.mypapit.rempit.track.TrackData;
import net.mypapit.rempit.track.TrackSegment;

/** Fixed world anchors. Dimensions include roof overhangs, contact patches and wind displacement. */
final class SceneryLayout {
	enum Kind {
		PALM(15,24), BOAT(11,10), PYLON(42,72), VILLAGE(36,21), SHIP(48,25), ISLAND(105,55),
		SHOP(27,31), TREE(12,26), STOP(12,12), POLE(7,23), TANK(13,45),
		BLOCK(35,78), OFFICE(35,150), SPIRE(40,220), MAST(15,115), CRANE(37,92),
		AD(10,34), EXIT(16,23), DECK(12,33), MRT(10,30);

		final float radius, height;
		Kind(float radius, float height) {
			this.radius = radius;
			this.height = height;
		}
		boolean span() { return this == DECK || this == MRT; }
	}

	record Item(Kind kind, float x, float z, float yaw, float heightScale, float lengthScale,
			int seed, boolean landmark) {
		float radius() {
			return kind.span() ? kind.radius + 40 * lengthScale : kind.radius;
		}
	}

	// Each road quad fits inside a capsule around its centreline, even at mitred ends.
	private record Road(float x, float z, float dx, float dz, float inverseLength2, float width) {
		boolean intersects(float px, float pz, float radius) {
			float a = px - x, b = pz - z;
			float t = Math.max(0, Math.min(1, (a * dx + b * dz) * inverseLength2));
			a -= dx * t;
			b -= dz * t;
			return a*a + b*b < (width + radius) * (width + radius);
		}
	}

	final Scenery theme;
	final List<Item> items = new ArrayList<>();
	private final List<Road> roads = new ArrayList<>();

	SceneryLayout(TrackData data, Scenery theme, float scale) {
		this.theme = theme;
		List<TrackSegment> segments = data.trackSegments;
		for (int i = 0; i < segments.size(); i++) {
			TrackSegment s = segments.get(i);
			float dx = (s.x2 - s.x1) * scale, dz = (s.y2 - s.y1) * scale;
			float x = s.x1 * scale, z = s.y1 * scale;
			float width = scale * Math.max(Math.max(-s.l1, s.r1), Math.max(-s.l2, s.r2)) + 3;
			if (i == 0) { x -= dx * 5; z -= dz * 5; }
			int count = 1 + (i == 0 ? 5 : 0) + (i == segments.size()-1 ? 5 : 0);
			dx *= count;
			dz *= count;
			roads.add(new Road(x, z, dx, dz, 1 / (dx*dx + dz*dz), width));
		}
		int salt = Long.hashCode(data.randomSeed) ^ theme.name().hashCode();
		float previousX = 0, previousZ = 0;
		for (int i = 0; i < segments.size(); i++) {
			TrackSegment s = segments.get(i);
			float x = (s.x1+s.x2)*scale*.5f, z = (s.y1+s.y2)*scale*.5f;
			float yaw = (float)Math.atan2(s.x2-s.x1, s.y2-s.y1);
			float nx = (float)Math.cos(yaw), nz = -(float)Math.sin(yaw);
			int h = TrackProps.hash(salt + i);
			if (theme == Scenery.FLYOVER_KL) {
				float ax = x - nx*91, az = z - nz*91;
				if (i > 0) {
					float dx = ax-previousX, dz = az-previousZ;
					float len = (float)Math.hypot(dx, dz);
					if (len > 20 && len < 155)
						add((i / 12) % 2 == 0 ? Kind.DECK : Kind.MRT, (ax+previousX)/2,
								(az+previousZ)/2, (float)Math.atan2(dx,dz), 1, len/80, h, false);
				}
				previousX = ax;
				previousZ = az;
			}
			for (int side = -1; side <= 1; side += 2) {
				int seed = TrackProps.hash(h + side);
				float angle = yaw + (side > 0 ? (float)Math.PI : 0);
				float a = side*nx, b = side*nz;
				float variation = TrackProps.jitter(seed, 2);
				switch (theme) {
				case STREET:
					add(Kind.SHOP,x+a*82,z+b*82,angle,1,1,seed,false);
					Kind street = seed%7 == 0 ? Kind.STOP : seed%2 == 0 ? Kind.TREE : Kind.POLE;
					add(street,x+a*63-nz*33,z+b*63+nx*33,angle,1,1,h,false);
					if (i%7 == 0) add(Kind.TANK,x+a*143,z+b*143,angle,1,1,h,false);
					break;
				case PESISIR:
					if (i%8 == 3) add(Kind.PYLON,x+a*94,z+b*94,angle,1,1,seed,false);
					else if (seed%4 != 0) add(Kind.PALM,x+a*66,z+b*66,angle+variation,.93f+.15f*variation,1,seed,false);
					if (seed%3 == 0) add(Kind.BOAT,x+a*124,z+b*124,angle+variation,1,1,h,false);
					if (seed%5 == 0) add(Kind.VILLAGE,x+a*195,z+b*195,angle,1,1,h,false);
					if (i%8 == 0) add(Kind.SHIP,x+a*340,z+b*340,angle,1,1,h,true);
					if (i%4 == 0 && .55f*a+.83f*b < .75f) {
						float offshore = 590 + 165*variation;
						add(Kind.ISLAND,x+a*offshore,z+b*offshore,angle,1+.3f*variation,1,h,true);
					}
					continue;
				case FLYOVER_KL:
					if (side > 0 && i%2 == 0)
						add(i%6 == 4 ? Kind.EXIT : Kind.AD,x+a*66,z+b*66,angle-.85f,1,1,i/2,false);
					if (i%9 == 3) add(side > 0 ? Kind.MAST : Kind.CRANE,x+a*155,z+b*155,angle,1,1,h,true);
					break;
				}
				boolean city = theme == Scenery.FLYOVER_KL;
				// Distant foothills use the same rounded mesh as offshore islands.
				if (i%7 == 0) {
					float ridge = 915 + variation*140;
					add(Kind.ISLAND,x+a*ridge,z+b*ridge,angle,city ? 2.4f : 1.8f,1,seed,true);
				}
				for (int row = 0; row < 3; row++) {
					if (i % (1 << row) != 0) continue;
					int key = TrackProps.hash(seed+row);
					float offset = 210 + row*row*115 + 48*TrackProps.jitter(key, 1);
					Kind k = !city || key%3 == 0 ? Kind.BLOCK : key%7 == 0 ? Kind.SPIRE : Kind.OFFICE;
					float height = (city ? .95f : .58f) + .27f*TrackProps.jitter(key, 3);
					add(k,x+a*offset,z+b*offset,angle,height,1,key,row > 0 || k == Kind.SPIRE);
				}
			}
		}
	}

	private void add(Kind kind,float x,float z,float yaw,float height,float length,int seed,boolean landmark) {
		Item item = new Item(kind,x,z,yaw,height,length,seed,landmark);
		if (!clear(item)) return;
		if (!kind.span()) {
			for (int i = items.size()-1; i >= 0; i--) {
				Item other = items.get(i);
				float dx = other.x-x, dz = other.z-z, r = kind.radius+other.radius();
				if (dx*dx+dz*dz < r*r) return;
			}
		}
		items.add(item);
	}

	boolean clear(Item item) {
		// Overlapping discs cover the full span, including the extra length at joints.
		int steps = item.kind.span() ? (int)Math.ceil(8*item.lengthScale) : 0;
		float dx = (float)Math.sin(item.yaw), dz = (float)Math.cos(item.yaw);
		for (int j = 0; j <= steps; j++) {
			float d = steps == 0 ? 0 : (80f*j/steps-40)*item.lengthScale;
			for (int i = 0; i < roads.size(); i++)
				if (roads.get(i).intersects(item.x+d*dx,item.z+d*dz,item.kind.radius)) return false;
		}
		return true;
	}
}
