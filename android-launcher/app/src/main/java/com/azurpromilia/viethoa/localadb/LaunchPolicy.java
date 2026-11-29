package com.azurpromilia.viethoa.localadb;

import org.json.JSONObject;

/** Shared policy for the pinned shortcut and in-app launch. Unknown is never shown as current. */
final class LaunchPolicy {
 static String decide(JSONObject state,long now) {
  if(state.optBoolean("pending")||state.optBoolean("stateUnreadable")||state.optBoolean("needsRestore")||state.optBoolean("localVersionChanged"))return "blocked";
  if(!state.optBoolean("vhModified"))return "original";
  long age=now-state.optLong("checkedAt",0);
  return state.optBoolean("checked")&&age>=-60000&&age<=24L*60*60*1000?"checked":"unverified";
 }
}
