# Building the 0.4.0 release candidate

Use Java 21. Supply the local compile dependencies listed in libs/README.txt. The Sodium renderer metadata hooks require sodium.jar and the matching fabric-renderer-api.jar. Set healthbarMissileApiJar to your local compatible Healthbar API JAR. The development fixture for the retired Fire Control rewrite is libs/baseline-775-r3.jar. Shader contract tests use the local Photon original and patched checkouts under patch/baselines/photon and patch/photon.

On Windows use the included Gradle wrapper.

```powershell
.\gradlew.bat clean test jar sourcesJar -PhealthbarMissileApiJar=PATH_TO_HEALTHBAR_API
python -m unittest discover -s tools/patcher -p 'test_*.py'
python tools/patcher/build_exes.py tools/patcher/payloads dist --release 0.4.0 --family Photon --family Complementary --family Complementary-Euphoria --family Mellow --family Sundial
```

The build emits the mod and source archives with reproducible ordering and timestamps. Local deployment is explicit. Use `-PdeployAfterBuild` only for an intended author-side deployment. Third-party compile inputs and full shader packs are local fixtures. The five publishable shader attachments are patcher executables that validate the user's original files.

The release keeps the white-hot user's gain and offset controls. Client diagnostics such as slosmoke, mkTrail and dedicated particle probes require the opt-in JVM property `-Dslo.enableTestControls=true`. Photon enables the smoke fog and edge corrections by default and hides diagnostic smoke controls.
