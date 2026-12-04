from pathlib import Path
p=Path('../sable-light-overhaul/build.gradle');s=p.read_text().replace("compileOnly files('libs/healthbar-api.jar', 'libs/wolfmisc.jar')","compileOnly files('libs/healthbar-api.jar', 'libs/wolfmisc.jar')\n    compileOnly files(providers.gradleProperty('healthbarMissileApiJar').orElse('../wolfs-mobs/libs/sable-healthbar-0.8.223-api.jar'))");p.write_text(s)
p=Path('../sable-light-overhaul/src/main/java/dev/sablelightoverhaul/compat/HealthbarServerFlights.java');s=p.read_text();s=s.replace('  dev.sablehealthbar.api.missile.ControlledFlightApi.listen(ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","drake_kinetic_flight"),naval);','  try { Class.forName("dev.sablehealthbar.api.missile.ControlledFlightApi");DrakeControlledFeed.install(naval); }\n  catch(ReflectiveOperationException|LinkageError olderHost) { /* Ordinary cannon feed remains available. */ }',1)
s=s.replace('private static final class NavalFeed implements ServerFlightListener,dev.sablehealthbar.api.missile.ControlledFlightApi.Listener {','private static final class NavalFeed implements ServerFlightListener {',1)
a=s.index('  private static java.util.UUID controlledId(');b=s.index('  @Override public void launched(ServerLevel level, FlightSnapshot start)',a)
s=s[:a]+'''  private void controlled(ServerLevel level,java.util.UUID id,HostileShellPayload.Model model,Vec3 from,Vec3 to,boolean terminal) {
   if(model!=HostileShellPayload.Model.DRAKE_AP||!HostileShellPayload.validStep(from,to))return;
   var rows=levels.computeIfAbsent(level,ignored->new LinkedHashMap<>());var previous=rows.get(id);
   rows.put(id,terminal&&previous!=null?previous.terminalAt(to):new HostileShellPayload.Shell(0,id,model,from,to,terminal,true));
  }

'''+s[b:]
pos=s.index(' private static final class NavalFeed')
s=s[:pos]+''' private static final class DrakeControlledFeed implements dev.sablehealthbar.api.missile.ControlledFlightApi.Listener {
  private final NavalFeed naval;
  private DrakeControlledFeed(NavalFeed naval){this.naval=naval;}
  static void install(NavalFeed naval){dev.sablehealthbar.api.missile.ControlledFlightApi.listen(ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","drake_kinetic_flight"),new DrakeControlledFeed(naval));}
  private void row(ServerLevel level,dev.sablehealthbar.api.missile.ControlledFlightApi.Snapshot before,dev.sablehealthbar.api.missile.ControlledFlightApi.Snapshot shot,boolean terminal){
   var model=HostileShellPayload.Model.forType(shot.type().toString());if(model!=HostileShellPayload.Model.DRAKE_AP)return;
   var id=java.util.UUID.nameUUIDFromBytes(("drake-kinetic/"+shot.id().serverSession()+"/"+shot.id().number()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
   naval.controlled(level,id,model,before.position(),shot.position(),terminal);
  }
  @Override public void launched(ServerLevel level,dev.sablehealthbar.api.missile.ControlledFlightApi.Snapshot shot){row(level,shot,shot,false);}
  @Override public void advanced(ServerLevel level,dev.sablehealthbar.api.missile.ControlledFlightApi.Snapshot before,dev.sablehealthbar.api.missile.ControlledFlightApi.Snapshot shot){row(level,before,shot,false);}
  @Override public void ended(ServerLevel level,dev.sablehealthbar.api.missile.ControlledFlightApi.Snapshot shot,dev.sablehealthbar.api.missile.ControlledFlightApi.EndReason reason){row(level,shot,shot,true);}
 }

'''+s[pos:];p.write_text(s)
