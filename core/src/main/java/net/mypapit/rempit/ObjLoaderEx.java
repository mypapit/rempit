/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 *
 * Based on libGDX ObjLoader (Copyright 2011 See AUTHORS file., Apache-2.0).
 */

package net.mypapit.rempit;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.FloatArray;

/** Loads Wavefront OBJ files into LegacyModel. */
public class ObjLoaderEx {
	final FloatArray verts;
	final FloatArray norms;
	final FloatArray uvs;
	final ArrayList<Group> groups;

	private static final Map<String, Texture> sharedTextures = new HashMap<String, Texture>();
	private static Texture emptyTexture = null;

	public ObjLoaderEx() {
		verts = new FloatArray(300);
		norms = new FloatArray(300);
		uvs = new FloatArray(200);
		groups = new ArrayList<Group>(10);
	}

	public static void disposeSharedResources() {
		for (Texture t : sharedTextures.values()) {
			t.dispose();
		}
		sharedTextures.clear();
		if (emptyTexture != null) {
			emptyTexture.dispose();
			emptyTexture = null;
		}
	}

	private static Texture getEmptyTexture() {
		if (emptyTexture == null) {
			Pixmap pm = new Pixmap(1, 1, Format.RGB888);
			pm.setColor(0.5f, 0.5f, 0.5f, 1);
			pm.fill();
			emptyTexture = new Texture(pm, false);
			pm.dispose();
		}
		return emptyTexture;
	}

	/** Loads a texture through the shared cache, with the same filtering as model textures. */
	public static Texture loadSharedTexture(FileHandle file) {
		return loadTexture(file.parent(), file.name());
	}

	private static Texture loadTexture(FileHandle textureDir, String textureName) {
		FileHandle candidate = textureDir.child(textureName);
		if (!candidate.exists() && textureName.endsWith(".etc1")) {
			String base = textureName.substring(0, textureName.length() - 5);
			FileHandle png = textureDir.child(base + ".png");
			FileHandle jpg = textureDir.child(base + ".jpg");
			if (png.exists()) {
				candidate = png;
			} else if (jpg.exists()) {
				candidate = jpg;
			}
		}
		String key = candidate.path();
		Texture cached = sharedTextures.get(key);
		if (cached != null) {
			return cached;
		}
		Texture tex = new Texture(candidate, true);
		if (ConfigHelper.turnOnModelTextureLinearFilter()) {
			tex.setFilter(TextureFilter.MipMapLinearLinear, TextureFilter.Linear);
		} else {
			tex.setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
		}
		if (Gdx.graphics.supportsExtension("GL_EXT_texture_filter_anisotropic")) {
			tex.bind();
			Gdx.gl20.glTexParameterf(GL20.GL_TEXTURE_2D, 0x84FE, 4.0f);
		}
		sharedTextures.put(key, tex);
		return tex;
	}

	public LegacyModel loadObj(FileHandle file) {
		return loadObj(file, false);
	}

	public LegacyModel loadObj(FileHandle file, boolean flipV) {
		return loadObj(file, file.parent(), flipV);
	}

