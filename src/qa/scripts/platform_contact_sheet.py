"""Assemble saved Forge QA frames, never capture or control desktop applications."""
import argparse
from pathlib import Path
from PIL import Image, ImageDraw, ImageOps

SHAPES = (
    (9, "human"), (13, "cube transition"), (17, "cube"), (42, "charged ball"),
    (51, "swarm"), (72, "puddle"), (76, "ribbon transition"), (83, "ribbon"),
    (93, "paper"), (101, "paper edge"), (111, "sand"), (119, "shell"),
    (128, "shell .35x"), (137, "shell 2x"), (146, "vanilla restored"), (165, "boat"),
    (207, "squeeze"), (366, "puddle spread"), (412, "growth"),
)
VIEWS = ((611, "First person empty hand"), (625, "First person held sword"),
         (641, "Vanilla restored in third person"))

def sheet(screens, name, entries, columns, size, destination, crop):
    width, height = size
    output = Image.new("RGB", (columns * width, 29 + (height + 22) *
                       ((len(entries)+columns-1)//columns)), (20, 24, 35))
    pen = ImageDraw.Draw(output)
    pen.text((8,7), "Forge actual client; only presentation montage; not a source comparison", fill="white")
    for i,(tick,label) in enumerate(entries):
        path = screens / f"{name}-shader_platform-{tick}.png"
        with Image.open(path) as source:
            source = source.convert("RGB")
            if crop:
                w,h=source.size
                source=source.crop((round(w*.23),round(h*.15),round(w*.77),round(h*.92)))
            card = ImageOps.contain(source, (width,height))
        x,y=i%columns*width,29+i//columns*(height+22)
        output.paste(card,(x+(width-card.width)//2,y+(height-card.height)//2))
        pen.text((x+6,y+height+3),f"{tick} {label}",fill=(245,245,245))
    output.save(destination)
    print(destination)

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world")
    a=parser.parse_args()
    if not a.world.startswith("omni-native-") or not a.world[12:].isdigit():
        raise SystemExit("requires an isolated Forge QA world ID")
    screens=Path("run/omni-qa/screenshots")
    output=Path("build/shader-audit-platform")
    output.mkdir(parents=True,exist_ok=True)
    sheet(screens,a.world,SHAPES,4,(300,220),output/f"{a.world}-body.png",True)
    sheet(screens,a.world,VIEWS,2,(540,330),output/f"{a.world}-view.png",False)
