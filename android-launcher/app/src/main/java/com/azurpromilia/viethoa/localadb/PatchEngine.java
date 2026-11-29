package com.azurpromilia.viethoa.localadb;
import android.content.Context;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** All game writes are constrained to the frozen allowlist and guarded by SHA-256 preimages. */
final class PatchEngine {
 private final Context context;
 interface Shell {String exec(String cmd,long timeout)throws Exception;}
 private final Shell shell;
 private final JSONArray files;
 private final String resourceVersion;
 private final JSONObject payload;
 private final File journal;
 private final String root="/sdcard/Android/data/"+Store.GAME+"/files/.res";
 PatchEngine(Context c,AdbClient a)throws Exception{this(c,a::exec,null);}
 PatchEngine(Context c,AdbClient a,JSONObject manifest)throws Exception{this(c,a::exec,manifest);}
 PatchEngine(Context c,Shell s)throws Exception{this(c,s,null);}
 PatchEngine(Context c,Shell s,JSONObject manifest)throws Exception{
  context=c;shell=s;journal=Store.internal(c,"transaction.json");
  if(pending(c)){JSONObject tx=Store.read(journal);manifest=tx.optJSONObject("payload");}
  if(manifest==null){try(InputStream in=c.getAssets().open("patch/manifest.json")){manifest=new JSONObject(new String(Store.slurp(in,4194304),StandardCharsets.UTF_8));}}
  payload=manifest;resourceVersion=manifest.getString("resourceVersion");if(!resourceVersion.matches("[0-9]{1,16}"))throw new StellaException("E-MANIFEST-INVALID","Phiên bản tài nguyên không hợp lệ.",null);
  files=manifest.getJSONArray("files");
  if(files.length()<1||files.length()>5000)throw new StellaException("E-MANIFEST-INVALID","Danh sách tài nguyên không hợp lệ.",null);
  HashSet<String> unique=new HashSet<>(); boolean manifests=false;
  for(int i=0;i<files.length();i++){
   JSONObject f=files.getJSONObject(i);String rel=f.getString("relative");
   if(!rel.matches("(default_package|raw_base_package)/(BundleFiles/[a-z0-9]+\\.r|ManifestFiles/0release_(default_package|raw_base_package)_"+resourceVersion+"\\.(bytes|hash))")||!unique.add(rel))throw new StellaException("E-SECURITY","Đường dẫn payload không hợp lệ.",null);
   if(rel.contains("/ManifestFiles/"))manifests=true;else if(manifests)throw new StellaException("E-MANIFEST-INVALID","Thứ tự manifest không hợp lệ.",null);
   if(!f.getString("patch").matches("patch/[0-9]{2}\\.xorp")){File pf=new File(f.getString("patch"));File allowed=Store.external(c,"downloads");if(!pf.getCanonicalPath().startsWith(allowed.getCanonicalPath()+"/")||!pf.getName().matches("[a-f0-9]{64}\\.xorp"))throw new StellaException("E-SECURITY","Tên patch không hợp lệ.",null);}
   for(String k:new String[]{"originalSha256","candidateSha256","patchSha256"})if(!f.getString(k).matches("[a-f0-9]{64}"))throw new StellaException("E-MANIFEST-INVALID","Hash payload không hợp lệ.",null);
  }
 }
 private String remote(JSONObject f)throws Exception{return root+"/"+f.getString("relative");}
 private String sh(String cmd)throws Exception{return shell.exec(cmd,110000);}
 private String hash(String path)throws Exception{String s=sh("sha256sum "+Store.q(path));String h=s.split("\\s+")[0];if(!h.matches("[a-f0-9]{64}"))throw new StellaException("E-VERIFY-WRITE","Không đọc được SHA-256 trên điện thoại.",null);return h;}
 private void require(String path,String want)throws Exception{if(!hash(path).equals(want))throw new StellaException("E-VERIFY-WRITE","SHA-256 không khớp: "+path.substring(path.lastIndexOf('/')+1),null);}
 private void localRequire(File f,String h)throws Exception{if(!f.isFile()||!Store.hash(f).equals(h))throw new StellaException("E-BACKUP","Tệp chuẩn bị không khớp SHA-256: "+f.getName(),null);}
 private void cp(String from,String to)throws Exception{sh("cp "+Store.q(from)+" "+Store.q(to));}
 private void mkdirParent(String path)throws Exception{sh("mkdir -p "+Store.q(path.substring(0,path.lastIndexOf('/'))));}
 private boolean known(JSONObject f,String h)throws Exception{if(h.equals(f.getString("originalSha256"))||h.equals(f.getString("candidateSha256")))return true;JSONArray a=f.optJSONArray("allowedCurrentSha256");if(a!=null)for(int i=0;i<a.length();i++)if(h.equals(a.optString(i)))return true;return false;}
 private void gamePresent()throws Exception{
  if(!sh("am get-current-user").equals(Integer.toString(android.os.Process.myUid()/100000)))throw new StellaException("E-GAME-ROOT-CHANGED","Hãy chạy launcher và game trong cùng người dùng chính trên Android.",null);
  if(!sh("pm path "+Store.q(Store.GAME)).startsWith("package:"))throw new StellaException("E-NO-GAME","Chưa tìm thấy Azur Promilia JP. Hãy cài và tải đủ dữ liệu game trước.",null);
  String resolved=sh("readlink -f "+Store.q(root));String uid=Integer.toString(android.os.Process.myUid()/100000);String suffix="/Android/data/"+Store.GAME+"/files/.res";
  if(!resolved.equals("/storage/emulated/"+uid+suffix)&&!resolved.equals("/mnt/user/"+uid+"/primary"+suffix))throw new StellaException("E-GAME-ROOT-CHANGED","Thư mục tài nguyên không còn thuộc game và người dùng đã chọn.",null);
  StringBuilder paths=new StringBuilder();for(String part:new String[]{"/sdcard/Android","/sdcard/Android/data","/sdcard/Android/data/"+Store.GAME,"/sdcard/Android/data/"+Store.GAME+"/files",root})paths.append(Store.q(part)).append(' ');
  for(int z=0;z<files.length();z++){String path=remote(files.getJSONObject(z));paths.append(Store.q(path)).append(' ').append(Store.q(path.substring(0,path.lastIndexOf('/')))).append(' ');}
  sh("for p in "+paths+"; do if [ -L \"$p\" ]; then echo 'SYMLINK'; exit 40; fi; done");
  for(String pkg:new String[]{"default_package","raw_base_package"}){
   String names=sh("ls -1 "+Store.q(root+"/"+pkg+"/ManifestFiles/"));
   boolean hasExpected=false;
   for(String token:names.split("\\s+")){
    if(token.equals("0release_"+pkg+"_"+resourceVersion+".bytes"))hasExpected=true;
    else if(token.startsWith("0release_"+pkg+"_")&&token.endsWith(".bytes"))throw new StellaException("E-VER-CHANGED","Game đã có phiên bản tài nguyên khác "+resourceVersion+". Cần gói Việt hóa tương ứng.",null);
   }
   if(!hasExpected)throw new StellaException("E-VER-CHANGED","Game không còn manifest phiên bản tài nguyên "+resourceVersion+". Cần gói Việt hóa tương ứng.",null);
  }
 }
 JSONObject check()throws Exception{
  if(pending(context))throw new StellaException("E-RECOVERY-REQUIRED","Có phiên cài chưa hoàn tất. Hãy chọn Khôi phục phiên gián đoạn trước.",null);
  gamePresent();int original=0,vietnamese=0,unknown=0;
  for(int i=0;i<files.length();i++){
   JSONObject f=files.getJSONObject(i);String h=hash(remote(f));
   if(h.equals(f.getString("originalSha256")))original++;else if(h.equals(f.getString("candidateSha256")))vietnamese++;else unknown++;
   RuntimeState.update("Đối chiếu tài nguyên "+(i+1)+"/"+files.length()+"",(i+1)*100/files.length());
  }
  String state=unknown>0?"Không tương thích":vietnamese==files.length()?"Đã cài Việt hóa":original==files.length()?"Bản gốc tương thích":"Đang trộn bản gốc / Việt hóa";
  RuntimeState.gameState=state;
  JSONObject r=Store.obj("original",original,"vietnamese",vietnamese,"unknown",unknown,"resourceVersion",resourceVersion,"state",state,"total",files.length());
  Store.write(Store.internal(context,"last-check.json"),r);
  if(unknown>0)throw new StellaException("E-FILE-CHANGED","Có "+unknown+"/"+files.length()+" tệp khác bản hỗ trợ. Launcher dừng để tránh chép đè sai dữ liệu.",null);
  RuntimeState.update(state+" · "+vietnamese+"/"+files.length()+" tệp Việt hóa",100);return r;
 }
 JSONObject checkForLaunch()throws Exception{JSONObject r=check();if(r.getInt("original")!=files.length()&&r.getInt("vietnamese")!=files.length())throw new StellaException("E-GAME-STATE","Dữ liệu đang trộn bản gốc và Việt hóa. Hãy cài lại hoặc khôi phục bản gốc trước khi mở game.",null);return r;}
 static boolean pending(Context c){File f=Store.internal(c,"transaction.json");return f.exists()||new File(f+".bak").exists();}
 void change(boolean restore)throws Exception{
  if(pending(context))throw new StellaException("E-RECOVERY-REQUIRED","Hãy khôi phục phiên gián đoạn trước khi cài hoặc gỡ.",null);
  gamePresent();RuntimeState.gameState="Đang kiểm tra";
  long requiredBytes=100000000L;for(int z=0;z<files.length();z++)requiredBytes+=5L*Math.max(files.getJSONObject(z).getLong("originalSize"),files.getJSONObject(z).getLong("candidateSize"));
  if(Store.external(context,"prepared").getUsableSpace()<requiredBytes)throw new StellaException("E-STORAGE","Cần ít nhất 1,5 GB trống để chuẩn bị, sao lưu và cài.",null);
  sh("am force-stop "+Store.q(Store.GAME));
  JSONArray entries=new JSONArray();String id=UUID.randomUUID().toString().replace("-","");
  for(int i=0;i<files.length();i++){
   JSONObject f=files.getJSONObject(i);String h=hash(remote(f));
   if(!known(f,h))throw new StellaException("E-FILE-CHANGED","Game đã thay đổi: "+f.getString("relative")+". Chưa ghi tệp nào.",null);
   entries.put(Store.obj("before",h,"after",f.getString(restore?"originalSha256":"candidateSha256")));
  }
  JSONObject tx=Store.obj("id",id,"restore",restore,"state","preparing","entries",entries,"resourceVersion",resourceVersion,"binding",deviceBinding(),"payload",payload);
  Store.write(journal,tx); // Durable before any target staging. Recovery can discard a partial preparation.
  try{
   File prep=Store.external(context,"prepared"), originals=Store.external(context,"originals/"+resourceVersion);
   for(int i=0;i<files.length();i++){
    JSONObject f=files.getJSONObject(i),e=entries.getJSONObject(i);String rel=f.getString("relative"),dest=remote(f),before=e.getString("before");
    RuntimeState.update("Chuẩn bị và sao lưu "+(i+1)+"/"+files.length()+"",i*65/files.length());
    File current=new File(prep,i+".current"),output=new File(prep,i+".output"),original=new File(originals,rel);
    String backup=backup(id,rel);mkdirParent(backup);require(dest,before);cp(dest,backup);require(backup,before);
    cp(backup,current.getAbsolutePath());localRequire(current,before);
    boolean isOriginal=before.equals(f.getString("originalSha256"));
    if(!original.getParentFile().isDirectory()&&!original.getParentFile().mkdirs())throw new StellaException("E-BACKUP","Không tạo được thư mục bản gốc.",null);
    if(isOriginal){copyFile(current,original);}else if(before.equals(f.getString("candidateSha256"))){
     transform(current,original,f,false);localRequire(original,f.getString("originalSha256"));
    }else{
     localRequire(original,f.getString("originalSha256"));
    }
    localRequire(original,f.getString("originalSha256"));
    if(restore)copyFile(original,output);else transform(original,output,f,true);
    localRequire(output,e.getString("after"));
    mkdirParent(stage(id,rel));cp(output.getAbsolutePath(),stage(id,rel));require(stage(id,rel),e.getString("after"));
   }
   // Recheck every preimage immediately before entering the commit phase.
   for(int i=0;i<files.length();i++)require(remote(files.getJSONObject(i)),entries.getJSONObject(i).getString("before"));
   tx.put("state","committing");Store.write(journal,tx);
   for(int i=0;i<files.length();i++){
    JSONObject f=files.getJSONObject(i),e=entries.getJSONObject(i);String rel=f.getString("relative");
    RuntimeState.update((restore?"Khôi phục bản gốc ":"Cài Việt hóa ")+(i+1)+"/"+files.length()+"",65+i*25/files.length());
    require(remote(f),e.getString("before"));require(stage(id,rel),e.getString("after"));
    sh("mv -f "+Store.q(stage(id,rel))+" "+Store.q(remote(f)));require(remote(f),e.getString("after"));
   }
   for(int i=0;i<files.length();i++){require(remote(files.getJSONObject(i)),entries.getJSONObject(i).getString("after"));RuntimeState.update("Đọc lại kết quả "+(i+1)+"/"+files.length()+"",90+i*10/files.length());}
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
 private String deviceBinding()throws Exception{return Store.digest(sh("settings get secure android_id")+"|"+sh("getprop ro.product.device")+"|"+sh("am get-current-user")+"|"+Store.GAME);}
 private JSONObject transaction()throws Exception{
  JSONObject tx=Store.read(journal);if(!tx.getString("id").matches("[a-f0-9]{32}")||!tx.getString("resourceVersion").equals(resourceVersion)||tx.getJSONArray("entries").length()!=files.length())throw new StellaException("E-JOURNAL","Nhật ký khôi phục không hợp lệ.",null);
  for(int i=0;i<files.length();i++){JSONObject f=files.getJSONObject(i),e=tx.getJSONArray("entries").getJSONObject(i);if(!known(f,e.getString("before"))||!known(f,e.getString("after")))throw new StellaException("E-JOURNAL","Hash trong nhật ký không hợp lệ.",null);}
  if(!tx.optString("binding").isEmpty()&&!tx.getString("binding").equals(deviceBinding()))throw new StellaException("E-GAME-ROOT-CHANGED","Nhật ký thuộc thiết bị hoặc người dùng khác.",null);
  return tx;
 }
 void recover()throws Exception{
  if(!pending(context))throw new StellaException("E-NO-RECOVERY","Không có phiên gián đoạn cần khôi phục.",null);
  JSONObject tx=transaction();String id=tx.getString("id");JSONArray entries=tx.getJSONArray("entries");
  gamePresent();sh("am force-stop "+Store.q(Store.GAME));
  if(tx.getString("state").equals("completed")){
   for(int i=0;i<files.length();i++)require(remote(files.getJSONObject(i)),entries.getJSONObject(i).getString("after"));
   cleanup(tx);new android.util.AtomicFile(journal).delete();RuntimeState.update("Phiên trước đã hoàn tất; đã kiểm tra lại "+files.length()+"/"+files.length()+" tệp.",100);return;
  }
  // Validate ALL targets and required preimages before rolling back ANY target.
  for(int i=0;i<files.length();i++){
   JSONObject f=files.getJSONObject(i),e=entries.getJSONObject(i);String h=hash(remote(f));
   if(!h.equals(e.getString("before"))){if(!h.equals(e.getString("after")))throw new StellaException("E-FILE-CHANGED","Dữ liệu game đã đổi sau phiên cài. Dừng khôi phục tự động.",null);require(backup(id,f.getString("relative")),e.getString("before"));}
  }
  for(int i=0;i<files.length();i++){
   JSONObject f=files.getJSONObject(i),e=entries.getJSONObject(i);String rel=f.getString("relative"),dest=remote(f),h=hash(dest);
   if(!h.equals(e.getString("before"))){if(!h.equals(e.getString("after")))throw new StellaException("E-FILE-CHANGED","Dữ liệu thay đổi khi khôi phục.",null);mkdirParent(stage(id,rel));cp(backup(id,rel),stage(id,rel));require(stage(id,rel),e.getString("before"));sh("mv -f "+Store.q(stage(id,rel))+" "+Store.q(dest));}
   require(dest,e.getString("before"));RuntimeState.update("Khôi phục phiên gián đoạn "+(i+1)+"/"+files.length()+"",(i+1)*100/files.length());
  }
  cleanup(tx);new android.util.AtomicFile(journal).delete();RuntimeState.gameState="Đã trả lại trạng thái trước phiên cài";RuntimeState.update("Đã khôi phục và kiểm tra SHA-256 "+files.length()+"/"+files.length()+" tệp.",100);
 }
 private void cleanup(JSONObject tx)throws Exception{
  String id=tx.getString("id");File prep=Store.external(context,"prepared");
  for(int i=0;i<files.length();i++){
   String rel=files.getJSONObject(i).getString("relative");
   sh("rm -f "+Store.q(backup(id,rel))+" "+Store.q(stage(id,rel)));
   new File(prep,i+".current").delete();new File(prep,i+".output").delete();
  }
  new File(prep,"active.xor.gz").delete();
 }
}
