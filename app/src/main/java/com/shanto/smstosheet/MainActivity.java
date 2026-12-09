package com.shanto.smstosheet;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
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
    Button saveBtn;
    boolean unlocked = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        buildUi();
        if (!Sender.prefs(this).getBoolean("consent", false)) showConsent();
    }

    void buildUi() {
        final SharedPreferences p = Sender.prefs(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(40, 60, 40, 40);

        TextView t = new TextView(this);
        t.setText("SMS to Google Sheet");
        t.setTextSize(22);
        l.addView(t);

        urlBox = box(l, "Apps Script Web App URL", p.getString("url", ""));
        keyBox = box(l, "Secret Key", p.getString("key", ""));

        live = new CheckBox(this);
        live.setText("notun SMS ashlei Sheet-e pathao");
        live.setChecked(p.getBoolean("live", true));
        l.addView(live);

        saveBtn = btn(l, "Save");
        saveBtn.setOnClickListener(v -> {
            p.edit().putString("url", urlBox.getText().toString().trim())
                    .putString("key", keyBox.getText().toString().trim())
                    .putBoolean("live", live.isChecked()).apply();
            askPerm();
            toast("Save hoyeche");
        });

        Button admin = btn(l, "Admin settings khulun");
        admin.setOnClickListener(v -> adminUnlock());

        Button test = btn(l, "Test pathao");
        test.setOnClickListener(v -> {
            JSONArray a = new JSONArray();
            long now = System.currentTimeMillis();
            a.put(Sender.sms("test-" + now, "test", "TEST", "test message", now));
            sendBg(a);
        });

        daysBox = box(l, "Puraton SMS koto diner? (jemon 30)", "30");
        daysBox.setInputType(InputType.TYPE_CLASS_NUMBER);
        Button old = btn(l, "Puraton SMS Sheet-e pathao");
        old.setOnClickListener(v -> sendOld());

        status = new TextView(this);
        status.setPadding(0, 30, 0, 0);
        l.addView(status);

        ScrollView sv = new ScrollView(this);
        sv.addView(l);
        setContentView(sv);

        setEditable(false);
    }

    void setEditable(boolean on) {
        unlocked = on;
        urlBox.setEnabled(on);
        keyBox.setEnabled(on);
        live.setEnabled(on);
        saveBtn.setEnabled(on);
        keyBox.setInputType(on ? InputType.TYPE_CLASS_TEXT
                : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD));
    }

    void showConsent() {
        new AlertDialog.Builder(this)
                .setCancelable(false)
                .setTitle("Onumoti")
                .setMessage("Ei app ei phone-er SMS pore ekti Google Sheet-e pathabe. "
                        + "Er moddhe OTP o bank-er message-o thakte pare.\n\n"
                        + "Apni ki ete raji?")
                .setPositiveButton("Ami raji", (d, w) -> {
                    Sender.prefs(this).edit().putBoolean("consent", true).apply();
                    toast("Dhonnobad");
                })
                .setNegativeButton("Na", (d, w) -> finish())
                .show();
    }

    void adminUnlock() {
        final SharedPreferences p = Sender.prefs(this);
        final String pin = p.getString("pin", "");
        final EditText in = new EditText(this);
        in.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        String title = pin.isEmpty() ? "Notun Admin PIN din (ontoto 4 digit)" : "Admin PIN din";
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(in)
                .setPositiveButton("OK", (d, w) -> {
                    String v = in.getText().toString().trim();
                    if (pin.isEmpty()) {
                        if (v.length() < 4) { toast("Ontoto 4 digit PIN din"); return; }
                        p.edit().putString("pin", v).apply();
                        setEditable(true);
                        toast("PIN set holo, settings khola");
                    } else if (v.equals(pin)) {
                        setEditable(true);
                        toast("Settings khola");
                    } else {
                        toast("Bhul PIN");
                    }
                    showStatus();
                })
                .setNegativeButton("Batil", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        checkPermChange();
        showStatus();
    }

    void checkPermChange() {
        SharedPreferences p = Sender.prefs(this);
        if (!p.getBoolean("consent", false)) return;
        boolean ok = Build.VERSION.SDK_INT < 23 ||
                checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
        boolean was = p.getBoolean("perm_ok", false);
        p.edit().putBoolean("perm_ok", ok).apply();
        if (was && !ok) {
            JSONArray a = new JSONArray();
            long now = System.currentTimeMillis();
            a.put(Sender.sms("alert-" + now, "alert", "APP",
                    "SMS permission bondho kora hoyeche", now));
            sendBg(a);
        }
    }

    void showStatus() {
        SharedPreferences p = Sender.prefs(this);
        int pend = 0;
        try { pend = new JSONArray(p.getString("pending", "[]")).length(); } catch (Exception ignored) { }
        boolean ok = Build.VERSION.SDK_INT < 23 ||
                checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
        status.setText("Permission: " + (ok ? "ache" : "nei")
                + "\nSettings: " + (unlocked ? "khola" : "lock")
                + "\nPathano baki (net na thakay joma): " + pend
                + "\n" + p.getString("last", ""));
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
        toast(arr.length() + " ti SMS pathano hochche...");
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
            runOnUiThread(() -> { toast(fOk ? "Sob pathano hoyeche" : "Kichu pathano jayni - net/URL check korun"); showStatus(); });
        }).start();
    }

    void sendBg(final JSONArray a) {
        new Thread(() -> {
            final boolean ok = Sender.send(this, a);
            runOnUiThread(() -> { toast(ok ? "Pathano hoyeche" : "Jayni - URL/Key/net check korun"); showStatus(); });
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
