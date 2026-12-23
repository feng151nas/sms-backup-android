package com.local.smsbackup;

public class SmsItem {
    public long id;
    public int type;          // 1 收件 2 已发送 3 草稿 4 发件箱 5 发送失败 6 待发送
    public String address;    // 对方号码
    public String body;       // 短信内容
    public long date;         // 接收/发送时间（毫秒）
    public long dateSent;     // 系统发送时间（毫秒）
    public int read;          // 1 已读 0 未读
    public int subId;         // SIM 卡订阅 ID
    public String serviceCenter;
    public String subject;
}