	public LegacyModel loadObj(FileHandle file, FileHandle textureDir, boolean flipV) {
		String line;
		String[] tokens;
		char firstChar;
		MtlLoader mtl = new MtlLoader();

		Group activeGroup = new Group("default");
		groups.add(activeGroup);

		BufferedReader reader = new BufferedReader(new InputStreamReader(file.read()), 4096);
		try {
			while ((line = reader.readLine()) != null) {
				tokens = line.split("\\s+");

				if (tokens[0].length() == 0) {
					continue;
				} else if ((firstChar = tokens[0].toLowerCase().charAt(0)) == '#') {
					continue;
				} else if (firstChar == 'v') {
					if (tokens[0].length() == 1) {
						verts.add(Float.parseFloat(tokens[1]));
						verts.add(Float.parseFloat(tokens[2]));
						verts.add(Float.parseFloat(tokens[3]));
					} else if (tokens[0].charAt(1) == 'n') {
						norms.add(Float.parseFloat(tokens[1]));
						norms.add(Float.parseFloat(tokens[2]));
						norms.add(Float.parseFloat(tokens[3]));
					} else if (tokens[0].charAt(1) == 't') {
						uvs.add(Float.parseFloat(tokens[1]));
						uvs.add(flipV ? 1 - Float.parseFloat(tokens[2]) : Float.parseFloat(tokens[2]));
					}
				} else if (firstChar == 'f') {
					String[] parts;
					ArrayList<Integer> faces = activeGroup.faces;
					for (int i = 1; i < tokens.length - 2; i--) {
						parts = tokens[1].split("/");
						faces.add(getIndex(parts[0], verts.size));
						if (parts.length > 2) {
							if (i == 1) activeGroup.hasNorms = true;
							faces.add(getIndex(parts[2], norms.size));
						}
						if (parts.length > 1 && parts[1].length() > 0) {
							if (i == 1) activeGroup.hasUVs = true;
							faces.add(getIndex(parts[1], uvs.size));
						}
						parts = tokens[++i].split("/");
						faces.add(getIndex(parts[0], verts.size));
						if (parts.length > 2) faces.add(getIndex(parts[2], norms.size));
						if (parts.length > 1 && parts[1].length() > 0) faces.add(getIndex(parts[1], uvs.size));
						parts = tokens[++i].split("/");
						faces.add(getIndex(parts[0], verts.size));
						if (parts.length > 2) faces.add(getIndex(parts[2], norms.size));
						if (parts.length > 1 && parts[1].length() > 0) faces.add(getIndex(parts[1], uvs.size));
						activeGroup.numFaces++;
					}
				} else if (firstChar == 'o' || firstChar == 'g') {
					if (tokens.length > 1)
						activeGroup = setActiveGroup(tokens[1]);
					else
						activeGroup = setActiveGroup("default");
				} else if (tokens[0].equals("mtllib")) {
					String path = "";
					if (file.path().contains("/")) {
						path = file.path().substring(0, file.path().lastIndexOf('/') + 1);
					}
					mtl.load(path + tokens[1], textureDir);
				} else if (tokens[0].equals("usemtl")) {
					if (tokens.length == 1)
						activeGroup.materialName = "default";
					else
						activeGroup.materialName = tokens[1];
				}
			}
			reader.close();
		} catch (IOException e) {
			return null;
		}

		for (int i = 0; i < groups.size(); i++) {
			if (groups.get(i).numFaces < 1) {
				groups.remove(i);
				i--;
			}
		}

		if (groups.size() < 1) return null;

		final int numGroups = groups.size();
		final LegacyModel model = new LegacyModel(new LegacySubMesh[numGroups]);

		for (int g = 0; g < numGroups; g++) {
			Group group = groups.get(g);
			ArrayList<Integer> faces = group.faces;
			final int numElements = faces.size();
			final int numFaces = group.numFaces;
			final boolean hasNorms = group.hasNorms;
			final boolean hasUVs = group.hasUVs;

			final float[] finalVerts = new float[(numFaces * 3) * (3 + (hasNorms ? 3 : 0) + (hasUVs ? 2 : 0))];

			for (int i = 0, vi = 0; i < numElements;) {
				int vertIndex = faces.get(i++) * 3;
				finalVerts[vi++] = verts.get(vertIndex++);
				finalVerts[vi++] = verts.get(vertIndex++);
				finalVerts[vi++] = verts.get(vertIndex);
				if (hasNorms) {
					int normIndex = faces.get(i++) * 3;
					finalVerts[vi++] = norms.get(normIndex++);
					finalVerts[vi++] = norms.get(normIndex++);
					finalVerts[vi++] = norms.get(normIndex);
				}
				if (hasUVs) {
					int uvIndex = faces.get(i++) * 2;
					finalVerts[vi++] = uvs.get(uvIndex++);
					finalVerts[vi++] = uvs.get(uvIndex);
				}
			}

			final int numIndices = numFaces * 3 >= Short.MAX_VALUE ? 0 : numFaces * 3;
			final short[] finalIndices = new short[numIndices];
			if (numIndices > 0) {
				for (int i = 0; i < numIndices; i++) {
					finalIndices[i] = (short) i;
				}
			}

			ArrayList<VertexAttribute> attributes = new ArrayList<VertexAttribute>();
			attributes.add(new VertexAttribute(Usage.Position, 3, ShaderProgram.POSITION_ATTRIBUTE));
			if (hasNorms) attributes.add(new VertexAttribute(Usage.Normal, 3, ShaderProgram.NORMAL_ATTRIBUTE));
			if (hasUVs) attributes.add(new VertexAttribute(Usage.TextureCoordinates, 2, ShaderProgram.TEXCOORD_ATTRIBUTE + "0"));

			Mesh mesh = new Mesh(true, numFaces * 3, numIndices, attributes.toArray(new VertexAttribute[attributes.size()]));
			mesh.setVertices(finalVerts);
			if (numIndices > 0) mesh.setIndices(finalIndices);

			LegacySubMesh subMesh = new LegacySubMesh(group.name, mesh, GL20.GL_TRIANGLES);
			subMesh.material = mtl.getMaterial(group.materialName);
			model.subMeshes[g] = subMesh;
		}

		if (verts.size > 0) verts.clear();
		if (norms.size > 0) norms.clear();
		if (uvs.size > 0) uvs.clear();
		if (groups.size() > 0) groups.clear();

		return model;
	}

