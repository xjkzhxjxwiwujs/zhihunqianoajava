package com.example.oareimbursejava.ocr;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 腾讯云文字识别 API 3.0。
 * GeneralAccurateOCR：通用高精度文字识别。
 * RecognizeTableAccurateOCR：表格识别 V3。
 * 密钥只在调用时传入，不写进源码。
 */
public final class TencentOcrClient {

    public static final String ACTION_GENERAL = "GeneralAccurateOCR";
    public static final String ACTION_TABLE = "RecognizeTableAccurateOCR";

    private static final String HOST = "ocr.tencentcloudapi.com";
    private static final String SERVICE = "ocr";
    private static final String VERSION = "2018-11-19";
    private static final String REGION = "ap-guangzhou";

    private TencentOcrClient() {}

    /* ---------------- 发票专用接口（P0-OCR-04） ---------------- */

    /** 通用票据识别（高级版）：一页多票混贴、PDF 多页、直接带出票面二维码。 */
    public static final String ACTION_MIXED = "RecognizeGeneralInvoice";
    /** 增值税发票识别：全字段键值对 + 明细条目。 */
    public static final String ACTION_VAT = "VatInvoiceOCR";
    /** 增值税发票核验（新版）：税局口径验真。 */
    public static final String ACTION_VERIFY = "VatInvoiceVerifyNew";
    /** 二维码识别：相机拍照后作为本地解码失败时的兜底。 */
    public static final String ACTION_QR = "QRCodeOCR";

    /** 一次识别调用的完整结果，含落库需要的元信息（P2-OCR-12）。 */
    public static final class InvoiceResult {
        public final List<InvoiceDraft> drafts = new ArrayList<>();
        public final String requestId;
        public final String raw;
        public final String action;

        public InvoiceResult(String action, String requestId, String raw) {
            this.action = action;
            this.requestId = requestId == null ? "" : requestId;
            this.raw = raw == null ? "" : raw;
        }

        public String provider() {
            return action + "/" + VERSION;
        }
    }

    /** 验真结果。 */
    public static final class VerifyResult {
        public final boolean pass;
        public final String message;
        public final String typeLabel;
        public final String seller;
        public final String buyer;

        public VerifyResult(boolean pass, String message, String typeLabel, String seller) {
            this(pass, message, typeLabel, seller, "");
        }

        public VerifyResult(boolean pass, String message, String typeLabel, String seller, String buyer) {
            this.pass = pass;
            this.message = message == null ? "" : message;
            this.typeLabel = typeLabel == null ? "" : typeLabel;
            this.seller = seller == null ? "" : seller;
            this.buyer = buyer == null ? "" : buyer;
        }
    }

    /** 通用票据识别的 SubType 英文枚举 → 中文票种，避免界面上直接出现 ElectronicTrainTicketFull 这种串。 */
    public static String subTypeCn(String subType) {
        if (subType == null) return "";
        switch (subType) {
            case "VatInvoice": return "增值税发票";
            case "VatCommonInvoice": return "增值税普通发票";
            case "OtherInvoice": return "其他发票";
            case "ElectronicTrainTicketFull": return "铁路电子客票";
            case "TrainTicket": return "火车票";
            case "AirTransport": return "航空运输电子客票行程单";
            case "ElectronicFlightItinerary": return "电子机票行程单";
            case "TaxiTicket": return "出租车票";
            case "QuotaInvoice": return "定额发票";
            case "VatSalesList": return "增值税销货清单";
            case "MachinePrintedInvoice": return "通用机打发票";
            case "BusTicket": return "客运汽车票";
            case "FerryTicket": return "船票";
            case "MotorVehicleSaleInvoice": return "机动车销售统一发票";
            case "UsedCarPurchaseInvoice": return "二手车销售统一发票";
            case "TollInvoice": return "过路过桥费发票";
            case "MedicalInvoice": return "医疗发票";
            case "MedicalOutpatientInvoice": return "医疗门诊发票";
            case "MedicalHospitalizedInvoice": return "医疗住院发票";
            case "NonTaxIncomeUniversalInvoice": return "非税收入通用票据";
            case "InsuranceInvoice": return "保险发票";
            default: return subType;
        }
    }

