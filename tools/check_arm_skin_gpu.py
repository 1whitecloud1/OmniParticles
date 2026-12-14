"""Lightweight read-only desktop GPU check, not an in-world gameplay claim.

Link the five authoring paths, then capture every cell of the two production arm
includes with all sleeve switches. Compare UVs and alpha to independent Java chart
coordinates using a position-coded synthetic texture. No files are modified.
"""
from pathlib import Path
import base64
import json

import numpy as np

from desktop_shader_gpu import DesktopGpu
from paired_body_coat_frames import ROOT, SH, java_shader
from morph_eye_shader_qa import encode

INCLUDE = SH / "include/morph_body"
NATIVE = ROOT / "build/shader-pairs/native/glfw.dll"
NAMES = ["voxel_morph_layout", "voxel_morph_grain", "voxel_morph_color", "java_arm_atlas", "java_arm_skin"]
VERTEX = "#version 150\nconst vec2 UV_ANIM=vec2(0.);\n" + "\n".join(
    (INCLUDE / (name + ".glsl")).read_text("utf-8") for name in NAMES
) + """
uniform sampler2D Sampler0;
out vec4 shape,uvs,rgba,delta;
void main(){
 Grain g; g.id=float(gl_VertexID/6); float face=float(gl_VertexID%6);
 bodyCell(g.id,g.rest,g.halfSize,g.part,g.localId);
 vec3 src=g.rest,hs=g.halfSize;
 vec2 before=skinUV(g.part,face,g.rest);
 javaArmShape(g);
 vec2 uv=javaSkinUV(g,face);
 shape=vec4(g.rest,g.halfSize.x);
 uvs=vec4(uv,javaSleeveUV(uv));
 rgba=javaGrainSkin(Sampler0,uv);
 delta=vec4(length(g.rest-src),length(g.halfSize-hs),length(uv-before),g.id);
 gl_Position=vec4(0.,0.,0.,1.);
}"""
FRAGMENT = "#version 150\nout vec4 color; void main(){color=vec4(1.);}"
COUNT = 1728 * 6


def sample_skin():
    y, x = np.mgrid[:64, :64]
    sleeves = ((x >= 48) & (y >= 48)) | ((x >= 40) & (y >= 32) & (y < 48))
    opacity = np.choose((x + y) % 3, [0, 127, 255])
    return np.stack((x * 4, y * 4, (x ^ y) * 4, np.where(sleeves, opacity, 255)), axis=-1).astype(np.uint8)


def link(gpu):
    path = SH / "core"
    for name in ["morph_body", "morph_eye", "scout_body", "disguise_body", "morph_remains"]:
        info = json.loads((path / (name + ".json")).read_text("utf-8"))
        assert [entry for entry in info["uniforms"] if entry["name"] == "BodyArms"] == [
            dict(name="BodyArms", type="float", count=3, values=[0, 0, 0])
        ]
        frag = info["fragment"].split(":")[1]
        error = gpu.linked(name, java_shader(path / (name + ".vsh")), java_shader(path / (frag + ".fsh")), "UV0", [])
        assert not error, (name, error)
        assert gpu.gl["GetUniformLocation"](gpu.programs[name], b"BodyArms") >= 0, name
        print("linked", name, flush=True)
    error = gpu.linked("test", VERTEX, FRAGMENT, "UV0", ["shape", "uvs", "rgba", "delta"])
    assert not error, error
    gpu.mesh(2, "src", encode(np.zeros((COUNT, 2), dtype="<f4")))


def check(gpu, skin, width, left_sleeve, right_sleeve):
    draw = dict(program="test", mesh="src", textures=["skin"],
                uniforms=dict(BodyArms=[width, left_sleeve, right_sleeve], Sampler0=[0]))
    result = np.frombuffer(base64.b64decode(gpu.signatures(draw, 16)), dtype="<f4").reshape(-1, 16)
    ids, face = np.divmod(np.arange(COUNT), 6)
    arms = (ids >= 832) & (ids < 1216)
    left = ids < 1024
    local = np.where(left, ids - 832, ids - 1024)
    assert np.array_equal(result[:, 15], ids)
    assert not result[~arms, 12:15].any()
    assert (result[~arms, 6:8] < 0).all()
    for side in (True, False):
        mask = arms & (left == side)
        xs = result[mask, 0]
        assert abs(np.mean(xs) - (1 if side else -1) * (4 + width / 2)) < 1e-5
        assert np.allclose(result[mask, 3], .455 * width / 4)
        assert abs(xs.max() - xs.min() + width / 4 - width) < 1e-6
        position = (4 if side else -4 - width) + (local[mask] % 4 + .5) * width / 4
        assert np.array_equal(xs, position)
        assert np.array_equal(result[mask, 1], local[mask] // 16 + 12.5)
        assert np.array_equal(result[mask, 2], local[mask] // 4 % 4 - 1.5)

    active = arms & np.where(left, left_sleeve, right_sleeve).astype(bool)
    assert (result[~active, 6:8] < 0).all()
    x = np.floor((local % 4 + .5) * width / 4).astype(int)
    y, z = 11 - local // 16, local // 4 % 4
    # ModelPart.Cube: arm-end, shoulder, north, south, west and east.
    u = np.where(left, 32, 40) + np.choose(face, [4 + width + x, 4 + x, 4 + x,
                                                 8 + width + (width - 1 - x), 3 - z, 4 + width + z])
    v = np.where(left, 48, 16) + np.where(face < 2, 3 - z, 4 + y)
    assert np.array_equal(result[arms, 4] * 64 - .5, u[arms])
    assert np.array_equal(result[arms, 5] * 64 - .5, v[arms])
    ou, ov = u + left * 16, v + (~left) * 16
    assert np.array_equal(result[active, 6] * 64 - .5, ou[active])
    assert np.array_equal(result[active, 7] * 64 - .5, ov[active])
    rgb = skin[v[arms], u[arms]].astype(float) / 255
    top = skin[ov[arms], ou[arms]].astype(float) / 255
    blend = top[:, 3:] * active[arms, None]
    color = rgb[:, :3] * (1 - blend) + top[:, :3] * blend
    assert np.allclose(color, result[arms, 8:11], atol=1e-6)
    print("PASS", width, left_sleeve, right_sleeve, "grains", 1728, "armFaces", arms.sum(),
          "otherFaces", (~arms).sum(), "overlays", active.sum(), flush=True)


def main():
    skin = sample_skin()
    with DesktopGpu(NATIVE.resolve(), None) as gpu:
        print("renderer", gpu.hardware(), flush=True)
        link(gpu)
        gpu.texture(2, "skin", 64, 64, encode(skin))
        for width in (3, 4):
            for left, right in [(1, 0), (0, 1), (0, 0), (1, 1)]:
                check(gpu, skin, width, left, right)


if __name__ == "__main__":
    main()
