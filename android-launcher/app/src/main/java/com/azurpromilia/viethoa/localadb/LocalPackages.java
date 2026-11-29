package com.azurpromilia.viethoa.localadb;

import android.content.Context;
import android.net.Uri;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** A portable, hash-bound update channel. Import never writes to the game. */
final class LocalPackages {
 static final String ACTIVE="local_package.json";
 static JSONObject read(Context c)throws Exception {
  File f=Store.internal(c,ACTIVE);if(!Store.atomicExists(f))return null;
  JSONObject manifest=Store.read(f);
  if(!manifest.optBoolean("local"))throw new StellaException("E-MANIFEST-INVALID","Biên bản gói local không hợp lệ.",null);
  return manifest;
 }
 static JSONObject importUri(Context c,Uri uri,ChannelClient.Progress progress)throws Exception {
  if(!"content".equals(uri.getScheme()))throw new StellaException("E-SECURITY","Hãy chọn gói từ trình chọn tệp Android.",null);
  try(InputStream in=c.getContentResolver().openInputStream(uri)) {
   if(in==null)throw new StellaException("E-STORAGE","Không đọc được tệp đã chọn.",null);
   return importStream(c,in,progress);
  }
 }
 static JSONObject importStream(Context c,InputStream input,ChannelClient.Progress progress)throws Exception {
  File stage=new File(Store.external(c,"imports"),UUID.randomUUID().toString());
  if(!stage.mkdir())throw new IOException("Không tạo được vùng kiểm tra gói.");
  try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(input))) {
   ZipEntry entry=zip.getNextEntry();
   if(entry==null||!entry.getName().equals("android_patch_manifest.json"))throw new StellaException("E-MANIFEST-INVALID","Gói .azurvh phải bắt đầu bằng android_patch_manifest.json.",null);
   JSONObject raw=new JSONObject(new String(Store.readAll(zip,4194304),StandardCharsets.UTF_8));
   JSONObject manifest=ChannelClient.validateLocalManifest(raw);
   Map<String,JSONObject> required=new HashMap<>();
   long total=0;
   for(int i=0;i<manifest.getJSONArray("files").length();i++) {
    JSONObject f=manifest.getJSONArray("files").getJSONObject(i);String name=f.getString("patch_sha256")+".xorp";
    JSONObject prev=required.put(name,f);if(prev!=null&&prev.getLong("patch_size")!=f.getLong("patch_size"))throw new StellaException("E-MANIFEST-INVALID","Kích thước patch trùng hash không khớp.",null);
    total=Math.addExact(total,f.getLong("patch_size"));
   }
   if(total>2147483648L)throw new StellaException("E-MANIFEST-INVALID","Gói patch vượt 2 GB.",null);
   if(stage.getUsableSpace()<total+100000000L)throw new StellaException("E-STORAGE","Thiếu bộ nhớ để kiểm tra gói local.",null);
   Set<String> seen=new HashSet<>();long count=0;
   while((entry=zip.getNextEntry())!=null) {
    String path=entry.getName();
    if(entry.isDirectory()||!path.matches("patches/[a-f0-9]{64}\\.xorp")||!seen.add(path))throw new StellaException("E-SECURITY","Gói có đường dẫn lạ hoặc tệp trùng: "+path,null);
    String name=path.substring(8);JSONObject f=required.get(name);
    if(f==null)throw new StellaException("E-MANIFEST-INVALID","Gói có patch ngoài bảng kê.",null);
    File target=new File(stage,name);MessageDigest md=MessageDigest.getInstance("SHA-256");long size=0;byte[] buffer=new byte[131072];int n;
    try(FileOutputStream out=new FileOutputStream(target)) {
     while((n=zip.read(buffer))!=-1) {size+=n;if(size>f.getLong("patch_size"))throw new StellaException("E-DL-OVERSIZE","Patch vượt kích thước đã kê khai.",null);md.update(buffer,0,n);out.write(buffer,0,n);}
     out.getFD().sync();
    }
    if(size!=f.getLong("patch_size")||!Store.hex(md.digest()).equals(f.getString("patch_sha256")))throw new StellaException("E-VERIFY","Patch local sai kích thước hoặc SHA-256.",null);
    count+=size;if(progress!=null)progress.update("Kiểm tra gói local · "+seen.size()+"/"+required.size()+" patch",(int)(count*95/Math.max(1,total)));
   }
   if(seen.size()!=required.size())throw new StellaException("E-MANIFEST-INVALID","Gói thiếu patch đã kê khai. Gói đang dùng vẫn được giữ nguyên.",null);
   File downloads=Store.external(c,"downloads");
   for(String name:required.keySet()) {
    File dest=new File(downloads,name),src=new File(stage,name);
    if(dest.isFile()&&Store.hash(dest).equals(name.substring(0,64))){src.delete();continue;}
    java.nio.file.Files.move(src.toPath(),dest.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
   }
   manifest.put("local",true);manifest.put("importedAt",System.currentTimeMillis());
   Store.write(Store.internal(c,ACTIVE),manifest);
   if(progress!=null)progress.update("Đã nạp gói "+manifest.getString("version")+". Chưa cài vào game.",100);
   return manifest;
  } finally {File[] files=stage.listFiles();if(files!=null)for(File f:files)f.delete();stage.delete();}
 }
 static void extractToDownloads(Context c,File archive,JSONObject manifest,ChannelClient.Progress progress)throws Exception {
  File stage=new File(Store.external(c,"imports"),UUID.randomUUID().toString());
  if(!stage.mkdir())throw new IOException("Không tạo được vùng giải nén gói.");
  try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(new FileInputStream(archive)))) {
   Map<String,JSONObject> required=new HashMap<>();long total=0;
   for(int i=0;i<manifest.getJSONArray("files").length();i++) {
    JSONObject f=manifest.getJSONArray("files").getJSONObject(i);String name=f.getString("patch_sha256")+".xorp";
    required.put(name,f);total=Math.addExact(total,f.getLong("patch_size"));
   }
   if(stage.getUsableSpace()<total+100000000L)throw new StellaException("E-STORAGE","Thiếu bộ nhớ để giải nén gói bản dịch.",null);
   Set<String> seen=new HashSet<>();long count=0;ZipEntry entry;
   while((entry=zip.getNextEntry())!=null) {
    String path=entry.getName();
    if("android_patch_manifest.json".equals(path))continue;
    if(entry.isDirectory()||!path.matches("patches/[a-f0-9]{64}\\.xorp")||!seen.add(path))throw new StellaException("E-SECURITY","Gói chứa tệp lạ hoặc trùng: "+path,null);
    String name=path.substring(8);JSONObject f=required.get(name);
    if(f==null)throw new StellaException("E-MANIFEST-INVALID","Gói chứa patch ngoài bảng kê.",null);
    File target=new File(stage,name);MessageDigest md=MessageDigest.getInstance("SHA-256");long size=0;byte[] buffer=new byte[131072];int n;
    try(FileOutputStream out=new FileOutputStream(target)) {
     while((n=zip.read(buffer))!=-1){size+=n;if(size>f.getLong("patch_size"))throw new StellaException("E-DL-OVERSIZE","Patch vượt kích thước đã kê khai.",null);md.update(buffer,0,n);out.write(buffer,0,n);}
     out.getFD().sync();
    }
    if(size!=f.getLong("patch_size")||!Store.hex(md.digest()).equals(f.getString("patch_sha256")))throw new StellaException("E-VERIFY","Patch sai kích thước hoặc SHA-256.",null);
    count+=size;if(progress!=null)progress.update("Giải nén gói · "+seen.size()+"/"+required.size()+" patch",(int)(count*100/Math.max(1,total)));
   }
   if(seen.size()!=required.size())throw new StellaException("E-MANIFEST-INVALID","Gói thiếu patch đã kê khai.",null);
   File downloads=Store.external(c,"downloads");
   for(String name:required.keySet()) {
    File dest=new File(downloads,name),src=new File(stage,name);
    if(dest.isFile()&&Store.hash(dest).equals(name.substring(0,64))){src.delete();continue;}
    java.nio.file.Files.move(src.toPath(),dest.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
   }
  } finally {File[] files=stage.listFiles();if(files!=null)for(File f:files)f.delete();stage.delete();}
 }
 static void clear(Context c)throws Exception {new android.util.AtomicFile(Store.internal(c,ACTIVE)).delete();}
}
