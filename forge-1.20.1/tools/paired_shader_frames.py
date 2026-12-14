"""Offline same-camera source vs Forge shader audit. This is not a game recording.

Run from @op:
  python -B tools/paired_shader_frames.py --bedrock PATH --engine PATH --chrome PATH
The Bedrock tree and installed engine are opened read-only. Only build/shader-pairs
is written. Reference data come from the original pack's audited uniforms, mesh,
and textures; target data use the actual Forge shader resource with only the
compiler header changed from desktop GLSL 150 to WebGL2 GLSL ES 300.
"""
from __future__ import annotations

import argparse
import hashlib
import importlib
import json
from pathlib import Path
import re
import sys

import numpy as np
from PIL import Image, ImageDraw

PROJECT = Path(__file__).resolve().parents[1]
TARGET = PROJECT / "src/main/resources/assets/omniparticles/shaders/core/bedrock_fx"
SAMPLES = (512, 288)
BG = (.35, .42, .53)
FIELDS = (("clip", 4), ("ink", 4), ("skin", 4), ("surface", 4), ("tint", 3), ("light", 4))

PAIR_JS = r"""
function linked(name, vs, fs, uvName, attributes) {
    const c = context(2), gl = c.gl;
    const v = shader(gl, gl.VERTEX_SHADER, vs), f = shader(gl, gl.FRAGMENT_SHADER, fs);
    if (v.log || f.log) return v.log ? 'vertex: '+v.log : 'fragment: '+f.log;
    const p = gl.createProgram();
    gl.attachShader(p,v.s); gl.attachShader(p,f.s);
    gl.bindAttribLocation(p,0,uvName);
    if (attributes.length) gl.transformFeedbackVaryings(p,attributes,gl.INTERLEAVED_ATTRIBS);
    gl.linkProgram(p);
    if (!gl.getProgramParameter(p,gl.LINK_STATUS)) return 'link: '+gl.getProgramInfoLog(p);
    gl.deleteShader(v.s); gl.deleteShader(f.s);
    c.programs[name]=p;
    return '';
}
const _setOld = setUniforms;
setUniforms = function(gl,p,params) {
    _setOld(gl,p,Object.fromEntries(Object.entries(params).filter(([k,v])=>!k.startsWith('Sampler'))));
    for(const [k,v] of Object.entries(params)) if(k.startsWith('Sampler')) {
        const loc=gl.getUniformLocation(p,k);
        if(loc!==null) gl.uniform1i(loc,v[0]);
    }
}
function signatures(draw, width) {
    const c=context(2), b=bind(c,draw.program,draw.mesh,draw.textures,draw.uniforms), gl=b.gl;
    const out=gl.createBuffer(), bytes=b.m.count*4*width;
    gl.bindBuffer(gl.TRANSFORM_FEEDBACK_BUFFER,out);
    gl.bufferData(gl.TRANSFORM_FEEDBACK_BUFFER,bytes,gl.STREAM_READ);
    gl.bindBufferBase(gl.TRANSFORM_FEEDBACK_BUFFER,0,out);
    gl.enable(gl.RASTERIZER_DISCARD);
    gl.beginTransformFeedback(gl.POINTS);
    gl.drawArrays(gl.POINTS,0,b.m.count);
    gl.endTransformFeedback();
    gl.disable(gl.RASTERIZER_DISCARD);
    const error=gl.getError();
    if(error) throw new Error('feedback GL error '+error);
    const result=new Uint8Array(bytes);
    gl.getBufferSubData(gl.TRANSFORM_FEEDBACK_BUFFER,0,result);
    gl.bindBufferBase(gl.TRANSFORM_FEEDBACK_BUFFER,0,null);
    gl.deleteBuffer(out);
    let encoded='';
    for(let i=0;i<result.length;i+=16384) encoded+=String.fromCharCode.apply(null,result.subarray(i,i+16384));
    return btoa(encoded);
}
function hardware() {
    const gl=context(2).gl, e=gl.getExtension('WEBGL_debug_renderer_info');
    return e ? gl.getParameter(e.UNMASKED_RENDERER_WEBGL) : gl.getParameter(gl.RENDERER);
}
"""

