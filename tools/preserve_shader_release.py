"""Create a digest-verified, immutable rollback copy of the previous build."""
from hashlib import sha256
from pathlib import Path
from sys import argv

root = Path(__file__).resolve().parents[1]
expected = "db5ed2685edb5b86dad0aaa15851cf2185408f5ecb0d57163c8e753adaf59725"
label = "shader-before-third-20261213"
if argv[1:] == ["before-ui"]:
    expected = "648297fbc80447030454031f1a9500ebe7ca6aca6ef6e9c452c00667f2327330"
    label = "action-fx-before-ui-20261213"
elif argv[1:] == ["before-motion"]:
    expected = "d47fc93d3d281eb9d917d64211d80a8201b72e9d90d4d0c2c16b616cf0375302"
    label = "body-ui-combat-before-motion-20261213"
elif argv[1:] == ["before-organ-flight"]:
    expected = "4c4d49b0b8defcefc43c388590997e291a5294b2d475a5e4369eec8a5dff7335"
    label = "motion-before-organ-flight-20261213"
elif argv[1:]:
    raise SystemExit("Expected no arguments, before-ui, before-motion, or before-organ-flight")
original = root / "build" / "libs" / "omniparticles-1.0.jar"
backup = root / "build" / "reference" / f"omniparticles-1.0-{label}.jar"
if backup.exists():
    if sha256(backup.read_bytes()).hexdigest() != expected:
        raise SystemExit("Previous release backup has an unexpected digest; will not overwrite")
    print(backup)
    raise SystemExit(0)
payload = original.read_bytes()
if sha256(payload).hexdigest() != expected:
    raise SystemExit("Unexpected current release digest; will not write an incorrect rollback")
backup.parent.mkdir(parents=True, exist_ok=True)
with backup.open("xb") as out:
    out.write(payload)
if sha256(backup.read_bytes()).hexdigest() != expected:
    raise SystemExit("Release backup readback failed")
print(backup)
