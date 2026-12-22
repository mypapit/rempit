"""Blender background step for gen_lod.py. Export faceted crowns at two resolutions."""
import bmesh
import json
import sys

levels = []
for n in (2, 1):
    mesh = bmesh.new()
    bmesh.ops.create_icosphere(mesh, subdivisions=n, radius=1)
    levels.append([[tuple(v.co) for v in face.verts] for face in mesh.faces])
    mesh.free()
with open(sys.argv[-1], 'w') as out:
    json.dump(levels, out)
