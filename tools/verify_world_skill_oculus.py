"""Verify the actual final-color draw masks of all controlled world-skill lanes.
Run on the explicit world directory from one isolated off/active Oculus receipt.
A lane receipt proves capture/draw routing, not a real cast of every skill.
"""
import argparse
import json
import re
from pathlib import Path
from collections import defaultdict

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT/'src/main/resources/assets/omniparticles/shaders/core/bedrock_fx.programs'
PATTERN = re.compile(
    r'(?P<key>[^ ]+) shadow=false rgb0=(?P<rgb>true|false) anyRgb=(?P<anyrgb>true|false) '
    r'alpha=(?P<alpha>true|false) depth=(?P<depth>true|false) discard=(?P<discard>true|false) '
    r'ownProgram=(?P<own>true|false) fbo=(?P<fbo>\d+) samples=(?P<samples>\d+)$')

def programs():
    names=set()
    for line in MANIFEST.read_text(encoding='utf-8').splitlines():
        line=line.strip()
        if line and not line.startswith('#'):
            mode,lo,hi=map(int,line.split())
            suffix='' if lo<0 else (f'_p{lo:02}' if lo==hi else f'_p{lo:02}_{hi:02}')
            names.add(f'bedrock_fx_{mode:02}{suffix}')
    if len(names)!=53 or 'bedrock_fx_32_p08' not in names:
        raise ValueError(f'Expected 53 distinct shader programs including wing rain, got {len(names)}')
    return names

def parse_receipt(world, expected_mode):
    env=(world/'environment.txt').read_text(encoding='utf-8').strip()
    expected_active='false' if expected_mode=='off' else 'true'
    for word in (f'profile={expected_mode}',f'world={world.name}',f'active={expected_active}','oculus=1.8.0'):
        if word not in env.split():
            raise ValueError(f'Missing expected runtime word {word}: {env}')
    rows=defaultdict(list)
    real=defaultdict(list)
    for line in (world/'write-states.txt').read_text(encoding='utf-8').splitlines():
        match=PATTERN.fullmatch(line.strip())
        if match is None:
            continue
        row=match.groupdict()
        key=row['key']
        if key.startswith('controlled_bedrock_fx_'):
            rows[key.removeprefix('controlled_').removesuffix('_third')].append(row)
        elif key.startswith('bedrock_fx_'):
            real[key].append(row)
    names=programs()
    if set(rows)!=names:
        raise ValueError(f'Missing lanes: {sorted(names-rows.keys())}; unexpected: {sorted(rows.keys()-names)}')
    def makes_color(row):
        return row['rgb']==row['anyrgb']==row['own']=='true' and row['discard']=='false' and int(row['samples'])>0
    blocked=[key for key,states in rows.items() if any(not makes_color(r) for r in states)]
    if blocked:
        raise ValueError(f'Controlled lane color blocked: {blocked}')
    real_blocked=[key for key,states in real.items() if any(not makes_color(r) for r in states)]
    if real_blocked:
        raise ValueError(f'Real world skill passes still blocked: {real_blocked}')
    if len(real)<3:
        raise ValueError(f'Too few naturally exercised program/camera combinations: {list(real)}')
    return dict(world=world.name,profile=expected_mode,controlled_lanes=len(rows),
                color_writable=len(names)-len(blocked),controlled_draw_samples=sum(
                    int(row['samples']) for states in rows.values() for row in states),
                natural_program_camera_pairs=len(real),natural_keys=sorted(real))

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('world',type=Path)
    parser.add_argument('--profile',required=True,choices=('off','complementary','makeup'))
    arg=parser.parse_args()
    try:
        print(json.dumps(parse_receipt(arg.world,arg.profile),indent=2))
    except (ValueError,OSError) as exc:
        parser.exit(1,str(exc)+'\n')
if __name__=='__main__':
    main()
