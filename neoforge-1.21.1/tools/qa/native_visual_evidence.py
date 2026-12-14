"""Conservative visual evidence ledger for one isolated native QA world."""
from __future__ import annotations

import argparse
import json
import re
import struct
from collections import defaultdict
from pathlib import Path

BASE = {
    "wound_mound_actual_draw": ((0, 80), "base-shader-wound-mound"),
    "hurt_stitch_arrival": ((1, 80), "base-shader-wound-return"),
    "decoy_returns_without_stitch": ((1, 80), "base-shader-decoy-return"),
    "rope_face_gpu_not_mirrored": ((4, 0), "base-shader-rope-third"),
    "release_rope_break_gpu": ((5, 0), "base-shader-rope-break"),
    "decoy_7_2_gpu": ((7, 2), "base-shader-decoy-shatter"),
    "steam_7_3_exact_materials": ((7, 3), "base-shader-mixture-steam"),
    "free_7_3_exact_materials": ((7, 3), "base-shader-mixture-free"),
    "swarm_wrap_500_in_two_gpu_bands": ((12, 0), "base-shader-swarm-wrap"),
}
ORGANS = {
    "feather_planted": (0, "02-feather-planted"), "feather_recall_arc": (1, "03-recall"),
    "dynamic_flight_wake": (1, "04-flight-wake"), "shield_wave": (1, "05-wing-shield"),
    "pulse_rocket": (1, "06-pulse-rocket"), "feather_barrage_clusters": (0, "07-feather-barrage"),
    "barrage_cone": (1, "07-feather-barrage"), "orbiting_prisms": (2, "08-orbit-prism"),
    "deployed_ring": (3, "09-ring-attack"), "ring_guard": (3, "10-ring-guard"),
    "deflection_prism": (2, "11-storm-intercept"), "parry_and_lightning": (4, "11-storm-intercept"),
    "prism_volley_beam": (4, "12-halo-volley"),
    "sweep": (5, "13-claw-sweep"), "hook": (5, "14-claw-hook"), "leap": (6, "15-claw-leap"),
    "steam_slam": (6, "16-lava-fissures"), "lava_fissures": (7, "16-lava-fissures"),
    "water_tsunami": (6, "17-water-tsunami"), "amber_ground_crystals": (7, "18-amber-aftershock"),
    "resonant_prisms_first_person": (2, "19-resonance-first"),
    "lantern_roots": (7, "20-lantern-roots"),
}
DRAW = re.compile(r"OMNI_BEDROCK_FX_DRAW mode=(\d+) param=(-?[\d.]+)")
WORLD = re.compile(r"OMNI_NATIVE_WORLD world=([\w-]+)")
SCENARIO = re.compile(r"OMNI_NATIVE_SCENARIO_BEGIN phase=([\w-]+)")
FORM_KIND = re.compile(r"OMNI_FORM_SHADER_(GAMEPLAY|RASTER) kind=(\d+) name=(\S+) pass=(true|false)")
PORT = {
    "neutral_single_j": ([(23,0)],"single-j"),
    "group_j_two_paid_bursts": ([(23,0)],"group-j"),
    "cannon_lift_23_8": ([(23,8)],"cannon-lift"),
    "cannon_orbit_20": ([(20,0)],"cannon-orbit"),
    "cannon_single_body_muzzle_impact": ([(21,0),(23,1),(23,10)],"cannon-"),
    "cannon_meteor": ([(21,0),(23,1),(23,10)],"cannon-meteor-"),
    "cannon_devour_actual_orbit": ([(23,9)],"cannon-devour"),
    "core_mode22_appears": ([(22,0)],"core-open"),
    "core_mode22_pulls": ([(22,0)],"core-pull"),
    "core_nova_23_2": ([(23,2)],"core-nova"),
    "core_antigrav_23_4": ([(23,4)],"core-antigrav"),
    "core_absorb_23_3": ([(23,3)],"core-absorb"),
}
MODE_NAMES = {
    0:"伤口残粒",1:"微粒返还",4:"牵引索",5:"断索",6:"侦察眼",7:"通用元素与技能散粒",
    9:"侦察专用回声标记",11:"侦察视角边框",12:"离散群体包裹",13:"元素连接与藤索",
    14:"封印、标记及晶茧",15:"定点元素植株与沙环",16:"液态区域",17:"余粒风暴",
    18:"分解光束",19:"脆化层",20:"物质炮旋转持料",21:"物质炮飞行体",22:"重力黑洞",
    23:"战斗瞬时事件",24:"元素反应",25:"元素反应补充分支",26:"反应光环",
    27:"炼金区域",28:"跨形态连锁",30:"原生药云",31:"基础形态动作",32:"三外件技能"
}

def png_size(path: Path) -> tuple[int,int] | None:
    if not path.is_file():
        return None
    with path.open("rb") as src:
        head = src.read(24)
    if len(head) != 24 or head[:8] != b"\x89PNG\x0d\x0a\x1a\x0a" or head[12:16] != b"IHDR":
        return None
    return struct.unpack(">II", head[16:24])

