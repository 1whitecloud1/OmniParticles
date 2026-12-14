"""Create a compact native screen contact sheet for the 63 body coat fixture cases."""
from pathlib import Path
from sys import argv
from PIL import Image, ImageDraw

ROOT=Path(__file__).resolve().parents[1]
FORMS=("human","cube","ball","swarm","puddle","ribbon","paper","sand","shell")
COATS=("clear","steam","storm","pulse","lantern","water","amber")
world=argv[1]
if not world.startswith("omni-native-") or not world.removeprefix("omni-native-").isdigit():
    raise SystemExit("Expected isolated world id")
base=ROOT/"run"/"omni-qa"/"screenshots"
out=ROOT/"build"/"reports"/"body-coats"
out.mkdir(parents=True,exist_ok=True)
cell_w,cell_h=168,128
result=Image.new("RGB",(94+cell_w*len(COATS),27+cell_h*len(FORMS)),"#12202A")
labels=ImageDraw.Draw(result)
for x,coat in enumerate(COATS):
    labels.text((94+x*cell_w+8,8),coat,fill="white")
for y,form in enumerate(FORMS):
    labels.text((8,27+y*cell_h+42),form,fill="white")
    for x,coat in enumerate(COATS):
        path=base/f"{world}-body-coat-{form}-{coat}.png"
        with Image.open(path) as img:
            w,h=img.size
            crop=img.crop((round(w*.32),round(h*.35),round(w*.68),round(h*.773))).convert("RGB")
        crop.thumbnail((cell_w-3,cell_h-3))
        result.paste(crop,(94+x*cell_w+(cell_w-crop.width)//2,27+y*cell_h+(cell_h-crop.height)//2))
output=out/f"{world}-actual-java.png"
result.save(output)
print(output)
