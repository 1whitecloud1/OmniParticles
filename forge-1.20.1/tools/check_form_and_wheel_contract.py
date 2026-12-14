"""Run from the repository root: python -B tools/check_form_and_wheel_contract.py"""
import json
import re
from pathlib import Path

root = Path('src/main/java/com/whitecloud233/modid/omniparticles')
resources = Path('src/main/resources/assets/omniparticles/lang')


def no_duplicate_keys(items):
    result = {}
    for key, value in items:
        assert key not in result, f'Duplicate translation key: {key}'
        result[key] = value
    return result


def source(path):
    return (root / path).read_text(encoding='utf-8')


base = source('forms/BaseForm.java')
sizes = source('forms/BodySizePreset.java')
wheel = source('client/ui/MorphWheel.java')
forms = re.findall(r'^    [A-Z]+\("([^"]+)"', base, re.M)
assert forms == ['human', 'cube', 'swarm', 'puddle', 'ribbon', 'ball', 'paper', 'sand', 'shell']
assert re.findall(r'[A-Z]+\("([.0-9]+)"', sizes) == ['0.35', '1.0', '2.0']
assert 'List.of(NORMAL, SMALL, LARGE)' in sizes
assert 'BodySizePreset.byId(arg)' in source('combat/HudSync.java')
assert 'BaseForm.values()' in wheel and 'BodySizePreset.ASCENDING' in wheel
assert 'name.substring' not in wheel

keys = {'form.omniparticles.' + form for form in forms}
for path in ('MorphWheel', 'MorphDrawer', 'MorphSettingsScreen'):
    text = source('client/ui/' + path + '.java')
    keys |= set(re.findall(r'"((?:wheel|drawer)\.omniparticles\.[a-z_.0-9]*[a-z0-9])"', text))
for path in ('settings/AutoPreferences.java', 'settings/LayoutChoices.java', 'combat/HudSync.java'):
    keys |= set(re.findall(r'"((?:wheel|drawer)\.omniparticles\.[a-z_.0-9]*[a-z0-9])"', source(path)))
keys |= {'drawer.omniparticles.room_mode.' + mode for mode in ('auto', 'party', 'survival')}
for locale in ('en_us', 'zh_cn'):
    catalog = json.loads((resources / (locale + '.json')).read_text(encoding='utf-8'),
                         object_pairs_hook=no_duplicate_keys)
    assert not keys - catalog.keys(), (locale, sorted(keys - catalog.keys()))
print(f'{len(forms)} form IDs, 3 stable size IDs, {len(keys)} UI keys in both locales')