def read_lanes(path: Path) -> list[tuple[int,int,int]]:
    rows = [tuple(map(int, line.split())) for line in path.read_text(encoding="utf-8").splitlines()
            if line.strip() and not line.lstrip().startswith("#")]
    if len(rows) != len(set(rows)):
        raise ValueError("duplicate lane in program manifest")
    return rows

def locate(lanes, mode, kind):
    return next((row for row in lanes if row[0] == mode and (row[1] < 0 or row[1] <= kind <= row[2])), None)

def compare_declared_pair(root: Path, world: str, pair: list[str]) -> dict:
    """Compare caller-declared same-camera frames; record a delta, not skill parity."""
    try:
        from PIL import Image, ImageChops
    except ImportError as error:
        raise SystemExit("--pair needs Pillow; no change to the game or dependencies was made") from error
    paths = [Path(name) for name in pair]
    if any(p.name != str(p) or not p.name.startswith(world+"-") or p.suffix != ".png" for p in paths):
        raise SystemExit("--pair requires two PNG basenames within the selected QA world")
    with Image.open(root / paths[0]) as old, Image.open(root / paths[1]) as new:
        if old.size != new.size:
            raise SystemExit("--pair images must have equal frame dimensions")
        delta=ImageChops.difference(old.convert("RGB"),new.convert("RGB"))
        changed=sum(any(rgb) for rgb in delta.getdata())
        return {"negative":pair[0],"positive":pair[1],"changed_pixels":changed,
                "dimensions":list(old.size),"delta_bbox":delta.getbbox(),
                "classification":"caller-declared same-view comparison; not effect attribution"}

