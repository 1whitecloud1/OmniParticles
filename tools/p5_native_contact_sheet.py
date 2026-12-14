"""Build a contact sheet from 15 P5 actual-input Java client screenshots."""
from pathlib import Path
from sys import argv
from PIL import Image, ImageDraw
ROOT = Path(__file__).resolve().parents[1]
LABELS = (
    "FLASH_BOIL", "OVERLOAD_ARC", "PISTON_BURST", "PYRO_SPORE", "THERMAL_SHATTER",
    "ELECTRO_CONDUCT", "HYDRO_HAMMER", "VERDANT_BLOOM", "QUICKSAND_FREEZE",
    "RAILGUN_BOOST", "CATALYZE_SURGE", "PIEZOELECTRIC", "SPORE_SCATTER",
    "CRYSTAL_SHATTER", "GILDED_COCOON",
)
world = argv[1]
if not world.startswith("omni-native-") or not world.removeprefix("omni-native-").isdigit():
    raise ValueError("specify an isolated QA world label")
samples = ROOT / "run" / "omni-qa" / "screenshots"
out = ROOT / "build" / "reports" / "p5-native"
out.mkdir(parents=True, exist_ok=True)
sheet = Image.new("RGB", (1128, 1080), "#181c22")
labels = ImageDraw.Draw(sheet)
for i, fmt in enumerate(LABELS):
    tick = 141 + 84 * i
    with Image.open(samples / f"{world}-p5-{tick}.png") as shot:
        shot = shot.convert("RGB")
        shot.thumbnail((370, 194))
        x = i % 3 * 376
        y = i // 3 * 216
        sheet.paste(shot, (x + (376 - shot.width) // 2, y + 20))
        labels.text((x + 8, y + 4), f"{i + 1:02}  {fmt}  ({tick})", fill="white")
file = out / (world + "-reactions.png")
sheet.save(file)
print(file)
