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
