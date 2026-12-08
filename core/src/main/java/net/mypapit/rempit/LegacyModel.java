/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

public class LegacyModel {
	public final LegacySubMesh[] subMeshes;

	public LegacyModel(LegacySubMesh[] subMeshes) {
		this.subMeshes = subMeshes;
	}

	public LegacySubMesh[] getSubMeshes() {
		return subMeshes;
	}

	public void dispose() {
		if (subMeshes == null) return;
		for (LegacySubMesh sm : subMeshes) {
			if (sm != null && sm.mesh != null) {
				sm.mesh.dispose();
			}
		}
	}
}
