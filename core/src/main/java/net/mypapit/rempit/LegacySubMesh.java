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
