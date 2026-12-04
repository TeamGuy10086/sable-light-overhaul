# 冷烟演化实验 / Cold smoke evolution

- Branch: `experiment/cold-smoke-evolution`
- Source version: `0.1.764-cold-smoke.exp1`
- Accepted baseline: `milestone/0.1.763` (commit `c82941f`), frozen deployed JAR `0E011A3A707B6ED32915D713ABFD6B9521F77DB66DF619B9BAF01A2573C3B4B0`.
- Status: experiment setup and evaluation contract only. No experimental smoke material is active yet. No default migration, automatic deployment or merge to main.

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
