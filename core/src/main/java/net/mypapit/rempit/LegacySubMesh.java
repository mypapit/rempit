/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.graphics.Mesh;

public class LegacySubMesh {
	public String name;
	public Mesh mesh;
	public int primitiveType;
	public LegacyMaterial material;

	public LegacySubMesh(String name, Mesh mesh, int primitiveType) {
		this.name = name;
		this.mesh = mesh;
		this.primitiveType = primitiveType;
	}

	public Mesh getMesh() {
		return mesh;
	}

	public void setMesh(Mesh mesh) {
		this.mesh = mesh;
	}
}
