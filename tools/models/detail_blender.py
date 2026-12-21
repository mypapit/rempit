"""Build the Rempit detail meshes with Blender 4.3.
blender -b -t 2 --python-exit-code 1 -P tools/models/detail_blender.py

Run after gen_kapcai.py. Keep the original body UVs, bone map and axle origins.
All coordinates use the game's Y-up, Z-forward convention.
"""
from math import cos, sin, tau
from pathlib import Path

import bmesh
from mathutils import Vector, Matrix

DATA = Path(__file__).resolve().parents[2] / 'app/src/main/assets/data'
MARK = '# Blender Rempit details'
SPORT = dict(rubber=(90, 141), alloy=(105, 22), gold=(69, 200), carbon=(310, 25),
             paint=(190, 38), steel=(40, 247))
# Each UV selects both a colour and the corresponding rider.skeleton.png joint.
RIDER = dict(shell=(115, 320), visor=(115, 365), flash=(110, 430),
             suit=(100, 510), piping=(160, 440), left=(145, 105), right=(550, 170))
KAPCAI = dict(black=(3, 1), chrome=(1, 3), gold=(5, 3), red=(1, 5), amber=(3, 5))


def start(palette, size):
    global bm, colours
    bm = bmesh.new()
    colours = {key: (x / size, 1 - y / size) for key, (x, y) in palette.items()}


def finish(name, material, replace=False):
    # The legacy loader requires positive indices and v/vt/vn for every corner.
    path = DATA / (name + '.obj')
    base = ('mtllib ' + name + '.mtl\n' if replace else
            path.read_bytes().decode().split(MARK)[0])
    offsets = [sum(line.startswith(k + ' ') for line in base.splitlines())
               for k in ('v', 'vt', 'vn')]
    bm.verts.index_update()
    bm.normal_update()
    smooth_normals = [v.normal.copy() for v in bm.verts]
    bmesh.ops.triangulate(bm, faces=list(bm.faces), quad_method='FIXED')
    out = [MARK, 'o ' + name + 'Details', 'usemtl ' + material]
    for v in bm.verts:
        out.append('v %.6f %.6f %.6f' % tuple(v.co))
    for uv in colours.values():
        out.append('vt %.7f %.7f' % uv)
    normals = {}
    faces = []
    for f in sorted(bm.faces, key=lambda face: sorted(v.index for v in face.verts)):
        corners = []
        vertices = list(f.verts)
        first = min(range(3), key=lambda i: vertices[i].index)
        a, b, c = vertices[first:] + vertices[:first]
        normal = (b.co - a.co).cross(c.co - a.co).normalized()
        for v in (a, b, c):
            n = tuple(round(x, 5) + 0.0 for x in (smooth_normals[v.index] if f.smooth else normal))
            ni = normals.setdefault(n, len(normals) + 1)
            corners.append('%d/%d/%d' % (offsets[0] + v.index + 1,
                                         offsets[1] + f.material_index + 1, offsets[2] + ni))
        faces.append('f ' + ' '.join(corners))
    out.extend('vn %.6f %.6f %.6f' % n for n in normals)
    path.write_bytes((base + '\n'.join(out + faces) + '\n').encode())
    print(name, len(faces), 'detail triangles')
    bm.free()


def coat(faces, colour, smooth=False):
    for f in faces:
        f.material_index = list(colours).index(colour)
        f.smooth = smooth


def part(op, colour, matrix, smooth=False, **kwargs):
    verts = op(bm, matrix=matrix, **kwargs)['verts']
    coat({f for v in verts for f in v.link_faces}, colour, smooth)


def pad(center, radii, colour, tilt=0):
    transform = Matrix.Translation(center) @ Matrix.Rotation(tilt, 4, 'X')
    part(bmesh.ops.create_uvsphere, colour, transform @ Matrix.Diagonal((*radii, 1)),
         True, u_segments=12, v_segments=6, radius=1)


def tube(a, b, radius, colour, sides=8, end=None):
    a, b = Vector(a), Vector(b)
    rot = (b - a).to_track_quat('Z', 'Y').to_matrix().to_4x4()
    part(bmesh.ops.create_cone, colour, Matrix.Translation((a+b)/2) @ rot,
         segments=sides, radius1=radius, radius2=end or radius, depth=(b-a).length,
         cap_ends=True)


def lathe(profile, colour, count=32, smooth=False):
    # Closed section swept around the wheel axle.
    rings = [[bm.verts.new((x, r*cos(i*tau/count), r*sin(i*tau/count)))
              for i in range(count)] for x, r in profile]
    faces = []
    for a, b in zip(rings, rings[1:] + rings[:1]):
        for i in range(count):
            faces.append(bm.faces.new((a[i-1], b[i-1], b[i], a[i])))
    bmesh.ops.recalc_face_normals(bm, faces=faces)
    coat(faces, colour, smooth)


