"""Read-only desktop GL test of real jointed body programs, with synthetic poses.

This is shader evidence, not proof of player input or the Forge event. The
isolated SHADER_VANILLA_POSE client fixture covers that side independently.
"""
import argparse
import json
from pathlib import Path
import numpy as np
import paired_body_coat_frames as body

NAMES = ('BodyHeadPose', 'BodyTorsoPose', 'BodyArmPoseL', 'BodyArmPoseR', 'BodyLegPoseL', 'BodyLegPoseR')
BOUNDS = ((1216, 1728), (384, 832), (832, 1024), (1024, 1216), (0, 192), (192, 384))
I = np.eye(4, dtype='<f4')


def rotate_x(x, y, radians):
    m = I.copy()
    s, c = np.sin(radians), np.cos(radians)
    m[1:3,1:3] = [[c, -s], [s, c]]
    pivot = np.array([x, y, 0])
    m[:3,3] = pivot - m[:3,:3] @ pivot
    return body.cols(m)


def check(gpu, name):
    vs, fs = [body.java_shader(body.SH / 'core' / (name + '.' + ext)) for ext in ('vsh', 'fsh')]
    error = gpu.linked(name, vs, fs, 'UV0', ['gl_Position', 'skinSample'])
    if error:
        raise RuntimeError(name + ': ' + error)
    cfg = json.loads((body.SH / 'core' / (name + '.json')).read_text('utf-8'))
    keys = [u['name'] for u in cfg['uniforms']]
    assert all(keys.count(k) == 1 and gpu.gl['GetUniformLocation'](gpu.programs[name], k.encode()) >= 0
               for k in NAMES + ('BodyJoints',)), 'inactive or missing uniform'
    uniforms = {k: body.cols(I) for k in NAMES + ('WORLD', 'WORLDVIEW', 'WORLDVIEWPROJ', 'PROJ')}
    uniforms.update(BodyFrom=[1,0,1,0], BodyTo=[1,0,1,0], BodyPath=[0,0,-1,1], BodyMotion=[1,0,0,0],
                    BodyLight=[1,1,9000,10000], BodyStyle=[0,0,0,0],
                    Disguise=[0,1,0,1], Detail=[5,0,0,0], MotionA=[0,0,0,-1])
    draw = dict(program=name, mesh='body', textures=[], uniforms=uniforms, overlay=False)
    def sample(**values):
        draw['uniforms'] = dict(uniforms, **values)
        pos, skin = body.feedback(gpu, draw, [4,4])
        assert np.isfinite(pos).all() and np.isfinite(skin).all()
        return pos.reshape(1728,36,4), skin
    tests = 0
    for width in (4,3):
        uniforms['BodyArms'] = [width,0,0]
        baseline, uv = sample(BodyJoints=[0,0,0])
        neutral, uv2 = sample(BodyJoints=[1,1,1])
        np.testing.assert_allclose(baseline, neutral, atol=2e-5, rtol=0)
        assert np.array_equal(uv, uv2)
        tests += 1
        for joint, (lo, hi), (x,y) in zip(NAMES, BOUNDS, [(0,24),(0,24),(5,22),(-5,22),(2,12),(-2,12)]):
            moved, uv3 = sample(BodyJoints=[1,1,1], **{joint:rotate_x(x,y,1.2)})
            assert np.array_equal(uv, uv3), (name, joint, 'skin coords changed')
            changed = (np.abs(moved-baseline).max(axis=(1,2)) > .0001)
            assert np.array_equal(changed, (np.arange(1728)>=lo)&(np.arange(1728)<hi)), (name, joint, int(changed.sum()))
            if 'Arm' in joint:
                # Source forward (-Z); hand must rise and move out in front, not behind player.
                wrist = moved[lo:lo+16,:,:3].mean(axis=(0,1))
                assert wrist[2] < -7 and wrist[1] < 8, (joint, 'wrong swing direction', wrist)
            tests += 1
        swing = dict(BodyJoints=[0,1,0],BodyArmPoseR=rotate_x(-5,22,1.2))
        if name=='morph_body':
            walking = dict(BodyMotion=[1,.9,1.52,0])
            standing = dict(BodyMotion=[1,.9,0,0])
            a,_ = sample(**swing, **walking)
            b,_ = sample(**swing, **standing)
            np.testing.assert_allclose(a[832:1216],b[832:1216],atol=2e-5,rtol=0)
            assert np.max(np.abs(a[:384]-b[:384]))>1.
            tests += 1
            for form in (2,3):
                alt = dict(BodyFrom=[form,0,1,0],BodyTo=[form,0,1,0])
                assert np.array_equal(sample(**swing, **alt)[0], sample(BodyJoints=[0,0,0], **alt)[0])
                tests += 1
        reset,_=sample(BodyJoints=[0,0,0],BodyArmPoseR=rotate_x(-5,22,1.2))
        assert np.array_equal(reset,baseline), 'foreign pose carried over'
        tests += 1
    print(name, 'PASS', tests, 'groups, 62208 vertices/draw, Classic+Slim', flush=True)


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('--glfw', type=Path, default=body.ROOT / 'build/shader-pairs/native/glfw.dll')
    dll = ap.parse_args().glfw.resolve()
    if not dll.is_file() or dll.suffix.lower() != '.dll':
        raise FileNotFoundError('Use an existing GLFW DLL for this read-only check')
    with body.DesktopGpu(dll,None) as gpu:
        print('GL',gpu.hardware(),flush=True)
        gpu.mesh(2,'body',body.eye.mesh())
        for name in ('morph_body','disguise_body'):
            check(gpu,name)


if __name__ == '__main__':
    main()
