"""Fail a combat/auto-morph QA receipt on missing stages or failed native assertions.

Forge's runClient can exit 0 even if a screenshot/behavior assertion failed.
Do not treat this receipt as visual parity: view the screenshots separately.
"""
import argparse
import gzip
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MARKERS = {
    'SHADER_MOB_ASSIMILATION': 'OMNI_MOB_ASSIMILATION_DONE',
    'SHADER_GRAVITY_ELEMENT_BODY': 'OMNI_GRAVITY_ELEMENT_DONE',
    'SHADER_DECOY_CAMO': 'OMNI_DECOY_CAMO_DONE',
    'AUTO_MORPH': 'OMNI_AUTO_MORPH_DONE',
    'SHADER_MOB_GUARD': 'OMNI_MOB_GUARD_DONE',
    'AUTO_FIELD': 'OMNI_AUTO_FIELD_DONE',
    'SHADER_DECOY_BEARING': 'OMNI_DECOY_BEARING_DONE',
    'SHADER_EXTERNAL_MOB': 'OMNI_EXTERNAL_MOB_VOXEL_DONE',
    'SHADER_OCULUS_SKILL_DEPTH': 'OMNI_OCULUS_SKILL_DEPTH_DONE',
}

def verify(log, phases):
    begins = list(re.finditer(r'OMNI_NATIVE_BEGIN world=(omni-native-\d+)\b', log))
    if not begins:
        raise ValueError('Missing isolated native Forge world')
    world = begins[-1][1]
    log = log[begins[-1].start():]
    finish = re.search(r'OMNI_NATIVE_FINISHED world='+world+r' driverError=(true|false)\b', log)
    if not finish:
        raise ValueError(f'{world}: native driver did not finish')
    driver_errors = re.findall(r'OMNI_NATIVE_(?:SCENARIO_ERROR|NO_SCENARIO) phase=([A-Z0-9_]+)\b', log)
    if set(driver_errors).intersection(phases) or (finish[1]=='true' and not driver_errors):
        raise ValueError(f'{world}: native stage error: {driver_errors}')

    stages = list(re.finditer(r'OMNI_NATIVE_SCENARIO_BEGIN phase=([A-Z0-9_]+)\b', log))
    sections = {}
    for i, stage in enumerate(stages):
        name = stage[1]
        if name in sections:
            raise ValueError(f'{world}: duplicate phase {name}')
        sections[name] = log[stage.end():stages[i+1].start() if i+1<len(stages) else len(log)]
    result = {}
    for name in phases:
        section = sections.get(name, '')
        marker = MARKERS[name]
        summary = re.findall(rf'{marker} checks=(\d+) failures=(\d+)\b', section)
        if len(summary)!=1:
            raise ValueError(f'{world}: expected one {marker} result; found {len(summary)}')
        checks, failures = map(int, summary[0])
        if checks<=0 or failures:
            raise ValueError(f'{world}: {name} failed {failures}/{checks}')
        result[name] = checks
    return {'world': world, 'native_checks': result, 'excluded_driver_errors': driver_errors}

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('log', nargs='?', type=Path, default=ROOT/'run/omni-qa/logs/latest.log')
    parser.add_argument('--phases', nargs='+', choices=MARKERS, default=list(MARKERS)[:4])
    a=parser.parse_args()
    try:
        open_log = gzip.open if a.log.suffix=='.gz' else open
        with open_log(a.log, 'rt', encoding='utf-8', errors='replace') as f:
            summary=verify(f.read(), a.phases)
    except (OSError, ValueError) as error:
        parser.exit(1, f'{error}\n')
    print(json.dumps(summary, indent=2))

if __name__=='__main__':
    main()
