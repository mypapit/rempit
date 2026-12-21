"""Render transparent Race Setup captures. Run with Blender 4.3 after detail_blender.py.
blender -b -t 4 --python-exit-code 1 -P tools/models/capture_selector.py
"""
from pathlib import Path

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
            obj.location = (0, -z, y)
            for mat in obj.data.materials:
                material(mat, image, paint)
    target = Vector((0, 0, .82))
    bpy.ops.object.camera_add(location=(12, -4.6, 3.5))
    camera = scene.camera = bpy.context.object
    camera.rotation_euler = (target - camera.location).to_track_quat('-Z', 'Y').to_euler()
    camera.data.type = 'ORTHO'
    camera.data.ortho_scale = 7.2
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
