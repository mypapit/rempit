package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.geom.Line2D;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import net.mypapit.rempit.scenery.Scenery;
import net.mypapit.rempit.track.CircuitPreset;
import net.mypapit.rempit.track.TrackData;
import net.mypapit.rempit.track.TrackSegLines;
import net.mypapit.rempit.track.TrackSegLine;

class SceneryLayoutTest {
	@Test void budgetsAndBoundaries() {
		assertEquals(0, SceneryQuality.lod(159.99f));
		assertEquals(1, SceneryQuality.lod(160));
		assertEquals(1, SceneryQuality.lod(399.99f));
		assertEquals(2, SceneryQuality.lod(400));
		assertEquals(.5f, SceneryQuality.smooth(160,140,180));
		assertEquals(0, SceneryQuality.smooth(120,140,180));
		assertEquals(1, SceneryQuality.smooth(200,140,180));
		int i = 0;
		for (ConfigHelper.EffectsQuality preset : ConfigHelper.EffectsQuality.values()) {
			SceneryQuality q = SceneryQuality.from(preset,false);
			assertEquals(new int[]{400,640,800}[i], q.limit(false));
			assertEquals(50+25*i++,q.density);
			assertEquals(1500,q.limit(true));
			assertTrue(SceneryQuality.from(preset,true).density < q.density);
		}
	}

	@Test void fixedSeedAllCircuitsAndThemes() {
		for (CircuitPreset circuit : CircuitPreset.values()) {
			TrackData data = circuit.createGenerator(999939).generate();
			for (Scenery theme : Scenery.values()) {
				SceneryLayout layout = new SceneryLayout(data,theme,40);
				assertFalse(layout.items.isEmpty());
				assertEquals(layout.items,new SceneryLayout(data,theme,40).items);
				assertTrue(layout.items.stream().anyMatch(SceneryLayout.Item::landmark));
				for (SceneryLayout.Item item : layout.items) {
					assertTrue(layout.clear(item));
					// Test the entire viaduct axis against both actual barrier lines.
					double length = item.kind().span() ? 40 * item.lengthScale() : 0;
					double x = Math.sin(item.yaw()) * length, z = Math.cos(item.yaw()) * length;
					var axis = new Line2D.Double(item.x()-x, item.z()-z, item.x()+x, item.z()+z);
					for (var segment : data.trackSegments) {
						var lines = (TrackSegLines) segment.attributes.get("lines");
						assertClear(axis, lines.l, item.kind().radius);
						assertClear(axis, lines.r, item.kind().radius);
					}
				}
			}
		}
	}

	private static void assertClear(Line2D axis, TrackSegLine line, double radius) {
		double x1 = 40 * line.x1, z1 = 40 * line.y1, x2 = 40 * line.x2, z2 = 40 * line.y2;
		assertFalse(axis.intersectsLine(x1, z1, x2, z2));
		assertTrue(Line2D.ptSegDist(x1,z1,x2,z2,axis.getX1(),axis.getY1()) >= radius);
		if (axis.getX1() != axis.getX2() || axis.getY1() != axis.getY2()) {
			assertTrue(Line2D.ptSegDist(x1,z1,x2,z2,axis.getX2(),axis.getY2()) >= radius);
			assertTrue(axis.ptSegDist(x1,z1) >= radius);
			assertTrue(axis.ptSegDist(x2,z2) >= radius);
		}
	}

	@Test void seedChangesPlacementWithoutChangingTheRoad() {
		TrackData data = CircuitPreset.GRAND_PRIX.createGenerator(228309).generate();
		var first = new SceneryLayout(data, Scenery.PESISIR, 40);
		data.randomSeed++;
		var second = new SceneryLayout(data, Scenery.PESISIR, 40);
		assertNotEquals(first.items.stream().map(SceneryLayout.Item::x).toList(),
				second.items.stream().map(SceneryLayout.Item::x).toList());
		var s = data.trackSegments.get(0);
		assertFalse(first.clear(new SceneryLayout.Item(SceneryLayout.Kind.SHOP,
				s.x1*40, s.y1*40, 0, 1, 1, 0, false)));
	}

	@Test void everyMeshFitsItsClearanceEnvelope() throws IOException {
		try (var in = new DataInputStream(new BufferedInputStream(new FileInputStream(
				"../app/src/main/assets/data/scenery/district.bin")))) {
			for (var kind : SceneryLayout.Kind.values()) {
				assertEquals(kind.name(),in.readUTF());
				for (int lod=0; lod<3; lod++) {
					int count = in.readInt();
					assertTrue(count>0 && count%3==0);
					for (int i=0; i<count; i++) {
						float x = in.readFloat(), y = in.readFloat(), z = in.readFloat();
						if (kind.span()) z = Math.max(0, Math.abs(z)-40);
						assertTrue(Math.hypot(x,z)<=kind.radius,kind.name());
						assertTrue(y<=kind.height,kind.name());
						in.skipNBytes(16);
					}
				}
			}
			assertEquals(-1,in.read());
		}
	}
}
