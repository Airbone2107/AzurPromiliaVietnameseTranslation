package com.azurpromilia.viethoa.localadb;
import android.content.Context;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Azur resource adapter for the unchanged AmeeVH service contract. */
final class GamePatcher {
 private final Context c;private final AdbClient adb;private final ChannelClient.Progress progress;private JSONObject target;
 GamePatcher(Context c,AdbClient adb,ChannelClient.Progress progress){this.c=c;this.adb=adb;this.progress=progress;}
 boolean hasTarget(){return target!=null&&target.optBoolean("installed");}
 static String relative(String path)throws IOException{
  if(path==null||!path.matches("(default_package|raw_base_package)/(BundleFiles/[a-z0-9]+\\.r|ManifestFiles/0release_(default_package|raw_base_package)_[0-9]+\\.(bytes|hash))"))throw new StellaException("E-SECURITY","Đường dẫn ngoài danh sách tài nguyên Azur Android.",null);
  return path;
 }
 static boolean hasPending(Context c){File f=Store.internal(c,"state/receipt_before.json");return PatchEngine.pending(c)||f.exists()||new File(f+".bak").exists();}
 boolean pending(){return hasPending(c);}
 private String sh(String cmd)throws Exception{return adb.exec(cmd,110000);}
 private static String pickPackageVersion(Set<String> vers,String mark){
  if(!mark.isEmpty()&&vers.contains(mark)&&mark.matches("[0-9]{1,16}"))return mark;
  // When YooAsset keeps an older manifest file alongside a newer one after a game update, pick the highest numeric version.
  long best=-1L;String bestStr="";
  for(String v:vers){
   if(v.matches("[0-9]{1,16}")){
    long n=Long.parseLong(v);if(n>best){best=n;bestStr=v;}
   }
  }
  return bestStr;
 }
 JSONObject detect()throws Exception{
  if(!adb.verified)throw new StellaException("E-ADB-NOT-CONNECTED","Hãy kết nối Local ADB trước.",null);
  String user=sh("am get-current-user").trim();if(!user.equals(Integer.toString(android.os.Process.myUid()/100000)))throw new StellaException("E-GAME-ROOT-CHANGED","Launcher và game phải thuộc cùng người dùng Android.",null);
  String pm=sh("pm path --user "+user+" "+Store.q(Store.GAME)+" || true");
  if(!pm.contains("package:")){
   String others=sh("pm list packages --user "+user+" | grep -i 'azurpromilia' || true");String other="";
   for(String s:others.split("\\r?\\n")){s=s.replace("package:","").trim();if(!s.isEmpty()&&!s.equals(Store.GAME)){other=s;break;}}
   target=Store.obj("installed",false,"package",Store.GAME,"versionsKnown",false,"wrongEdition",other,"reason",other.isEmpty()?"Chưa tìm thấy Azur Promilia JP.":"Máy đang cài Azur Promilia khu vực khác: "+other);return target;
  }
  String root="/storage/emulated/"+user+"/Android/data/"+Store.GAME+"/files";
  String aid=sh("settings --user "+user+" get secure android_id");String device=sh("getprop ro.product.device");String binding=Store.digest(aid+"|"+device+"|"+user+"|"+Store.GAME);
  String defMfDir=root+"/.res/default_package/ManifestFiles";
  String rawMfDir=root+"/.res/raw_base_package/ManifestFiles";
  String names=sh("if [ -d "+Store.q(defMfDir)+" ]; then ls -1 "+Store.q(defMfDir)+"; fi");
  Set<String> resources=new HashSet<>();java.util.regex.Matcher m=java.util.regex.Pattern.compile("0release_default_package_([0-9]+)\\.bytes").matcher(names);while(m.find())resources.add(m.group(1));
  String rawNames=sh("if [ -d "+Store.q(rawMfDir)+" ]; then ls -1 "+Store.q(rawMfDir)+"; fi");
  Set<String> rawVersions=new HashSet<>();java.util.regex.Matcher rawMatch=java.util.regex.Pattern.compile("0release_raw_base_package_([0-9]+)\\.bytes").matcher(rawNames);while(rawMatch.find())rawVersions.add(rawMatch.group(1));
  String defMark=sh("if [ -f "+Store.q(defMfDir+"/0release_default_package.version")+" ]; then cat "+Store.q(defMfDir+"/0release_default_package.version")+"; elif [ -f "+Store.q(root+"/.res/default_package/0release_default_package.version")+" ]; then cat "+Store.q(root+"/.res/default_package/0release_default_package.version")+"; fi").trim();
  String rawMark=sh("if [ -f "+Store.q(rawMfDir+"/0release_raw_base_package.version")+" ]; then cat "+Store.q(rawMfDir+"/0release_raw_base_package.version")+"; elif [ -f "+Store.q(root+"/.res/raw_base_package/0release_raw_base_package.version")+" ]; then cat "+Store.q(root+"/.res/raw_base_package/0release_raw_base_package.version")+"; fi").trim();
  String defVer=pickPackageVersion(resources,defMark);
  String rawVer=pickPackageVersion(rawVersions,rawMark);
  String resource=(!defVer.isEmpty()&&!rawVer.isEmpty())?VersionCompatibility.canonicalResource(defVer,rawVer):"";
  String game="";
  try{
   String pkg=sh("dumpsys package "+Store.q(Store.GAME)+" | grep 'versionName=' | head -n 1 || true");
   game=pkg.replaceFirst("(?s).*versionName=","").trim().split("\\s+")[0];
  }catch(Exception ignored){}
  if(!game.matches("[0-9][A-Za-z0-9_.-]*")){
   try{String pmVer=c.getPackageManager().getPackageInfo(Store.GAME,0).versionName;if(pmVer!=null&&pmVer.matches("[0-9][A-Za-z0-9_.-]*"))game=pmVer;else game="";}catch(Exception ignored){game="";}
  }
  boolean manifestMissing=names.trim().isEmpty()||rawNames.trim().isEmpty();
  boolean incompleteBundles=false;
  int rawBundleCount=0,defBundleCount=0;
  if(!manifestMissing){
   String counts=sh("r=0; if [ -d "+Store.q(root+"/.res/raw_base_package/BundleFiles")+" ]; then r=$(ls -1 "+Store.q(root+"/.res/raw_base_package/BundleFiles")+" 2>/dev/null | grep -c '\\.r$' || true); fi; d=0; if [ -d "+Store.q(root+"/.res/default_package/BundleFiles")+" ]; then d=$(ls -1 "+Store.q(root+"/.res/default_package/BundleFiles")+" 2>/dev/null | grep -c '\\.r$' || true); fi; echo \"$r $d\"");
   String[] cp=counts.trim().split("\\s+");
   try{if(cp.length>=2){rawBundleCount=Integer.parseInt(cp[0]);defBundleCount=Integer.parseInt(cp[1]);}}catch(NumberFormatException ignored){}
   if(rawBundleCount<1||defBundleCount<5)incompleteBundles=true;
  }
  String reason="";
  if(manifestMissing)reason="Hãy mở Azur Promilia JP và tải đủ dữ liệu trước.";
  else if(incompleteBundles)reason="Game mới tải bảng kê (RES "+(resource.isEmpty()?"?":resource)+") nhưng chưa tải xong gói dữ liệu tài nguyên (BundleFiles: "+defBundleCount+" tệp). Hãy mở Azur Promilia JP chờ tải dữ liệu vào màn hình chính, thoát hẳn game rồi kiểm tra lại.";
  else if(resource.isEmpty())reason="Chưa xác định được phiên bản manifest của default_package hoặc raw_base_package. Hãy hoàn tất cập nhật dữ liệu trong game rồi kiểm tra lại.";
  target=Store.obj("installed",true,"package",Store.GAME,"root",root,"user",user,"deviceId",binding,"binding",binding,"versionsKnown",!game.isEmpty()&&!resource.isEmpty(),"gameVersion",game,"resourceVersion",resource,"defaultResourceVersion",defVer,"rawResourceVersion",rawVer,"noData",manifestMissing,"incompleteData",incompleteBundles,"rawBundleCount",rawBundleCount,"defaultBundleCount",defBundleCount,"reason",reason);
  Store.write(Store.internal(c,"game_observation.json"),target);
  return target;
 }
 private JSONObject requireTarget()throws Exception{
  JSONObject t=detect();
  if(!t.optBoolean("installed"))throw new StellaException(t.optString("wrongEdition").isEmpty()?"E-NO-GAME":"E-GAME-WRONG-EDITION",t.optString("reason"),null);
  if(t.optBoolean("noData"))throw new StellaException("E-GAME-NO-DATA",t.optString("reason"),null);
  if(t.optBoolean("incompleteData"))throw new StellaException("E-GAME-INCOMPLETE",t.optString("reason"),null);
  if(!t.optBoolean("versionsKnown"))throw new StellaException("E-GAME-VERSION","Chưa xác định được phiên bản game và tài nguyên.",null);
  return t;
 }
 private File receiptFile()throws Exception{return Store.internal(c,"receipts/"+requireTarget().getString("binding")+".json");}
 JSONObject receiptState(){try{
  JSONObject t=target;if(t==null||!t.optBoolean("installed"))return Store.obj("present",false);
  File f=Store.internal(c,"receipts/"+t.getString("binding")+".json");if(!Store.atomicExists(f))return Store.obj("present",false);
  JSONObject r=Store.read(f);int count=r.optJSONArray("files")==null?0:r.getJSONArray("files").length();
  return Store.obj("present",!r.optBoolean("restored"),"pending",r.optBoolean("pending"),"stale",!r.optString("resourceVersion").equals(t.optString("resourceVersion"))||!r.optString("gameVersion").equals(t.optString("gameVersion")),"version",r.optString("version"),"manifestSha256",r.optString("manifestSha256"),"files",count,"fileCount",count,"installedResourceVersion",r.optString("resourceVersion"),"installedGameVersion",r.optString("gameVersion"),"resourceVersion",r.optString("resourceVersion"),"gameVersion",r.optString("gameVersion"));
 }catch(Exception e){return Store.obj("present",false,"unreadable",true,"error",Store.cleanError(e));}}
 JSONObject checkForLaunch()throws Exception{requireTarget();if(pending())throw new StellaException("E-RECOVERY-REQUIRED","Có phiên gián đoạn cần phục hồi trước khi mở game.",null);JSONObject receipt=receiptState();if(receipt.optBoolean("unreadable"))throw new StellaException("E-JOURNAL","Không đọc được biên bản cài đặt.",null);if(receipt.optBoolean("present")&&receipt.optBoolean("stale"))throw new StellaException("E-VER-CHANGED","Game hoặc tài nguyên đã đổi sau khi cài Việt hóa. Hãy khôi phục gốc trước.",null);return installedEngine().checkForLaunch();}
 static JSONObject bundled(Context c)throws Exception{
  JSONObject raw;try(InputStream in=c.getAssets().open("patch/manifest.json")){raw=new JSONObject(new String(Store.readAll(in,4194304),StandardCharsets.UTF_8));}
  JSONArray fs=new JSONArray();
  for(int i=0;i<raw.getJSONArray("files").length();i++){
   JSONObject f=raw.getJSONArray("files").getJSONObject(i);
   JSONObject item=Store.obj("path",f.getString("relative"),"size",f.getLong("candidateSize"),"sha256",f.getString("candidateSha256"),"original_sha256",f.getString("originalSha256"),"original_size",f.getLong("originalSize"),"patch_asset",f.getString("patch"),"patch_sha256",f.getString("patchSha256"),"patch_size",f.getLong("patchSize"));
   if(!f.optString("tier","").isEmpty())item.put("tier",f.optString("tier"));
   if(f.optJSONArray("allowedCurrentSha256")!=null)item.put("allowed_current_sha256",f.optJSONArray("allowedCurrentSha256"));
   fs.put(item);
  }
  java.util.List<String> canonical=new java.util.ArrayList<>();for(int i=0;i<fs.length();i++){JSONObject f=fs.getJSONObject(i);canonical.add(f.getString("path")+":"+f.getLong("size")+":"+f.getString("sha256")+"\n");}java.util.Collections.sort(canonical);
  String defVer=VersionCompatibility.defaultSlot(raw.getString("resourceVersion"));
  String rawVer=raw.optString("rawResourceVersion","").trim();
  if(rawVer.isEmpty())rawVer=VersionCompatibility.rawSlot(raw.getString("resourceVersion"));
  String canonicalRes=VersionCompatibility.canonicalResource(defVer,rawVer);
  return Store.obj("platform","android","game_package",Store.GAME,"client_game_version","*","resource_version",canonicalRes,"default_resource_version",defVer,"raw_resource_version",rawVer,"version",raw.optString("version","1.1.1.15-android-baseline"),"files",fs,"bundled",true,"manifest_sha256",Store.digest(String.join("",canonical)));
 }
 JSONObject install(ChannelClient channel)throws Exception{return install(channel,null);}
 JSONObject install(ChannelClient channel,JSONObject manifest)throws Exception{
  JSONObject t=requireTarget();if(manifest==null){JSONObject sync=channel.sync();manifest=sync.optJSONObject("manifest");}if(manifest==null)throw new StellaException("E-NO-PACKAGE","Chưa có gói Android tương thích.",null);
  if(!VersionCompatibility.matchesBoth(manifest.getString("client_game_version"),manifest.getString("resource_version"),t.getString("gameVersion"),t.getString("resourceVersion")))throw new StellaException("E-PKG-MISMATCH","Gói Việt hóa chưa khớp phiên bản Azur trên máy.",null);
  JSONObject engineManifest=engineManifest(manifest);File rf=receiptFile();JSONObject previous=Store.atomicExists(rf)?Store.read(rf):null;
  JSONObject r=Store.obj("package",Store.GAME,"version",manifest.getString("version"),"gameVersion",t.getString("gameVersion"),"resourceVersion",t.getString("resourceVersion"),"manifestSha256",manifest.getString("manifest_sha256"),"files",manifest.getJSONArray("files"),"engineManifest",engineManifest,"binding",t.getString("binding"),"restored",false,"pending",true,"installedAt",System.currentTimeMillis());
  Store.write(Store.internal(c,"state/receipt_before.json"),Store.obj("present",previous!=null,"receipt",previous==null?JSONObject.NULL:previous,"binding",t.getString("binding")));
  Store.write(rf,r);RuntimeState.sink=progress;
  try{new PatchEngine(c,adb,engineManifest).change(false);r.put("pending",false);Store.write(rf,r);Store.internal(c,"state/receipt_before.json").delete();return r;}
  catch(Exception e){if(!PatchEngine.pending(c))restorePreviousReceipt();throw e;}finally{RuntimeState.sink=null;}
 }
 private JSONObject engineManifest(JSONObject manifest)throws Exception{
  JSONArray fs=new JSONArray();File receipt=receiptFile();JSONObject old=Store.atomicExists(receipt)?Store.read(receipt):null;
  if(!manifest.optBoolean("local")&&!manifest.optBoolean("bundled")&&manifest.has("package_zip")){
   File dlDir=Store.external(c,"downloads");boolean allCached=true;
   for(int i=0;i<manifest.getJSONArray("files").length();i++){
    JSONObject f=manifest.getJSONArray("files").getJSONObject(i);File cached=new File(dlDir,f.getString("patch_sha256")+".xorp");
    if(!cached.isFile()||cached.length()!=f.getLong("patch_size")||!Store.hash(cached).equals(f.getString("patch_sha256"))){allCached=false;break;}
   }
   if(!allCached){
    JSONObject pz=manifest.getJSONObject("package_zip");File zipFile=new File(dlDir,"package_"+pz.getString("sha256").substring(0,12)+".azurvh");
    ChannelClient.download(pz.getString("url"),zipFile,pz.getLong("size"),pz.getString("sha256"),progress);
    try{LocalPackages.extractToDownloads(c,zipFile,manifest,progress);}finally{zipFile.delete();}
   }
  }
  for(int i=0;i<manifest.getJSONArray("files").length();i++){
   JSONObject f=manifest.getJSONArray("files").getJSONObject(i);String patch=f.optString("patch_asset");
   if(manifest.optBoolean("local")){
    File local=new File(Store.external(c,"downloads"),f.getString("patch_sha256")+".xorp");if(!local.isFile()||local.length()!=f.getLong("patch_size")||!Store.hash(local).equals(f.getString("patch_sha256")))throw new StellaException("E-VERIFY","Gói local thiếu hoặc hỏng patch. Hãy nạp lại gói.",null);patch=local.getAbsolutePath();
   }else if(!manifest.optBoolean("bundled")){
    File local=new File(Store.external(c,"downloads"),f.getString("patch_sha256")+".xorp");
    if(!manifest.has("package_zip"))ChannelClient.download(f.getString("patch_url"),local,f.getLong("patch_size"),f.getString("patch_sha256"),progress);
    else if(!local.isFile()||local.length()!=f.getLong("patch_size")||!Store.hash(local).equals(f.getString("patch_sha256")))throw new StellaException("E-VERIFY","Gói tải về thiếu hoặc hỏng patch.",null);
    patch=local.getAbsolutePath();
   }
   JSONObject e=Store.obj("relative",relative(f.getString("path")),"originalSha256",f.getString("original_sha256"),"candidateSha256",f.getString("sha256"),"originalSize",f.getLong("original_size"),"candidateSize",f.getLong("size"),"patch",patch,"patchSha256",f.getString("patch_sha256"));
   if(!f.optString("tier","").isEmpty())e.put("tier",f.optString("tier"));
   LinkedHashSet<String> allowedSet=new LinkedHashSet<>();
   JSONArray declaredPrev=f.optJSONArray("allowed_current_sha256");
   if(declaredPrev!=null)for(int j=0;j<declaredPrev.length();j++){String h=declaredPrev.optString(j,"").toLowerCase(Locale.ROOT);if(h.matches("[a-f0-9]{64}"))allowedSet.add(h);}
   if(old!=null){
    JSONArray prev=old.optJSONArray("files");
    if(prev!=null)for(int j=0;j<prev.length();j++){
     JSONObject p=prev.getJSONObject(j);
     if(p.optString("path").equals(f.getString("path"))&&p.optString("original_sha256").equals(f.getString("original_sha256")))allowedSet.add(p.getString("sha256"));
    }
   }
   JSONArray allowed=new JSONArray();for(String h:allowedSet)allowed.put(h);
   e.put("allowedCurrentSha256",allowed);fs.put(e);
  }
  String resVer=manifest.getString("resource_version");
  String rawResVer=manifest.optString("raw_resource_version",VersionCompatibility.rawSlot(resVer));
  return Store.obj("resourceVersion",VersionCompatibility.defaultSlot(resVer),"rawResourceVersion",rawResVer,"files",fs);
 }
 private PatchEngine installedEngine()throws Exception{File r=receiptFile();if(Store.atomicExists(r)){JSONObject j=Store.read(r);if(j.has("engineManifest"))return new PatchEngine(c,adb,j.getJSONObject("engineManifest"));}return new PatchEngine(c,adb);}
 private PatchEngine restoreEngine(JSONObject t,JSONObject currentManifest)throws Exception{
  String gVer=t.getString("gameVersion"),rVer=t.getString("resourceVersion");
  File r=receiptFile();
  if(Store.atomicExists(r)){
   JSONObject j=Store.read(r);
   if(j.has("engineManifest")&&rVer.equals(j.optString("resourceVersion"))){
    return new PatchEngine(c,adb,j.getJSONObject("engineManifest"));
   }
  }
  // Receipt is missing or stale (game already updated past the old receipt's resourceVersion).
  // Use any compatible manifest for the live game's current resourceVersion so restore cleanly
  // heals drifted/hybridized files back to verified Yostar originals instead of deadlocking with E-VER-CHANGED.
  JSONObject bundledMf=null;
  try{bundledMf=bundled(c);}catch(Exception ignored){}
  if(bundledMf!=null&&VersionCompatibility.matchesBoth(bundledMf.optString("client_game_version"),bundledMf.optString("resource_version"),gVer,rVer)){
   DiagnosticLog.log(c,"restore","Biên bản cũ khác phiên bản game hiện tại (RES "+rVer+"); dùng bảng kê tích hợp tương thích để khôi phục bản gốc sạch.");
   return new PatchEngine(c,adb,engineManifest(bundledMf));
  }
  JSONObject localMf=null;
  try{localMf=LocalPackages.read(c);}catch(Exception ignored){}
  if(localMf!=null&&VersionCompatibility.matchesBoth(localMf.optString("client_game_version"),localMf.optString("resource_version"),gVer,rVer)){
   DiagnosticLog.log(c,"restore","Biên bản cũ khác phiên bản game hiện tại (RES "+rVer+"); dùng gói local tương thích để khôi phục bản gốc sạch.");
   return new PatchEngine(c,adb,engineManifest(localMf));
  }
  if(currentManifest!=null&&VersionCompatibility.matchesBoth(currentManifest.optString("client_game_version"),currentManifest.optString("resource_version"),gVer,rVer)){
   DiagnosticLog.log(c,"restore","Biên bản cũ khác phiên bản game hiện tại (RES "+rVer+"); dùng bảng kê kênh cập nhật tương thích để khôi phục bản gốc sạch.");
   return new PatchEngine(c,adb,engineManifest(currentManifest));
  }
  return installedEngine();
 }
 JSONObject verify()throws Exception{requireTarget();RuntimeState.sink=progress;try{JSONObject r=installedEngine().check();if(r.getInt("vietnamese")!=r.getInt("total")){if(r.getInt("vietnamese")==0&&r.getInt("original")==r.getInt("total")&&!receiptState().optBoolean("present"))throw new StellaException("E-NO-RECEIPT","Chưa có biên bản cài Việt hoá trên máy (dữ liệu hiện đang là bản gốc tiếng Nhật).",null);throw new StellaException("E-FILE-MISMATCH","Tệp bản dịch không khớp ("+r.getInt("vietnamese")+"/"+r.getInt("total")+" tệp Việt hoá). Hãy bấm Cài / Cập nhật Việt hoá lại.",null);}return Store.obj("files",r.getInt("total"),"version",receiptState().optString("version"));}finally{RuntimeState.sink=null;}}
 boolean forceStopGame()throws Exception{sh("am force-stop "+Store.q(Store.GAME));return true;}
 JSONObject restore()throws Exception{return restore(null);}
 JSONObject restore(JSONObject currentManifest)throws Exception{JSONObject t=requireTarget();RuntimeState.sink=progress;try{restoreEngine(t,currentManifest).change(true);File f=receiptFile();if(Store.atomicExists(f)){JSONObject r=Store.read(f);r.put("restored",true);r.put("pending",false);Store.write(f,r);}OfficialAndroidClient.clearGuardAlertAfterRestore(c);return Store.obj("message","Đã khôi phục các tệp gốc Azur và đối chiếu SHA-256 đầy đủ.");}finally{RuntimeState.sink=null;}}
 private void restorePreviousReceipt()throws Exception{File before=Store.internal(c,"state/receipt_before.json");if(!Store.atomicExists(before))return;JSONObject b=Store.read(before);String id=b.getString("binding");if(!id.matches("[a-f0-9]{64}"))throw new StellaException("E-JOURNAL","Biên bản phục hồi không hợp lệ.",null);File rf=Store.internal(c,"receipts/"+id+".json");if(b.getBoolean("present"))Store.write(rf,b.getJSONObject("receipt"));else new android.util.AtomicFile(rf).delete();new android.util.AtomicFile(before).delete();}
 JSONObject recover()throws Exception{
  RuntimeState.sink=progress;
  try{
   boolean completed=false,restoring=false;
   if(PatchEngine.pending(c)){JSONObject tx=Store.read(Store.internal(c,"transaction.json"));completed=tx.optString("state").equals("completed");restoring=tx.optBoolean("restore");new PatchEngine(c,adb).recover();}
   else if(hasPending(c)){JSONObject checked=installedEngine().checkForLaunch();completed=checked.optInt("vietnamese")==checked.optInt("total");}
   else throw new StellaException("E-NO-RECOVERY","Không có phiên bị ngắt cần phục hồi.",null);
   if(completed){File f=receiptFile();if(Store.atomicExists(f)){JSONObject r=Store.read(f);r.put("pending",false);if(restoring)r.put("restored",true);Store.write(f,r);}new android.util.AtomicFile(Store.internal(c,"state/receipt_before.json")).delete();}
   else restorePreviousReceipt();
   return Store.obj("message","Đã phục hồi và đối chiếu trạng thái tài nguyên cùng biên bản cài đặt.");
  }finally{RuntimeState.sink=null;}
 }
}
