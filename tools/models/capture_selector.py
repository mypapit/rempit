"""Render transparent Race Setup captures. Run with Blender 4.3 after detail_blender.py.
blender -b -t 4 --python-exit-code 1 -P tools/models/capture_selector.py
"""
from pathlib import Path

import math
import bpy
from mathutils import Vector

DATA = Path(__file__).resolve().parents[2] / 'app/src/main/assets/data'
OUT = DATA / 'selector'
OUT.mkdir(exist_ok=True)


def material(mat, image, paint):
    mat.use_nodes = True
    nodes = mat.node_tree.nodes
    link = mat.node_tree.links.new
    texture = nodes.new('ShaderNodeTexImage')
    texture.image = image
    color = texture.outputs['Color']
    if paint:
        # Recolour only the blue fairing, leaving the gold trim and rubber intact.
        rgb = nodes.new('ShaderNodeSeparateColor')
        link(color, rgb.inputs[0])
        mask = nodes.new('ShaderNodeMath')
        mask.operation = 'SUBTRACT'
        link(rgb.outputs[2], mask.inputs[0])
        link(rgb.outputs[1], mask.inputs[1])
        weight = nodes.new('ShaderNodeMath')
        weight.operation = 'MULTIPLY'
        weight.use_clamp = True
        link(mask.outputs[0], weight.inputs[0])
        weight.inputs[1].default_value = 4
        mix = nodes.new('ShaderNodeMixRGB')
        link(weight.outputs[0], mix.inputs[0])
        link(color, mix.inputs[1])
        mix.inputs[2].default_value = paint
        color = mix.outputs[0]
    shader = nodes.get('Principled BSDF')
    link(color, shader.inputs['Base Color'])
    shader.inputs['Roughness'].default_value = .33
    shader.inputs['Metallic'].default_value = .24


def sport_body():
    """Selector-only sport roadster. Blender axes are width, rearward, up."""
    def finish(obj, color, bevel=.025):
        obj.data.materials.append(color)
        edge = obj.modifiers.new('Edge highlights', 'BEVEL')
        edge.width = bevel
        edge.segments = 3
        obj.modifiers.new('Normals', 'WEIGHTED_NORMAL')

    def paint(name, rgb, metal=.35):
        mat = bpy.data.materials.new(name)
        mat.use_nodes = True
        bsdf = mat.node_tree.nodes['Principled BSDF']
        bsdf.inputs['Base Color'].default_value = (*rgb, 1)
        bsdf.inputs['Metallic'].default_value = metal
        bsdf.inputs['Roughness'].default_value = .3
        if name == 'Saddle':
            bsdf.inputs['Roughness'].default_value = .77
        return mat

    def panel(profile, width, color, bevel=.04, center=0):
        n = len(profile)
        vertices = [(center+s*width, y, z) for s in (-1,1) for y,z in profile]
        faces = [list(range(n)), list(range(2*n-1,n-1,-1))]
        for i in range(n):
            j = (i+1)%n
            faces.append((i,i+n,j+n,j))
        mesh = bpy.data.meshes.new(color.name)
        mesh.from_pydata(vertices, [], faces)
        obj = bpy.data.objects.new(color.name, mesh)
        bpy.context.collection.objects.link(obj)
        finish(obj, color, bevel)

    def bar(a, b, radius, color):
        axis = Vector(b)-Vector(a)
        bpy.ops.mesh.primitive_cylinder_add(vertices=24, radius=radius, depth=axis.length,
                                           location=(Vector(a)+Vector(b))*.5)
        obj = bpy.context.object
        obj.rotation_euler = axis.to_track_quat('Z','Y').to_euler()
        finish(obj, color, min(.025, radius*.2))

    green = paint('Emerald', (.012,.48,.048))
    lime = paint('Citron', (.54,.92,.025))
    alloy = paint('Alloy', (.42,.48,.53), .8)
    dark = paint('Graphite', (.048,.061,.078), .7)
    seat = paint('Saddle', (.012,.017,.025), .04)
    gold = paint('Forks', (.74,.39,.055), .7)
    red = paint('Tail lamp', (.95,.018,.006))
    lens = paint('Headlight', (.78,.96,1), .1)

    panel([(-1.45,1.45),(-.95,2.05),(-.15,2.09),(.5,1.51),(.23,1.05),(-1,1)], .61,green,.19)
    panel([(.15,1.29),(1.2,1.39),(1.86,1.68),(2.62,1.68),(2.31,1.26),(.91,.91)], .41,green,.085)
    panel([(.24,1.46),(1.15,1.5),(1.81,1.83),(2.51,1.79),(2.42,1.63),(1.88,1.62),(1.2,1.3),(.32,1.28)],.43,seat)
    panel([(2.38,1.65),(2.64,1.64),(2.52,1.46),(2.23,1.46)],.39,red)
    panel([(-1.83,1.85),(-1.65,2.14),(-1.49,1.83),(-1.89,.98),(-2.15,1.16),(-2.31,1.72)],.42,green)
    panel([(-2.35,1.76),(-1.92,1.54),(-2.07,1.09),(-2.3,1.22)],.43,dark)
    panel([(-2.37,1.64),(-2.05,1.48),(-2.16,1.2),(-2.3,1.27)],.44,lens)
    panel([(-1.34,1.16),(-.8,1.1),(-.46,.2),(-1.08,.12)],.43,dark)
    panel([(-.85,.95),(.38,.85),(.63,-.16),(.23,-.48),(-.63,-.43)],.45,dark)
    for i in range(6):
        z = .3+i*.11
        bar((-.47,-.83,z),(.47,-.83,z),.044,alloy)
    bar((-.52,-.18,.03),(.52,-.18,.03),.41,alloy)
    bar((-.55,-.18,.03),(.55,-.18,.03),.32,dark)
    bar((-.57,-.18,.03),(.57,-.18,.03),.19,alloy)
    bar((-.98,-1.46,2.14),(.98,-1.46,2.14),.067,seat)
    for s in (-1,1):
        bar((s*.26,-2.35,0),(s*.26,-1.5,1.94),.094,gold)
        bar((s*.34,-1.5,1.92),(s*.65,-1.46,2.14),.053,alloy)
        bar((s*.66,-1.46,2.14),(s*.8,-1.63,2.49),.024,dark)
        bar((s*.8,-1.69,2.49),(s*.8,-1.57,2.49),.122,seat)
        panel([(-1.46,1.59),(-.5,1.62),(.1,1.23),(-.63,1.04),(-1.13,.56)],.075,green,.04,s*.56)
        panel([(-1.42,1.56),(-.65,1.48),(-.14,1.24),(-.78,1.34)],.008,lime,.004,s*.64)
        for a,b in [((-.54,1.12),(.53,.38)),((.53,.38),(1.3,1.21)),((.53,.38),(.07,1.35)),
                    ((-.54,1.12),(1.3,1.21)),((.53,.38),(.75,-.23))]:
            bar((s*.48,*a),(s*.48,*b),.066,green)
        bar((s*.23,-.93,.39),(s*.23,-.63,-.5),.084,gold)
        bar((s*.23,-.63,-.5),(s*.57,.77,-.42),.084,gold)
        # Crankcase bolts, rearsets, and a radiator grille under the tank.
        for i in range(8):
            a = i*math.pi/4
            y, z = -.18+.357*math.cos(a), .03+.357*math.sin(a)
            bar((s*.52,y,z),(s*.54,y,z),.026,seat)
        for i in range(7):
            z = .27+i*.075
            bar((s*.436,-1.06,z),(s*.436,-.93,z+.07),.016,alloy)
        panel([(.41,.39),(.83,.71),(1,.63),(.85,.1),(.5,-.05)],.04,alloy,.025,s*.51)
        bar((s*.52,.57,.09),(s*.76,.57,.09),.055,dark)
        panel([(1.32,1.22),(1.86,1.49),(2.36,1.57),(1.9,1.39)],.01,lime,.005,s*.414)
    bar((.59,.62,-.4),(.65,1.82,.16),.19,alloy)
    bar((.6,.77,-.33),(.65,1.71,.11),.203,dark)
    bar((.65,1.82,.16),(.66,1.88,.19),.14,seat)


