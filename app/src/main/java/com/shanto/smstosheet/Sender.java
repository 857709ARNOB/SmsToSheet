package com.shanto.smstosheet;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Sheet-এ ডাটা পাঠায়। নেট না থাকলে জমা রাখে, পরে আবার পাঠায়। */
public class Sender {
    static final String PREF = "cfg";

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** একটা বা অনেকগুলো SMS পাঠাও (ব্যাকগ্রাউন্ড থ্রেড থেকে কল করতে হবে) */
    static synchronized boolean send(Context c, JSONArray items) {
        SharedPreferences p = prefs(c);
        String url = p.getString("url", "");
        String key = p.getString("key", "");
        if (url.isEmpty()) { queue(c, items); return false; }

        // আগের জমা থাকা SMS গুলোও সাথে পাঠাও
        JSONArray all = new JSONArray();
        try {
            JSONArray pending = new JSONArray(p.getString("pending", "[]"));
            for (int i = 0; i < pending.length(); i++) all.put(pending.get(i));
            for (int i = 0; i < items.length(); i++) all.put(items.get(i));
        } catch (Exception e) { all = items; }
        if (all.length() == 0) return true;

        try {
            JSONObject body = new JSONObject();
            body.put("key", key);
            body.put("items", all);
            byte[] data = body.toString().getBytes("UTF-8");

            HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
            con.setRequestMethod("POST");
            con.setInstanceFollowRedirects(false); // Apps Script ডাটা সেভ করে তারপর redirect দেয়
            con.setConnectTimeout(20000);
            con.setReadTimeout(30000);
            con.setDoOutput(true);
            con.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            OutputStream os = con.getOutputStream();
            os.write(data);
            os.close();
            int code = con.getResponseCode();
            con.disconnect();
            if (code == 200 || code == 302) {
                p.edit().putString("pending", "[]")
                        .putString("last", "শেষ পাঠানো: " + all.length() + " টি SMS, " + new java.util.Date())
                        .apply();
                return true;
            }
        } catch (Exception ignored) { }
        p.edit().putString("pending", all.toString()).apply();
        return false;
    }

    static synchronized void queue(Context c, JSONArray items) {
        SharedPreferences p = prefs(c);
        try {
            JSONArray pending = new JSONArray(p.getString("pending", "[]"));
            for (int i = 0; i < items.length(); i++) pending.put(items.get(i));
            p.edit().putString("pending", pending.toString()).apply();
        } catch (Exception ignored) { }
    }

    static JSONObject sms(String id, String type, String from, String body, long time) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("type", type);
            o.put("from", from);
            o.put("body", body);
            o.put("time", time);
            o.put("device", android.os.Build.MODEL);
        } catch (Exception ignored) { }
        return o;
    }
}
