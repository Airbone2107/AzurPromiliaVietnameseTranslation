package com.azurpromilia.viethoa.localadb;
import android.content.Context;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** Azur guard metadata adapter. Never queries Stella servers or infers a game update from corpus commits. */
final class OfficialAndroidClient {
 static final String GUARD_STATE_FILE="official_guard_state.json";
 static JSONObject readInstalledLocalState(Context c){
  JSONObject out=Store.obj("vhModified",false,"localGameVersion","","localResourceVersion","","translationVersion","","pending",GamePatcher.hasPending(c));
  try{File[] fs=Store.internal(c,"receipts").listFiles();JSONObject best=null;long at=-1;if(fs!=null)for(File f:fs)if(f.getName().endsWith(".json")||f.getName().endsWith(".json.bak")){if(f.getName().endsWith(".bak"))f=new File(f.toString().substring(0,f.toString().length()-4));JSONObject r=Store.read(f);if(!r.optBoolean("restored")&&r.optLong("installedAt",0)>=at){at=r.optLong("installedAt",0);best=r;}}if(best!=null){out.put("vhModified",true);out.put("localGameVersion",best.optString("gameVersion"));out.put("localResourceVersion",best.optString("resourceVersion"));out.put("translationVersion",best.optString("version"));}
   if(best!=null){
    String installed=c.getPackageManager().getPackageInfo(Store.GAME,0).versionName;
    out.put("installedGameVersion",installed);out.put("localVersionChanged",!best.optString("gameVersion").equals(installed));
    File observed=Store.internal(c,"game_observation.json");
    if(observed.isFile()){JSONObject t=Store.read(observed);if(t.optString("binding").equals(best.optString("binding"))&&t.optString("gameVersion").equals(installed)&&t.optBoolean("versionsKnown")){out.put("observedResourceVersion",t.optString("resourceVersion"));if(!t.optString("resourceVersion").equals(best.optString("resourceVersion")))out.put("localVersionChanged",true);}}
   }
  }catch(Exception e){out=Store.obj("vhModified",true,"pending",true,"stateUnreadable",true,"message","Không đọc được biên bản cài đặt. Hãy kiểm tra trong launcher trước khi mở game.");}return out;
 }
 static JSONObject readCachedGuardState(Context c){
  JSONObject local=readInstalledLocalState(c),s;
  try{s=Store.read(Store.internal(c,GUARD_STATE_FILE));}catch(Exception e){s=Store.obj("checked",false,"latestGameVersion","","latestResourceVersion","","available",false,"message","Kho Azur chưa có metadata phiên bản Android chính thức. Chưa xác minh được cập nhật game từ mạng.");}
  try{s.put("vhModified",local.optBoolean("vhModified"));s.put("localGameVersion",local.optString("localGameVersion"));s.put("localResourceVersion",local.optString("localResourceVersion"));s.put("translationVersion",local.optString("translationVersion"));boolean changed=s.optBoolean("checked")&&isUpdateAvailable(s.optString("latestResourceVersion"),s.optString("latestGameVersion"),local.optString("localResourceVersion"),local.optString("localGameVersion"));s.put("updateAvailable",changed||local.optBoolean("localVersionChanged"));s.put("pending",local.optBoolean("pending"));s.put("localVersionChanged",local.optBoolean("localVersionChanged"));s.put("stateUnreadable",local.optBoolean("stateUnreadable"));s.put("needsRestore",local.optBoolean("pending")||(local.optBoolean("vhModified")&&(changed||local.optBoolean("localVersionChanged"))));s.put("installedGameVersion",local.optString("installedGameVersion"));s.put("observedResourceVersion",local.optString("observedResourceVersion"));}catch(Exception ignored){}return s;
 }
 static boolean isUpdateAvailable(String res,String game,String oldRes,String oldGame){
  if(res==null||res.isEmpty()||oldRes==null||oldRes.isEmpty())return false;
  String nd=VersionCompatibility.defaultSlot(res),nr=VersionCompatibility.rawSlot(res);
  String od=VersionCompatibility.defaultSlot(oldRes),orr=VersionCompatibility.rawSlot(oldRes);
  return compareDottedVersions(nd,od)>0||compareDottedVersions(nr,orr)>0||compareDottedVersions(game,oldGame)>0;
 }
 static int compareDottedVersions(String a,String b){return VersionCompatibility.compareDotted(a,b);}
 static JSONObject checkAndSave(Context c,int timeout)throws IOException{return checkAndSave(c,timeout,null,null);}
 static JSONObject checkAndSave(Context c,int timeout,String overrideGame,String overrideRes)throws IOException{
  HttpURLConnection con=null;
  try{
   JSONObject cfg=Store.config(c);String address=cfg.optString("official_metadata_url");if(address.isEmpty())address="https://raw.githubusercontent.com/"+cfg.getString("repo")+"/"+URLEncoder.encode(cfg.optString("branch","main"),"UTF-8")+"/launcher/official_android.json";
   URL u=new URL(address);if(!u.getProtocol().equals("https")||u.getUserInfo()!=null)throw new StellaException("E-CONFIG-CHANNEL","Metadata cập nhật cần URL HTTPS hợp lệ.",null);
   con=(HttpURLConnection)u.openConnection();con.setConnectTimeout(timeout);con.setReadTimeout(timeout);con.setInstanceFollowRedirects(false);con.setRequestProperty("User-Agent",ChannelClient.USER_AGENT);int code=con.getResponseCode();if(code==404){JSONObject missing=readCachedGuardState(c);missing.put("available",false);missing.put("online",false);missing.put("channelNotPublished",true);missing.put("message","Kênh chưa công bố metadata phiên bản Azur Android. Chưa xác minh được cập nhật game từ mạng.");return missing;}if(code!=200)throw new StellaException("E-HTTP-"+code,"Kênh Azur chưa cung cấp metadata phiên bản game Android (HTTP "+code+").",null);
   JSONObject raw;try(InputStream in=con.getInputStream()){raw=new JSONObject(new String(Store.readAll(in,65536),StandardCharsets.UTF_8));}
   String rawDefRes=raw.optString("resource_version").trim();
   String rawRawRes=raw.optString("raw_resource_version","").trim();
   if(!raw.optString("game_package").equals(Store.GAME)||!raw.optString("platform").equals("android")||!VersionCompatibility.isValidResource(rawDefRes)||(!rawRawRes.isEmpty()&&!rawRawRes.matches("[0-9]{1,16}"))||!raw.optString("client_game_version").matches("[0-9][A-Za-z0-9_.-]*"))throw new StellaException("E-PKG-MISMATCH","Metadata phiên bản không dành cho Azur Promilia JP Android.",null);
   String latestRes=rawRawRes.isEmpty()?rawDefRes:VersionCompatibility.canonicalResource(VersionCompatibility.defaultSlot(rawDefRes),rawRawRes);
   JSONObject local=readInstalledLocalState(c);String lg=overrideGame==null?local.optString("localGameVersion"):overrideGame,lr=overrideRes==null?local.optString("localResourceVersion"):overrideRes;
   JSONObject s=Store.obj("checked",true,"available",true,"checkedAt",System.currentTimeMillis(),"source",address,"sourceKind","configured-channel-metadata","latestGameVersion",raw.getString("client_game_version"),"latestResourceVersion",latestRes,"localGameVersion",lg,"localResourceVersion",lr,"vhModified",local.optBoolean("vhModified"),"updateAvailable",isUpdateAvailable(latestRes,raw.getString("client_game_version"),lr,lg),"needsRestore",local.optBoolean("pending")||(local.optBoolean("vhModified")&&isUpdateAvailable(latestRes,raw.getString("client_game_version"),lr,lg)));
   Store.write(Store.internal(c,GUARD_STATE_FILE),s);return readCachedGuardState(c);
  }catch(IOException e){throw e;}catch(Exception e){throw new IOException(Store.cleanError(e),e);}finally{if(con!=null)con.disconnect();}
 }
 static void clearGuardAlertAfterRestore(Context c){try{JSONObject s=readCachedGuardState(c);s.put("needsRestore",false);s.put("vhModified",false);Store.write(Store.internal(c,GUARD_STATE_FILE),s);}catch(Exception ignored){}}
}