def capture(name, prefix, paint):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.engine = 'CYCLES'
    scene.cycles.samples = 24
    scene.render.resolution_x = 640
    scene.render.resolution_y = 352
    scene.render.film_transparent = True
    scene.world = bpy.data.worlds.new('Studio')
    scene.world.color = (.46, .52, .66)
    image = bpy.data.images.load(str(DATA / (prefix + '.png')))
    for part, z, y in [('Body', 0, 0), ('RearWheel', -2.4, .05), ('FrontWheel', 2.35, 0)]:
        bpy.ops.wm.obj_import(filepath=str(DATA / (prefix + part + '.obj')))
        for obj in bpy.context.selected_objects:
            if name == 'sport_250' and part == 'Body' and not obj.name.startswith(('FrontFender','RearBar')):
                bpy.data.objects.remove(obj, do_unlink=True)
                continue
            obj.location = (0, -z, y)
            for mat in obj.data.materials:
                material(mat, image, paint)
    if name == 'sport_250':
        sport_body()
    target = Vector((0, 0, .82))
    bpy.ops.object.camera_add(location=(12, -7.8, 3.8) if name == 'superbike_1000' else (12, -4.6, 3.5))
    camera = scene.camera = bpy.context.object
    camera.rotation_euler = (target - camera.location).to_track_quat('-Z', 'Y').to_euler()
    camera.data.type = 'ORTHO'
    camera.data.ortho_scale = 7.65 if name == 'superbike_1000' else 7.2
    for position, energy, size, tint in [((4,-3,6), 820, 5, (1,.94,.86)),
                                          ((-3,2,4), 1150, 4, (.54,.78,1)),
                                          ((2,4,1), 190, 3, (.76,.83,1))]:
        bpy.ops.object.light_add(type='AREA', location=position)
        lamp = bpy.context.object
        lamp.rotation_euler = (target - lamp.location).to_track_quat('-Z', 'Y').to_euler()
        lamp.data.energy, lamp.data.size, lamp.data.color = energy, size, tint
    scene.render.filepath = str(OUT / (name + '.png'))
    bpy.ops.render.render(write_still=True)


capture('kapcai_125', 'kapcai', (.75,.012,.019,1))
capture('sport_250', 'bike', (.015,.46,.053,1))
capture('superbike_1000', 'bike', None)
