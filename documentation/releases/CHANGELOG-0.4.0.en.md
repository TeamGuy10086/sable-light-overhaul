# Sable Light Overhaul 0.4.0

Draft release notes relative to 0.3.4. Minecraft 1.21.1, Java 21, NeoForge 21.1.228 or newer, and Create Big Cannons 5.11.7 or newer. Use the matching shader adapter for shader-pack features.

- Meteor showers can occur once per Overworld night. The default chance is 5%, followed by a separate 100% default chance for the main meteor. One eligible player anchors the event in multiplayer. Adjust spawn rates, speed, altitude, density and trails under Weather Events in F9.
- White-hot thermal vision supports entities, Sable vehicles, emissive surfaces, hot smoke, the sun and meteor trails. It preserves scene depth and terrain LOD. Hold the thermal viewer to adjust contrast and offset with Ctrl+1, Ctrl+2 and the mouse wheel. Ctrl+3 and Ctrl+4 toggle automatic offset and gain.
- Updated adapters for Photon + Voxy, Complementary, Sundial, Mellow and the tested Complementary + Euphoria build. Cold smoke skips drawing in thermal mode. Sundial cold smoke responds to daylight, block light and SLO lights.
- Sable blueprint restoration relinks affected lights and generators. Fixed misplaced effects for a standard impact detonation from a CBC shell block assembled into a Sable body.
- Debris uses eight shared meshes with an emphasis on block shapes. Grouped updates and bounded mesh residency reduce cleanup and repeated uploads. Ground debris omits individual smoke wakes.
- Expanded integration APIs for hot launches, launcher exhaust, muzzle distortion, downwash and per-explosion visual parameters. Projectile model and tracer policy updates include configurable source limits and a default 30-block missile model LOD switch.
- Added a dedicated creative tab, bounded tracer snapshots and profile synchronization, and hardened dynamic-light tile texture uploads.
