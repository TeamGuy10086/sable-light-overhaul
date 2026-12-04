# Client effect contracts at milestone 0.1.763

All entries are optional client APIs. Callers own flight, damage, fire timing and actual world geometry. No effect API creates an authoritative projectile. Reuse stable IDs, sample current world-space poses, and stop sources on removal/world changes; already released smoke remains a world snapshot.

| API | Version | Key contract |
| --- | --- | --- |
| ClientLaserApi | 4 | Complete beam lifecycle; caller radius and Appearance independently control outer/core visual scale. Old constructors remain. |
| ClientDownwashApi | 2 | Frame(origin,direction,diameter,power,emitting,Profile); old Frame5 remains. Profile(rangeScale,particleScale), null=1/1. |
| ClientMissileLaunchApi | 3 | Old Frame5/6 plus Frame7 with HotLaunchProfile. SmokeProfile count 0 explicitly disables initial cloud; 1..96 and null unchanged. |
| ClientLauncherVentApi | 3 | Frame5/6 and optional JetProfile6 hotExhaust; true diameter, world origin and backward direction, duration seconds. |
| ClientWeaponMuzzleApi | 1 | Independent AA/Ground additive profile. A successful claim does not remove the caller's main muzzle core. |
| ClientExplosionVisualApi | 1 | airburst(level,eventId,worldPoint,power,geometry,sparks), pure visual, no damage/audio/network. Share the event ID across duplicate end notifications. |
| ClientTracerStyleApi | 2 | declareSource(level,UUID,maxLength[,minimumTravel]); source max never enlarges legacy length. Unknown replay launch origins are not invented. |
| ClientProjectileModelsApi | 1 | Explicit model/category policy and useLod(type,distanceSquared); model ownership stays with the provider. |

`ClientMissileLaunchApi.VERSION` remains 3 when count=0 is added; old builds may reject zero at construction. Callers supporting older SLO must handle that validation difference without accidentally disabling continuous flame/trails.

A true return often means the event is owned even when disabled, duplicate, outside range or budget-clipped. Check the individual API documentation before invoking a fallback: do not double draw on a true claim.

Source is authoritative for detailed signatures: [API package](../../src/main/java/dev/sablelightoverhaul/api).
