import gg.rsmod.game.tools.importer.*;
import com.displee.cache.CacheLibrary;
import java.io.*;
import java.util.*;
import kotlin.Unit;
void checkCarpet() throws Exception {
 var root="C:/RSPS";
 var maps=new HashMap<Integer,Integer>();
 for(int x=0;x<256;x++) for(int z=0;z<256;z++){
   maps.put(("l"+x+"_"+z).hashCode(),x*256+z);
   maps.put(("ul"+x+"_"+z).hashCode(),65536+x*256+z);
 }
 var keys=Rev667RegionProbeTool.INSTANCE.loadKeys(new File(root+"/game/game/data/xteas/xteas.json"));
 for(String path : new String[]{root+"/game/game/data/cache",root+"/file-server/cache"}) {
  var cache=new CacheLibrary(path,false,null);
  try {
   var method=ModelNamespaceCensusTool.class.getDeclaredMethod("referencedModelIds",String.class);
   method.setAccessible(true);
   var refs=(ModelNamespaceCensusTool.ReferencedIds)method.invoke(ModelNamespaceCensusTool.INSTANCE,path);
   if(!Set.of("loc_model").equals(refs.getById().get(1923))) throw new IllegalStateException("Unexpected model roles: "+refs.getById().get(1923));
   var defs=Rev667RegionProbeTool.INSTANCE.locTypes(cache);
   var types=new TreeSet<Integer>();
   defs.forEach((id,def)->{if(def.getAllModels().contains(1923)) types.add(id);});
   if(!types.equals(Set.of(62540))) throw new IllegalStateException("LOCS "+types);
   int checked=0, unreadable=0, seen=0;
   var index=cache.index(5);
   for(var a:index.archives()) {
    Integer sq=maps.get(a.getHashName());
    if(sq==null) continue;
    boolean wet=sq>=65536;
    var archive=index.archive(a.getId(),wet ? null : keys.get(sq));
    var file=archive==null ? null : archive.file(0);
    if(file==null || file.getData()==null){unreadable++;continue;}
    checked++;
    for(var loc:Rev667LocCodec.INSTANCE.decode(file.getData())) {
     if(!types.contains(loc.getId())) continue;
     if(sq!=12600) throw new IllegalStateException("Outside Ferox: "+sq);
     seen++;
    }
   }
   if(seen!=6) throw new IllegalStateException("Found "+seen+" placements after "+checked+" readable and "+unreadable+" unreadable groups");
   System.out.println("GROUPS "+checked+" unreadable="+unreadable); var raw=ModelArchive.INSTANCE.read(cache,1923);
   if(!CacheItemProbeTool.INSTANCE.sha1(raw).equals("08548c8fbfdcc2a51fd8dc38bb03fb73a4b2c609")) throw new IllegalStateException("Unexpected starting model");
   var model=Rev667ModelDecoder.INSTANCE.decode(raw,false);
   var lifted=Objects.requireNonNull(OsrsDecalLiftTool.INSTANCE.liftAll(model),"expected overlapping carpet layers");
   var updated=Rev667ModelEncoder.INSTANCE.encode(lifted.getFirst());
   if(!CacheItemProbeTool.INSTANCE.sha1(updated).equals("c7ac353c189e629ed12560eb536951f392cec895")) throw new IllegalStateException("Unexpected planned model");
   var decoded=Rev667ModelDecoder.INSTANCE.decode(updated,false);
   if(OsrsDecalLiftTool.INSTANCE.liftAll(decoded)!=null) throw new IllegalStateException("still coplanar");
   if(!Arrays.equals(Rev667ModelEncoder.INSTANCE.encode(model),raw)) throw new IllegalStateException("model does not round-trip");
   System.out.printf("%s groups=%d placements=%d old=%s new=%s Y before=%s after=%s%n",path,checked,seen,CacheItemProbeTool.INSTANCE.sha1(raw),CacheItemProbeTool.INSTANCE.sha1(updated),Arrays.toString(Arrays.stream(model.getVertexY()).distinct().sorted().toArray()),Arrays.toString(Arrays.stream(decoded.getVertexY()).distinct().sorted().toArray()));
  } finally {cache.close();}
 }
}
checkCarpet();
/exit
