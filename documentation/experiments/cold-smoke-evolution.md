# 冷烟演化实验 / Cold smoke evolution

- Branch: `experiment/cold-smoke-evolution`
- Source version: `0.1.764-cold-smoke.exp2`
- Accepted baseline: `milestone/0.1.763` (commit `c82941f`), frozen deployed JAR `0E011A3A707B6ED32915D713ABFD6B9521F77DB66DF619B9BAF01A2573C3B4B0`.
- Status: first opt-in prototype implemented and compared offscreen. Disabled by default; not visually accepted, deployed or merged to main.

## Goal

Improve coherent cold-cloud evolution and readable large-scale shading at 1/8 render resolution. Keep existing particle counts, world-space motion, batch ownership and gameplay semantics. Final user-visible quality determines whether this experiment is merged; test counts alone do not accept it.

## What we learned

EO's baked time sequences contain changing contour, folds and occluded-looking dark regions. Its REALISTIC cloud uses several camera-facing nodes in 3D; REALISTIC_2's main cloud uses one larger billboard. The camera quaternion prevents edge-on disappearance but does not reconstruct the interior from a new viewing angle. Neither time frames nor alpha discard provide true volumetric geometry.

Current SLO cold puffs mostly transform a cached multi-lobe shape. At 1/8, both render-target dimensions shrink, so approximately 1/64 of the full-resolution pixel samples remain. Fine noise disappears; useful improvements must survive that filtering. ShaderPack depth-aware upsampling can preserve boundaries but cannot recover lost material details.

## Staged experiment

1. **Controlled baseline:** record matched world seeds, density, camera and age; compare full, 1/4 and 1/8 with smoke simulation frozen while camera height/pitch changes. Keep native gameplay out of the render comparison.
2. **Offline material prototype:** try 4–6 authored density variants and 16–24 coherent frames with interpolation. Establish silhouette, thick dark core, readable shoulders and a few persistent gaps before high-frequency detail. Normal/depth-like information, if proposed, must fit an explicitly reviewed channel and texture-memory budget.
3. **Runtime opt-in:** introduce experimental material behind an explicit opt-in switch; retain accepted material for immediate A/B. Preserve existing sampler ownership and shared batches; do not add per-particle flushes or a new full-screen pipeline simply to hide defects.
4. **Evaluation:** test camera ascent/descent and pitch, lateral parallax, near/far clouds, flat ground and Sable hull contact. Observe opacity/brightness continuity, phantom holes and plane rotation separately from overall appearance.
5. **Acceptance:** present matched imagery and measured cost with limitations. Merge only after final visual evaluation supports it. Otherwise revise or keep the branch isolated.

## Budget and non-goals

- No automatic increase of particle count, lifetime, draw calls or CPU collisions.
- Keep ground/hull smoke's minimum 1/8 floor and existing performance controls.
- Preserve 763 APIs, body/tracer clocks, launch/vent ownership, heat/fire effects and world cleanup.
- Do not copy or distribute EO textures/code. Material prototypes use our own source/generator.
- Not a claim to solve 3D geometry with one billboard. Multi-view/depth impostors or true density rendering require a separate explicit experiment.
- Do not declare faster/slower from competing GPU runs or compare different scene coverage as equal work.

## Initial review matrix

| Dimension | Cases |
| --- | --- |
| Power | 6 / 20 / 50 |
| Smoke age | 0.5 / 2 / 5 / 8 seconds where alive |
| Resolution | full / 1/4 / 1/8 |
| Camera | side, 65° pitch, near-vertical, rising and descending while changing pitch |
| Surface | flat terrain, terrain break, moving hull |
| Material | milestone baseline vs experimental, same seed/count |

Build manually with `gradlew --offline test jar sourcesJar`. The historical `build` task invokes a local deployment hook; do not use it for unattended experiment builds. Nothing in this experiment authorizes modifying a live instance.

## Exp1 implementation and actual results (2026-12-04)

![Matched 1/8 preview](cold-smoke-exp1-preview.png)

Left: accepted 763. Right: experimental material. Equal seed, particle nodes, size, age, opacity and camera. Both use the actual shared material GLSL and production depth-reduction / depth-aware upsampling shaders, rendered offscreen at 1920×1080 → 240×135. Neutral lighting; **not a full Minecraft/Photon screenshot**. Large shadow pockets and bright shoulders survive the 1/8 pass more clearly. Their aesthetic balance remains for user evaluation.

The new, independently generated material has four density variants with sixteen coherent time frames each. An offline Gaussian-density integration bakes broad self-shadowing into the atlas; runtime interpolates adjacent frames with a slowing age curve. It is still a camera-facing card, not live volumetric integration or view-dependent reconstruction. The fixed-geometry animation advances only the material clock, to separate internal evolution from particle movement.

