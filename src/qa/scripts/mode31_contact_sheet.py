"""Layout original Forge framebuffer screenshots, not generated artwork."""
import argparse
import re
from pathlib import Path
from PIL import Image,ImageDraw,ImageOps

NAMES=("shell absorb","shell burst","shell guard","shell recover","swarm dash",
       "swarm sting","swarm vortex","swarm release","swarm gather","swarm jab","swarm part",
       "ribbon hook","ribbon lunge","ribbon bind","ribbon snap","ball roll","ball hit","ball bounce",
       "water spray","water surf","sand dive","sand emerge","ball parry","paper slip","handoff ambush",
       "handoff shock","swarm worker")
AGE={5:4,15:4,10:6,14:6,22:6,23:6}
LIVE={15:"shell build",75:"shell h",124:"roll charge",172:"paper edge",200:"swarm attack",
      229:"worker",267:"vortex",305:"swarm hold",345:"swarm sprint",393:"ribbon hook",
      418:"ribbon lunge",475:"water spray",529:"water surf",567:"sand emerge",655:"ambush",704:"landing"}

def pack(paths,output,title,cols=3):
    width,height=500,332
    canvas=Image.new("RGB",(width*cols,48+height*((len(paths)+cols-1)//cols)),(17,22,32))
    draw=ImageDraw.Draw(canvas)
    draw.text((12,16),title,fill=(240,244,249))
    saved=0
    for idx,(l,p) in enumerate(paths):
        xy=(idx%cols*width,48+idx//cols*height)
        if p.exists():
            with Image.open(p) as frame:
                reduced=ImageOps.contain(frame.convert("RGB"),(width,height-26))
            canvas.paste(reduced,xy)
            saved+=1
        else:
            draw.text((xy[0]+8,xy[1]+100),"missing capture",fill=(239,147,120))
        draw.text((xy[0]+8,xy[1]+height-20),l,fill=(240,245,250))
    canvas.save(output)
    return saved

def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument("world")
    cfg=ap.parse_args()
    if not re.fullmatch(r"omni-native-[0-9]{13}",cfg.world):
        ap.error("requires a guarded native QA world id")
    source=Path("run/omni-qa/screenshots")
    out=Path("build/shader-pairs/forms-parity")
    out.mkdir(parents=True,exist_ok=True)
    def shot(t):
        return source/f"{cfg.world}-shader_forms-{t}.png"
    shaders=[(f"{i:02d} {name}",shot(26+28*i+AGE.get(i,8))) for i,name in enumerate(NAMES)]
    actions=[(f"t{relative} {name}",shot(790+relative)) for relative,name in LIVE.items()]
    print("mode31 actual source screenshot counts",
          pack(shaders,out/f"{cfg.world}-forge-direct.png","Forge screenshot | diagnostic cues | "+cfg.world),
          pack(actions,out/f"{cfg.world}-forge-input.png","Forge screenshot | actual actions | "+cfg.world))
if __name__=="__main__":
    main()
