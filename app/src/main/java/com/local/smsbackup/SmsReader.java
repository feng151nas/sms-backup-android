package com.local.smsbackup;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 读取系统短信库 content://sms（需要 READ_SMS 权限）。 */
public class SmsReader {

    public static List<SmsItem> readAll(ContentResolver cr) {
        ArrayList<SmsItem> list = new ArrayList<>();
        Cursor c = null;
        try {
            c = cr.query(Uri.parse("content://sms"), null, null, null, null);
            if (c != null) {
                int iId = c.getColumnIndex("_id");
                int iAddr = c.getColumnIndex("address");
                int iBody = c.getColumnIndex("body");
                int iDate = c.getColumnIndex("date");
                int iDateSent = c.getColumnIndex("date_sent");
                int iType = c.getColumnIndex("type");
                int iRead = c.getColumnIndex("read");
                int iSub = c.getColumnIndex("sub_id");
                int iSc = c.getColumnIndex("service_center");
                int iSubj = c.getColumnIndex("subject");
                while (c.moveToNext()) {
                    SmsItem it = new SmsItem();
                    it.id = getLong(c, iId);
                    it.address = getStr(c, iAddr);
                    it.body = getStr(c, iBody);
                    it.date = getLong(c, iDate);
                    it.dateSent = getLong(c, iDateSent);
                    it.type = (int) getLong(c, iType);
                    it.read = (int) getLong(c, iRead);
                    it.subId = (int) getLong(c, iSub);
                    it.serviceCenter = getStr(c, iSc);
                    it.subject = getStr(c, iSubj);
                    list.add(it);
                }
            }
        } finally {
            if (c != null) {
                try { c.close(); } catch (Exception ignored) { }
            }
        }
        Collections.sort(list, new Comparator<SmsItem>() {
            @Override
            public int compare(SmsItem a, SmsItem b) {
                int r = Long.compare(a.date, b.date);
                if (r != 0) return r;
                return Long.compare(a.id, b.id);
            }
        });
        return list;
    }

    private static String getStr(Cursor c, int idx) {
        if (idx < 0) return "";
        try {
            String s = c.getString(idx);
            return s == null ? "" : s;
        } catch (Exception e) {
            return "";
        }
    }

    private static long getLong(Cursor c, int idx) {
        if (idx < 0) return 0L;
        try {
            return c.getLong(idx);
        } catch (Exception e) {
            return 0L;
        }
    }
}