class QaBrowser:
    """Temporary headless user-data profile; no user settings, login, or browsing session."""
    def __init__(self, chrome, backend, base):
        self.chrome, self.backend, self.base = chrome, backend, base

    def __enter__(self):
        from playwright.sync_api import sync_playwright
        self.driver = sync_playwright().start()
        args = ["--enable-webgl", "--ignore-gpu-blocklist", "--use-angle=" + self.backend,
                "--disable-background-networking", "--disable-component-update"]
        if self.backend == "swiftshader":
            args.append("--enable-unsafe-swiftshader")
        try:
            self.browser = self.driver.chromium.launch(executable_path=str(self.chrome), args=args)
            self.page = self.browser.new_page()
            self.page.set_content("<!doctype html><title>OmniParticle local shader QA</title>")
            self.page.add_script_tag(content=self.base.PAGE_JS)
            self.page.add_script_tag(content=PAIR_JS)
            self.call("hardware")
            return self
        except BaseException:
            self.__exit__()
            raise

    def __exit__(self, *ignored):
        if getattr(self, "browser", None):
            self.browser.close()
        self.driver.stop()

    def call(self, fn, *args):
        return self.page.evaluate("(a)=>window[a[0]](...a.slice(1))", [fn, *args])


def desktop_to_es(source):
    converted, count = re.subn(r"^#version 150\s*\n",
            "#version 300 es\nprecision highp float;\nprecision highp int;\n", source, count=1)
    if count != 1:
        raise ValueError("expected packaged desktop #version 150")
    return converted


def sha(value):
    return hashlib.sha256(value).hexdigest()


def build(browser, name, vs, fs, attr):
    log = browser.call("linked", name, vs, fs, attr,
                       ["gl_Position", "grainColor", "skinSample", "surfaceSample", "surfaceTint", "sceneLight"])
    if log:
        raise RuntimeError(f"{name}: {log}")


def inputs(fx, base):
    # Both renders get identical Bedrock actor-clock values, texture objects,
    # rasterization, camera matrices, and exact packed face slots.
    look = dict(fovy=70., aspect=SAMPLES[0] / SAMPLES[1])
    target_eye = fx.eyes(position=(0., 26., 70.), forward=(0., -.18, -1.), **look)
    observer = fx.eyes(position=(30., 33., 110.), forward=(-.2, -.23, -1.), **look)
    for name in ("flash_boil", "hydro_hammer"):
        for age in (.15, .35, .55):
            for eye_label, camera, own in (("owner", target_eye, True), ("observer", observer, False)):
                yield (f"{name}-{eye_label}-{int(age*1000)}ms",
                       [fx.reaction_burst(name, age, own,
                         end=(0., 2., -40.) if name == "hydro_hammer" else (0., 0., 0.),
                         home=(0., 18., 70.))], camera)
    for age in (.15, .45, 1.):
        yield (f"deconstruct-observer-{int(age*1000)}ms",
                [fx.X.decon_beam(fx.CLOCK, age, (-29., 12., 17.), (38., 12., -37.),
                                (-28., 13., 17.), 0x769750, 0)], observer)
    for stacks in (1,3,6):
        yield f"brittle-observer-{stacks}", [fx.X.brittle(fx.CLOCK,stacks,29.)], observer
    variant_camera = base.camera(direction=(.38, .38, -1.), centre=(0., 9., 0.), span=88.,
                                 aspect=SAMPLES[0] / SAMPLES[1])
    # Original authored audit_54_variants.py tuples. Values are untouched and in model pixels.
    for name, age, a, b, c in (
        ("variant_thermal", .544, (0.,0.,0.,40.), (11.,.85,1.,0.), (1.,0.,0.,0.)),
        ("variant_sand_surge_storm", .576, (57.6,12.8,-32.,48.), (8.,.9,.84,1.), (2.,0.,0.,0.)),
        ("variant_chain_contact", .416, (32.,16.,-32.,48.), (1.,.65,1.,1.), (2.,0.,0.,0.)),
    ):
        yield name, [((.7, age, 4., 4194304.+7.), a,b,c)], variant_camera


def layout(scene, name, uniforms, camera, java=False):
    draw = scene.draw(name, "fx", uniforms, camera)
    u = draw["uniforms"]
    # UV_ANIM is vec4 on Bedrock and vec2 on Forge; all-zero defaults already match.
    # Fog is intentionally off in this first geometry comparison, as in the
    # < 4000 px source scene. Production distance/light adapter stays intact.
    if java:
        u.update(Sampler0=[0], Sampler1=[1], Sampler2=[2], ProxyLight=[1.,1.,1.], FogRange=[9000.,10000.])
    return draw


def sig(browser, base, draw):
    width = sum(n for _,n in FIELDS)
    return np.frombuffer(base.base64.b64decode(browser.call("signatures", draw, width)), "<f4").reshape(-1,width)


def max_relative(a,b):
    if not np.isfinite(a).all() or not np.isfinite(b).all():
        return None
    return float((np.abs(a-b) / np.maximum(1., np.maximum(np.abs(a),np.abs(b)))).max(initial=0.))


