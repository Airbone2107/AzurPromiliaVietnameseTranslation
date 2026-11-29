package com.azurpromilia.viethoa.localadb;
import android.content.Context;
import org.json.*;
import java.io.File;

final class RuntimeState {
 static final Object OPERATIONS=new Object();
 static volatile ChannelClient.Progress sink;
 static volatile boolean busy=false;
 static volatile String message="Kết nối Local ADB để kiểm tra bản game.", phase="Chưa kết nối", gameState="Chưa kiểm tra";
 static volatile int progress=0;
 static AdbClient adb;
 private static final StringBuilder log=new StringBuilder();
 static synchronized AdbClient adb(Context c){if(adb==null)adb=new AdbClient(c);return adb;}
 static synchronized void update(String msg,int p){message=msg;progress=p;if(sink!=null)sink.update(msg,p);log.append(msg).append('\n');if(log.length()>16000)log.delete(0,log.length()-12000);}
 static synchronized String log(){return log.toString();}
 static JSONObject snapshot(Context c){return Store.obj("busy",busy,"connected",adb!=null&&adb.verified,"message",message,"phase",phase,"gameState",gameState,"progress",progress,"pending",PatchEngine.pending(c),"log",log());}
}
