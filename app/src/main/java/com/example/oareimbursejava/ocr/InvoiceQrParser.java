package com.example.oareimbursejava.ocr;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 发票二维码解析。
 * 电子发票二维码有两类内容，必须分开处理，不能一律 split(",")：
 * ① 增值税发票固定串：01,01,发票代码,发票号码,金额,开票日期(YYYYMMDD),校验码后6位,随机码
 * ② 数电票/查验平台链接：https://inv-veri.chinatax.gov.cn/...?fpdm=xxx&fphm=xxx&kprq=xxx
 */
public final class InvoiceQrParser {

    public static final class QrResult {
        public boolean valid;
        public String raw = "";
        public String hint = "";
        public String code = "";
        public String number = "";
        public String date = "";
        public String checkCode = "";
        public String kind = "";
        public Double amount;

        public String summary() {
            if (!valid) return hint;
            StringBuilder sb = new StringBuilder("二维码");
            if (!number.isEmpty()) sb.append(" · ").append(number);
            if (amount != null) sb.append(" · ¥").append(InvoiceDraft.money(amount));
            if (!date.isEmpty()) sb.append(" · ").append(date);
            return sb.toString();
        }
    }

    private InvoiceQrParser() {}

    public static QrResult parse(String raw) {
        QrResult r = new QrResult();
        if (raw == null) {
            r.hint = "二维码内容为空";
            return r;
        }
        String s = raw.trim();
        r.raw = s;
        if (s.isEmpty()) {
            r.hint = "二维码内容为空";
            return r;
        }
        QrResult parsed;
        if (s.startsWith("http") || s.contains("inv-veri") || s.contains("fpdm=")) {
            parsed = parseUrl(r, s);
        } else if (s.contains(",")) {
            parsed = parseCsv(r, s);
        } else {
            r.hint = "这不是发票二维码";
            parsed = r;
        }
        return parsed;
    }

    /** ① 逗号分隔固定串。 */
    private static QrResult parseCsv(QrResult r, String raw) {
        String[] parts = raw.split(",", -1);
        for (int i = 0; i < parts.length; i++) parts[i] = parts[i].trim();

        if (parts.length >= 6) {
            String code = digitsOnly(parts[2]);
            String number = digitsOnly(parts[3]);
            String amount = parts[4];
            String date = digitsOnly(parts[5]);
            String check = parts.length > 6 ? parts[6] : "";
            boolean classic = (code.length() == 10 || code.length() == 12)
                    && (number.length() == 8 || number.length() == 20);
            // 全电票 / 铁路电子客票：发票代码为空，号码固定 20 位。
            boolean fullElectronic = code.isEmpty() && number.length() == 20;
            if (classic || fullElectronic) {
                r.code = code;
                r.number = number;
                r.amount = TencentOcrClient.parseMoney(amount);
                r.date = normalizeYmd(date);
                r.checkCode = normalizeCheckCode(check);
                r.kind = parts[1];
                r.valid = true;
                r.hint = "";
                return r;
            }
        }

        // 位置不规整时退化为按模式扫描
        r.code = firstMatch(raw, "(?<![0-9])([0-9]{12}|[0-9]{10})(?![0-9])");
        r.number = firstMatch(raw, "(?<![0-9])([0-9]{20}|[0-9]{8})(?![0-9])");
        r.date = normalizeYmd(firstMatch(raw, "((?:19|20)[0-9]{6})(?![0-9])"));
        r.amount = TencentOcrClient.parseMoney(firstMatch(raw, "([0-9]+\\.[0-9]{1,2})"));
        r.valid = !r.number.isEmpty();
        if (!r.valid) r.hint = "二维码里没有找到发票号码，可能不是发票码";
        return r;
    }

    /** 票种代码对应的中文名，扫码填单时直接展示。 */
    public static String kindLabel(String kind) {
        if (kind == null) return "";
        switch (kind.trim()) {
            case "01": return "增值税专用发票";
            case "04": return "增值税普通发票";
            case "10": return "增值税电子普通发票";
            case "20": return "增值税电子专用发票";
            case "31": return "电子发票（增值税专用发票）";
            case "32": return "电子发票（普通发票）";
            case "51": return "电子发票（铁路电子客票）";
            case "61": return "电子发票（航空运输电子客票行程单）";
            default: return "";
        }
    }

    /** 校验码只收 5～6 位数字；全电票二维码末尾的 4 位随机串不能当成校验码。 */
    private static String normalizeCheckCode(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.matches("[0-9]{5,6}")) return s;
        if (s.length() > 6 && s.substring(s.length() - 6).matches("[0-9]{6}")) {
            return s.substring(s.length() - 6);
        }
        return "";
    }

    /** ② 查验平台链接。 */
    private static QrResult parseUrl(QrResult r, String raw) {
        r.code = firstMatch(raw, "fpdm=([0-9]{10,12})");
        r.number = firstMatch(raw, "fphm=([0-9]{8,20})");
        String dateRaw = firstMatch(raw, "kprq=([0-9]{8})");
        if (dateRaw.isEmpty()) dateRaw = firstMatch(raw, "kprq=([0-9]{4}-[0-9]{2}-[0-9]{2})");
        r.date = TencentOcrClient.normalizeDate(dateRaw);
        r.amount = TencentOcrClient.parseMoney(firstMatch(raw, "je=([0-9.]+)"));
        r.checkCode = firstMatch(raw, "(?:jy|checkcode)=([0-9A-Za-z]{4,8})");
        r.valid = !r.number.isEmpty();
        if (!r.valid) {
            r.hint = "这是查验平台链接，但没有解析出发票号码";
        }
        return r;
    }

    private static String normalizeYmd(String ymd) {
        if (ymd == null || ymd.length() != 8) return "";
        return String.format(Locale.US, "%s-%s-%s", ymd.substring(0, 4), ymd.substring(4, 6), ymd.substring(6, 8));
    }

    private static String firstMatch(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1) : "";
    }

    private static String digitsOnly(String s) {
        if (s == null) return "";
        return s.replaceAll("[^0-9]", "");
    }
}
