package com.shanto.smstosheet;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import org.json.JSONArray;

/** নতুন SMS আসলেই এটা চালু হয় এবং Sheet-এ পাঠায় */
public class SmsReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(final Context context, Intent intent) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) return;
        if (!Sender.prefs(context).getBoolean("live", true)) return;

        SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (parts == null || parts.length == 0) return;

        // লম্বা SMS কয়েক টুকরায় আসে — জোড়া লাগাও
        StringBuilder body = new StringBuilder();
        for (SmsMessage m : parts) body.append(m.getMessageBody());
        String from = parts[0].getOriginatingAddress();
        long time = parts[0].getTimestampMillis();

        final JSONArray arr = new JSONArray();
        arr.put(Sender.sms("live-" + from + "-" + time, "inbox", from, body.toString(), time));

        final PendingResult pr = goAsync();
        new Thread(new Runnable() {
            public void run() {
                try { Sender.send(context, arr); } finally { pr.finish(); }
            }
        }).start();
    }
}