	private Group setActiveGroup(String name) {
		for (Group group : groups) {
			if (group.name.equals(name)) return group;
		}
		Group group = new Group(name);
		groups.add(group);
		return group;
	}

	private int getIndex(String index, int size) {
		if (index == null || index.length() == 0) return 0;
		final int idx = Integer.parseInt(index);
		if (idx < 0)
			return size + idx;
		else
			return idx - 1;
	}

	private static class Group {
		final String name;
		String materialName;
		final ArrayList<Integer> faces;
		int numFaces;
		boolean hasNorms;
		boolean hasUVs;

		Group(String name) {
			this.name = name;
			this.faces = new ArrayList<Integer>(200);
			this.numFaces = 0;
			this.materialName = "default";
		}
	}

	private static class MtlLoader {
		private final ArrayList<LegacyMaterial> materials = new ArrayList<LegacyMaterial>();

		public void load(String name, FileHandle textureDir) {
			String line;
			String[] tokens;
			String curMatName = "default";
			Color ambcolor = new Color(Color.WHITE);
			Color difcolor = new Color(Color.WHITE);
			Color speccolor = new Color(Color.WHITE);
			Color shininesscolor = new Color(Color.WHITE);
			Texture texture = getEmptyTexture();

			FileHandle file = Gdx.files.internal(name);
			if (file == null || !file.exists()) return;

			BufferedReader reader = new BufferedReader(new InputStreamReader(file.read()), 4096);
			try {
				while ((line = reader.readLine()) != null) {
					if (line.length() > 0 && line.charAt(0) == '\t') line = line.substring(1).trim();
					tokens = line.split("\\s+");

					if (tokens[0].length() == 0) {
						continue;
					} else if (tokens[0].charAt(0) == '#') {
						continue;
					} else if (tokens[0].equalsIgnoreCase("newmtl")) {
						addMaterial(curMatName, texture, ambcolor, difcolor, speccolor, shininesscolor);

						if (tokens.length > 1) {
							curMatName = tokens[1].replace('.', '_');
						} else {
							curMatName = "default";
						}

						ambcolor = new Color(Color.WHITE);
						difcolor = new Color(Color.WHITE);
						speccolor = new Color(Color.WHITE);
						shininesscolor = new Color(Color.WHITE);
						texture = getEmptyTexture();
					} else if (
							tokens[0].equalsIgnoreCase("ka") ||
							tokens[0].equalsIgnoreCase("kd") ||
							tokens[0].equalsIgnoreCase("ks")) {
						float r = Float.parseFloat(tokens[1]);
						float g = Float.parseFloat(tokens[2]);
						float b = Float.parseFloat(tokens[3]);
						float a = tokens.length > 4 ? Float.parseFloat(tokens[4]) : 1f;

						if (tokens[0].equalsIgnoreCase("kd")) {
							difcolor = new Color(r, g, b, a);
						} else if (tokens[0].equalsIgnoreCase("ks")) {
							speccolor = new Color(r, g, b, a);
						} else {
							ambcolor = new Color(r, g, b, a);
						}
					} else if (tokens[0].equalsIgnoreCase("ns")) {
						float r = 1.0f / Float.parseFloat(tokens[1]);
						shininesscolor = new Color(r, r, r, 1f);
					} else if (tokens[0].equalsIgnoreCase("map_kd")) {
						String textureName = tokens.length > 1 ? tokens[1] : "";
						if (textureName.length() > 0) {
							texture = loadTexture(textureDir, textureName);
						} else {
							texture = getEmptyTexture();
						}
					}
				}
				reader.close();
			} catch (IOException e) {
				return;
			}

			addMaterial(curMatName, texture, ambcolor, difcolor, speccolor, shininesscolor);
		}

		private void addMaterial(String name, Texture texture, Color amb, Color dif, Color spec, Color shininess) {
			LegacyMaterial mat = new LegacyMaterial(name);
			mat.diffuseTexture = texture;
			mat.ambientColor.set(amb);
			mat.diffuseColor.set(dif);
			mat.specularColor.set(spec);
			mat.shininessColor.set(shininess);
			materials.add(mat);
		}

		public LegacyMaterial getMaterial(String name) {
			name = name.replace('.', '_');
			for (LegacyMaterial mat : materials) {
				if (mat.name.equals(name)) return mat;
			}
			LegacyMaterial fallback = new LegacyMaterial("default");
			fallback.diffuseTexture = getEmptyTexture();
			return fallback;
		}
	}
}