| Budget / scope | Exp1 |
| --- | --- |
| Atlas | 1056×2112 RGBA8; top half preserves the legacy atlas exactly |
| Base-level atlas memory | 8.508 MiB selected atlas vs 4.254 MiB legacy; +4.254 MiB, excluding mipmaps/driver overhead |
| Cold-material fetches | Two adjacent frame reads instead of one cached-frame read |
| New samplers / FBOs / particle quads | None |
| Initial runtime coverage | Uncoloured non-luminous impact cold puffs; dust columns/tinted dust and other smoke groups keep existing material |
| Build | 871 tests, zero failures/errors/skips; normal jar and sourcesJar produced |
| Opt-out regression | New shader + legacy material vs 763: max 1 RGB byte, mean 0.00001688 byte in matched preview |
| GPU timing | Not established; image comparison is not a performance benchmark |

Activation for a **separate test instance** requires both `-Dslo.coldSmokeEvolution=true` and a matching generated ShaderPack material include. The flag is read at startup. With it absent, the legacy atlas/UVs remain selected. Do not enable the new atlas against an old pack shader. No existing F9 option is repurposed. Existing minimum 1/8 ground/hull smoke resolution and particle budgets remain in force.

Local review delivery: `handoff/cold-smoke-exp1/` contains the JAR, sources, manifest, matched PNGs, fixed-geometry GIF and two-file Photon shader delta with base/target SHA256. This is not an installer. Its shader files were derived read-only from the current Photon/Voxy pack; no live instance was changed. Other ShaderPacks share the canonical material generator but have not received a complete runtime visual matrix.

### Reproduction

Requires Python with NumPy, Pillow, glfw and PyOpenGL, plus an OpenGL 3.3 driver and the Git tag `milestone/0.1.763`. The preview was rendered on an RTX 2060. From the repository root:

```text
python tools/experiments/bake_cold_evolution.py
python tools/experiments/render_cold_comparison.py
python tools/experiments/validate_cold_preview.py
gradlew --offline test jar sourcesJar
```

Generated reports and images go to `build/cold-smoke-experiment/`. The portable scene configuration lives in `tools/experiments/cold-scene-config.json`. The tools create a hidden OpenGL context and use source-derived equal scene nodes; they do not launch the user's game. Compare `comparison-763-vs-exp1.png` for full/quarter/eighth resolution, `camera-763-vs-exp1.png` for elevated cameras, and `material-evolution-vs-763.gif` for isolated temporal evolution.

Not yet accepted: full in-game Photon lighting/bloom, moving Sable hull contact, continuous camera ascent/descent with pitch, or fair GPU timings. The offline camera snapshots do not prove those cases. Broad shading does not repair billboard parallax. Main/tag 763 remain the accepted milestone.

## Exp2: full main-cold lifecycle and alpha early-out

![Matched main-cold lifecycle frame](cold-smoke-exp2-preview.png)

The new `render_cold_geometry.py` advances the shared main-cold nodes from 0 to 5.25 seconds: radial shove handing off to drift, lift, expansion, integrated slowing signed roll, lifetime opacity, and retirement. It does not freeze geometry as the exp1 material-only GIF did. The 763 and experimental columns use the same deterministic nodes and opacity envelopes. This is a source-derived offline reconstruction, not a captured Minecraft simulation; wind, hot fireballs/emitted stems, dust columns and Sable hull interaction are omitted.

A second animation holds smoke age at two seconds and continuously changes camera elevation/pitch from 25° to 88.5° and back. The quads follow the changing camera, exercising the actual billboard geometry and depth-tested ground plane. It does not implement multi-view volumetric reconstruction.

Experimental shader early-outs now reject zero opacity and coordinates outside the supported card before fetching either atlas frame. After fetching density and evaluating the existing thick-core rule, the optional soft-edge threshold is applied **before** shade recovery and RGB work. The threshold remains the existing configurable value (preview 0.016), with its existing smooth transition; disabling soft-edge culling still works. We deliberately do not compare raw particle opacity against that cutoff: optical coverage is nonlinear, and such a shortcut could abruptly delete still-visible dense puffs.

The offscreen test uses real OpenGL passed-sample queries to check edge-cull on/off and zero-opacity rendering, and checks that the final expired frame equals the zero-smoke background. Passed samples include overlapping cards; they are neither unique screen pixels nor a measurement of shader instructions or milliseconds saved. Density-based rejection still needs its two atlas reads. No new sampler, render target, particles or collision simulation was introduced.

Reproduce: `python tools/experiments/render_cold_geometry.py`. Outputs: `geometry-evolution-vs-763.gif`, `geometry-evolution-vs-763.png`, `camera-motion-vs-763.gif`, `alpha-early-out-comparison.png`, and `geometry-report.json` under `build/cold-smoke-experiment/`. Exp2 remains default-off and is not deployed or merged.

Exp2 validation: 871 Java tests passed; opt-out regression remains at most one RGB byte. At two seconds / 1/8, passed samples were 26,402 with edge culling disabled vs 23,430 enabled; zero-opacity samples were zero. The final expired image matched the empty scene exactly. The experimental cloud remains visually thicker late in its fade than 763. These numbers are not GPU time measurements.