def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("log", type=Path)
    ap.add_argument("--world", required=True)
    ap.add_argument("--screenshots", type=Path)
    ap.add_argument("--manifest", type=Path, default=Path("src/main/resources/assets/omniparticles/shaders/core/bedrock_fx.programs"))
    ap.add_argument("--pair", nargs=2, action="append", default=[], metavar=("NO_EFFECT_PNG","EFFECT_PNG"))
    args = ap.parse_args()
    root = args.screenshots or args.log.parent.parent / "screenshots"
    screens = sorted(p for p in root.glob(f"{args.world}-*.png") if png_size(p))
    lanes = read_lanes(args.manifest)
    evidence = defaultdict(list)
    negative = []
    failures = []
    phase = ""
    accepted = False
    matrix_index = 0

    def add(mode, kind, label, tier, frame_hint=None):
        lane = locate(lanes, mode, kind)
        if lane is None:
            return
        captures = [p.name for p in screens if frame_hint and frame_hint in p.name]
        row = {"phase": phase, "kind": kind, "case": label, "tier": tier, "capture": captures}
        if row not in evidence[lane]:
            evidence[lane].append(row)

    for line in args.log.read_text(encoding="utf-8", errors="replace").splitlines():
        wm = WORLD.search(line)
        if wm:
            if accepted and wm[1] != args.world:
                break
            accepted = wm[1] == args.world
        if not accepted:
            continue
        sm = SCENARIO.search(line)
        if sm:
            phase = sm[1]
            if phase=="P5": matrix_index=0
        if "OMNI_NATIVE_SCENARIO_ERROR" in line or re.search(r"failures=[1-9]\d*|failed=[1-9]\d*|driverError=true",line):
            failures.append({"phase": phase, "line": line.split("]: ")[-1]})
        dm = DRAW.search(line)
        if dm and phase:
            add(int(dm[1]), int(float(dm[2])), "renderer submission", "draw-only")
        bm = re.search(r"OMNI_SHADER_BASE_CHECK name=(\w+) pass=(true|false)",line)
        if phase == "SHADER_BASE" and bm and bm[1] in BASE:
            (mode,kind), frame = BASE[bm[1]]
            add(mode,kind,bm[1], "action-draw" if bm[2] == "true" else "assertion-failed", frame)
        if phase == "SHADER_BASE" and bm and bm[2] == "true" and re.search(r"clear|cleanup|expires|no_precast",bm[1]):
            negative.append({"phase": phase,"case": bm[1],"tier":"no-cue assertion (not pixel baseline)"})
        fm = FORM_KIND.search(line)
        if phase == "SHADER_FORMS" and fm:
            tier = ("action-draw" if fm[1] == "GAMEPLAY" else "direct-raster") if fm[4] == "true" else "assertion-failed"
            add(31,int(fm[2]),fm[3],tier)
        om = re.search(r"OMNI_ORGAN_SHADER_(\w+) pass=(true|false)",line)
        if phase == "SHADER_ORGANS" and om and om[1] in ORGANS:
            kind,frame = ORGANS[om[1]]
            add(32,kind,om[1],"action-draw" if om[2] == "true" else "assertion-failed",frame)
        if phase == "SHADER_P5" and "OMNI_SHADER_REACTION_RESULT" in line:
            if "actualReaction=true" in line:
                add(24,0,"normal elemental reaction","action-draw","shader-actual-reaction")
            if "flash=true" in line:
                add(24,0,"injected flash fixture","direct-draw","shader-flash-")
            if "hydro=true" in line:
                add(24,6,"injected hydro fixture","direct-draw","shader-hydro-")
        pm = re.search(r"OMNI_COMBAT_PORT_SHADER_(\w+) pass=(true|false)",line)
        if phase == "SHADER_COMBAT_PORT" and pm:
            label, passed = pm[1], pm[2]=="true"
            tier = "action-draw" if passed else "assertion-failed"
            if label in PORT:
                for mode, kind in PORT[label][0]:
                    add(mode,kind,label,tier,"combat-port-shader-"+PORT[label][1])
            elif label.endswith("_side_actual") or label.endswith("_shatter_recipe"):
                is_branch = label.endswith("_side_actual")
                suffix = "_side_actual" if is_branch else "_shatter_recipe"
                add(18 if is_branch else 23, -1 if is_branch else 0, label, tier,
                    "combat-port-shader-"+label.removesuffix(suffix)+("-branch" if is_branch else "-shatter"))
            if passed and (label.startswith("empty_") or label.endswith("_side_stops")):
                negative.append({"phase": phase, "case": label, "tier":"no-cue assertion (not pixel baseline)"})
        cm = re.search(r"OMNI_P4_SHADER_(\w+) pass=(true|false)",line)
        if phase == "SHADER_P4" and cm:
            label, passed = cm[1], cm[2]=="true"
            tier = "action-draw" if passed else "assertion-failed"
            if label=="mode18_draws_not_just_queued" or label.endswith("_primary_gpu"):
                add(18,0,label,tier)
            if label=="brittle_mode19_persists_after_h":
                add(19,0,label,tier)
            if passed and label in {"empty_sight_has_no_mode18","release_stops_proxy","brittle_mode19_consumed_after_j"}:
                negative.append({"phase": phase,"case": label,"tier":"no-cue assertion (not pixel baseline)"})
        if phase=="PURGE" and "OMNI_SURPLUS_SHADER_RESULT" in line:
            for key, mode, kind in (("grow",23,5),("shed",23,6),("purge",23,7),("storm",17,0)):
                if re.search(rf"\b{key}=[1-9]\d*",line):
                    add(mode,kind,key,"seeded-gameplay-draw")
        smark = re.search(r"OMNI_SCOUT_CHECK (\w+) result=(true|false)",line)
        if phase=="SHADER_SCOUT" and smark and smark[1] in {"scout_frame_render","private_survey_render"}:
            add(11 if smark[1]=="scout_frame_render" else 9,0,smark[1],
                "action-draw" if smark[2]=="true" else "assertion-failed")
        if phase=="SHADER_SCOUT" and "OMNI_SCOUT_CHECK world_eye_not_in_pilot_view result=true" in line:
            negative.append({"phase":phase,"case":"mode6 excluded under own pilot camera","tier":"no-draw assertion (not pixel baseline)"})
        if phase=="SHADER_CLOUD" and "OMNI_CLOUD_SHADER_RESULT actualCloud=true" in line and "pass=true" in line:
            add(30,2,"native lingering potion cloud","action-draw")
        if phase=="SHADER_P5_PARITY" and "OMNI_QA_P5_PARITY " in line:
            for key, mode, kind in (("halo",26,0),("mire",27,1),("stormCloud",27,2),("steamWall",27,3),
                                    ("stomp",7,4),("recall",7,4),("ambient",7,4),("fourWetDraw",7,4)):
                if f"{key}=true" in line:
                    add(mode,kind,key,"action-draw")
        combo = re.search(r"OMNI_COMBO_FX index=(\d+) render=(true|false)",line)
        if phase=="SHADER_COMBO" and combo:
            add(28,int(combo[1]),"controlled accepted-damage receipt",
                "seeded-gameplay-draw" if combo[2]=="true" else "assertion-failed")
        pair = re.search(r"OMNI_SHADER_P5_PAIR pair=(\w+) draws=(\d+) active=(\d+)",line)
        if phase=="P5" and pair:
            add(24,-1,pair[1],"action-draw" if int(pair[2])>0 else "assertion-failed",
                f"-p5-{141+84*matrix_index}.png")
            matrix_index+=1
    if not accepted:
        raise SystemExit(f"world {args.world!r} not found in isolated native log")
    report = []
    for lane in lanes:
        rows=evidence[lane]
        report.append({"mode":lane[0],"params":list(lane[1:]),"family":MODE_NAMES.get(lane[0],"未命名"),
                       "action_draw": any(e["tier"]=="action-draw" for e in rows),
                       "direct_raster": any(e["tier"]=="direct-raster" for e in rows),
                       "evidence":rows})
    print(json.dumps({"world":args.world,"screenshots":len(screens),"failures":failures,
                      "matched_frame_comparisons":[compare_declared_pair(root,args.world,p) for p in args.pair],
                      "negative_assertions":negative,"lanes":report},ensure_ascii=True,indent=2))

if __name__=="__main__":
    main()