def compare_signature(a,b):
    # Source parks hidden vertices at clip (3,3,1,1). Inactive varying values
    # never touch a framebuffer; do not compare undefined values on parked rows.
    shown_a=(a[:,0]!=3.)|(a[:,1]!=3.)
    shown_b=(b[:,0]!=3.)|(b[:,1]!=3.)
    paired=shown_a&shown_b
    field={}
    i=0
    for name,width in FIELDS:
        field[name]=max_relative(a[paired,i:i+width],b[paired,i:i+width])
        i+=width
    return {"source_active_vertices": int(shown_a.sum()), "java_active_vertices": int(shown_b.sum()),
            "visibility_mismatches": int((shown_a!=shown_b).sum()), "max_relative_error": field}


def compare_pixels(a,b):
    a=np.asarray(a,dtype=np.int16); b=np.asarray(b,dtype=np.int16)
    key=np.round(np.asarray(BG)*255).astype(np.int16)
    mask_a=(np.abs(a-key).max(2)>3)
    mask_b=(np.abs(b-key).max(2)>3)
    both=mask_a&mask_b; either=mask_a|mask_b
    diff=np.abs(a-b)
    return {"source_painted_px": int(mask_a.sum()), "java_painted_px": int(mask_b.sum()),
            "paint_mask_iou": float(both.sum()/max(either.sum(),1)),
            "identical_rgb_pixels": int((diff.max(2)==0).sum()),
            "all_pixels": int(diff.shape[0]*diff.shape[1]),
            "mean_abs_diff_on_paint": round(float(diff[either].mean()) if either.any() else 0.,4),
            "max_channel_diff": int(diff.max(initial=0))}


def with_define(source, define):
    first, tail = source.split("\n",1)
    return first+"\n#define "+define+"\n"+tail


def fixed_mode(uniforms):
    return int(uniforms[0][3])-4194304


def source_material_program(engine, mode, whole_material=False):
    family = "VM_FX_BASE" if mode < 17 else "VM_FX_COMBAT"
    vs=engine.stage("voxel_morph_fx.vertex",2,(family,"USE_UV_ANIM"))
    if whole_material:
        return vs
    # The original ESSL material may exceed the same GPU instruction limit.
    # For a fixed mode, substitute the original dispatch arm. The motif,
    # vertex pack geometry, lighting, projection and blend code stay exact.
    arms={7:"variantBurst",18:"deconBeam",19:"brittleShards",24:"reactionBurst"}
    entry="    // Each in-game material selects one family"
    start=vs.index(entry)
    end=vs.index("    if (bit.gone ||",start)
    return vs[:start]+f"    {arms[mode]}(bit,f);\n"+vs[end:]


def java_mode_program(vertex_bytes, mode):
    fresh=with_define(vertex_bytes.decode(),f"OMNI_FIXED_MODE {mode}")
    if "defined(OMNI_FIXED_MODE)" not in fresh and "#ifdef OMNI_FIXED_MODE" not in fresh:
        raise RuntimeError("missing fixed-mode specialization in the Forge asset")
    generated=(PROJECT/"build/generated/omniBedrockShaders/assets/omniparticles/shaders/core"/
               f"bedrock_fx_{mode:02d}.vsh")
    if generated.is_file() and generated.read_text("utf-8")==fresh:
        return generated.read_bytes(), "generated"
    return fresh.encode(), "same Gradle #define specialization of current source"



