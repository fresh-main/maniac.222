"""Render six Minecraft-style cubemap faces from a Blender scene.

blender -b scene.blend -P tools/render_panorama.py -- OUTPUT_DIRECTORY [SIZE]
The active scene camera supplies the common position. Its rotation is ignored.
"""
import math
import os
import sys

import bpy
from mathutils import Matrix, Vector

args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
if not args or len(args) > 2:
    raise SystemExit("Pass OUTPUT_DIRECTORY and optionally SIZE after --")
output = os.path.abspath(args[0])
size = int(args[1]) if len(args) == 2 else 1024
if size < 1:
    raise SystemExit("SIZE must be positive")
scene = bpy.context.scene
if scene.camera is None:
    raise SystemExit("Set an active camera at the desired capture position")
position = scene.camera.matrix_world.translation.copy()
camera_data = bpy.data.cameras.new("Panorama capture")
camera = bpy.data.objects.new("Panorama capture", camera_data)
scene.collection.objects.link(camera)
scene.camera = camera
camera.location = position
camera_data.type = 'PERSP'
camera_data.sensor_fit = 'HORIZONTAL'
camera_data.lens = camera_data.sensor_width / 2
scene.render.resolution_x = size
scene.render.resolution_y = size
scene.render.resolution_percentage = 100
scene.render.pixel_aspect_x = 1
scene.render.pixel_aspect_y = 1
scene.render.image_settings.file_format = 'PNG'
scene.render.image_settings.color_mode = 'RGB'
scene.render.film_transparent = False
scene.render.use_border = False
scene.render.use_compositing = False
scene.render.use_sequencer = False
if hasattr(scene.render, 'use_motion_blur'):
    scene.render.use_motion_blur = False
camera_data.dof.use_dof = False
os.makedirs(output, exist_ok=True)

# Blender uses Z up. Side faces turn clockwise, followed by ceiling and floor.
directions = [((0, 1, 0), (0, 0, 1)), ((1, 0, 0), (0, 0, 1)),
              ((0, -1, 0), (0, 0, 1)), ((-1, 0, 0), (0, 0, 1)),
              ((0, 0, 1), (0, -1, 0)), ((0, 0, -1), (0, 1, 0))]
for index, (forward, up) in enumerate(directions):
    forward, up = Vector(forward), Vector(up)
    right = forward.cross(up).normalized()
    rotation = Matrix((right, up, -forward)).transposed()
    camera.rotation_euler = rotation.to_euler()
    scene.render.filepath = os.path.join(output, f"panorama_{index}.png")
    bpy.ops.render.render(write_still=True)