    /** 核验接口返回的 Invoice.Type（票种代码）→ 中文。 */
    public static String invoiceKindCn(String kind) {
        if (kind == null) return "";
        switch (kind.trim()) {
            case "01": return "增值税专用发票";
            case "02": return "货物运输业增值税专用发票";
            case "03": return "机动车销售统一发票";
            case "04": return "增值税普通发票";
            case "08": return "增值税电子专用发票";
            case "10": return "增值税电子普通发票（含全电）";
            case "11": return "增值税普通发票（卷式）";
            case "14": return "增值税电子普通发票（通行费）";
            case "15": return "二手车销售统一发票";
            case "16": return "财务发票";
            case "32": return "区块链电子发票";
            case "83": return "铁路电子客票";
            default: return kind;
        }
    }

    public static final class Line {
        public final String text;
        public final int confidence;

        public Line(String text, int confidence) {
            this.text = text == null ? "" : text;
            this.confidence = confidence;
        }
    }

    public static final class Result {
        public final String action;
        public final List<Line> lines = new ArrayList<>();
        public final String excelBase64;
        public final String requestId;
        public String invoiceNo = "";
        public String invoiceCode = "";
        public String amount = "";
        public String issueDate = "";

        public Result(String action, String excelBase64, String requestId) {
            this.action = action;
            this.excelBase64 = excelBase64;
            this.requestId = requestId;
        }
    }

    public static Result recognizeGeneral(String secretId, String secretKey, byte[] fileBytes, boolean pdf) throws Exception {
        JSONObject body = new JSONObject();
        body.put("ImageBase64", android.util.Base64.encodeToString(fileBytes, android.util.Base64.NO_WRAP));
        if (pdf) {
            body.put("IsPdf", true);
            body.put("PdfPageNumber", 1);
        }
        String raw = call(secretId, secretKey, ACTION_GENERAL, body.toString());
        return parseGeneral(raw);
    }

    public static Result recognizeTable(String secretId, String secretKey, byte[] fileBytes, boolean pdf) throws Exception {
        JSONObject body = new JSONObject();
        body.put("ImageBase64", android.util.Base64.encodeToString(fileBytes, android.util.Base64.NO_WRAP));
        if (pdf) body.put("PdfPageNumber", 1);
        String raw = call(secretId, secretKey, ACTION_TABLE, body.toString());
        return parseTable(raw);
    }

    /**
     * 报销场景默认入口：通用票据识别（高级版）。
     * EnableMultiplePage 让 PDF 多页一次识别；EnableQRCode 直接带回票面二维码，
     * 可与相机扫码结果做交叉校验。
     */
    public static InvoiceResult recognizeMixed(String secretId, String secretKey, byte[] fileBytes, boolean pdf) throws Exception {
        JSONObject body = new JSONObject();
        body.put("ImageBase64", android.util.Base64.encodeToString(fileBytes, android.util.Base64.NO_WRAP));
        if (pdf) body.put("EnableMultiplePage", true);
        body.put("EnableQRCode", true);
        body.put("EnableOther", true);
        String raw = call(secretId, secretKey, ACTION_MIXED, body.toString());
        return parseMixed(raw);
    }

    /** 增值税发票 PDF 最多翻几页（一份 PDF 里塞多张票时逐页识别）。 */
    private static final int MAX_PDF_PAGES = 5;

    /** 只处理增值税发票时用：字段更全，含税额、购销方、校验码。PDF 会逐页识别并合并。 */
    public static InvoiceResult recognizeVat(String secretId, String secretKey, byte[] fileBytes, boolean pdf) throws Exception {
        if (!pdf) {
            InvoiceResult one = recognizeVatPage(secretId, secretKey, fileBytes, false, 1);
            return one;
        }
        InvoiceResult merged = null;
        for (int page = 1; page <= MAX_PDF_PAGES; page++) {
            InvoiceResult r;
            try {
                r = recognizeVatPage(secretId, secretKey, fileBytes, true, page);
            } catch (IllegalStateException e) {
                if (page == 1) throw e;   // 第一页就失败：把真实错误抛给用户
                break;                    // 后续页没有票了，正常收尾
            }
            if (r.drafts.isEmpty()) break;
            if (merged == null) {
                merged = r;
            } else {
                merged.drafts.addAll(r.drafts);
            }
        }
        return merged != null ? merged : recognizeVatPage(secretId, secretKey, fileBytes, true, 1);
    }

