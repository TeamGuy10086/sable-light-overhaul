package dev.sablelightoverhaul.client;
import java.util.LinkedHashMap;
import java.util.List;
/** Per-main-world-render ownership. No callbacks, worlds or caller keys survive drain/abort. */
final class FrameDrawQueue<W> {
 static final int LIMIT=256;
 private final LinkedHashMap<Object,Runnable> pending=new LinkedHashMap<>();
 private W world;private boolean open;private int depth;
 void begin(W world){clear();this.world=world;open=world!=null;}
 void enterWorld(){if(open)depth++;}
 void leaveWorld(){if(open&&depth>0)depth--;}
 boolean offer(W level,Object key,Runnable draw){
  if(!open||depth!=1||level==null||level!=world||key==null||draw==null)return false;
  if(pending.size()>=LIMIT&&!pending.containsKey(key))return false;
  pending.put(key,draw);return true;
 }
 List<Runnable> drain(W current){
  open=false;
  var draws=current==world&&!pending.isEmpty()?List.copyOf(pending.values()):List.<Runnable>of();
  clear();return draws;
 }
 void clear(){pending.clear();world=null;open=false;depth=0;}
}
