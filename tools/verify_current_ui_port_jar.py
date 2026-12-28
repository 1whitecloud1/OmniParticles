"""Verify the standard non-QA deployable OmniParticles Forge JAR, read only."""
from pathlib import Path
from zipfile import ZipFile
import hashlib, json, re, sys

root=Path(__file__).resolve().parents[1]
version = next(line.partition('=')[2].strip() for line in (root/'gradle.properties').read_text(encoding='utf-8').splitlines() if line.startswith('mod_version='))
file = root / 'build' / 'libs' / f'omniparticles-{version}.jar'
core="assets/omniparticles/shaders/core/"
with ZipFile(file) as z:
    names=z.namelist()
    assert z.testzip() is None
    assert not any("/qa/" in n or n.endswith((".b64",".base64")) for n in names)
    lane_names=[n for n in names if re.match(core+r"bedrock_fx_\d{2}(_p\d{2}(_\d{2})?)?\.json$",n)]
    assert len(lane_names)==53 and core+'bedrock_fx_32_p08.json' in lane_names, len(lane_names)
    for n in lane_names:
        spec=json.loads(z.read(n))
        assert core+spec["vertex"].split(":")[1]+".vsh" in names, n
        assert core+spec["fragment"].split(":")[1]+".fsh" in names, n
    assert "assets/omniparticles/ui/bedrock_morph.json" in names
    assert "assets/omniparticles/guide/book_zh_cn.json" in names
    ui=[x for x in names if x.startswith("assets/omniparticles/textures/voxel_morph_ui/") and x.endswith(".png")]
    assert len(ui)==246,len(ui)
    for name in ('StudyCommands', 'Growth', 'StudyScreen', 'StudyPath', 'TuningScreen', 'Awakening', 'AwakeningReplay'):
        assert any(n.endswith('/'+name+'.class') for n in names),name
    motion_programs=["morph_remains","scout_body"]
    for shader in motion_programs:
        spec=json.loads(z.read(core+shader+".json"))
        for kind,suffix in (("vertex",".vsh"),("fragment",".fsh")):
            assert core+spec[kind].split(":")[1]+suffix in names,(shader,kind)
    includes="assets/omniparticles/shaders/include/morph_body/"
    assert all(includes+"voxel_morph_"+q+".glsl" in names for q in ("transition","transfer"))
    for clazz in ("BodyRemains","RemainsProgram","BodyEnvironmentForces","TransferPresentation","ClientPassage",
                  "WoundShardContacts","WoundShardDraw","ShardGlide","BodyCoatRenderer$IntrinsicBodyRegistration"):
        assert any(n.endswith("/"+clazz+".class") for n in names),clazz
    assert all(core+f+e in names for f in ("morph_body","morph_eye") for e in (".json",".vsh",".fsh"))
    pilot_ready = False
    if "--organ-flight" in sys.argv[1:]:
        pilot = "voxel_morph_wing_pilot.glsl"
        assert includes+pilot in names,pilot
        assert pilot.encode() in z.read(core+"morph_body.vsh"),"pilot file must be used by the intrinsic body draw"
        for clazz in ("WingPilotPose","AttachmentWingStroke","OrganTelemetry","AttachedOrganRenderer"):
            assert any(n.endswith("/"+clazz+".class") for n in names),clazz
        pilot_ready = True
    combat_ready = "--combat-morph" in sys.argv[1:]
    if combat_ready:
        assert re.search(r'^version\s*=\s*"'+re.escape(version)+r'"', z.read("META-INF/mods.toml").decode(), re.M)
        refmap=json.loads(z.read("omniparticles.refmap.json"))["mappings"]
        prefix="com/whitecloud233/modid/omniparticles/mixin/"
        for mixin in ("DisguiseShadowMixin","MobPaidDamageMixin","DragonParticleBodyMixin"):
            assert prefix+mixin in refmap and prefix+mixin+".class" in names, mixin
        assert "renderShadow" in refmap[prefix+"DisguiseShadowMixin"]
        for shader in ("mob_particle", "disguise_body"):
            spec=json.loads(z.read(core+shader+".json"))
            assert core+spec["vertex"].split(":")[1]+".vsh" in names, shader
            assert core+spec["fragment"].split(":")[1]+".fsh" in names, shader
        atlas="assets/omniparticles/textures/grains/bedrock_mob_cells.png"
        assert hashlib.sha256(z.read(atlas)).hexdigest()=="593b6ff398dfccabefdab2b4767b119f7b506b218b655b74c5644869484ccb6e", atlas
        for clazz in ("MobParticleRenderer","MobParticleScene","MobParticleSpecies","DisguiseRenderer",
                      "CamoBackdrop","CoreLoanBody","AutoEcology","AutoEcologyRules","AutoEcologyTravel"):
            assert any(n.endswith("/"+clazz+".class") for n in names), clazz
    external_ready = "--external-mobs" in sys.argv[1:]
    if external_ready:
        assert not any(n.startswith(("assets/enderzoology/","fuzs/","assets/puzzleslib/","fuzss/")) or
                       ("enderzoology" in n.lower() or "puzzleslib" in n.lower()) for n in names), "fixture mods leaked"
        assert ["ExternalMobBodyMixin"] == [m for m in json.loads(z.read("omniparticles.mixins.json"))["client"]
                                             if m=="ExternalMobBodyMixin"]
        refmap=json.loads(z.read("omniparticles.refmap.json"))["mappings"]
        assert "com/whitecloud233/modid/omniparticles/mixin/ExternalMobBodyMixin" in refmap
        for clazz in ("ExternalMobParticles","PosedQuads","SurfaceGrains","GrainPass","ExternalSkinCache"):
            assert any(n.endswith("/client/render/external/"+clazz+".class") for n in names), clazz
    oculus_skills_ready = "--oculus-skills" in sys.argv[1:]
    if oculus_skills_ready:
        assert not any(n.startswith(("net/irisshaders/","shaders/")) or
                       ("omni-oculus" in n or n.endswith("oculus.properties")) for n in names), "QA or pack dependency leaked"
        refmap=json.loads(z.read("omniparticles.refmap.json"))["mappings"]
        mixin=json.loads(z.read("omniparticles.mixins.json"))["client"]
        prefix="com/whitecloud233/modid/omniparticles/"
        for name in ("SkillFxFrameMixin","SkillBlendModeAccessor"):
            assert name in mixin and prefix+"mixin/"+name in refmap, name
            assert prefix+"mixin/"+name+".class" in names, name
        for name in ("BedrockFxRenderer","OculusPack","SkillFxFrame","SkillFxGlState"):
            assert prefix+"render/bedrock/"+name+".class" in names, name
        assert "modId=\"oculus\"" not in z.read("META-INF/mods.toml").decode().replace(" ","")
    oculus_body_ready = "--oculus-body" in sys.argv[1:]
    if oculus_body_ready:
        prefix="com/whitecloud233/modid/omniparticles/"
        bridge=prefix+"render/bedrock/BodyFxFrame"
        assert bridge+".class" in names and bridge+"$Fog.class" in names
        for clazz in ("BodyCoatRenderer","DisguiseRenderer","ScoutBodyDraw","RemainsProgram","MobParticleRenderer","AttachedOrganRenderer"):
            assert bridge.encode() in z.read(prefix+"client/render/"+clazz+".class"), clazz
        for program in ("morph_body","morph_eye","disguise_body","scout_body","morph_remains","mob_particle",
                        "attached_wings","attached_halo","attached_claw"):
            spec=json.loads(z.read(core+program+".json"))
            assert core+spec["vertex"].split(":")[1]+".vsh" in names, program
            assert core+spec["fragment"].split(":")[1]+".fsh" in names, program
    print(json.dumps(dict(bytes=file.stat().st_size,sha256=hashlib.sha256(file.read_bytes()).hexdigest(),
        zip_entries=len(names), program_lanes=len(lane_names), ui_images=len(ui), wing_pilot_checked=pilot_ready,
        combat_morph_checked=combat_ready, external_mobs_checked=external_ready, oculus_skills_checked=oculus_skills_ready, oculus_body_checked=oculus_body_ready, version=version,
        attachment_resources=[n.removeprefix(core) for n in names if n.startswith(core) and ("attach" in n or "organ" in n)],
        scouting=[n for n in names if n.endswith("/GrainScout.class") or n.endswith("/ScoutPilotClient.class")]),indent=2))
