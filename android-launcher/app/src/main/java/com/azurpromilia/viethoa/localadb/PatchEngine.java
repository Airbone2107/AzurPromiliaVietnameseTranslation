package com.azurpromilia.viethoa.localadb;
import android.content.Context;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** All game writes are constrained to the frozen allowlist and guarded by SHA-256 preimages. */
final class PatchEngine {
 private static final String MISSING_MARKER = "__MISSING__";
 private final Context context;
 interface Shell {String exec(String cmd,long timeout)throws Exception;}
 private final Shell shell;
 private final JSONArray files;
 private final String resourceVersion;
 private final String defaultResourceVersion;
 private final String rawResourceVersion;
 private final JSONObject payload;
 private final File journal;
 private final String uid;
 private final String root;
 PatchEngine(Context c,AdbClient a)throws Exception{this(c,a::exec,null);}
 PatchEngine(Context c,AdbClient a,JSONObject manifest)throws Exception{this(c,a::exec,manifest);}
 PatchEngine(Context c,Shell s)throws Exception{this(c,s,null);}
 PatchEngine(Context c,Shell s,JSONObject manifest)throws Exception{
  context=c;shell=s;journal=Store.internal(c,"transaction.json");
  uid=Integer.toString(android.os.Process.myUid()/100000);
  root="/storage/emulated/"+uid+"/Android/data/"+Store.GAME+"/files/.res";
  if(pending(c)){JSONObject tx=Store.read(journal);manifest=tx.optJSONObject("payload");}
  if(manifest==null){try(InputStream in=c.getAssets().open("patch/manifest.json")){manifest=new JSONObject(new String(Store.slurp(in,4194304),StandardCharsets.UTF_8));}}
  payload=manifest;
  String rawResField=manifest.getString("resourceVersion");
  String optRawRes=manifest.optString("rawResourceVersion","").trim();
  if(!VersionCompatibility.isValidResource(rawResField))throw new StellaException("E-MANIFEST-INVALID","Phiên bản tài nguyên không hợp lệ.",null);
  defaultResourceVersion=VersionCompatibility.defaultSlot(rawResField);
  rawResourceVersion=optRawRes.isEmpty()?VersionCompatibility.rawSlot(rawResField):optRawRes;
  if(!defaultResourceVersion.matches("[0-9]{1,16}")||!rawResourceVersion.matches("[0-9]{1,16}"))throw new StellaException("E-MANIFEST-INVALID","Phiên bản tài nguyên không hợp lệ.",null);
  resourceVersion=VersionCompatibility.canonicalResource(defaultResourceVersion,rawResourceVersion);
  files=manifest.getJSONArray("files");
  if(files.length()<1||files.length()>5000)throw new StellaException("E-MANIFEST-INVALID","Danh sách tài nguyên không hợp lệ.",null);
  HashSet<String> unique=new HashSet<>(); boolean manifests=false;
  for(int i=0;i<files.length();i++){
   JSONObject f=files.getJSONObject(i);String rel=f.getString("relative");
   boolean okRel=rel.matches("(default_package|raw_base_package)/BundleFiles/[a-z0-9]+\\.r")
     ||rel.matches("default_package/ManifestFiles/0release_default_package_"+defaultResourceVersion+"\\.(bytes|hash)")
     ||rel.matches("raw_base_package/ManifestFiles/0release_raw_base_package_"+rawResourceVersion+"\\.(bytes|hash)");
   if(!okRel||!unique.add(rel))throw new StellaException("E-SECURITY","Đường dẫn payload không hợp lệ.",null);
   if(rel.contains("/ManifestFiles/"))manifests=true;else if(manifests)throw new StellaException("E-MANIFEST-INVALID","Thứ tự manifest không hợp lệ.",null);
   if(!f.getString("patch").matches("patch/[0-9]{2,4}\\.xorp")){File pf=new File(f.getString("patch"));File allowed=Store.external(c,"downloads");if(!pf.getCanonicalPath().startsWith(allowed.getCanonicalPath()+"/")||!pf.getName().matches("[a-f0-9]{64}\\.xorp"))throw new StellaException("E-SECURITY","Tên patch không hợp lệ.",null);}
   for(String k:new String[]{"originalSha256","candidateSha256","patchSha256"})if(!f.getString(k).matches("[a-f0-9]{64}"))throw new StellaException("E-MANIFEST-INVALID","Hash payload không hợp lệ.",null);
  }
 }
 private static String baseName(String path){int i=path.lastIndexOf('/');return i>=0?path.substring(i+1):path;}
 private String remote(JSONObject f)throws Exception{return root+"/"+f.getString("relative");}
 private String sh(String cmd)throws Exception{return shell.exec(cmd,110000);}
 private String hashOrMissing(String path)throws Exception{
  String s=sh("if [ ! -e "+Store.q(path)+" ]; then echo "+MISSING_MARKER+"; elif [ ! -f "+Store.q(path)+" ]; then echo __NOTFILE__; else sha256sum "+Store.q(path)+"; fi");
  String h=s.trim().split("\\s+")[0];
  if(MISSING_MARKER.equals(h))return MISSING_MARKER;
  if("__NOTFILE__".equals(h))throw new StellaException("E-SECURITY","Đích tài nguyên không phải tệp hợp lệ: "+baseName(path),null,"file",baseName(path));
  if(!h.matches("[a-f0-9]{64}"))throw new StellaException("E-VERIFY-WRITE","Không đọc được SHA-256 trên điện thoại: "+baseName(path),null,"file",baseName(path));
  return h;
 }
 private String hash(String path)throws Exception{
  String h=hashOrMissing(path);
  if(MISSING_MARKER.equals(h))throw new StellaException("E-GAME-INCOMPLETE","Không tìm thấy tệp tài nguyên game trên máy: "+baseName(path)+". Hãy mở Azur Promilia JP tải đủ dữ liệu trước.",null,"file",baseName(path));
  return h;
 }
 private void require(String path,String want)throws Exception{
  if(MISSING_MARKER.equals(want)){
   if(!MISSING_MARKER.equals(hashOrMissing(path)))throw new StellaException("E-FILE-CHANGED","Tệp game vừa xuất hiện ngoài thao tác: "+baseName(path),null,"file",baseName(path));
   return;
  }
  String actual=hash(path);
  if(!actual.equals(want))throw new StellaException("E-VERIFY-WRITE","SHA-256 không khớp: "+baseName(path),null,"file",baseName(path),"expectedSha256",want,"actualSha256",actual);
 }
 private void localRequire(File f,String h)throws Exception{if(!f.isFile()||!Store.hash(f).equals(h))throw new StellaException("E-BACKUP","Tệp chuẩn bị không khớp SHA-256: "+f.getName(),null,"file",f.getName());}
 private void cp(String from,String to)throws Exception{sh("cp "+Store.q(from)+" "+Store.q(to));}
 private void mkdirParent(String path)throws Exception{sh("mkdir -p "+Store.q(path.substring(0,path.lastIndexOf('/'))));}
 private boolean known(JSONObject f,String h)throws Exception{
  if(h.equals(f.getString("originalSha256"))||h.equals(f.getString("candidateSha256")))return true;
  JSONArray a=f.optJSONArray("allowedCurrentSha256");
  if(a!=null)for(int i=0;i<a.length();i++)if(h.equals(a.optString(i)))return true;
  return false;
 }
 private static boolean isCoreFile(JSONObject f){
  String rel=f.optString("relative");
  if(rel.contains("/ManifestFiles/")||rel.startsWith("raw_base_package/"))return true;
  String tier=f.optString("tier","");
  if("full".equalsIgnoreCase(tier))return false;
  if("core".equalsIgnoreCase(tier))return true;
  return false;
 }
 private void gamePresent()throws Exception{
  if(!sh("am get-current-user").trim().equals(uid))throw new StellaException("E-GAME-ROOT-CHANGED","Hãy chạy launcher và game trong cùng người dùng chính trên Android.",null);
  if(!sh("pm path --user "+uid+" "+Store.q(Store.GAME)+" || true").contains("package:"))throw new StellaException("E-NO-GAME","Chưa tìm thấy Azur Promilia JP. Hãy cài và tải đủ dữ liệu game trước.",null);
  if(!sh("if [ -d "+Store.q(root)+" ]; then echo OK; else echo NO; fi").trim().equals("OK"))throw new StellaException("E-GAME-NO-DATA","Chưa thấy thư mục dữ liệu tài nguyên (.res) của Azur Promilia JP. Hãy mở game tải dữ liệu rồi thoát hẳn game.",null);
  String resolved=sh("readlink -f "+Store.q(root)).trim();
  String suffix="/Android/data/"+Store.GAME+"/files/.res";
  boolean okRoot=resolved.equals("/storage/emulated/"+uid+suffix)
    ||resolved.equals("/mnt/user/"+uid+"/primary"+suffix)
    ||resolved.equals("/data/media/"+uid+suffix)
    ||resolved.equals("/mnt/pass_through/"+uid+"/emulated/"+uid+suffix);
  if(!okRoot)throw new StellaException("E-GAME-ROOT-CHANGED","Thư mục tài nguyên không còn thuộc game và người dùng đã chọn ("+resolved+").",null);
  String base="/storage/emulated/"+uid;
  StringBuilder paths=new StringBuilder();
  for(String part:new String[]{base+"/Android",base+"/Android/data",base+"/Android/data/"+Store.GAME,base+"/Android/data/"+Store.GAME+"/files",root})paths.append(Store.q(part)).append(' ');
  for(int z=0;z<files.length();z++){String path=remote(files.getJSONObject(z));paths.append(Store.q(path)).append(' ').append(Store.q(path.substring(0,path.lastIndexOf('/')))).append(' ');}
  String symOut=sh("for p in "+paths+"; do if [ -L \"$p\" ]; then echo SYMLINK; exit 0; fi; done; echo OK").trim();
  if(symOut.contains("SYMLINK"))throw new StellaException("E-SECURITY","Phát hiện liên kết tượng trưng (symlink) bất thường trong thư mục dữ liệu game.",null);
  for(String pkg:new String[]{"default_package","raw_base_package"}){
   String expectedPkgVer="default_package".equals(pkg)?defaultResourceVersion:rawResourceVersion;
   long targetVer=Long.parseLong(expectedPkgVer);
   String mfDir=root+"/"+pkg+"/ManifestFiles";
   if(!sh("if [ -d "+Store.q(mfDir)+" ]; then echo OK; else echo NO; fi").trim().equals("OK"))throw new StellaException("E-GAME-NO-DATA","Game chưa tải thư mục ManifestFiles cho "+pkg+". Hãy mở Azur Promilia JP tải đủ dữ liệu trước.",null);
   String names=sh("ls -1 "+Store.q(mfDir));
   boolean hasExpected=false;
   long highestFound=-1L;
   String prefix="0release_"+pkg+"_";
   for(String token:names.split("\\s+")){
    if(token.equals(prefix+expectedPkgVer+".bytes"))hasExpected=true;
    if(token.startsWith(prefix)&&token.endsWith(".bytes")){
     String num=token.substring(prefix.length(),token.length()-6);
     if(num.matches("[0-9]{1,16}")){long v=Long.parseLong(num);if(v>highestFound)highestFound=v;}
    }
   }
   String verMark=sh("if [ -f "+Store.q(mfDir+"/0release_"+pkg+".version")+" ]; then cat "+Store.q(mfDir+"/0release_"+pkg+".version")+"; elif [ -f "+Store.q(root+"/"+pkg+"/0release_"+pkg+".version")+" ]; then cat "+Store.q(root+"/"+pkg+"/0release_"+pkg+".version")+"; fi").trim();
   boolean hasVerMark=!verMark.isEmpty()&&verMark.matches("[0-9]{1,16}");
   if(hasVerMark&&!verMark.equals(expectedPkgVer))throw new StellaException("E-VER-CHANGED","Game đang dùng "+pkg+" phiên bản "+verMark+" (khác "+expectedPkgVer+"). Cần gói Việt hóa tương ứng.",null);
   if(!hasExpected)throw new StellaException("E-VER-CHANGED","Game không còn manifest "+pkg+" phiên bản "+expectedPkgVer+". Cần gói Việt hóa tương ứng.",null);
   if(!hasVerMark&&highestFound>targetVer)throw new StellaException("E-VER-CHANGED","Game đã có phiên bản tài nguyên "+pkg+" mới hơn ("+highestFound+" > "+expectedPkgVer+"). Cần gói Việt hóa tương ứng.",null);
  }
 }
 JSONObject check()throws Exception{
  if(pending(context))throw new StellaException("E-RECOVERY-REQUIRED","Có phiên cài chưa hoàn tất. Hãy chọn Khôi phục phiên gián đoạn trước.",null);
  gamePresent();int original=0,vietnamese=0,unknown=0,missing=0;String firstMissing="",firstUnknown="",firstUnknownSha="";
  for(int i=0;i<files.length();i++){
   JSONObject f=files.getJSONObject(i);String h=hashOrMissing(remote(f));
   if(MISSING_MARKER.equals(h)){missing++;if(firstMissing.isEmpty())firstMissing=f.getString("relative");}
   else if(h.equals(f.getString("originalSha256")))original++;
   else if(h.equals(f.getString("candidateSha256")))vietnamese++;
   else {unknown++;if(firstUnknown.isEmpty()){firstUnknown=f.getString("relative");firstUnknownSha=h;}}
   RuntimeState.update("Đối chiếu tài nguyên "+(i+1)+"/"+files.length()+"",(i+1)*100/files.length());
  }
  String state=missing>0?"Thiếu tệp tài nguyên":unknown>0?"Không tương thích":vietnamese==files.length()?"Đã cài Việt hóa":original==files.length()?"Bản gốc tương thích":"Đang trộn bản gốc / Việt hóa";
  RuntimeState.gameState=state;
  JSONObject r=Store.obj("original",original,"vietnamese",vietnamese,"unknown",unknown,"missing",missing,"resourceVersion",resourceVersion,"state",state,"total",files.length());
  Store.write(Store.internal(context,"last-check.json"),r);
  if(missing>0)throw new StellaException("E-GAME-INCOMPLETE","Thiếu "+missing+"/"+files.length()+" tệp tài nguyên game (ví dụ: "+baseName(firstMissing)+"). Hãy mở Azur Promilia JP tải đủ dữ liệu tài nguyên hoặc cài lại khi có mạng.",null,"file",firstMissing,"missingCount",missing,"totalCount",files.length());
  if(unknown>0)throw new StellaException("E-FILE-CHANGED","Có "+unknown+"/"+files.length()+" tệp khác bản hỗ trợ (ví dụ: "+baseName(firstUnknown)+"). Launcher dừng để tránh chép đè sai dữ liệu.",null,"file",firstUnknown,"actualSha256",firstUnknownSha,"unknownCount",unknown,"totalCount",files.length());
  RuntimeState.update(state+" · "+vietnamese+"/"+files.length()+" tệp Việt hóa",100);return r;
 }
 JSONObject checkForLaunch()throws Exception{JSONObject r=check();if(r.getInt("original")!=files.length()&&r.getInt("vietnamese")!=files.length())throw new StellaException("E-GAME-STATE","Dữ liệu đang trộn bản gốc và Việt hóa. Hãy cài lại hoặc khôi phục bản gốc trước khi mở game.",null);return r;}
 static boolean pending(Context c){File f=Store.internal(c,"transaction.json");return f.exists()||new File(f+".bak").exists();}
 void change(boolean restore)throws Exception{
  if(pending(context))throw new StellaException("E-RECOVERY-REQUIRED","Hãy khôi phục phiên gián đoạn trước khi cài hoặc gỡ.",null);
  gamePresent();RuntimeState.gameState="Đang kiểm tra";
  long sumBytes=0L,maxFile=0L;
  for(int z=0;z<files.length();z++){
   long sz=Math.max(files.getJSONObject(z).getLong("originalSize"),files.getJSONObject(z).getLong("candidateSize"));
   sumBytes+=sz;if(sz>maxFile)maxFile=sz;
  }
  // Peak usage: backup (1x) + stage (1x) + originals cache (1x) + active current/output (2*maxFile) + 150 MB margin
  long requiredBytes=150000000L+3L*sumBytes+2L*maxFile;
  if(Store.external(context,"prepared").getUsableSpace()<requiredBytes){
   String needGb=String.format(Locale.ROOT,"%.1f GB",requiredBytes/(1024.0*1024.0*1024.0));
   throw new StellaException("E-STORAGE","Cần ít nhất "+needGb+" dung lượng trống để chuẩn bị, sao lưu và cài đặt an toàn.",null);
  }
  sh("am force-stop "+Store.q(Store.GAME));
  JSONArray entries=new JSONArray();String id=UUID.randomUUID().toString().replace("-","");
  int missingCore=0,missingFull=0,presentDefaultBundles=0,totalDefaultBundles=0,healedCount=0;
  String firstMissingCore="",firstMissingFull="",firstHealed="";
  for(int i=0;i<files.length();i++){
   JSONObject f=files.getJSONObject(i);String rel=f.getString("relative");
   RuntimeState.update("Kiểm tra tệp game "+(i+1)+"/"+files.length()+"",i*12/files.length());
   String h=hashOrMissing(remote(f));
   boolean isDefBundle=rel.startsWith("default_package/BundleFiles/");
   if(isDefBundle)totalDefaultBundles++;
   if(MISSING_MARKER.equals(h)){
    if(isCoreFile(f)){
     missingCore++;if(firstMissingCore.isEmpty())firstMissingCore=rel;
    }else{
     missingFull++;if(firstMissingFull.isEmpty())firstMissingFull=rel;
    }
    entries.put(Store.obj("before",MISSING_MARKER,"after",restore?MISSING_MARKER:f.getString("candidateSha256"),"existedBefore",false,"skip",restore,"healed",false));
   }else{
    if(isDefBundle)presentDefaultBundles++;
    boolean healed=!known(f,h);
    if(healed){
     healedCount++;if(firstHealed.isEmpty())firstHealed=rel;
    }
    entries.put(Store.obj("before",h,"after",f.getString(restore?"originalSha256":"candidateSha256"),"existedBefore",true,"skip",false,"healed",healed));
   }
  }
  if(!restore){
   // If ANY core game file is missing, or fewer than half of default_package bundles exist, the user hasn't finished even Basic Download in-game!
   boolean tooFewDefaults=totalDefaultBundles>0&&presentDefaultBundles*2<totalDefaultBundles;
   if(missingCore>0||tooFewDefaults){
    int totalMissing=missingCore+missingFull;
    String sample=!firstMissingCore.isEmpty()?firstMissingCore:firstMissingFull;
    throw new StellaException("E-GAME-INCOMPLETE",
      "Game chưa tải đủ dữ liệu tài nguyên trên máy (thiếu "+totalMissing+"/"+files.length()+" tệp, ví dụ: "+baseName(sample)+"). Hãy mở Azur Promilia JP cho game tải xong gói dữ liệu vào màn hình chính, vuốt thoát hẳn game rồi cài lại.",
      null,"file",sample,"missingCount",totalMissing,"missingCore",missingCore,"missingFull",missingFull,"totalCount",files.length());
   }
  }
  if(healedCount>0){
   DiagnosticLog.log(context,restore?"restore":"install","Phát hiện "+healedCount+"/"+files.length()+" tệp khác bản gốc (ví dụ: "+baseName(firstHealed)+"); tự động đồng bộ bản gốc chuẩn từ Yostar CDN.");
  }
  JSONObject tx=Store.obj("id",id,"restore",restore,"state","preparing","entries",entries,"resourceVersion",resourceVersion,"binding",deviceBinding(),"payload",payload);
  Store.write(journal,tx); // Durable before any target staging. Recovery can discard a partial preparation.
  try{
   File prep=Store.external(context,"prepared"), originals=Store.external(context,"originals/"+resourceVersion);
   for(int i=0;i<files.length();i++){
    JSONObject f=files.getJSONObject(i),e=entries.getJSONObject(i);
    if(e.optBoolean("skip",false))continue;
    String rel=f.getString("relative"),dest=remote(f),before=e.getString("before");
    boolean existed=e.optBoolean("existedBefore",true),healed=e.optBoolean("healed",false);
    RuntimeState.update((!existed?"Tải bổ sung & chuẩn bị ":healed?"Đồng bộ bản gốc chuẩn & chuẩn bị ":"Chuẩn bị và sao lưu ")+(i+1)+"/"+files.length()+"",12+i*53/files.length());
    File current=new File(prep,i+".current"),output=new File(prep,i+".output"),original=new File(originals,rel);
    if(!original.getParentFile().isDirectory()&&!original.getParentFile().mkdirs())throw new StellaException("E-BACKUP","Không tạo được thư mục bản gốc.",null);
    if(!existed){
     // Missing Full-tier (tags=[1]) pack on Basic-Download device: fetch cryptographically verified original from Yostar Android CDN!
     require(dest,MISSING_MARKER);
     ensureOriginalFromCacheOrYostar(rel,original,f.getLong("originalSize"),f.getString("originalSha256"),true,false,before);
    }else{
     String backup=backup(id,rel);mkdirParent(backup);require(dest,before);cp(dest,backup);require(backup,before);
     boolean isOriginal=before.equals(f.getString("originalSha256"));
     boolean isCandidate=before.equals(f.getString("candidateSha256"));
     if(isOriginal){
      cp(backup,current.getAbsolutePath());localRequire(current,before);
      copyFile(current,original);
     }else if(isCandidate){
      cp(backup,current.getAbsolutePath());localRequire(current,before);
      transform(current,original,f,false);localRequire(original,f.getString("originalSha256"));
     }else{
      // Either upgrading from an earlier official Vietnamese version (allowedCurrentSha256)
      // OR auto-healing a drifted/hybridized file left behind after an in-place game update.
      ensureOriginalFromCacheOrYostar(rel,original,f.getLong("originalSize"),f.getString("originalSha256"),false,healed,before);
     }
    }
    localRequire(original,f.getString("originalSha256"));
    if(restore)copyFile(original,output);else transform(original,output,f,true);
    localRequire(output,e.getString("after"));
    mkdirParent(stage(id,rel));cp(output.getAbsolutePath(),stage(id,rel));require(stage(id,rel),e.getString("after"));
    current.delete();output.delete();
   }
   // Recheck every preimage immediately before entering the commit phase.
   for(int i=0;i<files.length();i++){
    JSONObject e=entries.getJSONObject(i);if(e.optBoolean("skip",false))continue;
    require(remote(files.getJSONObject(i)),e.getString("before"));
   }
   tx.put("state","committing");Store.write(journal,tx);
   for(int i=0;i<files.length();i++){
    JSONObject f=files.getJSONObject(i),e=entries.getJSONObject(i);
    if(e.optBoolean("skip",false))continue;
    String rel=f.getString("relative"),dest=remote(f);
    RuntimeState.update((restore?"Khôi phục bản gốc ":"Cài Việt hóa ")+(i+1)+"/"+files.length()+"",65+i*25/files.length());
    require(dest,e.getString("before"));require(stage(id,rel),e.getString("after"));
    mkdirParent(dest);
    sh("mv -f "+Store.q(stage(id,rel))+" "+Store.q(dest));require(dest,e.getString("after"));
   }
   for(int i=0;i<files.length();i++){
    JSONObject e=entries.getJSONObject(i);if(e.optBoolean("skip",false))continue;
    require(remote(files.getJSONObject(i)),e.getString("after"));
    RuntimeState.update("Đọc lại kết quả "+(i+1)+"/"+files.length()+"",90+i*10/files.length());
   }
   Store.write(Store.internal(context,"last-result.json"),Store.obj("action",restore?"restore":"install","filesVerified",files.length(),"deviceReadbackSha256Verified",true,"resourceVersion",resourceVersion,"completedAt",System.currentTimeMillis()));
   tx.put("state","completed");Store.write(journal,tx);
   cleanup(tx);new android.util.AtomicFile(journal).delete();
   RuntimeState.gameState=restore?"Bản gốc tương thích":"Đã cài Việt hóa";
   RuntimeState.update(restore?"Đã khôi phục bản gốc · SHA-256 khớp "+files.length()+"/"+files.length()+" tệp":"Đã cài Việt hóa · SHA-256 khớp "+files.length()+"/"+files.length()+" tệp",100);
  }catch(Exception failure){
   if(pending(context))try{recover();RuntimeState.update("Thao tác chưa hoàn tất; đã trả lại trạng thái trước khi cài.",0);}catch(Exception recovery){RuntimeState.update("Cần khôi phục phiên gián đoạn. Kết nối lại Local ADB rồi chọn Khôi phục.",0);failure.addSuppressed(recovery);}
   throw failure;
  }
 }
 private void ensureOriginalFromCacheOrYostar(String rel,File original,long origSize,String origSha256,boolean missingOnPhone,boolean healedUnknown,String actualBefore)throws Exception{
  if(original.isFile()&&original.length()==origSize&&Store.hash(original).equals(origSha256))return;
  String fname=baseName(rel);
  String dlLabel=missingOnPhone?"Tải tệp gốc bổ sung ("+fname+"): ":"Đồng bộ bản gốc chuẩn Yostar ("+fname+"): ";
  try{
   ChannelClient.downloadVerifiedYostarAndroidOriginal(fname,original,origSize,origSha256,(msg,pct)->RuntimeState.update(dlLabel+pct+"%",-1));
  }catch(Exception cdnErr){
   if(missingOnPhone){
    throw new StellaException("E-GAME-INCOMPLETE",
      "Máy đang dùng gói tài nguyên cơ bản (thiếu tệp mở rộng "+fname+") và chưa tải bổ sung tự động từ máy chủ Yostar được ("+Store.cleanError(cdnErr)+"). Hãy bật Wi-Fi có Internet rồi thử lại, hoặc mở Azur Promilia JP tải đủ gói tài nguyên đầy đủ (Full).",
      cdnErr,"file",rel);
   }
   if(healedUnknown){
    throw new StellaException("E-FILE-CHANGED",
      "Tệp game trên máy đang lệch bản gốc ("+rel+") và chưa tải lại được bản gốc chuẩn từ máy chủ Yostar để tự sửa ("+Store.cleanError(cdnErr)+"). Chưa ghi tệp nào. Hãy giữ Wi-Fi có Internet ổn định rồi bấm thử lại.",
      cdnErr,"file",rel,"actualSha256",actualBefore==null?"":actualBefore,"expectedOriginalSha256",origSha256,"autoHealFailed",true);
   }
   throw new StellaException("E-BACKUP",
     "Bản sao lưu gốc cho "+fname+" bị thiếu và không tải lại được tệp gốc từ Yostar ("+Store.cleanError(cdnErr)+"). Hãy kiểm tra Internet rồi thử lại.",
     cdnErr,"file",rel);
  }
 }
 private InputStream openPatch(String path)throws Exception{return path.startsWith("patch/")?context.getAssets().open(path):new FileInputStream(path);}
 private void transform(File basis,File out,JSONObject f,boolean toCandidate)throws Exception{
  File diff=new File(Store.external(context,"prepared"),"active.xor.gz");
  try(InputStream in=openPatch(f.getString("patch"));OutputStream o=new FileOutputStream(diff)){Store.copy(in,o);}
  localRequire(diff,f.getString("patchSha256"));
  try(InputStream in=new FileInputStream(basis);InputStream patch=new FileInputStream(diff);FileOutputStream o=new FileOutputStream(out)){
   PatchCodec.apply(in,patch,o,f.getLong(toCandidate?"originalSize":"candidateSize"),f.getLong(toCandidate?"candidateSize":"originalSize"));o.getFD().sync();
  }
 }
 private static void copyFile(File in,File out)throws IOException{try(InputStream i=new FileInputStream(in);FileOutputStream o=new FileOutputStream(out)){Store.copy(i,o);o.getFD().sync();}}
 private String backup(String id,String rel){return root+"/.azurvi-launcher/"+id+"/before/"+rel;}
 private String stage(String id,String rel){return root+"/.azurvi-launcher/"+id+"/stage/"+rel;}
 private String deviceBinding()throws Exception{return Store.digest(sh("settings --user "+uid+" get secure android_id")+"|"+sh("getprop ro.product.device")+"|"+sh("am get-current-user")+"|"+Store.GAME);}
 private JSONObject transaction()throws Exception{
  JSONObject tx=Store.read(journal);if(!tx.getString("id").matches("[a-f0-9]{32}")||!tx.getString("resourceVersion").equals(resourceVersion)||tx.getJSONArray("entries").length()!=files.length())throw new StellaException("E-JOURNAL","Nhật ký khôi phục không hợp lệ.",null);
  for(int i=0;i<files.length();i++){
   JSONObject f=files.getJSONObject(i),e=tx.getJSONArray("entries").getJSONObject(i);
   String before=e.getString("before"),after=e.getString("after");
   boolean okBefore=MISSING_MARKER.equals(before)?!e.optBoolean("existedBefore",true):(known(f,before)||(e.optBoolean("healed",false)&&before.matches("[a-f0-9]{64}")));
   boolean okAfter=MISSING_MARKER.equals(after)?e.optBoolean("skip",false):known(f,after);
   if(!okBefore||!okAfter)throw new StellaException("E-JOURNAL","Hash trong nhật ký không hợp lệ.",null);
  }
  if(!tx.optString("binding").isEmpty()&&!tx.getString("binding").equals(deviceBinding()))throw new StellaException("E-GAME-ROOT-CHANGED","Nhật ký thuộc thiết bị hoặc người dùng khác.",null);
  return tx;
 }
 void recover()throws Exception{
  if(!pending(context))throw new StellaException("E-NO-RECOVERY","Không có phiên gián đoạn cần khôi phục.",null);
  JSONObject tx=transaction();String id=tx.getString("id");JSONArray entries=tx.getJSONArray("entries");String state=tx.getString("state");
  gamePresent();sh("am force-stop "+Store.q(Store.GAME));
  if("preparing".equals(state)){
   // No live game file was touched yet during prepare phase; discard temp staging cleanly.
   cleanup(tx);new android.util.AtomicFile(journal).delete();
   RuntimeState.gameState="Đã dọn phiên chuẩn bị gián đoạn";
   RuntimeState.update("Phiên trước dừng ở bước chuẩn bị; dữ liệu game nguyên vẹn.",100);
   return;
  }
  if("completed".equals(state)){
   for(int i=0;i<files.length();i++){JSONObject e=entries.getJSONObject(i);if(!e.optBoolean("skip",false))require(remote(files.getJSONObject(i)),e.getString("after"));}
   cleanup(tx);new android.util.AtomicFile(journal).delete();RuntimeState.update("Phiên trước đã hoàn tất; đã kiểm tra lại "+files.length()+"/"+files.length()+" tệp.",100);return;
  }
  // Validate ALL targets and required preimages before rolling back ANY target.
  for(int i=0;i<files.length();i++){
   JSONObject f=files.getJSONObject(i),e=entries.getJSONObject(i);
   if(e.optBoolean("skip",false))continue;
   String h=hashOrMissing(remote(f));
   if(!e.optBoolean("existedBefore",true)){
    if(!MISSING_MARKER.equals(h)&&!h.equals(e.getString("after")))throw new StellaException("E-FILE-CHANGED","Dữ liệu game đã đổi sau phiên cài. Dừng khôi phục tự động.",null);
   }else{
    if(!h.equals(e.getString("before"))){if(!h.equals(e.getString("after")))throw new StellaException("E-FILE-CHANGED","Dữ liệu game đã đổi sau phiên cài. Dừng khôi phục tự động.",null);require(backup(id,f.getString("relative")),e.getString("before"));}
   }
  }
  for(int i=0;i<files.length();i++){
   JSONObject f=files.getJSONObject(i),e=entries.getJSONObject(i);
   if(e.optBoolean("skip",false))continue;
   String rel=f.getString("relative"),dest=remote(f),h=hashOrMissing(dest);
   if(!e.optBoolean("existedBefore",true)){
    if(!MISSING_MARKER.equals(h)){if(!h.equals(e.getString("after")))throw new StellaException("E-FILE-CHANGED","Dữ liệu thay đổi khi khôi phục.",null);sh("rm -f "+Store.q(dest));}
    require(dest,MISSING_MARKER);
   }else{
    if(!h.equals(e.getString("before"))){if(!h.equals(e.getString("after")))throw new StellaException("E-FILE-CHANGED","Dữ liệu thay đổi khi khôi phục.",null);mkdirParent(stage(id,rel));cp(backup(id,rel),stage(id,rel));require(stage(id,rel),e.getString("before"));sh("mv -f "+Store.q(stage(id,rel))+" "+Store.q(dest));}
    require(dest,e.getString("before"));
   }
   RuntimeState.update("Khôi phục phiên gián đoạn "+(i+1)+"/"+files.length()+"",(i+1)*100/files.length());
  }
  cleanup(tx);new android.util.AtomicFile(journal).delete();RuntimeState.gameState="Đã trả lại trạng thái trước phiên cài";RuntimeState.update("Đã khôi phục và kiểm tra SHA-256 "+files.length()+"/"+files.length()+" tệp.",100);
 }
 private void cleanup(JSONObject tx)throws Exception{
  String id=tx.getString("id");File prep=Store.external(context,"prepared");
  for(int i=0;i<files.length();i++){
   String rel=files.getJSONObject(i).getString("relative");
   try{sh("rm -f "+Store.q(backup(id,rel))+" "+Store.q(stage(id,rel)));}catch(Exception ignored){}
   new File(prep,i+".current").delete();new File(prep,i+".output").delete();
  }
  if(id.matches("[a-f0-9]{32}")){
   try{sh("rm -rf "+Store.q(root+"/.azurvi-launcher/"+id));}catch(Exception ignored){}
  }
  new File(prep,"active.xor.gz").delete();
 }
}
