"""Compact user-facing overview from actual screenshots, not a recreation.
Run after both profiles: python src/qa/oculus/evidence_panel.py
"""
import os
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT=Path("run/omni-oculus/omni-qa")
OUT=Path("build/reports/omni-oculus")
PAIR="complementary"
def newest(profile):
    worlds=sorted((ROOT/"oculus-audit"/profile).glob("omni-native-*"),reverse=True)
    return next(p for p in worlds if (p/"environment.txt").is_file())
def font(sz):
    # Set OMNI_QA_FONT to an installed CJK font file if the default lookup misses it.
    for filename in (os.environ.get("OMNI_QA_FONT"), "msyh.ttc", "simhei.ttf", "NotoSansCJK-Regular.ttc", "DejaVuSans.ttf"):
        if not filename:
            continue
        try:return ImageFont.truetype(filename,sz)
        except OSError:pass
    return ImageFont.load_default()
def draw_frame(sheet,x,y,path,wide,high):
    with Image.open(path) as img:
        im=img.convert("RGB");im.thumbnail((wide,high),Image.Resampling.LANCZOS);sheet.paste(im,(x,y))
def main():
    off,on=newest("off"),newest(PAIR)
    for folder in [off,on]:
        if not (folder/"write-states.txt").is_file():raise SystemExit("incomplete draw-state record: "+str(folder))
    width,height=490,294;pad=14
    panel=Image.new("RGB",(2*width+3*pad,58+2*(height+66)+24),(20,24,32));d=ImageDraw.Draw(panel)
    d.text((pad,9),"Oculus 实机对照 · OmniParticles / Forge 1.20.1",fill="#edf3ff",font=font(23))
    d.text((pad,40),"两列都安装 Oculus 1.8.0 + Embeddium 0.3.31；均为正常绘制帧，未屏蔽任何效果。",fill="#bdc8d8",font=font(13))
    for col,(folder,label) in enumerate([(off,"光影关闭"),(on,"Complementary Reimagined r5.4 开启")]):
        x=pad+col*(width+pad);y=65
        d.text((x,y),label,fill="#9bdbe5",font=font(17))
        d.text((x,y+25),"第三人称 · 基础微粒身体",fill="#d7dbe1",font=font(14))
        draw_frame(panel,x,y+51,folder/"morph_body_third-real0.png",width,height)
        y+=height+75
        d.text((x,y),"第一人称 · 微粒眼缘转头时的正常游戏帧（测试刻 62）",fill="#d7dbe1",font=font(14))
        draw_frame(panel,x,y+29,ROOT/"screenshots"/(folder.name+"-shader_eyes-62.png"),width,height)
    OUT.mkdir(parents=True,exist_ok=True)
    file=OUT/"oculus-visibility-real-client.jpg";panel.save(file,quality=92,optimize=True)
    print(file)
if __name__=="__main__":main()