    private static InvoiceResult recognizeVatPage(String secretId, String secretKey, byte[] fileBytes,
                                                  boolean pdf, int page) throws Exception {
        JSONObject body = new JSONObject();
        body.put("ImageBase64", android.util.Base64.encodeToString(fileBytes, android.util.Base64.NO_WRAP));
        if (pdf) {
            body.put("IsPdf", true);
            body.put("PdfPageNumber", page);
        }
        String raw = call(secretId, secretKey, ACTION_VAT, body.toString());
        return parseVat(raw);
    }

    /** 相机拍照后的二维码兜底识别（本地 ZXing 解不出时用）。 */
    public static List<String> recognizeQrText(String secretId, String secretKey, byte[] fileBytes, boolean pdf) throws Exception {
        JSONObject body = new JSONObject();
        body.put("ImageBase64", android.util.Base64.encodeToString(fileBytes, android.util.Base64.NO_WRAP));
        if (pdf) body.put("IsPdf", true);
        String raw = call(secretId, secretKey, ACTION_QR, body.toString());
        JSONObject response = responseOrThrow(raw);
        List<String> out = new ArrayList<>();
        JSONArray arr = response.optJSONArray("QrcodeInfos");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String text = o.optString("Text", "").trim();
                if (!text.isEmpty()) out.add(text);
            }
        }
        return out;
    }

    /**
     * 验真时 Amount 参数该传哪个金额（腾讯云口径，填反了会直接 InvoiceMismatch）：
     * 全电发票传「价税合计（含税）」；专用发票/机动车等传「不含税金额」；
     * 增值税普通发票不需要传金额（靠校验码后 6 位校验，多传反而可能不一致）。
     */
    public static Double verifyAmountParam(Double totalWithTax, Double pretax, String typeLabel, boolean fullElectronic) {
        String label = typeLabel == null ? "" : typeLabel;
        if (fullElectronic) return totalWithTax;
        if (label.contains("专用")) return pretax;
        return null;
    }

    /**
     * 发票验真。注意腾讯云限制：不支持当日开具的发票；同一张票当日查验超过 5 次不可再查；
     * 增值税普通发票必须提供校验码后 6 位；全电发票不要传发票代码。
     */
    public static VerifyResult verifyInvoice(String secretId, String secretKey, String code, String number,
                                             String issueDate, String checkCode, Double amountParam) throws Exception {
        JSONObject body = new JSONObject();
        body.put("InvoiceNo", number);
        body.put("InvoiceDate", issueDate);
        if (code != null && !code.trim().isEmpty()) body.put("InvoiceCode", code.trim());
        if (checkCode != null && !checkCode.trim().isEmpty()) body.put("CheckCode", checkCode.trim());
        if (amountParam != null) body.put("Amount", String.format(Locale.US, "%.2f", amountParam));
        try {
            String raw = call(secretId, secretKey, ACTION_VERIFY, body.toString());
            JSONObject response = responseOrThrow(raw);
            JSONObject invoice = response.optJSONObject("Invoice");
            String type = "";
            String seller = "";
            String buyer = "";
            if (invoice != null) {
                type = invoiceKindCn(invoice.optString("Type", invoice.optString("InvoiceType", "")));
                seller = firstNonEmpty(invoice.optString("SellerName"), invoice.optString("Seller"));
                buyer = invoice.optString("BuyerName", "");
            }
            return new VerifyResult(true, "税局返回一致", type, seller, buyer);
        } catch (IllegalStateException e) {
            return new VerifyResult(false, e.getMessage(), "", "");
        }
    }

    /* ---------------- 发票响应解析 ---------------- */

    private static InvoiceResult parseMixed(String raw) throws Exception {
        JSONObject response = responseOrThrow(raw);
        InvoiceResult res = new InvoiceResult(ACTION_MIXED, response.optString("RequestId"), raw);
        JSONArray items = response.optJSONArray("MixedInvoiceItems");
        if (items == null) return res;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            InvoiceDraft d = new InvoiceDraft();
            d.subType = item.optString("SubType", "");
            d.typeLabel = item.optString("SubTypeDescription", item.optString("TypeDescription", ""));
            d.qrRaw = item.optString("QRCode", "").trim();
            JSONObject leaf = firstLeaf(item.optJSONObject("SingleInvoiceInfos"));
            if (leaf != null) fillFromInvoiceObject(d, leaf);
            // 票面没有中文票名时，用 SubType 中文映射兜底，避免界面显示 ElectronicTrainTicketFull
            if (d.typeLabel.isEmpty() || d.typeLabel.equals(d.subType)) {
                d.typeLabel = subTypeCn(d.subType);
            }
            if (d.number.isEmpty() && d.total == null) continue;
            res.drafts.add(d);
        }
        return res;
    }

    private static InvoiceResult parseVat(String raw) throws Exception {
        JSONObject response = responseOrThrow(raw);
        InvoiceResult res = new InvoiceResult(ACTION_VAT, response.optString("RequestId"), raw);
        JSONArray arr = response.optJSONArray("VatInvoiceInfos");
        if (arr == null) return res;
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String name = normKey(o.optString("Name", ""));
            String value = o.optString("Value", "").trim();
            if (!name.isEmpty() && !map.containsKey(name)) map.put(name, value);
        }
        InvoiceDraft d = new InvoiceDraft();
        d.subType = "VatInvoice";
        d.typeLabel = lookup(map, "发票类型", "发票名称");
        d.code = lookup(map, "发票代码");
        d.number = lookup(map, "发票号码");
        d.issueDate = normalizeDate(lookup(map, "开票日期"));
        d.checkCode = lookup(map, "校验码");
        d.pretax = parseMoney(lookup(map, "合计金额"));
        d.tax = parseMoney(lookup(map, "合计税额", "合计税额"));
        Double total = parseMoney(lookup(map, "价税合计(小写)", "价税合计"));
        if (total == null && d.pretax != null) {
            total = d.tax != null ? d.pretax + d.tax : d.pretax;
        }
        d.total = total;
        d.rawAmount = InvoiceDraft.money(total);
        d.seller = lookup(map, "销售方名称");
        d.sellerTaxNo = lookup(map, "销售方纳税人识别号", "销售方识别号");
        d.buyer = lookup(map, "购买方名称");
        d.buyerTaxNo = lookup(map, "购买方纳税人识别号", "购买方识别号");
        if (!d.number.isEmpty() || d.total != null) res.drafts.add(d);
        return res;
    }

    /** SingleInvoiceInfos 下只有一个是非空对象，取它即可，避免为每种票种写分支。 */
    private static JSONObject firstLeaf(JSONObject box) {
        if (box == null) return null;
        JSONArray names = box.names();
        if (names == null) return null;
        for (int i = 0; i < names.length(); i++) {
            JSONObject o = box.optJSONObject(names.optString(i));
            if (o != null) return o;
        }
        return null;
    }

    /**
     * 通用票据识别返回的每种票结构不同：
     * 增值税专普票等是英文键（Code/Number/Date/Total…），而"其他发票"(OtherInvoice) 把字段塞在
     * OtherInvoiceListItems 的 {Name,Value} 数组里，且顶层 Total 是"不含税金额"而非价税合计。
     * 所以先递归收集所有 {Name,Value} 键值对按中文键取，再用英文键兜底。
     */
    private static void fillFromInvoiceObject(InvoiceDraft d, JSONObject o) {
        Map<String, String> kv = new LinkedHashMap<>();
        collectNameValues(o, kv);

        String invoiceName = firstNonEmpty(lookup(kv, "发票名称"), o.optString("Title", ""), d.subType);
        d.typeLabel = invoiceName.isEmpty() ? d.subType : invoiceName;
        d.code = firstNonEmpty(lookup(kv, "发票代码"), pickStr(o, "Code"));
        d.number = firstNonEmpty(lookup(kv, "发票号码"), pickStr(o, "Number", "InvoiceNumber"));
        d.issueDate = normalizeDate(firstNonEmpty(lookup(kv, "开票日期"), pickStr(o, "Date", "IssueDate", "StartDate")));
        d.checkCode = firstNonEmpty(lookup(kv, "校验码"), pickStr(o, "CheckCode", "CheckCodeNew"));
        d.seller = firstNonEmpty(lookup(kv, "销售方"), pickStr(o, "Seller", "SellerName"));
        d.sellerTaxNo = firstNonEmpty(lookup(kv, "销售方纳税人识别号", "销售方识别号"), pickStr(o, "SellerTaxID", "SellerTaxNo"));
        d.buyer = firstNonEmpty(lookup(kv, "购买方"), pickStr(o, "Buyer", "BuyerName"));
        d.buyerTaxNo = firstNonEmpty(lookup(kv, "购买方纳税人识别号", "购买方识别号"), pickStr(o, "BuyerTaxID"));

        Double total = parseMoney(lookup(kv, "价税合计(小写)", "价税合计"));
        Double pretax = parseMoney(lookup(kv, "金额", "合计金额", "不含税金额"));
        Double tax = parseMoney(lookup(kv, "税额", "合计税额"));

        if (total == null) total = pickDouble(o, "TotalAmount", "AmountWithTax", "Fare", "Total");
        if (pretax == null && !lookup(kv, "价税合计(小写)").isEmpty()) {
            // OtherInvoice 场景：顶层 Total 就是不含税金额
            pretax = parseMoney(o.optString("Total", ""));
        }
        if (pretax == null) pretax = pickDouble(o, "PretaxAmount", "SubTotal", "Amount", "TicketAmount");
        if (tax == null) tax = pickDouble(o, "TaxAmount", "TotalTax", "Tax");
        if (total == null && pretax != null) total = tax != null ? pretax + tax : pretax;
        if (tax == null && total != null && pretax != null) tax = total - pretax;

        d.total = total;
        d.pretax = pretax;
        d.tax = tax;
        d.rawAmount = InvoiceDraft.money(total);
    }

    /** 递归收集所有含 Name/Value 的节点，键统一规范化，便于用中文名查找。 */
    private static void collectNameValues(Object node, Map<String, String> out) {
        if (node instanceof JSONObject) {
            JSONObject o = (JSONObject) node;
            String name = o.optString("Name", "").trim();
            String value = o.optString("Value", "").trim();
            if (!name.isEmpty() && !value.isEmpty()) {
                String key = normKey(name);
                if (!out.containsKey(key)) out.put(key, value);
            }
            JSONArray names = o.names();
            if (names != null) {
                for (int i = 0; i < names.length(); i++) {
                    collectNameValues(o.opt(names.optString(i)), out);
                }
            }
        } else if (node instanceof JSONArray) {
            JSONArray arr = (JSONArray) node;
            for (int i = 0; i < arr.length(); i++) collectNameValues(arr.opt(i), out);
        }
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) {
            if (v != null && !v.trim().isEmpty() && !"null".equals(v)) return v.trim();
        }
        return "";
    }

    private static String pickStr(JSONObject o, String... keys) {
        for (String k : keys) {
            String v = o.optString(k, "").trim();
            if (!v.isEmpty() && !"null".equals(v)) return v;
        }
        return "";
    }

    private static Double pickDouble(JSONObject o, String... keys) {
        for (String k : keys) {
            String v = o.optString(k, "").trim();
            if (!v.isEmpty() && !"null".equals(v)) {
                Double parsed = parseMoney(v);
                if (parsed != null) return parsed;
            }
        }
        return null;
    }

    private static String lookup(Map<String, String> map, String... candidates) {
        for (String c : candidates) {
            String key = normKey(c);
            for (Map.Entry<String, String> e : map.entrySet()) {
                if (e.getKey().contains(key) && e.getValue() != null && !e.getValue().isEmpty()) {
                    return e.getValue();
                }
            }
        }
        return "";
    }

    private static String normKey(String s) {
        if (s == null) return "";
        return s.replace(" ", "").replace("　", "")
                .replace('（', '(').replace('）', ')').trim();
    }

    /** 统一成 yyyy-MM-dd：兼容 2026年12月22日 / 2026-12-22 / 2026/12/22 / 20261222。 */
    public static String normalizeDate(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("((?:19|20)[0-9]{2})[年\\-/.]([0-9]{1,2})[月\\-/.]([0-9]{1,2})").matcher(s);
        if (m.find()) {
            return String.format(Locale.US, "%s-%02d-%02d", m.group(1),
                    Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
        }
        m = java.util.regex.Pattern.compile("(?<![0-9])((?:19|20)[0-9]{2})([0-9]{2})([0-9]{2})(?![0-9])").matcher(s);
        if (m.find()) {
            return String.format(Locale.US, "%s-%02d-%02d", m.group(1),
                    Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
        }
        return "";
    }

    /** 只认能解析成数字的金额，票面大写金额一律返回 null，避免"壹佰元"被当成数字。 */
    public static Double parseMoney(String raw) {
        if (raw == null) return null;
        String s = raw.replace(",", "").replace("¥", "").replace("￥", "").trim();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("([0-9]+(?:\\.[0-9]{1,2})?)").matcher(s);
        if (!m.find()) return null;
        try {
            return Double.parseDouble(m.group(1));
        } catch (Exception e) {
            return null;
        }
    }


    /** 网络抖动时的最大重试次数（不含首次）与退避基数。业务错误/鉴权错误不重试。 */
    private static final int RETRY_TIMES = 2;
    private static final long RETRY_BASE_MS = 700L;
    /** 模拟器或设备时钟偏离服务器时，用腾讯云返回的 server time 校正后续签名。 */
    private static volatile long clockOffsetSec = 0L;

    /**
     * 统一发请求。只对“网络层失败”（连不上、超时、读空）做重试，
     * 腾讯云返回的业务错误会由 responseOrThrow 抛 IllegalStateException，不在这里重试，
     * 避免把鉴权失败、QPS 超限这类确定性错误放大成雪崩。
     * 签名过期是例外：模拟器时钟经常不准，按服务器时间校正后再签一次。
     */
    private static String call(String secretId, String secretKey, String action, String payload) throws Exception {
        Exception last = null;
        for (int attempt = 0; attempt <= RETRY_TIMES; attempt++) {
            if (attempt > 0) {
                try {
                    Thread.sleep(RETRY_BASE_MS * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw ie;
                }
            }
            try {
                String raw = callOnce(secretId, secretKey, action, payload);
                Long serverTime = signatureExpireServerTime(raw);
                if (serverTime != null) {
                    clockOffsetSec = serverTime - System.currentTimeMillis() / 1000L;
                    raw = callOnce(secretId, secretKey, action, payload);
                }
                return raw;
            } catch (IllegalStateException e) {
                throw e;                       // 业务错误，直接上抛
            } catch (java.io.IOException e) {
                last = e;                      // 网络错误，退避重试
            }
        }
        throw last == null ? new IllegalStateException("网络请求失败") : last;
    }

    private static long nowSeconds() {
        return System.currentTimeMillis() / 1000L + clockOffsetSec;
    }

    private static Long signatureExpireServerTime(String raw) {
        if (raw == null || !raw.contains("SignatureExpire")) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("server time\\s+(\\d{9,12})")
                .matcher(raw);
        if (!m.find()) return null;
        try {
            return Long.parseLong(m.group(1));
        } catch (Exception e) {
            return null;
        }
    }

    private static String callOnce(String secretId, String secretKey, String action, String payload) throws Exception {
        long timestamp = nowSeconds();
        String date = utcDate(timestamp);
        String authorization = sign(secretId, secretKey, payload, timestamp, date);

        HttpURLConnection conn = (HttpURLConnection) new URL("https://" + HOST).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(60000);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("Host", HOST);
        conn.setRequestProperty("Authorization", authorization);
        conn.setRequestProperty("X-TC-Action", action);
        conn.setRequestProperty("X-TC-Version", VERSION);
        conn.setRequestProperty("X-TC-Timestamp", String.valueOf(timestamp));
        conn.setRequestProperty("X-TC-Region", REGION);
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        conn.setFixedLengthStreamingMode(bytes.length);
        conn.getOutputStream().write(bytes);

        int code = conn.getResponseCode();
        InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String text = readAll(in);
        conn.disconnect();
        if (text == null || text.isEmpty()) {
            throw new IllegalStateException("腾讯云没有返回内容，HTTP " + code);
        }
        return text;
    }

    private static Result parseGeneral(String raw) throws Exception {
        JSONObject response = responseOrThrow(raw);
        Result result = new Result(ACTION_GENERAL, null, response.optString("RequestId"));
        JSONArray arr = response.optJSONArray("TextDetections");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                result.lines.add(new Line(item.optString("DetectedText"), item.optInt("Confidence")));
            }
        }
        guessFields(result);
        return result;
    }

    private static Result parseTable(String raw) throws Exception {
        JSONObject response = responseOrThrow(raw);
        Result result = new Result(ACTION_TABLE, response.optString("Data", null), response.optString("RequestId"));
        JSONArray tables = response.optJSONArray("TableDetections");
        if (tables != null) {
            for (int t = 0; t < tables.length(); t++) {
                JSONObject table = tables.optJSONObject(t);
                if (table == null) continue;
                JSONArray cells = table.optJSONArray("Cells");
                if (cells == null) continue;
                for (int i = 0; i < cells.length(); i++) {
                    JSONObject cell = cells.optJSONObject(i);
                    if (cell == null) continue;
                    String text = cell.optString("Text", "").trim();
                    if (text.isEmpty()) continue;
                    int row = cell.optInt("RowTl");
                    int col = cell.optInt("ColTl");
                    result.lines.add(new Line("R" + (row + 1) + "C" + (col + 1) + "  " + text, cell.optInt("Confidence")));
                }
            }
        }
        guessFields(result);
        return result;
    }

    private static JSONObject responseOrThrow(String raw) throws Exception {
        JSONObject root = new JSONObject(raw);
        JSONObject response = root.optJSONObject("Response");
        if (response == null) throw new IllegalStateException("返回格式无法识别");
        JSONObject error = response.optJSONObject("Error");
        if (error != null) {
            String message = error.optString("Message", "识别失败");
            String code = error.optString("Code", "");
            throw new IllegalStateException(code.isEmpty() ? message : code + "：" + message);
        }
        return response;
    }

    /** 从识别文本里猜发票字段，只供本模块预览，不写入报销单。 */
    static void guessFields(Result result) {
        StringBuilder all = new StringBuilder();
        for (Line line : result.lines) {
            if (all.length() > 0) all.append('\n');
            all.append(line.text);
        }
        String text = all.toString();
        result.invoiceNo = firstGroup(text, "(?:发票号码|票据号码)[:：\\s]*([0-9]{8,20})");
        if (result.invoiceNo.isEmpty()) result.invoiceNo = firstGroup(text, "(?<![0-9])([0-9]{20})(?![0-9])");
        result.invoiceCode = firstGroup(text, "(?:发票代码)[:：\\s]*([0-9]{10,12})");
        result.issueDate = firstGroup(text, "((?:19|20)[0-9]{2}[年\\-/.][0-9]{1,2}[月\\-/.][0-9]{1,2}日?)");
        result.amount = firstGroup(text, "(?:价税合计|小写|金额|合计)[^0-9]{0,8}([0-9]+(?:\\.[0-9]{1,2})?)");
    }

    private static String firstGroup(String text, String regex) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1) : "";
    }

    private static String sign(String secretId, String secretKey, String payload, long timestamp, String date) throws Exception {
        String canonicalHeaders = "content-type:application/json; charset=utf-8\nhost:" + HOST + "\n";
        String signedHeaders = "content-type;host";
        String canonicalRequest = "POST\n/\n\n" + canonicalHeaders + "\n" + signedHeaders + "\n" + sha256Hex(payload);
        String credentialScope = date + "/" + SERVICE + "/tc3_request";
        String stringToSign = "TC3-HMAC-SHA256\n" + timestamp + "\n" + credentialScope + "\n" + sha256Hex(canonicalRequest);
        byte[] secretDate = hmac(("TC3" + secretKey).getBytes(StandardCharsets.UTF_8), date);
        byte[] secretService = hmac(secretDate, SERVICE);
        byte[] secretSigning = hmac(secretService, "tc3_request");
        String signature = hex(hmac(secretSigning, stringToSign));
        return "TC3-HMAC-SHA256 Credential=" + secretId + "/" + credentialScope
                + ", SignedHeaders=" + signedHeaders + ", Signature=" + signature;
    }

    private static String utcDate(long epochSeconds) {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        return fmt.format(new Date(epochSeconds * 1000L));
    }

    private static byte[] hmac(byte[] key, String msg) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(msg.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256Hex(String value) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return hex(md.digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    private static String hex(byte[] data) {
        StringBuilder sb = new StringBuilder(data.length * 2);
        for (byte b : data) sb.append(String.format(Locale.US, "%02x", b));
        return sb.toString();
    }

    private static String readAll(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) >= 0) bos.write(buf, 0, n);
        in.close();
        return bos.toString(StandardCharsets.UTF_8.name());
    }
}
