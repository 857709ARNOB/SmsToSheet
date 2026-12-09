package com.shanto.smstosheet;

import android.Manifest;
import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;

public class MainActivity extends Activity {
    EditText urlBox, keyBox, daysBox;
    TextView status;
    CheckBox live;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final SharedPreferences p = Sender.prefs(this);

        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(40, 60, 40, 40);

        TextView t = new TextView(this);
        t.setText("SMS to Google Sheet");
        t.setTextSize(22);
        l.addView(t);

        urlBox = box(l, "Apps Script Web App URL", p.getString("url", ""));
        keyBox = box(l, "Secret Key (Apps Script-এর KEY)", p.getString("key", ""));

        live = new CheckBox(this);
        live.setText("নতুন SMS আসলেই Sheet-এ পাঠাও");
        live.setChecked(p.getBoolean("live", true));
        l.addView(live);

        Button save = btn(l, "১) Save + Permission দাও");
        save.setOnClickListener(v -> {
            p.edit().putString("url", urlBox.getText().toString().trim())
                    .putString("key", keyBox.getText().toString().trim())
                    .putBoolean("live", live.isChecked()).apply();
            askPerm();
            toast("Save হয়েছে");
        });

        Button test = btn(l, "২) Test পাঠাও");
        test.setOnClickListener(v -> {
            JSONArray a = new JSONArray();
            long now = System.currentTimeMillis();
            a.put(Sender.sms("test-" + now, "test", "TEST", "এটা টেস্ট মেসেজ", now));
            sendBg(a);
        });

        daysBox = box(l, "পুরনো SMS কত দিনের? (যেমন 30)", "30");
        daysBox.setInputType(InputType.TYPE_CLASS_NUMBER);
        Button old = btn(l, "৩) পুরনো SMS Sheet-এ পাঠাও");
        old.setOnClickListener(v -> sendOld());

        status = new TextView(this);
        status.setPadding(0, 30, 0, 0);
        l.addView(status);

        ScrollView sv = new ScrollView(this);
        sv.addView(l);
        setContentView(sv);
        askPerm();
    }

    @Override
    protected void onResume() {
        super.onResume();
        showStatus();
    }

    void showStatus() {
        SharedPreferences p = Sender.prefs(this);
        int pend = 0;
        try { pend = new JSONArray(p.getString("pending", "[]")).length(); } catch (Exception ignored) { }
        boolean ok = Build.VERSION.SDK_INT < 23 ||
                checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
        status.setText("Permission: " + (ok ? "আছে ✅" : "নেই ❌") +
                "\nপাঠানো বাকি (নেট না থাকায় জমা): " + pend +
                "\n" + p.getString("last", ""));
    }

    void askPerm() {
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS}, 1);
        }
    }

    void sendOld() {
        if (Build.VERSION.SDK_INT >= 23 &&
                checkSelfPermission(Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) {
            askPerm();
            return;
        }
        int days = 30;
        try { days = Integer.parseInt(daysBox.getText().toString().trim()); } catch (Exception ignored) { }
        long since = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000;

        JSONArray arr = new JSONArray();
        Cursor c = getContentResolver().query(Uri.parse("content://sms"),
                new String[]{"_id", "address", "body", "date", "type"},
                "date > ?", new String[]{String.valueOf(since)}, "date ASC");
        if (c != null) {
            while (c.moveToNext()) {
                int type = c.getInt(4);
                String t = type == 1 ? "inbox" : type == 2 ? "sent" : "other";
                arr.put(Sender.sms("db-" + c.getString(0), t, c.getString(1), c.getString(2), c.getLong(3)));
            }
            c.close();
        }
        toast(arr.length() + " টি SMS পাঠানো হচ্ছে...");
        // একবারে অনেক বেশি না পাঠিয়ে ২০০ করে ভাগ করে পাঠাও
        final JSONArray all = arr;
        new Thread(() -> {
            boolean ok = true;
            try {
                for (int i = 0; i < all.length(); i += 200) {
                    JSONArray part = new JSONArray();
                    for (int j = i; j < Math.min(i + 200, all.length()); j++) part.put(all.get(j));
                    ok &= Sender.send(this, part);
                }
            } catch (Exception e) { ok = false; }
            final boolean fOk = ok;
            runOnUiThread(() -> { toast(fOk ? "সব পাঠানো হয়েছে ✅" : "কিছু পাঠানো যায়নি — নেট/URL চেক করুন"); showStatus(); });
        }).start();
    }

    void sendBg(final JSONArray a) {
        new Thread(() -> {
            final boolean ok = Sender.send(this, a);
            runOnUiThread(() -> { toast(ok ? "পাঠানো হয়েছে ✅" : "যায়নি ❌ — URL/Key/নেট চেক করুন"); showStatus(); });
        }).start();
    }

    EditText box(LinearLayout l, String hint, String val) {
        TextView h = new TextView(this);
        h.setText(hint);
        h.setPadding(0, 25, 0, 0);
        l.addView(h);
        EditText e = new EditText(this);
        e.setText(val);
        e.setSingleLine(true);
        l.addView(e);
        return e;
    }

    Button btn(LinearLayout l, String text) {
        Button b = new Button(this);
        b.setText(text);
        l.addView(b);
        return b;
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
