# Iris / Sodium 1.21.1 isolated visual regression

The ordinary `runClient`, release JAR and installed Minecraft profiles do not use these fixtures.
Use the same NeoForge/JDK 21 settings as the normal project. Run clients serially.
The local fixture check never downloads anything or writes to another project.

## Fixed inputs

Place only these copies under `build/fixtures/iris121/`:

| File | Source / pinned digest |
|---|---|
| `iris-neoforge-1.8.8+mc1.21.1.jar` | [Modrinth Iris oXIoDcGE](https://modrinth.com/mod/iris/version/oXIoDcGE), SHA-512 `0d3741374b145f51fa993c4fa6ddad7ee9479ec2a0635c2c71efd11d91b3d7bc450705e3ac8fc66d92508334146000212c61c5a67c718cf6df62c0903b043a3a` |
| `sodium-neoforge-0.6.13+mc1.21.1.jar` | [Modrinth Sodium Pb3OXVqC](https://modrinth.com/mod/sodium/version/Pb3OXVqC), SHA-512 `ce58f34d05d96c0a109a5cea23c741f6bdb2e6be31fc087c5989274cefca5f10ba0c08c62083cf554a51f2c7667bf46e4164383f675c844e77633aef2659996b` |
| `photon_v1.3b.zip` | Existing local test pack, SHA-256 `120897768eaa8cb1f14a3e98f88dff009ae3204ee3b96904a4fe8586edfc1ead` |

## Windows test commands

```powershell
.\gradlew.bat -I gradle/omni-iris-fixtures.gradle -PomniQa -PomniIrisQa -PomniPhase=SHADER_OCULUS_SKILL_DEPTH -PomniPack=off runClient
.\gradlew.bat -I gradle/omni-iris-fixtures.gradle -PomniQa -PomniIrisQa -PomniPhase=SHADER_OCULUS_SKILL_DEPTH -PomniPack=photon_v1.3b.zip runClient
```

Use `-PomniPhase=SHADER_OCULUS_LANES,SHADER_OCULUS_SKILL_DEPTH` on each run to also cover all generated shader lanes. The lane sample deliberately submits controlled cues rather than triggering every in-game skill. Treat it as render-path smoke, not individual visual parity. Other QA scenarios can run through the same fixture.

The init script verifies all three input digests, then stages only those files in `run/omni-oculus/omni-qa`. It rejects another game directory, unexpected mods, linked paths and Photon per-pack option overrides. It uses the exact same two mod binaries in OFF and ON. The profile asserts actual Iris, Sodium and pack state; launcher success by itself is not a valid result.

## Evidence to check

- `OMNI_OCULUS_CONFIRMED` shows actual Iris and Sodium versions and `active=false` in OFF; for ON it shows `active=true` and the expected pack name.
- `OMNI_OCULUS_SKILL_DEPTH_DONE` and `OMNI_OCULUS_BODY_DEPTH_DONE` each report four checks, zero failures, visible when unobstructed, hidden by the placed wall, visible after removal, and no duplicate frames.
- For the optional lane sweep, record both reached draw lanes and lanes with nonzero color writes. Compare actual screenshots in the same conditions; do not silently treat a registered shader as visible.
- Per-run logs are copied to `build/reports/omni-iris121/{off,photon13}/latest.log`. Screenshots stay in the isolated game directory. Simultaneous clients / GeckoLib / other shaderpacks are not covered by this fixture.
