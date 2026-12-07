package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import net.mypapit.rempit.ConfigHelper.BikeClass;

class BikeClassTest {
	@Test
	void legacyKapcaiNamesMapTo125() {
		assertEquals(BikeClass.KAPCAI_125, BikeClass.fromStoredName("KAPCAI_150"));
		assertEquals(BikeClass.KAPCAI_125, BikeClass.fromStoredName("Kapcai 150"));
		assertEquals(BikeClass.KAPCAI_125, BikeClass.fromStoredName("Kapcai 125"));
	}

	@Test
	void currentNamesAndLabelsResolve() {
		for (BikeClass bc : BikeClass.values()) {
			assertEquals(bc, BikeClass.fromStoredName(bc.name()));
			assertEquals(bc, BikeClass.fromStoredName(bc.displayName));
		}
		assertNull(BikeClass.fromStoredName("Moped 50"));
		assertNull(BikeClass.fromStoredName(null));
	}
}
