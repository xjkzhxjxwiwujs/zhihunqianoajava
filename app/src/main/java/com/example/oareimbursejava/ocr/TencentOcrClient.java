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
import java.util.List;
import java.util.Locale;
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

    private static String call(String secretId, String secretKey, String action, String payload) throws Exception {
        long timestamp = System.currentTimeMillis() / 1000L;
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
