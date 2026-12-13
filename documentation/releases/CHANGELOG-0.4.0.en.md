# Sable Light Overhaul 0.4.0

## Highlights

- Added configurable meteor showers to the Overworld. Each night has one event roll, with a 5% default chance and a separate 100% default chance for the main meteor after a shower is selected. In multiplayer, one eligible player anchors the shared event. Adjust spawn rates, speed, altitude, density and trail length under **F9 → Weather Events**.
- Added white-hot thermal vision for entities, Sable vehicles, emissive surfaces and hot particles, with terrain LOD and depth occlusion preserved on supported paths. Hold the thermal viewer and use **Ctrl+1** or **Ctrl+2** to select contrast or offset, then scroll to adjust it. **Ctrl+3** and **Ctrl+4** toggle automatic offset and automatic gain.
- Updated the shader adapters for Photon with Voxy, Complementary Unbound, its supported Euphoria combination, Sundial Lite and Mellow. Cold smoke is skipped in thermal vision. Sundial smoke now darkens at night and responds to block light and SLO lights. The Photon patcher recommends **v1.3b** and also accepts v1.3, v1.3a and the pinned ba11ae2 snapshot.

## Effects and performance

- Batched explosion debris updates and kept shared mesh data resident within a bounded cache. Added varied debris shapes and sizes, with block-like fragments most common. Ground debris no longer spawns individual smoke wakes.
- Expanded integration APIs for missile launch flames, canister exhaust, muzzle distortion, downwash and per-explosion visual parameters.
- Added source-specific tracer controls and a default 30-block missile model LOD switch. Ordinary CBC shells and autocannon ammunition require an explicit request for supplementary body rendering.
- Hardened dynamic light tile uploads and bounded native tracer snapshots and configuration synchronization.

## Fixes and usability

- Restored light and generator links when rebuilding Sable blueprints. Corrected the effect origin for the standard impact-detonation path of a CBC shell block assembled into a Sable body.
- Added a dedicated creative tab and updated English and Simplified Chinese localization. Development tools are hidden by default.
- Added exact upstream download links to all five offline shader patchers.

## Requirements

Minecraft **1.21.1**, Java **21**, NeoForge **21.1.228+**, and Create: Big Cannons **5.11.7+** with its dependencies. Install **LDLib2 2.2.17+** for the F9 configuration screen. To use a supported shader pack, generate the matching adapter with the offline patcher, select the resulting ZIP in Iris and choose **Advanced** in SLO.