def wheel(rear):
    start(SPORT, 400)
    w, r = (.30, 1) if rear else (.15, .95)
    lathe([(-w, .74), (-w, .82), (-.72*w, r-.04), (-.28*w, r),
           (.28*w, r), (.72*w, r-.04), (w, .82), (w, .74)], 'rubber', smooth=True)
    lathe([(-w, .68), (-w, .76), (w, .76), (w, .68)], 'carbon')
    tube((-.19, 0, 0), (.19, 0, 0), .16, 'alloy', 16)
    for side in (-1, 1):
        x = side*w
        lathe([(x, .715), (x, .75), (x*1.025, .75), (x*1.025, .715)], 'gold')
        for i in range(5):
            a = i*tau/5
            b = a + side*.24
            tube((0, .11*cos(a), .11*sin(a)), (side*w*.55, .71*cos(b), .71*sin(b)),
                 .073, 'gold', 6, .036)
    for x in ([-.17] if rear else [-.14, .14]):
        radius = .34 if rear else .46
        lathe([(x-.012, radius-.105), (x-.012, radius),
               (x+.012, radius), (x+.012, radius-.105)], 'steel', 24)
        for i in range(6):
            a = i*tau/6
            tube((x, 0, 0), (x, (radius-.08)*cos(a), (radius-.08)*sin(a)), .035, 'alloy', 5)
    finish('bikeRearWheel' if rear else 'bikeFrontWheel', 'TextureMapped', True)


def sport():
    start(SPORT, 400)
    for s in (-1, 1):
        # Inverted forks, lower sliders and radial brake calipers.
        tube((s*.22, 0, 2.35), (s*.22, .80, 2.01), .064, 'steel')
        tube((s*.22, .70, 2.05), (s*.22, 1.69, 1.63), .086, 'gold')
        pad((s*.18, .12, 1.94), (.074, .17, .10), 'gold', -.3)
        tube((s*.32, .06, -.78), (s*.71, .06, -.78), .052, 'alloy')
        # Raised tail rails flank the under-seat exhaust.
        tube((s*.38, 1.48, -1.32), (s*.21, 2.07, -2.46), .13, 'paint', 8, .075)
        tube((s*.32, 1.70, -1.68), (s*.22, 2.12, -2.44), .038, 'gold')
    tube((0, 2.10, -2.66), (0, 2.16, -2.79), .188, 'alloy', 16)
    tube((0, 2.16, -2.79), (0, 2.166, -2.803), .14, 'rubber', 16)
    finish('bikeBody', 'TextureMapped')


def underbone():
    start(KAPCAI, 8)
    for s in (-1, 1):
        # Gold coil-over springs around the existing twin dampers.
        axis = Vector((s*.015, .92, .35))
        u = Vector((.105, 0, 0))
        v = axis.normalized().cross(u)
        # Sweep one continuous wire, avoiding hidden caps at every bend.
        for i in range(41):
            angle = i*tau/8
            radial = u*cos(angle) + v*sin(angle)
            p = Vector((s*.336, .10, -2.15)) + axis*(.20+i*.017) + radial
            ring = [bm.verts.new(p + .022*(radial.normalized()*cos(j*tau/5)
                                           + axis.normalized()*sin(j*tau/5))) for j in range(5)]
            if i:
                for j in range(5):
                    coat([bm.faces.new((prev[j-1], ring[j-1], ring[j], prev[j]))], 'gold', True)
            prev = ring
        tube((s*.15, 1.26, -2.81), (s*.34, 1.24, -2.79), .04, 'black')
        pad((s*.34, 1.245, -2.80), (.087, .064, .098), 'amber')
        tube((s*.29, .02, 0), (s*.395, .02, 0), .245, 'chrome', 16)
        tube((s*.395, .02, 0), (s*.41, .02, 0), .175, 'black', 16)
    pad((0, 1.31, -2.90), (.21, .095, .065), 'red')
    tube((.46, .18, -2.24), (.47, .22, -2.36), .13, 'gold', 12)
    finish('kapcaiBody', 'KapcaiChrome')


def rider():
    start(RIDER, 1024)
    # Full-face shell with a wraparound silver visor and twin crown stripes.
    rings = []
    for y, width, depth, z in [(2.04,.38,.45,2.97), (2.35,.59,.74,2.98),
                               (2.64,.69,.87,2.93), (2.73,.71,.91,2.92),
                               (3.26,.70,.89,2.90), (3.37,.65,.85,2.90),
                               (3.68,.47,.61,2.87), (3.88,.24,.34,2.84),
                               (3.97,.05,.08,2.82)]:
        rings.append([bm.verts.new((width*sin(i*tau/20), y, z+depth*cos(i*tau/20)))
                      for i in range(20)])
    for j, (a, b) in enumerate(zip(rings, rings[1:])):
        for i in range(20):
            colour = 'shell'
            if j == 3 and (i <= 5 or i >= 16):
                colour = 'visor'
            elif j == 2 or (j >= 4 and i in (1, 8, 11, 18)):
                colour = 'flash'
            coat([bm.faces.new((a[i-1], a[i], b[i], b[i-1]))], colour, True)
    coat([bm.faces.new(rings[0][::-1]), bm.faces.new(rings[-1])], 'shell')
    pad((0, 2.23, 1.23), (.52, .31, .82), 'suit', -.69)
    for s in (-1, 1):
        pad((s*.18, 2.27, 1.19), (.069, .275, .71), 'piping', -.69)
        tube((s*.64, 3, 2.95), (s*.73, 3, 2.95), .122, 'flash', 12)
        pad((s*1.04, 2.08, 2.01), (.38, .37, .45), 'piping', -.42)
        pad((s*1.04, -1.35, 1.99), (.17, .27, .31), 'left' if s < 0 else 'right')
    finish('rider', 'Material')


wheel(False)
wheel(True)
sport()
underbone()
rider()
