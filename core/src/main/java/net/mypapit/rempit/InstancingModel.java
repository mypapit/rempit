/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;

public class InstancingModel {
	private final LegacyModel model;
	private final Mesh[] meshes;
	private final int[] nIndicesPerCopy;
	public final int copies;

	public InstancingModel(LegacyModel model, int copies) {
		this.model = model;
		this.copies = copies;
		LegacySubMesh[] subMeshes = model.getSubMeshes();
		meshes = new Mesh[subMeshes.length];
		nIndicesPerCopy = new int[subMeshes.length];
		for (int i = 0; i < meshes.length; ++i) {
			VertexAttributes vas = subMeshes[i].mesh.getVertexAttributes();
			VertexAttribute[] vaa = new VertexAttribute[vas.size()];
			for (int j = 0; j < vaa.length; ++j) vaa[j] = vas.get(j);
			meshes[i] = new Mesh(true,
					subMeshes[i].mesh.getNumVertices() * copies,
					subMeshes[i].mesh.getNumIndices() * copies, vaa);

			int nVertex = subMeshes[i].mesh.getNumVertices();
			int sizeVertex = subMeshVertexSizeFloats(subMeshes[i].mesh);
			float[] vertices = new float[nVertex * sizeVertex];
			float[] vertices2 = new float[nVertex * sizeVertex * copies];
			subMeshes[i].mesh.getVertices(vertices);
			int nIndices = subMeshes[i].mesh.getNumIndices();
			short[] indices = new short[nIndices];
			short[] indices2 = new short[nIndices * copies];
			subMeshes[i].mesh.getIndices(indices);

			nIndicesPerCopy[i] = nIndices;

			VertexAttribute skeAttr = null;
			int skeIdOffset = 0;
			for (int k = 0; k < vaa.length; ++k) {
				if (vaa[k].alias.equals("a_skeleton")) {
					skeAttr = vaa[k];
					skeIdOffset = vaa[k].offset / 4;
					break;
				}
			}

			int maxSkeId = 0;
			if (skeAttr != null) {
				for (int k = 0; k < nVertex; ++k) {
					int skeId = (int) Math.round(vertices[k * sizeVertex + skeIdOffset]);
					if (skeId > maxSkeId) maxSkeId = skeId;
				}
			}

			for (int k = 0; k < copies; ++k) {
				System.arraycopy(vertices, 0, vertices2, k * vertices.length, vertices.length);
				System.arraycopy(indices, 0, indices2, k * nIndices, indices.length);
				for (int l = 0; l < nIndices; ++l)
					indices2[k * nIndices + l] += k * nVertex;
				if (skeAttr != null) {
					for (int l = 0; l < nVertex; ++l) {
						int skeId = (int) Math.round(vertices2[k * vertices.length + l * sizeVertex + skeIdOffset]);
						if (skeId != 0)
							vertices2[k * vertices.length + l * sizeVertex + skeIdOffset] = skeId + k * maxSkeId;
					}
				}
			}

			meshes[i].setVertices(vertices2);
			meshes[i].setIndices(indices2);
		}
	}

	private static int subMeshVertexSizeFloats(Mesh mesh) {
		return mesh.getVertexSize() / 4;
	}

	public void render(ShaderProgram program, int nInst) {
		LegacySubMesh[] subMeshes = model.getSubMeshes();
		for (int i = 0; i < meshes.length; i++) {
			LegacySubMesh subMesh = subMeshes[i];
			if (i == 0) {
				subMesh.material.bind(program);
			} else if (!subMeshes[i - 1].material.equals(subMesh.material)) {
				subMesh.material.bind(program);
			}
			meshes[i].render(program, subMesh.primitiveType, 0, nInst * nIndicesPerCopy[i]);
		}
	}

	public void dispose() {
		for (int i = 0; i < meshes.length; ++i) {
			meshes[i].dispose();
		}
		model.dispose();
	}
}