def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ("bedrock","engine"):
        parser.add_argument("--"+name, type=Path, required=True)
    parser.add_argument("--chrome", type=Path)
    parser.add_argument("--desktop-glfw", type=Path, help="Use hidden OpenGL, from existing x64 GLFW DLL or native JAR.")
    parser.add_argument("--backend", default="gl", choices=("gl","d3d11","swiftshader"))
    parser.add_argument("--only", nargs="*", default=[])
    parser.add_argument("--source-only", action="store_true")
    parser.add_argument("--source-material", action="store_true", help="Compile the complete original material rather than a fixed dispatch arm.")
    args=parser.parse_args()
    if args.chrome is None and args.desktop_glfw is None:
        parser.error("use --chrome or --desktop-glfw")
    sys.path.insert(0, str(args.bedrock.resolve()/"tools"))
    base=importlib.import_module("grain_gl")
    fx=importlib.import_module("audit_grain_fx")
    src=base.Source(args.engine)
    fragments=src.stage("voxel_morph_grains.fragment",2,("USE_UV_ANIM",))
    jv=TARGET.with_suffix(".vsh").read_bytes() if not args.source_only else None
    jf=TARGET.with_suffix(".fsh").read_bytes() if not args.source_only else None
    samples=[x for x in inputs(fx,base) if not args.only or any(word in x[0] for word in args.only)]
    if not samples:
        raise ValueError("no samples matched")
    results=[]
    signatures={}
    sheet=Image.new("RGB",(SAMPLES[0]*(1 if args.source_only else 2),(SAMPLES[1]+20)*len(samples)),(20,25,35))
    label=ImageDraw.Draw(sheet)
    from desktop_shader_gpu import DesktopGpu
    adapter=DesktopGpu(args.desktop_glfw,PROJECT/"build/shader-pairs/native") if args.desktop_glfw else QaBrowser(args.chrome,args.backend,base)
    with adapter as browser:
        scene=base.Scene(args.engine,browser,2)
        scene.mesh("fx","grain_fx.geo.json")
        for index,(name,parts,camera) in enumerate(samples):
            for mode in set(map(fixed_mode,parts)):
                if mode in signatures: continue
                original=source_material_program(src,mode,args.source_material)
                print(f"Compiling Bedrock mode {mode} ({len(original)} chars) on {browser.call('hardware')}",flush=True)
                build(browser,f"source{mode}",original,fragments,"TEXCOORD_0")
                signatures[mode]={"source_expanded_sha":sha(original.encode())}
                if jv is not None:
                    compiled, provenance=java_mode_program(jv,mode)
                    print(f"Compiling Forge mode {mode} ({provenance})",flush=True)
                    build(browser,f"java{mode}",desktop_to_es(compiled.decode()),desktop_to_es(jf.decode()),"UV0")
                    signatures[mode].update(forge_resource_sha=sha(compiled),forge_vertex_provenance=provenance)
            source=[layout(scene,f"source{fixed_mode(u)}",u,camera) for u in parts]
            a=scene.render(source,SAMPLES,BG)
            y=(SAMPLES[1]+20)*index
            sheet.paste(a,(0,y))
            label.text((8,y+SAMPLES[1]+4),"Bedrock authored: "+name,fill=(245,245,245))
            row={"name":name,"source_uniforms":parts,"camera":camera}
            if jv is not None:
                java=[layout(scene,f"java{fixed_mode(u)}",u,camera,True) for u in parts]
                b=scene.render(java,SAMPLES,BG)
                row["signature"]=compare_signature(np.concatenate([sig(browser,base,d) for d in source]),
                                                  np.concatenate([sig(browser,base,d) for d in java]))
                row["pixels"]=compare_pixels(a,b)
                sheet.paste(b,(SAMPLES[0],y))
                label.text((SAMPLES[0]+8,y+SAMPLES[1]+4),"Forge asset via same GPU: "+name,fill=(245,245,245))
                print(name, row["signature"], row["pixels"], flush=True)
            else:
                print(name,"source",compare_pixels(a,a)["source_painted_px"],flush=True)
            results.append(row)
        renderer=browser.call("hardware")
    output=PROJECT/"build/shader-pairs"
    output.mkdir(parents=True,exist_ok=True)
    stem="bedrock-offline" if args.source_only else "bedrock-vs-forge-offline"
    sheet.save(output/(stem+".png"))
    audit={"scope":"same-camera offline source/Forge GL comparison; no game capture; neutral lighting and fog",
           "original_dispatch":"whole shipping material" if args.source_material else "one exact original dispatch arm specialized per mode",
           "renderer":renderer,"resolution":SAMPLES,"mode_programs":signatures,
           "source_fragment_sha":sha(fragments.encode()),"forge_fragment_sha":sha(jf) if jf is not None else None,
           "results":results}
    (output/(stem+".json")).write_text(json.dumps(audit, ensure_ascii=True, indent=2)+"\n",encoding="utf-8")
    if not args.source_only:
        exact_fields=("clip","ink","skin","surface","tint")
        fails=[r["name"] for r in results if r["signature"]["source_active_vertices"]==0
               or r["signature"]["visibility_mismatches"]!=0
               or any(r["signature"]["max_relative_error"][k] is None or
                      r["signature"]["max_relative_error"][k]>2e-5 for k in exact_fields)]
        print("OMNI_SHADER_PAIR cases=%d match=%d failed=%s renderer=%s" %
                (len(results),len(results)-len(fails),fails,renderer),flush=True)
        return 1 if fails else 0
    print("OMNI_SHADER_SOURCE cases=%d renderer=%s" % (len(results),renderer),flush=True)
    return 0

if __name__=="__main__":
    sys.exit(main())
