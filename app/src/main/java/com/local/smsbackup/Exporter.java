package com.local.smsbackup;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 把短信列表生成 CSV（Excel/WPS 可直接打开）和单文件 HTML（带搜索过滤）。 */
public class Exporter {

    private static final String[] WEEK = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};

    public static String typeName(int t) {
        switch (t) {
            case 1: return "收件";
            case 2: return "已发送";
            case 3: return "草稿";
            case 4: return "发件箱";
            case 5: return "发送失败";
            case 6: return "待发送";
            default: return "其他";
        }
    }

    private static String fmt(long ms) {
        if (ms <= 0) return "";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(new Date(ms));
    }

    // ---------------- CSV ----------------

    public static byte[] toCsv(List<SmsItem> list) {
        StringBuilder sb = new StringBuilder(Math.max(64, list.size() * 80));
        sb.append('\uFEFF'); // UTF-8 BOM，Excel 双击不乱码
        sb.append("序号,类型,对方号码,短信内容,时间,发送时间,已读,SIM卡ID\r\n");
        int no = 0;
        for (SmsItem it : list) {
            no++;
            sb.append(no).append(',');
            sb.append(csvCell(typeName(it.type), false)).append(',');
            sb.append(csvCell(it.address, true)).append(',');
            sb.append(csvCell(it.body, false)).append(',');
            sb.append(csvCell(fmt(it.date), false)).append(',');
            sb.append(csvCell(it.dateSent > 0 ? fmt(it.dateSent) : "", false)).append(',');
            sb.append(readText(it)).append(',');
            sb.append(it.subId > 0 ? String.valueOf(it.subId) : "").append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String readText(SmsItem it) {
        if (it.type == 1) return it.read == 1 ? "是" : "否";
        return "";
    }

    private static String csvCell(String s, boolean guardFormula) {
        if (s == null) s = "";
        String v = s;
        boolean needQuote = v.indexOf(',') >= 0 || v.indexOf('"') >= 0
                || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0;
        if (guardFormula && v.length() > 0 && "+-=@".indexOf(v.charAt(0)) >= 0) {
            v = "\t" + v; // Excel 把 +86 开头当公式，加制表符强制成文本
            needQuote = true;
        }
        if (needQuote) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    // ---------------- HTML ----------------

    public static byte[] toHtml(List<SmsItem> list, Date now) {
        int inbox = 0, sent = 0, other = 0;
        long min = Long.MAX_VALUE, max = Long.MIN_VALUE;
        for (SmsItem it : list) {
            if (it.type == 1) inbox++;
            else if (it.type == 2) sent++;
            else other++;
            if (it.date > 0) {
                if (it.date < min) min = it.date;
                if (it.date > max) max = it.date;
            }
        }
        String gen = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(now);
        String day = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(now);

        StringBuilder sb = new StringBuilder(Math.max(2048, list.size() * 260));
        sb.append("<!DOCTYPE html>\n<html lang=\"zh-CN\"><head><meta charset=\"utf-8\">\n");
        sb.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">\n");
        sb.append("<title>短信备份 ").append(day).append("</title>\n");
        sb.append("<style>\n");
        sb.append("*{box-sizing:border-box}body{margin:0;background:#f4f6fb;color:#0f172a;font:14px/1.6 -apple-system,\"PingFang SC\",\"Microsoft YaHei\",sans-serif}\n");
        sb.append("header{background:linear-gradient(135deg,#2563eb,#1d4ed8);color:#fff;padding:28px 20px 46px}\n");
        sb.append("header .in,main,footer{max-width:1080px;margin:0 auto}\n");
        sb.append("h1{margin:0 0 4px;font-size:24px;font-weight:700}\n");
        sb.append(".sub{opacity:.85;font-size:13px}\n");
        sb.append("main{padding:0 16px 30px;margin-top:-26px}\n");
        sb.append(".stats{display:flex;flex-wrap:wrap;gap:10px;margin-bottom:14px}\n");
        sb.append(".chip{background:#fff;border-radius:12px;padding:10px 16px;box-shadow:0 4px 14px rgba(15,23,42,.08);min-width:96px}\n");
        sb.append(".chip b{display:block;font-size:22px;color:#2563eb;line-height:1.3}\n");
        sb.append(".chip span{font-size:12px;color:#64748b}\n");
        sb.append(".bar{display:flex;flex-wrap:wrap;gap:10px;align-items:center;background:#fff;border-radius:12px;padding:10px 12px;margin-bottom:12px;box-shadow:0 2px 8px rgba(15,23,42,.06)}\n");
        sb.append("#q{flex:1;min-width:180px;border:1px solid #dbe1ee;border-radius:8px;padding:8px 10px;font-size:14px;outline:none}\n");
        sb.append("#q:focus{border-color:#2563eb}\n");
        sb.append("#t{border:1px solid #dbe1ee;border-radius:8px;padding:8px 10px;font-size:14px;background:#fff}\n");
        sb.append("#shown{color:#64748b;font-size:13px}\n");
        sb.append(".wrap{background:#fff;border-radius:12px;overflow:auto;box-shadow:0 2px 10px rgba(15,23,42,.06)}\n");
        sb.append("table{width:100%;border-collapse:collapse;table-layout:fixed}\n");
        sb.append("th{position:sticky;top:0;background:#eef2ff;color:#334155;font-size:13px;text-align:left;padding:9px 10px;border-bottom:1px solid #dbe1ee}\n");
        sb.append("td{padding:9px 10px;border-bottom:1px solid #eef1f7;vertical-align:top;word-break:break-word}\n");
        sb.append("tr:hover td{background:#f8faff}\n");
        sb.append(".num{font-variant-numeric:tabular-nums;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}\n");
        sb.append(".body{white-space:pre-wrap}\n");
        sb.append(".time{color:#64748b;font-size:12px;white-space:nowrap}\n");
        sb.append(".tag{display:inline-block;padding:1px 8px;border-radius:99px;font-size:12px;line-height:1.7}\n");
        sb.append(".t1{background:#dcfce7;color:#15803d}.t2{background:#dbeafe;color:#1d4ed8}.t3{background:#f1f5f9;color:#475569}\n");
        sb.append(".empty{color:#94a3b8;text-align:center;padding:40px 0}\n");
        sb.append("footer{color:#94a3b8;font-size:12px;text-align:center;padding:0 16px 30px}\n");
        sb.append("@media(max-width:640px){.col-time{display:none}}\n");
        sb.append("</style></head><body>\n");

        sb.append("<header><div class=\"in\"><h1>短信备份</h1><div class=\"sub\">导出时间 ")
          .append(esc(gen)).append(" · 共 ").append(list.size()).append(" 条 · 本文件完全离线，内容未上传任何服务器</div></div></header>\n");

        sb.append("<main>\n<div class=\"stats\">\n");
        chip(sb, String.valueOf(list.size()), "短信总数");
        chip(sb, String.valueOf(inbox), "收件");
        chip(sb, String.valueOf(sent), "已发送");
        chip(sb, String.valueOf(other), "草稿 / 其他");
        chip(sb, list.isEmpty() || min == Long.MAX_VALUE ? "-" : new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date(min)), "最早");
        chip(sb, list.isEmpty() || max == Long.MIN_VALUE ? "-" : new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date(max)), "最新");
        sb.append("</div>\n");

        sb.append("<div class=\"bar\"><input id=\"q\" type=\"search\" placeholder=\"搜索号码或短信内容…\">")
          .append("<select id=\"t\"><option value=\"all\">全部类型</option><option value=\"1\">收件</option><option value=\"2\">已发送</option><option value=\"3\">草稿 / 其他</option></select>")
          .append("<span id=\"shown\"></span></div>\n");

        sb.append("<div class=\"wrap\"><table><thead><tr>")
          .append("<th style=\"width:52px\">序号</th><th style=\"width:82px\">类型</th><th style=\"width:138px\" class=\"num\">号码</th><th>内容</th><th style=\"width:146px\" class=\"col-time\">时间</th>")
          .append("</tr></thead><tbody>\n");

        int no = 0;
        for (SmsItem it : list) {
            no++;
            String g = it.type == 1 ? "1" : (it.type == 2 ? "2" : "3");
            String tn = typeName(it.type);
            sb.append("<tr data-t=\"").append(g).append("\"><td>").append(no).append("</td><td><span class=\"tag t").append(g).append("\">").append(tn).append("</span></td>")
              .append("<td class=\"num\">").append(esc(it.address)).append("</td>")
              .append("<td class=\"body\">").append(esc(it.body)).append("</td>")
              .append("<td class=\"time col-time\">").append(esc(fmt(it.date))).append("</td></tr>\n");
        }
        if (list.isEmpty()) {
            sb.append("<tr><td colspan=\"5\" class=\"empty\">没有符合条件的短信</td></tr>\n");
        }
        sb.append("</tbody></table></div>\n</main>\n");
        sb.append("<footer>由「短信备份」App 生成 · ").append(esc(gen)).append(" · 数据仅保存在本机</footer>\n");
        sb.append("<script>\n");
        sb.append("(function(){var q=document.getElementById('q'),t=document.getElementById('t'),c=document.getElementById('shown'),rows=[].slice.call(document.querySelectorAll('tbody tr[data-t]'));\n");
        sb.append("function f(){var kw=q.value.trim().toLowerCase(),ty=t.value,n=0;for(var i=0;i<rows.length;i++){var r=rows[i],ok=(ty==='all'||r.getAttribute('data-t')===ty)&&(!kw||r.textContent.toLowerCase().indexOf(kw)>=0);r.style.display=ok?'':'none';if(ok)n++;}c.textContent='显示 '+n+' / '+rows.length+' 条';}\n");
        sb.append("q.addEventListener('input',f);t.addEventListener('change',f);f();})();\n");
        sb.append("</script>\n</body></html>\n");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void chip(StringBuilder sb, String value, String label) {
        sb.append("<div class=\"chip\"><b>").append(esc(value)).append("</b><span>").append(label).append("</span></div>\n");
    }

    public static String esc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '&': b.append("&amp;"); break;
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '"': b.append("&quot;"); break;
                case '\'': b.append("&#39;"); break;
                default: b.append(ch);
            }
        }
        return b.toString();
    }
}