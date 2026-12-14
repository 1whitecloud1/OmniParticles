"""Report final-target ABBA cohorts; never equate an inconclusive image with a swallowed layer.
Usage: python src/qa/oculus/compare_frames.py --input run/omni-oculus/omni-qa/oculus-audit --output build/reports/omni-oculus/pixels
A raw draw mask is stronger negative evidence for a sampled invocation than a zero/noisy difference.
"""
from pathlib import Path
import argparse
import csv
import json
import re
import numpy as np
from PIL import Image, ImageDraw

TAGS = ("real0", "mute1", "mute2", "real3")


def classify(paths):
    frames = [np.array(Image.open(p).convert("RGB"), dtype=np.int16) for p in paths]
    if len({f.shape for f in frames}) != 1:
        raise ValueError("frame size changed")
    a,b,c,d = frames
    h,w,_ = a.shape
    valid = np.ones((h,w), dtype=bool)
    # Vanilla reticle, lower-central survival HUD, subtitles/chat are not evidence of world output.
    valid[h//2-10:h//2+11,w//2-10:w//2+11] = False
    valid[int(.82*h):,int(.18*w):int(.82*w)] = False
    valid[int(.68*h):,:int(.31*w)] = False
    valid[int(.68*h):,int(.8*w):] = False
    # Require repeated same-sign real->muted channel differences above both same-state drifts;
    # broad autoexposure, moving sky, shader history and animation can still confound these candidates.
    d1,d2 = a-b, d-c
    noise = np.maximum(np.abs(a-d),np.abs(b-c))
    signal = np.minimum(np.abs(d1),np.abs(d2))
    stable = (((d1*d2.astype(np.int32))>0)&(signal>=18)&(signal>noise+12)).any(axis=2)&valid
    temporal = (noise.max(axis=2)>=18)&valid
    with Image.open(paths[0]) as raw:
        shot = raw.convert("RGB")
    with Image.open(paths[1]) as raw:
        muted=raw.convert("RGB")
    highlighted=np.clip(a*0.22,0,255).astype(np.uint8)
    highlighted[stable]=(255,145,35)
    digest=Image.fromarray(highlighted)
    cells = []
    for im in [shot,muted,digest]:
        im.thumbnail((252,148))
        cells.append(im.copy())
    row={"w":w,"h":h,"consistent_pixels":int(stable.sum()),
         "same_state_motion_px":int(temporal.sum()),"valid":int(valid.sum())}
    yy,xx=np.where(stable)
    row["bbox"]="" if not len(xx) else ";".join(str(int(q)) for q in [xx.min(),yy.min(),xx.max(),yy.max()])
    return row,cells


def gl_rows(path):
    table={}
    if not path.is_file():
        return table
    for line in path.read_text(encoding="utf8",errors="replace").splitlines():
        if " shadow=false " not in line:continue
        m=re.match(r"(\S+) shadow=false rgb0=(true|false) anyRgb=(true|false) alpha=(true|false) depth=(true|false) discard=(true|false) ownProgram=(true|false) fbo=(\d+) samples=(\d+)",line)
        if not m:continue
        key,rgb,anyrgb,alpha,depth,discard,own,fbo,nn=m.groups()
        t=table.setdefault(key,dict(samples=0,rgb0=0,anyrgb=0,z=0,alpha=0,own=0))
        nn=int(nn);t["samples"]+=nn
        for field,val in [("rgb0",rgb),("anyrgb",anyrgb),("alpha",alpha),("z",depth),("own",own)]:
            if val=="true" and (field in ("own",) or discard=="false"):t[field]+=nn
    return table


def main(indir,outdir):
    outdir.mkdir(parents=True,exist_ok=True)
    allrows=[]
    for profile in ["off","complementary","makeup"]:
        root=indir/profile
        if not root.is_dir():continue
        for world in sorted(root.glob("omni-native-*")):
            if not (world/"environment.txt").is_file():continue
            gl=gl_rows(world/"write-states.txt")
            keys=set(gl)|{f.name[:-len("-real0.png")] for f in world.glob("*-real0.png")}
            sheetrows=[]
            for name in sorted(keys):
                paths=[world/(name+"-"+t+".png") for t in TAGS]
                g=gl.get(name,{})
                row={"profile":profile,"world":world.name,"program_camera":name,
                     "rgb0_writable_samples":g.get("rgb0",0),"any_rgb_writable_samples":g.get("anyrgb",0),
                     "depth_writable_samples":g.get("z",0),"alpha_writable_samples":g.get("alpha",0),
                     "program_match_samples":g.get("own",0),"total_color_state_samples":g.get("samples",0),
                     "w":"","h":"","consistent_pixels":"","same_state_motion_px":"","valid":"","bbox":""}
                if all(f.is_file() for f in paths):
                    vals,cells=classify(paths)
                    row.update(vals)
                    sheetrows.append((name,vals,cells))
                allrows.append(row)
            for i in range(0,len(sheetrows),8):
                chunk=sheetrows[i:i+8];sheet=Image.new("RGB",(770,25+len(chunk)*176),(20,23,30));d=ImageDraw.Draw(sheet)
                d.text((5,5),profile+"   normal final framebuffer  |  only this program muted  |  above-temporal-noise pixels",fill="white")
                for n,(name,counts,cells) in enumerate(chunk):
                    y=25+n*176
                    d.text((5,y),name+"  stable="+str(counts["consistent_pixels"])+"; temporal="+str(counts["same_state_motion_px"]), fill="#dddddd")
                    for col,im in enumerate(cells):sheet.paste(im,(5+255*col,y+19))
                sheet.save(outdir/(profile+"-"+world.name+"-"+str(i//8+1)+".jpg"),quality=90)
    if not allrows: raise SystemExit("No confirmed native cohorts")
    with (outdir/"final-pixels.csv").open("w",newline="",encoding="utf8") as f:
        writer=csv.DictWriter(f,fieldnames=list(allrows[0]));writer.writeheader();writer.writerows(allrows)
    for row in allrows:
        print(row["profile"],row["program_camera"],"RGB0",str(row["rgb0_writable_samples"])+"/"+str(row["total_color_state_samples"]),
              "stable_px",row["consistent_pixels"],"same_state_motion_px",row["same_state_motion_px"])


if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument("--input",type=Path,required=True);p.add_argument("--output",type=Path,required=True)
    args=p.parse_args();main(args.input,args.output)
