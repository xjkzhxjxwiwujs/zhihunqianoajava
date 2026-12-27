package com.example.oareimbursejava.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import com.example.oareimbursejava.sign.SignatureCodec;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import android.os.Environment;

import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.model.Models.Assignee;
import com.example.oareimbursejava.model.Models.ClaimDetail;
import com.example.oareimbursejava.model.Models.ClaimRow;
import com.example.oareimbursejava.model.Models.DictItem;
import com.example.oareimbursejava.model.Models.ExpenseItem;
import com.example.oareimbursejava.model.Models.InvoiceItem;
import com.example.oareimbursejava.model.Models.LegItem;
import com.example.oareimbursejava.model.Models.NotifyItem;
import com.example.oareimbursejava.model.Models.OcrRecord;
import com.example.oareimbursejava.model.Models.OcrResultRow;
import com.example.oareimbursejava.model.Models.PersonItem;
import com.example.oareimbursejava.model.Models.ProjectItem;
import com.example.oareimbursejava.model.Models.TimelineNode;
import com.example.oareimbursejava.model.Models.TravelApplyBrief;
import com.example.oareimbursejava.model.Models.User;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 本地保存会话、单据、发票确认和多节点审批状态。 */
public class AppStore {

    private static final String PREFS = "oa_reimburse_java_prefs";
    private static final String KEY_SESSION = "zhx_session";
    private static final String KEY_SHARED = "zhx_shared_claims_v2";
    private static final String KEY_DETAILS = "zhx_claim_details_v1";
    private static final String KEY_PAYEE_PREFIX = "zhx_payee_";
    private static final String KEY_TOUR_PREFIX = "zhx_tour_v1_";
    private static final String KEY_NOTIFY = "zhx_user_notices_v1";
    private static final String KEY_OCR = "zhx_ocr_records_v1";
    private static final long BOARD_KEEP_MS = 3L * 24 * 60 * 60 * 1000;
    /** 课程测试阶段关闭发票占用查重，同一张样例票可以反复提交。正式演示时改回 true。 */
    public static final boolean CHECK_INVOICE_OCCUPY = false;

    private final Context ctx;
    private final SharedPreferences prefs;
    private final Object storeLock = new Object();
    private List<ClaimRow> sharedCache;
    private JSONObject detailsCache;

    public User user;
    public boolean mockMode = true;
    public String page = "dashboard";
    public String pbFilter = "current";
    public String mineTab = "all";
    public String mineKw = null;
    public String approvalTab = "todo";
    public String faTab = "all";
    public String faKw = "";
    public int pgMine = 1;
    public int pgAppr = 1;
    public int faPage = 1;
    public String noticeTab = "all";

    public List<ClaimRow> mineRows = new ArrayList<>();
    public List<ClaimRow> todoRows = new ArrayList<>();
    public List<ClaimRow> financeRows = new ArrayList<>();
    public List<NotifyItem> notifies = new ArrayList<>();

    public final List<ProjectItem> projects = Arrays.asList(
            new ProjectItem(1, "HX-2026-027", "智能传感网络校企联合项目"),
            new ProjectItem(2, "JX-2026-011", "新工科教学改革研究项目")
    );

    public final Map<String, List<DictItem>> dicts = new LinkedHashMap<>();

    public AppStore(Context context) {
        this.ctx = context.getApplicationContext();
        this.prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        dicts.put("PERSON_TYPE", Arrays.asList(
                new DictItem("PERSON_TYPE", "STAFF", "教师"),
                new DictItem("PERSON_TYPE", "STUDENT", "学生"),
                new DictItem("PERSON_TYPE", "GUEST", "校外人员")
        ));
        dicts.put("TRANSPORT", Arrays.asList(
                new DictItem("TRANSPORT", "HIGH_RAIL", "高铁/动车"),
                new DictItem("TRANSPORT", "TRAIN", "火车"),
                new DictItem("TRANSPORT", "PLANE", "飞机"),
                new DictItem("TRANSPORT", "SHIP", "轮船"),
                new DictItem("TRANSPORT", "OTHER", "其他")
        ));
        dicts.put("EXPENSE_TYPE", Arrays.asList(
                new DictItem("EXPENSE_TYPE", "TRANSPORT", "交通费"),
                new DictItem("EXPENSE_TYPE", "LODGING", "住宿费"),
                new DictItem("EXPENSE_TYPE", "SUBSIDY", "差旅补助"),
                new DictItem("EXPENSE_TYPE", "CONFERENCE", "会议费"),
                new DictItem("EXPENSE_TYPE", "OTHER", "其他")
        ));
        seedSharedData();
    }

    public void saveSession() {
        if (user == null) return;
        try {
            JSONObject o = new JSONObject();
            o.put("u", user.username);
            o.put("mode", mockMode ? "mock" : "server");
            prefs.edit().putString(KEY_SESSION, o.toString()).apply();
        } catch (Exception ignored) {}
    }

    public void clearSession() {
        prefs.edit().remove(KEY_SESSION).apply();
    }

    public boolean restoreSession() {
        String raw = prefs.getString(KEY_SESSION, null);
        if (raw == null) return false;
        try {
            JSONObject o = new JSONObject(raw);
            String u = o.optString("u", "");
            User found = Models.MOCK_USERS.get(u);
            if (found != null) {
                user = found;
                mockMode = true;
                loadMockData();
                return true;
            }
        } catch (Exception ignored) {}
        clearSession();
        return false;
    }

    public boolean hasSeenTour() {
        if (user == null) return true;
        return prefs.getBoolean(KEY_TOUR_PREFIX + user.username, false);
    }

    public void markTourSeen() {
        if (user == null) return;
        prefs.edit().putBoolean(KEY_TOUR_PREFIX + user.username, true).apply();
    }

    public String[] loadPayee() {
        if (user == null) return null;
        String raw = prefs.getString(KEY_PAYEE_PREFIX + user.username, null);
        if (raw == null) return null;
        try {
            JSONObject o = new JSONObject(raw);
            return new String[]{o.optString("bank", ""), o.optString("account", "")};
        } catch (Exception e) {
            return null;
        }
    }

    public void savePayee(String bank, String account) {
        if (user == null) return;
        if (bank != null && !bank.isEmpty() && account != null && account.matches("^\\d{19}$") && Models.luhnValid(account)) {
            try {
                JSONObject o = new JSONObject();
                o.put("bank", bank);
                o.put("account", account);
                prefs.edit().putString(KEY_PAYEE_PREFIX + user.username, o.toString()).apply();
            } catch (Exception ignored) {}
        }
    }

    public List<ClaimRow> readShared() {
        synchronized (storeLock) {
            if (sharedCache == null) sharedCache = parseSharedLocked();
            List<ClaimRow> copy = new ArrayList<>(sharedCache.size());
            for (ClaimRow r : sharedCache) copy.add(r.copy());
            return copy;
        }
    }

    public void writeShared(List<ClaimRow> list) {
        JSONArray arr = new JSONArray();
        for (ClaimRow r : list) arr.put(r.toJson());
        prefs.edit().putString(KEY_SHARED, arr.toString()).apply();
        synchronized (storeLock) {
            sharedCache = null;
        }
    }

    private List<ClaimRow> parseSharedLocked() {
        List<ClaimRow> list = new ArrayList<>();
        String raw = prefs.getString(KEY_SHARED, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                list.add(ClaimRow.fromJson(arr.getJSONObject(i)));
            }
        } catch (Exception ignored) {}
        return list;
    }

    public void upsertShared(ClaimRow row) {
        List<ClaimRow> list = readShared();
        int idx = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == row.id) { idx = i; break; }
        }
        if (idx >= 0) list.set(idx, row);
        else list.add(0, row);
        writeShared(list);
    }

    private void syncSharedByClaimNo(ClaimRow row) {
        if (row == null || row.claimNo == null || row.claimNo.isEmpty()) return;
        List<ClaimRow> list = readShared();
        boolean changed = false;
        for (int i = 0; i < list.size(); i++) {
            ClaimRow cur = list.get(i);
            if (cur.id == row.id) continue;
            if (!row.claimNo.equals(cur.claimNo)) continue;
            ClaimRow copy = row.copy();
            copy.id = cur.id;
            list.set(i, copy);
            changed = true;
        }
        if (changed) writeShared(list);
    }

    private JSONObject readDetailsMap() {
        synchronized (storeLock) {
            if (detailsCache == null) {
                try {
                    detailsCache = new JSONObject(prefs.getString(KEY_DETAILS, "{}"));
                } catch (Exception e) {
                    detailsCache = new JSONObject();
                }
            }
            return detailsCache;
        }
    }

    /* ---------------- OCR 识别记录 ---------------- */

    public void addOcrRecord(OcrRecord rec) {
        if (rec == null) return;
        if (rec.id <= 0) rec.id = System.currentTimeMillis();
        if (rec.createdAt == null || rec.createdAt.isEmpty()) rec.createdAt = Models.fmtNow();
        List<OcrRecord> list = readOcrRecords();
        list.add(0, rec);
        while (list.size() > 60) list.remove(list.size() - 1);
        JSONArray arr = new JSONArray();
        for (OcrRecord r : list) arr.put(r.toJson());
        prefs.edit().putString(KEY_OCR, arr.toString()).apply();
    }

    public List<OcrRecord> readOcrRecords() {
        List<OcrRecord> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_OCR, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) list.add(OcrRecord.fromJson(o));
            }
        } catch (Exception ignored) {}
        return list;
    }

    public void saveDetailExtra(long claimId, ClaimDetail detail) {
        synchronized (storeLock) {
            JSONObject map = readDetailsMap();
            try {
                map.put(String.valueOf(claimId), detail.toExtraJson());
                prefs.edit().putString(KEY_DETAILS, map.toString()).apply();
            } catch (Exception ignored) {}
        }
    }

    public JSONObject loadDetailExtra(long claimId) {
        JSONObject map = readDetailsMap();
        JSONObject hit = map.optJSONObject(String.valueOf(claimId));
        if (hit != null) return hit;
        ClaimRow row = findClaimRowRaw(claimId);
        if (row == null || row.claimNo == null || row.claimNo.isEmpty()) return null;
        for (ClaimRow other : readShared()) {
            if (other.id == claimId) continue;
            if (!row.claimNo.equals(other.claimNo)) continue;
            JSONObject sibling = map.optJSONObject(String.valueOf(other.id));
            if (sibling != null) return sibling;
        }
        return null;
    }

    private ClaimRow findClaimRowRaw(long id) {
        for (ClaimRow r : mineRows) if (r.id == id) return r;
        for (ClaimRow r : todoRows) if (r.id == id) return r;
        for (ClaimRow r : financeRows) if (r.id == id) return r;
        for (ClaimRow r : readShared()) if (r.id == id) return r;
        return null;
    }

    private boolean belongsToCurrentUser(ClaimRow r) {
        if (r == null || user == null) return false;
        if (user.username != null && user.username.equals(r.applicantUsername)) return true;
        boolean noUser = r.applicantUsername == null || r.applicantUsername.trim().isEmpty();
        return noUser && user.realName != null && user.realName.equals(r.applicantName);
    }

    private void fillApplicantIdentity(ClaimRow row) {
        if (row == null) return;
        if (row.applicantUsername != null && !row.applicantUsername.trim().isEmpty()) return;
        if (row.applicantName == null || row.applicantName.isEmpty()) return;
        for (User u : Models.MOCK_USERS.values()) {
            if (row.applicantName.equals(u.realName)) {
                row.applicantUsername = u.username;
                return;
            }
        }
    }

    private void saveDetailForClaimNo(ClaimRow row, ClaimDetail detail) {
        if (row == null || detail == null) return;
        saveDetailExtra(row.id, detail);
        if (row.claimNo == null || row.claimNo.isEmpty()) return;
        for (ClaimRow other : readShared()) {
            if (other.id == row.id) continue;
            if (!row.claimNo.equals(other.claimNo)) continue;
            saveDetailExtra(other.id, detail);
        }
    }

    private void clearStoreCache() {
        synchronized (storeLock) {
            sharedCache = null;
            detailsCache = null;
        }
    }

    private ClaimRow seedRow(long id, String no, String type, String typeLabel, String status, String node,
                             Double amt, String createdAt, String appName, String appUser,
                             String reason, String assigneeName, String assigneeUser, String sponsor, boolean timeout) {
        ClaimRow r = new ClaimRow();
        r.id = id;
        r.claimNo = no;
        r.claimType = type;
        r.typeLabel = typeLabel;
        r.status = status;
        r.currentNode = node;
        r.amount = "TRAVEL_APPLY".equals(type) ? null : amt;
        r.createdAt = createdAt;
        r.applicantName = appName;
        r.applicantUsername = appUser;
        r.reason = reason;
        r.currentAssigneeName = assigneeName;
        r.currentAssigneeUsername = assigneeUser;
        r.sponsor = sponsor == null ? "" : sponsor;
        r.timeout = timeout;
        return r;
    }

    public void seedSharedData() {
        if (readShared().isEmpty()) {
        List<ClaimRow> seed = Arrays.asList(
                seedRow(301001, "BX-2026-0921-001", "TRAVEL_CLAIM", "差旅报销", "APPROVING", "LEADER", 2346.80, "2026-09-21 09:12", "张同学", "zhang", "杭州学术年会差旅费报销（高铁+住宿+补助）", "李主任", "li", "", false),
                seedRow(301002, "SQ-2026-0915-001", "TRAVEL_APPLY", "出差申请", "APPROVED", null, 2800.0, "2026-09-15 14:30", "张同学", "zhang", "赴南京参加产学研合作调研", "", "", "", false),
                seedRow(301003, "BX-2026-0912-002", "TRAVEL_CLAIM", "差旅报销", "RETURNED", "LEADER", 890.0, "2026-09-12 16:20", "张同学", "zhang", "上海市内交通及住宿费报销（发票缺开票日期被退回）", "张同学", "zhang", "", false),
                seedRow(301004, "KY-2026-0920-001", "FUND", "科研/项目基金", "APPROVING", "TEACHER_SPONSOR", 15600.0, "2026-09-20 10:05", "张同学", "zhang", "智能传感项目实验耗材及测试费用", "王老师", "wang", "王老师（项目负责人）", false),
                seedRow(301005, "HD-2026-0916-002", "ACTIVITY", "学生活动/竞赛经费", "APPROVING", "TEACHER_SPONSOR", 3200.0, "2026-09-16 13:50", "张同学", "zhang", "全国大学生电子设计竞赛报名费及材料费", "王老师", "wang", "王老师（指导老师）", false),
                seedRow(301006, "BX-2026-0828-005", "TRAVEL_CLAIM", "差旅报销", "APPROVED", null, 4120.60, "2026-08-28 11:26", "张同学", "zhang", "暑期成都学科竞赛差旅报销", "", "", "", false),
                seedRow(301007, "CG-2026-0910-003", "PURCHASE", "大批物资采购", "REJECTED", "TEACHER_SPONSOR", 6800.0, "2026-09-10 15:08", "张同学", "zhang", "实验室示波器采购申请（超预算被驳回）", "张同学", "zhang", "王老师（项目负责人）", false),

                seedRow(302001, "BX-2026-0920-003", "TRAVEL_CLAIM", "差旅报销", "APPROVING", "LEADER", 4120.60, "2026-09-20 15:48", "王老师", "wang", "深圳智能传感项目联合攻关差旅费", "李主任", "li", "", true),
                seedRow(302002, "CG-2026-0919-001", "PURCHASE", "大批物资采购", "APPROVING", "LEADER", 28500.0, "2026-09-19 11:22", "王老师", "wang", "实验室服务器及网络设备集中采购", "李主任", "li", "", false),
                seedRow(302003, "HD-2026-0918-001", "ACTIVITY", "学生活动/竞赛经费", "APPROVING", "STUDENT_AFFAIR", 3200.0, "2026-09-18 09:15", "王老师", "wang", "全国大学生电子设计竞赛队伍集训经费", "李主任", "li", "", false),
                seedRow(302004, "BX-2026-0917-004", "TRAVEL_CLAIM", "差旅报销", "APPROVING", "FINANCE", 1289.0, "2026-09-17 13:40", "王老师", "wang", "市内教学调研交通费报销", "陈会计", "chen", "", true),
                seedRow(302005, "KY-2026-0914-002", "FUND", "科研/项目基金", "APPROVING", "COLLEGE", 32800.0, "2026-09-14 10:30", "王老师", "wang", "国家自然科学基金项目版面费与专利申请费", "周院长", "zhou", "", false),
                seedRow(302006, "SQ-2026-0913-002", "TRAVEL_APPLY", "出差申请", "APPROVED", null, 5600.0, "2026-09-13 09:00", "王老师", "wang", "赴苏州开展项目对接出差申请", "", "", "", false),
                seedRow(302007, "KY-2026-0909-004", "FUND", "科研/项目基金", "RETURNED", "COLLEGE", 9800.0, "2026-09-09 16:42", "王老师", "wang", "横向项目外协服务费（缺合同附件被退回）", "王老师", "wang", "", false)
        );
        List<ClaimRow> out = new ArrayList<>();
        for (ClaimRow r : seed) out.add(0, r);
        writeShared(out);
        }
        repairApprovingNodes();
        ensureInvoiceSampleClaims();
    }

    /** 审批中单据的当前节点必须落在该申请人的链路上，避免错派后直接办结。 */
    private void repairApprovingNodes() {
        List<ClaimRow> list = readShared();
        boolean changed = false;
        for (ClaimRow r : list) {
            fillApplicantIdentity(r);
            if (!"APPROVING".equals(r.status)) continue;
            List<String> chain = Models.claimChain(r);
            if (chain.isEmpty()) continue;
            String node = r.currentNode;
            if (node == null || !chain.contains(node)) {
                node = chain.get(0);
                r.currentNode = node;
                changed = true;
            }
            Assignee na = Models.NODE_ASSIGNEE.get(node);
            String curUser = r.currentAssigneeUsername == null ? "" : r.currentAssigneeUsername;
            String curName = r.currentAssigneeName == null ? "" : r.currentAssigneeName;
            if (na != null && (!na.username.equals(curUser) || !na.name.equals(curName))) {
                r.currentAssigneeUsername = na.username;
                r.currentAssigneeName = na.name;
                changed = true;
            }
        }
        if (changed) writeShared(list);
    }

    public void resetMockData() {
        prefs.edit().remove(KEY_SHARED).remove(KEY_DETAILS).remove(KEY_NOTIFY).apply();
        clearStoreCache();
        seedSharedData();
        if (user != null) loadMockData();
    }

    public void loadMockData() {
        if (user == null) return;
        repairApprovingNodes();
        boolean ap = user.isApprover();
        boolean fin = user.isFinance();
        String myName = user.realName;
        String me = user.username;

        List<ClaimRow> shared = readShared();
        List<ClaimRow> sharedTodos = new ArrayList<>();
        List<ClaimRow> sharedMine = new ArrayList<>();
        for (ClaimRow r : shared) {
            fillApplicantIdentity(r);
            if (me.equals(r.currentAssigneeUsername) && "APPROVING".equals(r.status)) {
                ClaimRow c = r.copy();
                String idStr = String.valueOf(r.id);
                String tail = idStr.length() > 5 ? idStr.substring(idStr.length() - 5) : idStr;
                c.todoId = Long.parseLong("9" + tail);
                sharedTodos.add(c);
            }
            if (belongsToCurrentUser(r)) {
                sharedMine.add(r.copy());
            }
        }

        todoRows = new ArrayList<>();
        if (ap && !fin) {
            ClaimRow t1 = seedRow(201, "SQ-2026-0921", "TRAVEL_APPLY", "出差申请", "APPROVING", "LEADER", 2800.0, "2026-09-20 08:42", "张同学", "zhang", "赴杭州参加全国高校电子信息学术年会", myName, me, "", false);
            t1.todoId = 501L;
            ClaimRow t2 = seedRow(202, "BX-2026-0919", "TRAVEL_CLAIM", "差旅报销", "APPROVING", "LEADER", 2346.80, "2026-09-19 16:05", "王老师", "wang", "南京产学研合作调研差旅费报销", myName, me, "", true);
            t2.todoId = 502L;
            todoRows.add(t1);
            todoRows.add(t2);
            todoRows.addAll(sharedTodos);
        }
        if (user.hasRole("COLLEGE")) {
            todoRows = new ArrayList<>();
            ClaimRow t3 = seedRow(203, "SQ-2026-0920", "TRAVEL_APPLY", "出差申请", "APPROVING", "COLLEGE", 4200.0, "2026-09-20 09:18", "王老师", "wang", "赴深圳开展智能传感项目联合攻关", myName, me, "", false);
            t3.todoId = 503L;
            todoRows.add(t3);
            todoRows.addAll(sharedTodos);
        }
        if (fin) {
            todoRows = new ArrayList<>();
            ClaimRow t4 = seedRow(204, "BX-2026-0918", "TRAVEL_CLAIM", "差旅报销", "APPROVING", "FINANCE", 3176.50, "2026-09-18 14:22", "张同学", "zhang", "杭州学术年会差旅费报销（高铁+住宿+补助）", myName, me, "", false);
            t4.todoId = 504L;
            ClaimRow t5 = seedRow(205, "BX-2026-0917", "TRAVEL_CLAIM", "差旅报销", "APPROVING", "FINANCE", 1289.00, "2026-09-17 10:36", "王老师", "wang", "市内教学调研交通费报销", myName, me, "", true);
            t5.todoId = 505L;
            todoRows.add(t4);
            todoRows.add(t5);
            todoRows.addAll(sharedTodos);
        }
        if (!sharedTodos.isEmpty() && !ap && !fin && !user.hasRole("COLLEGE")) {
            todoRows = new ArrayList<>(sharedTodos);
        }
        if (user.hasRole("ADMIN")) {
            Set<Long> have = new HashSet<>();
            for (ClaimRow r : todoRows) have.add(r.id);
            for (ClaimRow r : shared) {
                if (!"APPROVING".equals(r.status) || !"FINANCE".equals(r.currentNode)) continue;
                if (!have.add(r.id)) continue;
                ClaimRow c = r.copy();
                String idStr = String.valueOf(r.id);
                String tail = idStr.length() > 5 ? idStr.substring(idStr.length() - 5) : idStr;
                c.todoId = Long.parseLong("9" + tail);
                todoRows.add(c);
            }
        }
        // 已处理过的预设待办不再显示
        Set<Long> sharedIds = new HashSet<>();
        Map<Long, ClaimRow> sharedById = new LinkedHashMap<>();
        for (ClaimRow r : shared) {
            sharedIds.add(r.id);
            sharedById.put(r.id, r);
        }
        Iterator<ClaimRow> it = todoRows.iterator();
        Set<Long> seenTodoClaimIds = new HashSet<>();
        while (it.hasNext()) {
            ClaimRow r = it.next();
            ClaimRow ov = sharedById.get(r.id);
            if (ov != null && (!"APPROVING".equals(ov.status) || !me.equals(ov.currentAssigneeUsername))) {
                it.remove();
                continue;
            }
            if (!seenTodoClaimIds.add(r.id)) {
                it.remove();
            }
        }
        // 超时单置顶
        todoRows.sort((a, b) -> Boolean.compare(b.timeout, a.timeout));

        List<ClaimRow> presetMine = Arrays.asList(
                seedRow(101, "SQ-2026-0921", "TRAVEL_APPLY", "出差申请", "APPROVING", "LEADER", 2800.0, "2026-09-20 08:42", myName, me, "赴杭州参加全国高校电子信息学术年会", "李主任", "li", "", false),
                seedRow(102, "BX-2026-0918", "TRAVEL_CLAIM", "差旅报销", "APPROVING", fin ? "FINANCE" : "LEADER", 2346.80, "2026-09-18 14:22", myName, me, "杭州学术年会差旅费报销（高铁+住宿+补助）", fin ? myName : "李主任", fin ? me : "li", "", false),
                seedRow(103, "SQ-2026-0910", "TRAVEL_APPLY", "出差申请", "APPROVED", null, 1560.0, "2026-09-10 09:05", myName, me, "南京产学研合作调研出差申请", "", "", "", false),
                seedRow(104, "BX-2026-0908", "TRAVEL_CLAIM", "差旅报销", "RETURNED", "LEADER", 890.0, "2026-09-08 15:48", myName, me, "上海市内交通及住宿费报销", "李主任", "li", "", false),
                seedRow(105, "SQ-2026-0922", "TRAVEL_APPLY", "出差申请", "DRAFT", null, 3200.0, "2026-09-19 20:12", myName, me, "赴北京参加智能制造论坛（草稿）", "", "", "", false),
                seedRow(106, "BX-2026-0830", "TRAVEL_CLAIM", "差旅报销", "APPROVED", null, 4120.60, "2026-08-30 11:26", myName, me, "暑期科研合作单位差旅报销", "", "", "", false)
        );
        mineRows = new ArrayList<>();
        Set<Long> seenMine = new HashSet<>();
        Set<String> seenMineNos = new HashSet<>();
        Map<String, ClaimRow> sharedMineByNo = new LinkedHashMap<>();
        for (ClaimRow r : sharedMine) {
            mineRows.add(r);
            seenMine.add(r.id);
            if (r.claimNo != null && !r.claimNo.isEmpty()) {
                seenMineNos.add(r.claimNo);
                if (!sharedMineByNo.containsKey(r.claimNo)) sharedMineByNo.put(r.claimNo, r);
            }
        }
        for (ClaimRow r : presetMine) {
            if (seenMine.contains(r.id)) continue;
            ClaimRow ov = sharedById.get(r.id);
            if (ov == null && r.claimNo != null) ov = sharedMineByNo.get(r.claimNo);
            if (ov == null && r.claimNo != null) {
                for (ClaimRow s : shared) {
                    if (r.claimNo.equals(s.claimNo) && belongsToCurrentUser(s)) {
                        ov = s;
                        break;
                    }
                }
            }
            if (ov != null) {
                if (seenMine.contains(ov.id) || (ov.claimNo != null && seenMineNos.contains(ov.claimNo))) continue;
                ClaimRow row = ov.copy();
                mineRows.add(row);
                seenMine.add(row.id);
                if (row.claimNo != null && !row.claimNo.isEmpty()) seenMineNos.add(row.claimNo);
                continue;
            }
            if (r.claimNo != null && seenMineNos.contains(r.claimNo)) continue;
            mineRows.add(r);
            seenMine.add(r.id);
            if (r.claimNo != null && !r.claimNo.isEmpty()) seenMineNos.add(r.claimNo);
        }

        List<ClaimRow> presetFinance = Arrays.asList(
                seedRow(204, "BX-2026-0918", "TRAVEL_CLAIM", "差旅报销", "APPROVING", "FINANCE", 3176.50, "2026-09-18 14:22", "张同学", "zhang", "杭州学术年会差旅费报销", myName, me, "", false),
                seedRow(205, "BX-2026-0917", "TRAVEL_CLAIM", "差旅报销", "APPROVING", "FINANCE", 1289.00, "2026-09-17 10:36", "王老师", "wang", "市内教学调研交通费报销", myName, me, "", true),
                seedRow(206, "BX-2026-0915", "TRAVEL_CLAIM", "差旅报销", "APPROVED", null, 2560.00, "2026-09-15 09:50", "张同学", "zhang", "成都学科竞赛差旅报销", "", "", "", false),
                seedRow(207, "BX-2026-0912", "TRAVEL_CLAIM", "差旅报销", "APPROVED", null, 1843.30, "2026-09-12 16:14", "王老师", "wang", "苏州项目对接差旅报销", "", "", "", false),
                seedRow(208, "BX-2026-0905", "TRAVEL_CLAIM", "差旅报销", "RETURNED", "FINANCE", 760.00, "2026-09-05 13:30", "张同学", "zhang", "武汉学术交流交通费报销", "", "", "", false)
        );
        financeRows = new ArrayList<>();
        if (fin) {
            Set<Long> finIds = new HashSet<>();
            for (ClaimRow r : presetFinance) {
                ClaimRow ov = sharedById.get(r.id);
                financeRows.add(ov != null ? ov.copy() : r);
                finIds.add(r.id);
            }
            for (ClaimRow r : shared) {
                if (!"TRAVEL_APPLY".equals(r.claimType) && !finIds.contains(r.id)) {
                    ClaimRow c = r.copy();
                    if ("FINANCE".equals(c.currentNode)) c.currentAssigneeName = myName;
                    financeRows.add(c);
                }
            }
        }

        NotifyItem ann = new NotifyItem(9001, "【公告】国庆节前报销受理截止时间提醒",
                "9 月 29 日 17:00 前提交的单据可在节前完成审核，之后提交的顺延至节后处理。",
                false, "2026-09-19 10:00", "notice", null, null);
        notifies = new ArrayList<>();
        if (ap || !todoRows.isEmpty()) {
            notifies.add(ann);
            ClaimRow first = todoRows.isEmpty() ? null : todoRows.get(0);
            notifies.add(new NotifyItem(9002,
                    "您有新的待办审批：" + (first != null ? first.reason : "差旅单据"),
                    "申请人 " + (first != null ? first.applicantName : "") + " 提交的单据等待您审批，请及时处理。",
                    false, "2026-09-20 08:45", "todo-approval", "CLAIM", first != null ? first.id : null));
            notifies.add(new NotifyItem(9003,
                    "单据已超时提醒",
                    "有 1 笔待办超过处理时限，系统已自动催办，请优先处理。",
                    false, "2026-09-20 09:00", "todo-timeout", "CLAIM", null));
        } else {
            notifies.add(ann);
            notifies.add(new NotifyItem(9004,
                    "您的出差申请已提交，等待部门领导审批",
                    "SQ-2026-0921 赴杭州参加全国高校电子信息学术年会，当前节点：部门领导。",
                    false, "2026-09-20 08:43", "status", "CLAIM", 101L));
            notifies.add(new NotifyItem(9005,
                    "您的报销单已被退回",
                    "BX-2026-0908 住宿费发票缺少开票日期，请补充后重新提交。",
                    false, "2026-09-08 16:10", "status-return", "CLAIM", 104L));
            notifies.add(new NotifyItem(9006,
                    "报销审批已通过",
                    "SQ-2026-0910 南京产学研合作调研出差申请已审批完结。",
                    true, "2026-09-11 10:20", "status", "CLAIM", 103L));
        }
        List<NotifyItem> saved = loadUserNotices(me);
        for (int i = saved.size() - 1; i >= 0; i--) notifies.add(0, saved.get(i));
    }

    public boolean keepOnBoard(ClaimRow r) {
        if (r == null || !"APPROVED".equals(r.status)) return false;
        long doneAt = parseTime(r.completedAt);
        if (doneAt <= 0) doneAt = parseTime(r.createdAt);
        if (doneAt <= 0) return true;
        return System.currentTimeMillis() - doneAt <= BOARD_KEEP_MS;
    }

    public List<ClaimRow> recentCompletedForBoard() {
        List<ClaimRow> src = (user != null && user.isFinance()) ? financeRows : mineRows;
        List<ClaimRow> out = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (ClaimRow r : src) {
            if (!keepOnBoard(r) || !seen.add(r.id)) continue;
            out.add(r.copy());
        }
        out.sort((a, b) -> Long.compare(parseTime(b.completedAt), parseTime(a.completedAt)));
        return out;
    }

    public String takeCompletionPrompt() {
        if (user == null) return null;
        for (NotifyItem n : notifies) {
            if (!n.readFlag && "status-done".equals(n.eventKey)) {
                return n.title + "。" + n.content;
            }
        }
        return null;
    }

    public void persistNoticeReads() {
        if (user == null) return;
        List<NotifyItem> saved = loadUserNotices(user.username);
        if (saved.isEmpty()) return;
        Map<Long, Boolean> reads = new LinkedHashMap<>();
        for (NotifyItem n : notifies) reads.put(n.id, n.readFlag);
        for (NotifyItem n : saved) {
            Boolean flag = reads.get(n.id);
            if (flag != null) n.readFlag = flag;
        }
        writeUserNotices(user.username, saved);
    }

    private void pushUserNotice(String username, NotifyItem item) {
        if (username == null || username.isEmpty() || item == null) return;
        List<NotifyItem> saved = loadUserNotices(username);
        saved.add(0, item);
        writeUserNotices(username, saved);
    }

    private List<NotifyItem> loadUserNotices(String username) {
        List<NotifyItem> list = new ArrayList<>();
        if (username == null || username.isEmpty()) return list;
        try {
            JSONObject root = new JSONObject(prefs.getString(KEY_NOTIFY, "{}"));
            JSONArray arr = root.optJSONArray(username);
            if (arr == null) return list;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Long bizId = o.isNull("bizId") ? null : o.optLong("bizId");
                list.add(new NotifyItem(
                        o.optLong("id"),
                        o.optString("title", ""),
                        o.optString("content", ""),
                        o.optBoolean("readFlag", false),
                        o.optString("createdAt", ""),
                        o.optString("eventKey", "status-done"),
                        o.optString("bizType", "CLAIM"),
                        bizId));
            }
        } catch (Exception ignored) {}
        return list;
    }

    private void writeUserNotices(String username, List<NotifyItem> list) {
        try {
            JSONObject root = new JSONObject(prefs.getString(KEY_NOTIFY, "{}"));
            JSONArray arr = new JSONArray();
            for (NotifyItem n : list) {
                JSONObject o = new JSONObject();
                o.put("id", n.id);
                o.put("title", n.title == null ? "" : n.title);
                o.put("content", n.content == null ? "" : n.content);
                o.put("readFlag", n.readFlag);
                o.put("createdAt", n.createdAt == null ? "" : n.createdAt);
                o.put("eventKey", n.eventKey == null ? "" : n.eventKey);
                o.put("bizType", n.bizType == null ? "" : n.bizType);
                if (n.bizId != null) o.put("bizId", n.bizId);
                arr.put(o);
            }
            root.put(username, arr);
            prefs.edit().putString(KEY_NOTIFY, root.toString()).apply();
        } catch (Exception ignored) {}
    }

    private static long parseTime(String text) {
        if (text == null || text.trim().isEmpty()) return 0L;
        try {
            return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).parse(text.trim()).getTime();
        } catch (Exception e) {
            return 0L;
        }
    }

    public List<TravelApplyBrief> getApprovedApplies() {
        List<TravelApplyBrief> list = new ArrayList<>();
        list.add(new TravelApplyBrief(301, "SQ-2026-0910", "南京产学研合作调研出差申请", "APPROVED", "2026-09-14", "2026-09-16"));
        Set<String> seenNos = new HashSet<>();
        seenNos.add("SQ-2026-0910");
        for (ClaimRow r : mineRows) {
            if ("TRAVEL_APPLY".equals(r.claimType) && "APPROVED".equals(r.status) && !seenNos.contains(r.claimNo)) {
                JSONObject ex = loadDetailExtra(r.id);
                String sd = ex != null ? ex.optString("startDate", "2026-09-14") : "2026-09-14";
                String ed = ex != null ? ex.optString("endDate", "2026-09-16") : "2026-09-16";
                list.add(new TravelApplyBrief(r.id, r.claimNo, r.reason, r.status, sd, ed));
                seenNos.add(r.claimNo);
            }
        }
        return list;
    }

    public ClaimRow findClaimById(long id) {
        for (ClaimRow r : mineRows) if (r.id == id) return r;
        for (ClaimRow r : todoRows) if (r.id == id) return r;
        for (ClaimRow r : financeRows) if (r.id == id) return r;
        for (ClaimRow r : readShared()) if (r.id == id) return r;
        return null;
    }

    public ClaimRow findTodoByTodoId(long todoId) {
        for (ClaimRow r : todoRows) if (r.todoId != null && r.todoId == todoId) return r;
        return null;
    }

    /** 优先读取已提交明细；没有明细时用单据上的字段补全。 */
    public ClaimDetail buildDetail(ClaimRow r) {
        ClaimDetail d = new ClaimDetail();
        d.form = r.copy();
        boolean isApply = "TRAVEL_APPLY".equals(r.claimType);
        boolean isClaim = !isApply;
        String applicant = (r.applicantName != null && !r.applicantName.isEmpty())
                ? r.applicantName : (user != null ? user.realName : "");
        d.applicantName = applicant;

        JSONObject saved = loadDetailExtra(r.id);
        if (saved != null) {
            if (!saved.isNull("projectId")) d.projectId = saved.optLong("projectId");
            d.projectCode = saved.optString("projectCode", d.projectCode);
            d.projectName = saved.optString("projectName", d.projectName);
            d.startDate = saved.optString("startDate", d.startDate);
            d.endDate = saved.optString("endDate", d.endDate);
            d.remark = saved.optString("remark", d.remark);
            if (!saved.isNull("sourceApplyId")) d.sourceApplyId = saved.optLong("sourceApplyId");
            d.sourceApplyClaimNo = saved.optString("sourceApplyClaimNo", d.sourceApplyClaimNo);
            d.payeeBank = saved.optString("payeeBank", d.payeeBank);
            d.payeeAccount = saved.optString("payeeAccount", "");
            d.payeeAccountMasked = saved.optString("payeeAccountMasked", d.payeeAccountMasked);
            d.lastReturnComment = saved.optString("lastReturnComment", r.lastReturnComment);
            d.applicantSignature = saved.optString("applicantSignature", "");
            JSONArray signs = saved.optJSONArray("approvalSignatures");
            if (signs != null) d.approvalSignatures = signs;

            JSONArray pa = saved.optJSONArray("persons");
            if (pa != null) for (int i = 0; i < pa.length(); i++) d.persons.add(PersonItem.fromJson(pa.optJSONObject(i)));
            JSONArray la = saved.optJSONArray("legs");
            if (la != null) for (int i = 0; i < la.length(); i++) d.legs.add(LegItem.fromJson(la.optJSONObject(i)));
            JSONArray ea = saved.optJSONArray("expenses");
            if (ea != null) for (int i = 0; i < ea.length(); i++) d.expenses.add(ExpenseItem.fromJson(ea.optJSONObject(i)));
            JSONArray ia = saved.optJSONArray("invoices");
            if (ia != null) for (int i = 0; i < ia.length(); i++) d.invoices.add(InvoiceItem.fromJson(ia.optJSONObject(i)));
        }

        if (isApply && d.persons.isEmpty()) {
            d.persons.add(new PersonItem(null, applicant, "STAFF", true));
            d.persons.add(new PersonItem(null, "刘同学", "STUDENT", false));
        }
        if (isApply && d.legs.isEmpty()) {
            d.legs.add(new LegItem("湖州站", "杭州东站", "HIGH_RAIL", "2026-09-25"));
            d.legs.add(new LegItem("杭州东站", "湖州站", "HIGH_RAIL", "2026-09-27"));
        }
        String day = (r.createdAt != null && r.createdAt.length() >= 10) ? r.createdAt.substring(0, 10) : Models.todayStr();
        if (isClaim && d.expenses.isEmpty()) {
            double amt = r.amount == null ? 0 : r.amount;
            d.expenses.add(new ExpenseItem("TRANSPORT", day, Math.round(amt * 0.45 * 100.0) / 100.0, "高铁往返（二等座）"));
            d.expenses.add(new ExpenseItem("LODGING", day, Math.round(amt * 0.30 * 100.0) / 100.0, "协议酒店 2 晚"));
            d.expenses.add(new ExpenseItem("SUBSIDY", day, Math.round(amt * 0.25 * 100.0) / 100.0, "按出差天数计发"));
        }
        boolean atFin = "FINANCE".equals(r.currentNode) && isClaim;
        if (isClaim && d.invoices.isEmpty()) {
            InvoiceItem inv1 = new InvoiceItem();
            inv1.id = 8001; inv1.claimId = r.id; inv1.invoiceCode = "04400200"; inv1.invoiceNo = "044002000111";
            inv1.issueDate = day; inv1.amount = d.expenses.size() > 1 ? d.expenses.get(1).amount : r.amount;
            inv1.confirmStatus = atFin ? "PENDING" : "CONFIRMED"; inv1.verifyStatus = "SKIPPED";
            InvoiceItem inv2 = new InvoiceItem();
            inv2.id = 8002; inv2.claimId = r.id; inv2.invoiceCode = "01100200"; inv2.invoiceNo = "011002000456";
            inv2.issueDate = day; inv2.amount = !d.expenses.isEmpty() ? d.expenses.get(0).amount : r.amount;
            inv2.confirmStatus = atFin ? "PENDING" : "CONFIRMED"; inv2.verifyStatus = "SKIPPED";
            d.invoices.add(inv1);
            d.invoices.add(inv2);
        }

        if ("RETURNED".equals(r.status) && (d.lastReturnComment == null || d.lastReturnComment.isEmpty())) {
            d.lastReturnComment = "住宿费发票缺少开票日期，请补充后重新提交";
        }

        List<String> chain = Models.claimChain(r);
        int idx = r.currentNode != null ? chain.indexOf(r.currentNode) : -1;
        d.timeline.add(new TimelineNode("SUBMIT", "提交申请", applicant, r.createdAt, "DONE", ""));
        for (int i = 0; i < chain.size(); i++) {
            String node = chain.get(i);
            Assignee na = Models.NODE_ASSIGNEE.get(node);
            String label = Models.NODE_LABEL.getOrDefault(node, node);
            String assignee = na != null ? na.name : label;
            String state = "TODO";
            String actedAt = "";
            String comment = "";
            if ("APPROVED".equals(r.status)) {
                state = "DONE";
                actedAt = r.createdAt;
            } else if ("DRAFT".equals(r.status)) {
                state = "TODO";
            } else if (i < idx) {
                state = "DONE";
                actedAt = r.createdAt;
            } else if (i == idx) {
                if ("RETURNED".equals(r.status)) {
                    state = "RETURN";
                    actedAt = r.createdAt;
                    comment = (d.lastReturnComment != null && !d.lastReturnComment.isEmpty())
                            ? d.lastReturnComment : "材料不齐全，请按要求补充后重新提交";
                } else if ("REJECTED".equals(r.status)) {
                    state = "REJECT";
                    actedAt = r.createdAt;
                    comment = (d.lastReturnComment != null && !d.lastReturnComment.isEmpty())
                            ? d.lastReturnComment : "不符合报销规定，已驳回";
                } else {
                    state = "ACTIVE";
                }
                if (r.currentAssigneeName != null && !r.currentAssigneeName.isEmpty()) {
                    assignee = r.currentAssigneeName;
                }
            }
            TimelineNode timelineNode = new TimelineNode(node, label, assignee, actedAt, state, comment);
            timelineNode.signatureImage = signatureForNode(d.approvalSignatures, node);
            d.timeline.add(timelineNode);
        }
        return d;
    }

    private static String signatureForNode(JSONArray signs, String node) {
        if (signs == null || node == null) return "";
        for (int i = signs.length() - 1; i >= 0; i--) {
            JSONObject item = signs.optJSONObject(i);
            if (item != null && node.equals(item.optString("node"))) {
                return item.optString("image", "");
            }
        }
        return "";
    }

    public String dictLabel(String type, String code) {
        if (code == null) return "";
        List<DictItem> list = dicts.get(type);
        if (list != null) {
            for (DictItem d : list) {
                if (code.equals(d.dictCode) || code.equals(d.dictLabel)) return d.dictLabel;
            }
        }
        return code;
    }

    public ClaimRow saveOrSubmitClaim(boolean asDraft, Long editId, String claimType, String reason,
                                      Long projectId, String startDate, String endDate, String remark,
                                      Long sourceApplyId, String payeeBank, String payeeAccount,
                                      List<PersonItem> persons, List<LegItem> legs,
                                      List<ExpenseItem> expenses, List<InvoiceItem> invoices,
                                      String applicantSignature) {
        boolean isApply = "TRAVEL_APPLY".equals(claimType);
        long id = (editId != null && editId > 0) ? editId : (System.currentTimeMillis() % 900000L + 100000L);
        ClaimRow existing = findClaimById(id);

        String prefix = isApply ? "SQ-" : "FUND".equals(claimType) ? "KY-" : "PURCHASE".equals(claimType) ? "CG-" : "ACTIVITY".equals(claimType) ? "HD-" : "BX-";
        String year = Models.todayStr().substring(0, 4);
        String tail = String.valueOf(System.currentTimeMillis());
        tail = tail.substring(Math.max(0, tail.length() - 4));
        String claimNo = (existing != null && existing.claimNo != null && !existing.claimNo.isEmpty())
                ? existing.claimNo : (prefix + year + "-" + tail);

        double total = 0;
        if (!isApply && expenses != null) {
            for (ExpenseItem e : expenses) if (e.amount != null) total += e.amount;
        }
        Assignee assignee = Models.nextAssignee(claimType, user != null ? user.identity : "teacher");

        ClaimRow row = new ClaimRow();
        row.id = id;
        row.claimNo = claimNo;
        row.claimType = claimType;
        row.typeLabel = Models.CLAIM_TYPE_LABEL.getOrDefault(claimType, claimType);
        row.status = asDraft ? "DRAFT" : "APPROVING";
        row.currentNode = asDraft ? null : assignee.node;
        row.amount = isApply ? null : Math.round(total * 100.0) / 100.0;
        row.createdAt = Models.fmtNow();
        row.applicantName = user != null ? user.realName : "";
        row.applicantUsername = user != null ? user.username : "";
        row.reason = (reason != null && !reason.trim().isEmpty()) ? reason.trim() : "新建报销单";
        row.currentAssigneeName = asDraft ? "" : assignee.name;
        row.currentAssigneeUsername = asDraft ? "" : assignee.username;
        row.version = existing != null ? existing.version + 1 : 1;

        upsertShared(row);

        ClaimDetail detail = new ClaimDetail();
        JSONObject previous = loadDetailExtra(id);
        if (previous != null) {
            JSONArray oldSigns = previous.optJSONArray("approvalSignatures");
            if (oldSigns != null) detail.approvalSignatures = oldSigns;
        }
        detail.form = row;
        detail.applicantName = row.applicantName;
        detail.applicantSignature = applicantSignature == null ? "" : applicantSignature;
        detail.projectId = projectId;
        if (projectId != null) {
            for (ProjectItem p : projects) {
                if (p.id == projectId) {
                    detail.projectCode = p.code;
                    detail.projectName = p.name;
                }
            }
        }
        detail.startDate = startDate == null ? "" : startDate;
        detail.endDate = endDate == null ? "" : endDate;
        detail.remark = remark == null ? "" : remark;
        detail.sourceApplyId = sourceApplyId;
        if (sourceApplyId != null) {
            for (TravelApplyBrief a : getApprovedApplies()) {
                if (a.id == sourceApplyId) detail.sourceApplyClaimNo = a.claimNo;
            }
        }
        detail.payeeBank = payeeBank == null ? "" : payeeBank;
        detail.payeeAccount = payeeAccount == null ? "" : payeeAccount;
        if (payeeAccount != null && payeeAccount.length() >= 4) {
            detail.payeeAccountMasked = "**** " + payeeAccount.substring(payeeAccount.length() - 4);
        }
        if (persons != null) detail.persons.addAll(persons);
        if (legs != null) detail.legs.addAll(legs);
        if (expenses != null) detail.expenses.addAll(expenses);
        if (invoices != null) {
            long seq = 1;
            for (InvoiceItem inv : invoices) {
                inv.claimId = id;
                if (inv.id <= 0) inv.id = System.currentTimeMillis() + (seq++);
                inv.confirmStatus = "PENDING";
                detail.invoices.add(inv);
            }
        }
        saveDetailExtra(id, detail);

        if (!asDraft && !isApply) {
            savePayee(payeeBank, payeeAccount);
        }

        loadMockData();
        if (!asDraft) {
            notifies.add(0, new NotifyItem(System.currentTimeMillis(),
                    "提交成功：等待" + assignee.name + "审批",
                    claimNo + " " + row.reason,
                    false, Models.fmtNow(), "status", "CLAIM", row.id));
        }
        return row;
    }

    public String confirmInvoice(long claimId, long invoiceId) {
        ClaimRow row = findClaimById(claimId);
        if (row == null) return "单据不存在";
        ClaimDetail d = buildDetail(row);
        for (InvoiceItem inv : d.invoices) {
            if (inv.id == invoiceId) {
                inv.confirmStatus = "CONFIRMED";
                break;
            }
        }
        saveDetailExtra(claimId, d);
        return "发票已确认占用";
    }

    /** 撤销占用：财务点错了能改回来。 */
    public String unconfirmInvoice(long claimId, long invoiceId) {
        ClaimRow row = findClaimById(claimId);
        if (row == null) return "单据不存在";
        ClaimDetail d = buildDetail(row);
        for (InvoiceItem inv : d.invoices) {
            if (inv.id == invoiceId) {
                inv.confirmStatus = "PENDING";
                break;
            }
        }
        saveDetailExtra(claimId, d);
        return "已撤销占用，发票回到未占用状态";
    }

    public static final class InvoiceHit {
        public final long claimId;
        public final String claimNo;
        public final String status;
        public final String applicant;

        public InvoiceHit(long claimId, String claimNo, String status, String applicant) {
            this.claimId = claimId;
            this.claimNo = claimNo == null ? "" : claimNo;
            this.status = status == null ? "" : status;
            this.applicant = applicant == null ? "" : applicant;
        }

        public String describe() {
            return claimNo + "（" + applicant + "，" + Models.statusOf(status).label + "）";
        }
    }

    /**
     * 跨单据查重：同一「发票号码」是否已经被别的单据占用。
     * 只检查真实提交过明细的单据，种子数据的补全发票不参与，避免误判。
     */
    public InvoiceHit findInvoiceOwner(String invoiceCode, String invoiceNo, long excludeClaimId) {
        if (!CHECK_INVOICE_OCCUPY) return null;
        String number = invoiceNo == null ? "" : invoiceNo.trim();
        if (number.isEmpty()) return null;
        String code = invoiceCode == null ? "" : invoiceCode.trim();
        for (ClaimRow r : readShared()) {
            if (r.id == excludeClaimId) continue;
            JSONObject extra = loadDetailExtra(r.id);
            if (extra == null) continue;
            JSONArray arr = extra.optJSONArray("invoices");
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                InvoiceItem inv = InvoiceItem.fromJson(o);
                if (!number.equals(inv.invoiceNo == null ? "" : inv.invoiceNo.trim())) continue;
                String ic = inv.invoiceCode == null ? "" : inv.invoiceCode.trim();
                if (!code.isEmpty() && !ic.isEmpty() && !code.equals(ic)) continue;
                return new InvoiceHit(r.id, r.claimNo, r.status, r.applicantName);
            }
        }
        return null;
    }

    /** 发票验真结果回写。 */
    public String markInvoiceVerified(long claimId, long invoiceId, boolean pass, String message) {
        ClaimRow row = findClaimById(claimId);
        if (row == null) return "单据不存在";
        ClaimDetail d = buildDetail(row);
        for (InvoiceItem inv : d.invoices) {
            if (inv.id == invoiceId) {
                inv.verifyStatus = pass ? "SUCCESS" : "FAILED";
                inv.verifyMessage = message == null ? "" : message;
                saveDetailExtra(claimId, d);
                return inv.verifyStatus;
            }
        }
        return "发票不存在";
    }

    /**
     * 完整审批流转：
     * - pass: 财务节点先校验发票是否全部确认占用；中间节点自动流转至审批链下一节点并分配给下一审批人，末节点办结（APPROVED）。
     * - return / reject: 必须填写意见，单据标记 RETURNED / REJECTED 并保存退回意见，申请人可见并可继续编辑重提。
     */
    public static class DecideResult {
        public final boolean ok;
        public final String message;
        public DecideResult(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }
    }

    public DecideResult decide(long todoId, String action, String comment) {
        return decide(todoId, action, comment, "");
    }

    public DecideResult decide(long todoId, String action, String comment, String signaturePng) {
        if (("return".equals(action) || "reject".equals(action)) && (comment == null || comment.trim().isEmpty())) {
            return new DecideResult(false, "退回 / 驳回必须填写审批意见");
        }
        if ("pass".equals(action) && (signaturePng == null || signaturePng.trim().isEmpty())) {
            return new DecideResult(false, "确认通过前请先完成手写签名");
        }
        ClaimRow todo = findTodoByTodoId(todoId);
        if (todo == null) return new DecideResult(false, "待办不存在");
        fillApplicantIdentity(todo);
        boolean assigneeOk = user != null && user.username.equals(todo.currentAssigneeUsername);
        boolean adminFinance = user != null && user.hasRole("ADMIN") && "FINANCE".equals(todo.currentNode);
        if (!assigneeOk && !adminFinance) {
            return new DecideResult(false, "当前账号不是该节点审批人");
        }

        ClaimDetail detail = buildDetail(todo);
        boolean isFinNode = "FINANCE".equals(todo.currentNode) && user != null && user.isFinance() && !"TRAVEL_APPLY".equals(todo.claimType);

        if (CHECK_INVOICE_OCCUPY && "pass".equals(action) && isFinNode) {
            for (InvoiceItem inv : detail.invoices) {
                if (!"CONFIRMED".equals(inv.confirmStatus)) {
                    return new DecideResult(false, "财务节点通过前，请先逐张点击「确认占用」所有发票");
                }
            }
        }

        ClaimRow updated = todo.copy();
        updated.todoId = null;
        String toastMsg;
        if ("pass".equals(action)) {
            List<String> chain = Models.claimChain(updated);
            int idx = updated.currentNode != null ? chain.indexOf(updated.currentNode) : -1;
            if (idx < 0) {
                return new DecideResult(false, "当前节点不在审批链路中，请重置演示数据后重试");
            }
            if (idx < chain.size() - 1) {
                String nextNode = chain.get(idx + 1);
                Assignee na = Models.NODE_ASSIGNEE.get(nextNode);
                updated.status = "APPROVING";
                updated.currentNode = nextNode;
                updated.currentAssigneeName = na != null ? na.name : Models.NODE_LABEL.getOrDefault(nextNode, nextNode);
                updated.currentAssigneeUsername = na != null ? na.username : "";
                updated.timeout = false;
                toastMsg = "已通过，单据已流转至下一节点：" + Models.NODE_LABEL.getOrDefault(nextNode, nextNode) + "（" + updated.currentAssigneeName + "）";
            } else {
                updated.status = "APPROVED";
                updated.currentNode = null;
                updated.currentAssigneeName = "";
                updated.currentAssigneeUsername = "";
                updated.timeout = false;
                updated.completedAt = Models.fmtNow();
                toastMsg = "已通过，单据已审批办结（演示模式）";
            }
            try {
                JSONObject sign = new JSONObject();
                sign.put("node", todo.currentNode == null ? "" : todo.currentNode);
                sign.put("name", user != null ? user.realName : "");
                sign.put("username", user != null ? user.username : "");
                sign.put("signedAt", Models.fmtNow());
                sign.put("image", signaturePng);
                detail.approvalSignatures.put(sign);
            } catch (Exception ignored) {}
            fillApplicantIdentity(updated);
            upsertShared(updated);
            syncSharedByClaimNo(updated);
            saveDetailForClaimNo(updated, detail);
            loadMockData();
            notifies.add(0, new NotifyItem(System.currentTimeMillis(), "待办已处理：通过",
                    updated.claimNo + " " + updated.reason, true, Models.fmtNow(), "notice", null, null));
            if ("APPROVED".equals(updated.status)) {
                NotifyItem done = new NotifyItem(System.currentTimeMillis() + 1, "报销已办结",
                        updated.claimNo + " " + updated.reason + " 已办结，并归入我的单据。",
                        false, Models.fmtNow(), "status-done", "CLAIM", updated.id);
                pushUserNotice(updated.applicantUsername, done);
            }
        } else {
            String st = "return".equals(action) ? "RETURNED" : "REJECTED";
            updated.status = st;
            updated.currentAssigneeName = updated.applicantName;
            updated.currentAssigneeUsername = "";
            updated.lastReturnComment = comment.trim();
            updated.timeout = false;
            detail.lastReturnComment = comment.trim();
            fillApplicantIdentity(updated);
            upsertShared(updated);
            syncSharedByClaimNo(updated);
            saveDetailForClaimNo(updated, detail);
            loadMockData();
            notifies.add(0, new NotifyItem(System.currentTimeMillis(),
                    "return".equals(action) ? "已退回申请人" : "已驳回",
                    updated.claimNo + " " + comment.trim(), true, Models.fmtNow(), "notice", null, null));
            toastMsg = "return".equals(action) ? "已退回，申请人可修改后重提（演示模式）" : "已驳回（演示模式）";
        }
        return new DecideResult(true, toastMsg);
    }

    public List<OcrResultRow> loadOcrDebugRows() {
        return Arrays.asList(
                new OcrResultRow("ATT-20260918-001", "腾讯云(预留)", "FAILED", "—", null, "腾讯云接口未接通，识别入队后失败（mock）", "2026-09-18 14:22:10"),
                new OcrResultRow("ATT-20260918-002", "腾讯云(预留)", "FAILED", "—", null, "腾讯云接口未接通，识别入队后失败（mock）", "2026-09-18 11:08:45"),
                new OcrResultRow("ATT-20260917-009", "腾讯云(预留)", "SUCCESS", "044002000111", 326.50, "", "2026-09-17 16:40:02"),
                new OcrResultRow("ATT-20260917-005", "腾讯云(预留)", "FAILED", "—", null, "图片清晰度不足，无法识别发票代码（mock）", "2026-09-17 09:15:33"),
                new OcrResultRow("ATT-20260916-012", "腾讯云(预留)", "PENDING", "—", null, "", "2026-09-16 17:55:21")
        );
    }

    private File exportDir() {
        File dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
        if (dir == null) dir = ctx.getFilesDir();
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public File exportFinance(String fmt) throws Exception {
        String name;
        String content;
        if ("json".equals(fmt)) {
            name = "差旅报销台账.json";
            JSONArray arr = new JSONArray();
            for (ClaimRow r : financeRows) arr.put(r.toJson());
            content = arr.toString(2);
        } else if ("csv".equals(fmt)) {
            name = "差旅报销台账.csv";
            StringBuilder sb = new StringBuilder("\uFEFF");
            sb.append("\"单号\",\"类型\",\"事由\",\"申请人\",\"金额\",\"状态\",\"提交时间\"\r\n");
            for (ClaimRow r : financeRows) {
                String[] cols = {
                        r.claimNo, r.typeLabel, r.reason, r.applicantName,
                        r.amount == null ? "" : String.format(Locale.CHINA, "%.2f", r.amount),
                        Models.statusOf(r.status).label, r.createdAt
                };
                for (int i = 0; i < cols.length; i++) {
                    if (i > 0) sb.append(',');
                    String v = cols[i] == null ? "" : cols[i].replace("\"", "\"\"");
                    sb.append('"').append(v).append('"');
                }
                sb.append("\r\n");
            }
            content = sb.toString();
        } else {
            name = "差旅报销台账.xls";
            StringBuilder sb = new StringBuilder();
            sb.append("<html xmlns:x=\"urn:schemas-microsoft-com:office:excel\"><head><meta charset=\"utf-8\"></head><body><table border=\"1\">");
            sb.append("<thead><tr><th>单号</th><th>类型</th><th>事由</th><th>申请人</th><th>金额</th><th>状态</th><th>提交时间</th></tr></thead><tbody>");
            for (ClaimRow r : financeRows) {
                sb.append("<tr><td>").append(r.claimNo).append("</td><td>").append(r.typeLabel)
                        .append("</td><td>").append(r.reason).append("</td><td>").append(r.applicantName)
                        .append("</td><td>").append(r.amount == null ? "—" : String.format(Locale.CHINA, "%.2f", r.amount))
                        .append("</td><td>").append(Models.statusOf(r.status).label)
                        .append("</td><td>").append(r.createdAt).append("</td></tr>");
            }
            sb.append("</tbody></table></body></html>");
            content = sb.toString();
        }
        File f = new File(exportDir(), name);
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        }
        return f;
    }

    public File exportFormJson(String filename, String jsonText) throws Exception {
        File f = new File(exportDir(), filename);
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(jsonText.getBytes(StandardCharsets.UTF_8));
        }
        return f;
    }

    public File exportClaimPdf(long claimId) throws Exception {
        ClaimRow row = findClaimById(claimId);
        if (row == null) throw new IllegalArgumentException("找不到报销单 #" + claimId);
        ClaimDetail d = buildDetail(row);

        PdfDocument doc = new PdfDocument();
        Paint titleP = new Paint(Paint.ANTI_ALIAS_FLAG);
        titleP.setColor(Models.PRIMARY);
        titleP.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        titleP.setTextSize(20);

        Paint subP = new Paint(Paint.ANTI_ALIAS_FLAG);
        subP.setColor(Models.INK_2);
        subP.setTextSize(10);

        Paint labelP = new Paint(Paint.ANTI_ALIAS_FLAG);
        labelP.setColor(Models.INK_2);
        labelP.setTypeface(Typeface.DEFAULT_BOLD);
        labelP.setTextSize(11);

        Paint valP = new Paint(Paint.ANTI_ALIAS_FLAG);
        valP.setColor(Models.INK);
        valP.setTextSize(11);

        Paint lineP = new Paint(Paint.ANTI_ALIAS_FLAG);
        lineP.setColor(Models.PRIMARY);
        lineP.setStrokeWidth(2);

        Paint gridP = new Paint(Paint.ANTI_ALIAS_FLAG);
        gridP.setColor(Models.LINE);
        gridP.setStyle(Paint.Style.STROKE);
        gridP.setStrokeWidth(1);

        PdfPageCursor cur = startPdfPage(doc, 1, subP);
        Canvas c = cur.canvas;
        int y = 56;
        c.drawText("校园智能报销审批平台 · 报销单", 48, y, titleP);
        valP.setColor(Models.PRIMARY);
        c.drawText("[" + Models.statusOf(row.status).label + "]", 470, y, valP);
        valP.setColor(Models.INK);
        y += 18;
        c.drawText("CAMPUS REIMBURSEMENT FORM", 48, y, subP);
        y += 12;
        c.drawLine(48, y, 547, y, lineP);
        y += 26;

        String[][] fields = {
                {"单据编号", row.claimNo, "报销类型", row.typeLabel},
                {"申请人", row.applicantName, "提交时间", Models.fmtTime(row.createdAt)},
                {"报销事由", row.reason, "报销金额", row.amount != null ? Models.money(row.amount) : "—"}
        };
        for (String[] f : fields) {
            c.drawRect(48, y - 16, 547, y + 12, gridP);
            c.drawText(f[0], 56, y, labelP);
            c.drawText(clipPdf(f[1], 16), 130, y, valP);
            c.drawText(f[2], 320, y, labelP);
            c.drawText(clipPdf(f[3], 16), 395, y, valP);
            y += 28;
        }

        y += 18;
        titleP.setTextSize(14);
        c.drawText("审批进度", 48, y, titleP);
        y += 22;
        for (TimelineNode n : d.timeline) {
            if (y > 760) {
                finishPdfPage(doc, cur, subP);
                cur = startPdfPage(doc, cur.pageNo + 1, subP);
                c = cur.canvas;
                y = 56;
            }
            String stateText = "DONE".equals(n.state) ? "✓" : "ACTIVE".equals(n.state) ? "●" : ("RETURN".equals(n.state) || "REJECT".equals(n.state)) ? "×" : "○";
            c.drawText(stateText + "  " + n.nodeName + "  —  " + n.assigneeName + (n.actedAt.isEmpty() ? "" : "  (" + Models.fmtTime(n.actedAt) + ")"), 56, y, valP);
            y += 20;
            if (!n.comment.isEmpty()) {
                c.drawText("    意见：" + n.comment, 56, y, subP);
                y += 16;
            }
        }

        Bitmap applicantSign = SignatureCodec.fromBase64(d.applicantSignature);
        if (applicantSign != null) {
            if (y > 700) {
                finishPdfPage(doc, cur, subP);
                cur = startPdfPage(doc, cur.pageNo + 1, subP);
                c = cur.canvas;
                y = 56;
            }
            y += 8;
            c.drawText("申请人签名", 48, y, labelP);
            y += 8;
            c.drawBitmap(applicantSign, null, new RectF(48, y, 220, y + 56), null);
            applicantSign.recycle();
            y += 68;
        }

        if (!"TRAVEL_APPLY".equals(row.claimType)) {
            if (y > 700) {
                finishPdfPage(doc, cur, subP);
                cur = startPdfPage(doc, cur.pageNo + 1, subP);
                c = cur.canvas;
                y = 56;
            } else {
                y += 10;
            }
            titleP.setTextSize(14);
            c.drawText("发票 / 票据（含二维码）", 48, y, titleP);
            y += 18;
            c.drawText("共 " + d.invoices.size() + " 张。二维码优先使用票面原始串，没有扫码记录时按票号要素生成。", 48, y, subP);
            y += 16;

            if (d.invoices.isEmpty()) {
                c.drawText("本单暂无发票。", 56, y, valP);
            } else {
                for (int i = 0; i < d.invoices.size(); i++) {
                    InvoiceItem inv = d.invoices.get(i);
                    Bitmap qr = encodeQrBitmap(invoiceQrPayload(inv), 220);
                    Bitmap thumb = decodeInvoiceThumb(inv.filePath);
                    int blockH = 168 + (thumb != null ? 150 : 0);
                    if (y + blockH > 780) {
                        finishPdfPage(doc, cur, subP);
                        cur = startPdfPage(doc, cur.pageNo + 1, subP);
                        c = cur.canvas;
                        y = 56;
                        titleP.setTextSize(14);
                        c.drawText("发票 / 票据（续）", 48, y, titleP);
                        y += 22;
                    }

                    c.drawRect(48, y - 12, 547, y + blockH - 20, gridP);
                    String head = "第 " + (i + 1) + " 张  " + (inv.fileName == null || inv.fileName.isEmpty() ? "发票" : inv.fileName);
                    c.drawText(clipPdf(head, 42), 56, y + 4, labelP);
                    y += 22;
                    c.drawText("票种：" + emptyDash(inv.typeLabel.isEmpty() ? inv.invoiceType : inv.typeLabel), 56, y, valP);
                    y += 16;
                    c.drawText("发票号码：" + emptyDash(inv.invoiceNo), 56, y, valP);
                    y += 16;
                    c.drawText("发票代码：" + emptyDash(inv.invoiceCode), 56, y, valP);
                    y += 16;
                    c.drawText("开票日期：" + emptyDash(inv.issueDate), 56, y, valP);
                    y += 16;
                    c.drawText("价税合计：" + (inv.amount == null ? "—" : Models.money(inv.amount)), 56, y, valP);
                    y += 16;
                    String taxLine = "税额：" + (inv.taxAmount == null ? "—" : Models.money(inv.taxAmount))
                            + "    不含税：" + (inv.pretaxAmount == null ? "—" : Models.money(inv.pretaxAmount));
                    c.drawText(taxLine, 56, y, valP);
                    y += 16;
                    c.drawText("销方：" + emptyDash(inv.sellerName), 56, y, valP);
                    y += 16;
                    String verify = "SUCCESS".equals(inv.verifyStatus) ? "已通过"
                            : "FAILED".equals(inv.verifyStatus) ? "未通过" : "未验真";
                    String occupy = "CONFIRMED".equals(inv.confirmStatus) ? "已占用" : "未占用";
                    c.drawText("验真：" + verify + "    占用：" + occupy, 56, y, valP);

                    if (qr != null) {
                        c.drawBitmap(qr, null, new RectF(400, y - 118, 532, y + 14), null);
                        c.drawText("扫码核验", 430, y + 28, subP);
                        qr.recycle();
                    } else {
                        c.drawText("无二维码", 430, y - 40, subP);
                    }
                    y += 36;

                    if (thumb != null) {
                        c.drawText("票据影像", 56, y, labelP);
                        y += 8;
                        c.drawBitmap(thumb, null, new RectF(56, y, 300, y + 120), null);
                        thumb.recycle();
                        y += 132;
                    } else if (inv.fileName != null && !inv.fileName.isEmpty()) {
                        c.drawText("附件：" + clipPdf(inv.fileName, 40)
                                + (inv.filePath == null || inv.filePath.isEmpty() ? "（未保存影像）" : ""), 56, y, subP);
                        y += 18;
                    }
                    y += 16;
                }
            }
        }

        finishPdfPage(doc, cur, subP);

        File out = new File(exportDir(), "报销单_" + row.claimNo + ".pdf");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            doc.writeTo(fos);
        } finally {
            doc.close();
        }
        return out;
    }

    private static final class PdfPageCursor {
        final PdfDocument.Page page;
        final Canvas canvas;
        final int pageNo;

        PdfPageCursor(PdfDocument.Page page, Canvas canvas, int pageNo) {
            this.page = page;
            this.canvas = canvas;
            this.pageNo = pageNo;
        }
    }

    private PdfPageCursor startPdfPage(PdfDocument doc, int pageNo, Paint subP) {
        PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(595, 842, pageNo).create();
        PdfDocument.Page page = doc.startPage(info);
        return new PdfPageCursor(page, page.getCanvas(), pageNo);
    }

    private void finishPdfPage(PdfDocument doc, PdfPageCursor cur, Paint subP) {
        cur.canvas.drawText("本单据由校园智能报销审批平台生成 · 打印时间 " + Models.fmtNow()
                + " · 第 " + cur.pageNo + " 页", 110, 800, subP);
        doc.finishPage(cur.page);
    }

    private static String clipPdf(String text, int maxChars) {
        if (text == null) return "";
        String s = text.trim();
        return s.length() <= maxChars ? s : s.substring(0, Math.max(0, maxChars - 1)) + "…";
    }

    private static String emptyDash(String text) {
        return text == null || text.trim().isEmpty() ? "—" : text.trim();
    }

    private static String invoiceQrPayload(InvoiceItem inv) {
        if (inv == null) return "";
        if (inv.qrRaw != null && !inv.qrRaw.trim().isEmpty()) return inv.qrRaw.trim();
        String no = inv.invoiceNo == null ? "" : inv.invoiceNo.trim();
        if (no.isEmpty()) return "";
        String code = inv.invoiceCode == null ? "" : inv.invoiceCode.trim();
        String amt = inv.amount == null ? "" : String.format(Locale.US, "%.2f", inv.amount);
        String date = inv.issueDate == null ? "" : inv.issueDate.replace("-", "");
        String check = inv.checkCode == null ? "" : inv.checkCode.trim();
        String kind = inv.isFullElectronic() ? "32" : "10";
        return "01," + kind + "," + code + "," + no + "," + amt + "," + date + "," + check + ",";
    }

    private static Bitmap encodeQrBitmap(String content, int size) {
        if (content == null || content.trim().isEmpty() || size <= 0) return null;
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.MARGIN, 1);
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints);
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            for (int x = 0; x < size; x++) {
                for (int y = 0; y < size; y++) {
                    bmp.setPixel(x, y, matrix.get(x, y) ? Color.BLACK : Color.WHITE);
                }
            }
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    private static Bitmap decodeInvoiceThumb(String path) {
        if (path == null || path.trim().isEmpty()) return null;
        File file = new File(path);
        if (!file.exists()) return null;
        String name = file.getName().toLowerCase(Locale.US);
        if (name.endsWith(".pdf")) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            int sample = 1;
            int longEdge = Math.max(bounds.outWidth, bounds.outHeight);
            while (longEdge / sample > 640) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = Math.max(1, sample);
            return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 把课程样票写进演示单据：财务待办里能直接验真，申请人侧也能看到带二维码的真实票据。
     * 已有旧演示数据时也会补种，避免必须先点「重置演示数据」。
     */
    private void ensureInvoiceSampleClaims() {
        boolean hasFinance = false;
        boolean hasLeader = false;
        boolean hasApproved = false;
        for (ClaimRow r : readShared()) {
            if (r.id == 301008) hasFinance = true;
            if (r.id == 301009) hasLeader = true;
            if (r.id == 301010) hasApproved = true;
        }
        if (!hasFinance) {
            ClaimRow row = seedRow(301008, "BX-2026-0815-001", "TRAVEL_CLAIM", "差旅报销", "APPROVING", "FINANCE",
                    5145.00, "2026-08-16 09:20", "张同学", "zhang",
                    "青岛暑期调研差旅报销（铁路电子客票+住宿发票）", "陈会计", "chen", "", false);
            upsertShared(row);
            saveDetailExtra(row.id, buildQingdaoTravelDetail(row, true));
        } else if (loadDetailExtra(301008) == null) {
            ClaimRow row = findSharedClaim(301008);
            if (row != null) saveDetailExtra(301008, buildQingdaoTravelDetail(row, true));
        }
        if (!hasLeader) {
            ClaimRow row = seedRow(301009, "BX-2026-0812-002", "TRAVEL_CLAIM", "差旅报销", "APPROVING", "LEADER",
                    758.00, "2026-08-12 18:05", "张同学", "zhang",
                    "湖州至青岛往返铁路电子客票报销", "李主任", "li", "", false);
            upsertShared(row);
            saveDetailExtra(row.id, buildHuzhouQingdaoDetail(row));
        } else if (loadDetailExtra(301009) == null) {
            ClaimRow row = findSharedClaim(301009);
            if (row != null) saveDetailExtra(301009, buildHuzhouQingdaoDetail(row));
        }
        if (!hasApproved) {
            ClaimRow row = seedRow(301010, "BX-2026-0815-003", "TRAVEL_CLAIM", "差旅报销", "APPROVED", null,
                    1456.00, "2026-08-16 11:40", "张同学", "zhang",
                    "青岛调研住宿费报销（已办结样例）", "", "", "", false);
            upsertShared(row);
            ClaimDetail detail = buildHotelOnlyDetail(row);
            for (InvoiceItem inv : detail.invoices) {
                inv.confirmStatus = "CONFIRMED";
                inv.verifyStatus = "SUCCESS";
                inv.verifyMessage = "税局返回一致";
            }
            saveDetailExtra(row.id, detail);
        } else if (loadDetailExtra(301010) == null) {
            ClaimRow row = findSharedClaim(301010);
            if (row != null) saveDetailExtra(301010, buildHotelOnlyDetail(row));
        }
        ensureExtraSampleClaim(301011, "BX-2026-0815-004", "APPROVING", "FINANCE", 1404.00,
                "2026-08-16 14:10", "青岛调研住宿费报销（余娜住宿发票）", "陈会计", "chen",
                () -> buildSingleHotelDetail(findSharedClaim(301011),
                        "07-hotel-yuna-26317000002977286516.png",
                        "26317000002977286516", 1404.00, 79.47, 1324.53,
                        "01,32,,26317000002977286516,1404.00,20260815,,B5E7", true));
        ensureExtraSampleClaim(301012, "BX-2026-0815-005", "APPROVING", "LEADER", 748.00,
                "2026-08-15 19:30", "青岛至杭州、合肥铁路电子客票报销", "李主任", "li",
                () -> buildTwoTrainDetail(findSharedClaim(301012)));
    }

    private void ensureExtraSampleClaim(long id, String claimNo, String status, String node, double amount,
                                        String createdAt, String reason, String assigneeName, String assigneeUser,
                                        DetailFactory factory) {
        boolean exists = false;
        for (ClaimRow r : readShared()) {
            if (r.id == id) { exists = true; break; }
        }
        if (!exists) {
            ClaimRow row = seedRow(id, claimNo, "TRAVEL_CLAIM", "差旅报销", status, node, amount, createdAt,
                    "张同学", "zhang", reason, assigneeName, assigneeUser, "", false);
            upsertShared(row);
            saveDetailExtra(id, factory.create());
        } else if (loadDetailExtra(id) == null) {
            saveDetailExtra(id, factory.create());
        }
    }

    private interface DetailFactory {
        ClaimDetail create();
    }

    private ClaimDetail buildSingleHotelDetail(ClaimRow row, String fileName, String number,
                                               double amount, double tax, double pretax, String qr, boolean financePending) {
        if (row == null) row = seedRow(0, "", "TRAVEL_CLAIM", "差旅报销", "APPROVING", "FINANCE",
                amount, "", "张同学", "zhang", "", "", "", "", false);
        ClaimDetail d = new ClaimDetail();
        d.form = row;
        d.applicantName = row.applicantName;
        d.startDate = "2026-08-11";
        d.endDate = "2026-08-15";
        d.remark = "住宿全电发票样例，可扫码验真。";
        d.expenses.add(new ExpenseItem("LODGING", "2026-08-11", amount, "青岛住宿"));
        d.invoices.add(sampleInvoice(8401 + (int) (row.id % 100), row.id, fileName,
                "E_INVOICE", "VatElectronicInvoiceFull", "电子发票（普通发票）",
                number, "2026-08-15", amount, tax, pretax,
                "上海赫程国际旅行社有限公司", qr, financePending));
        return d;
    }

    private ClaimDetail buildTwoTrainDetail(ClaimRow row) {
        if (row == null) row = seedRow(301012, "BX-2026-0815-005", "TRAVEL_CLAIM", "差旅报销", "APPROVING", "LEADER",
                748.00, "2026-08-15 19:30", "张同学", "zhang", "", "李主任", "li", "", false);
        ClaimDetail d = new ClaimDetail();
        d.form = row;
        d.applicantName = row.applicantName;
        d.startDate = "2026-08-15";
        d.endDate = "2026-08-15";
        d.remark = "两张返程铁路电子客票样例。";
        d.legs.add(new LegItem("青岛北站", "杭州东站", "HIGH_RAIL", "2026-08-15"));
        d.expenses.add(new ExpenseItem("TRANSPORT", "2026-08-15", 748.00, "青岛北返程高铁"));
        d.invoices.add(sampleInvoice(8501, row.id, "02-train-yuna-qingdao-hangzhou-26929118088001760445.png",
                "TRAIN", "ElectronicTrainTicketFull", "电子发票（铁路电子客票）",
                "26929118088001760445", "2026-08-15", 385.00, null, null,
                "中国铁路济南局集团有限公司青岛站", "01,51,,26929118088001760445,385.00,20260815,,cac8", false));
        d.invoices.add(sampleInvoice(8502, row.id, "05-train-mayuqin-qingdao-hefei-26929118088001760127.png",
                "TRAIN", "ElectronicTrainTicketFull", "电子发票（铁路电子客票）",
                "26929118088001760127", "2026-08-15", 363.00, null, null,
                "中国铁路济南局集团有限公司青岛站", "01,51,,26929118088001760127,363.00,20260815,,276e", false));
        return d;
    }

    private ClaimRow findSharedClaim(long id) {
        for (ClaimRow r : readShared()) if (r.id == id) return r;
        return null;
    }

    private ClaimDetail buildQingdaoTravelDetail(ClaimRow row, boolean financePending) {
        ClaimDetail d = new ClaimDetail();
        d.form = row;
        d.applicantName = row.applicantName;
        d.startDate = "2026-08-11";
        d.endDate = "2026-08-15";
        d.remark = "样票来自铁路电子客票和住宿全电发票，可扫码或财务节点验真。";
        d.legs.add(new LegItem("湖州东站", "青岛北站", "HIGH_RAIL", "2026-08-11"));
        d.legs.add(new LegItem("青岛北站", "杭州东站", "HIGH_RAIL", "2026-08-15"));
        d.expenses.add(new ExpenseItem("TRANSPORT", "2026-08-11", 2285.00, "调研往返高铁"));
        d.expenses.add(new ExpenseItem("LODGING", "2026-08-11", 2860.00, "青岛协议酒店住宿"));
        d.invoices.add(sampleInvoice(8101, row.id, "01-train-yuna-huzhou-qingdao-26339132029000124375.png",
                "TRAIN", "ElectronicTrainTicketFull", "电子发票（铁路电子客票）",
                "26339132029000124375", "2026-08-12", 379.00, null, null,
                "湖杭铁路有限公司", "01,51,,26339132029000124375,379.00,20260812,,bd64", financePending));
        d.invoices.add(sampleInvoice(8102, row.id, "02-train-yuna-qingdao-hangzhou-26929118088001760445.png",
                "TRAIN", "ElectronicTrainTicketFull", "电子发票（铁路电子客票）",
                "26929118088001760445", "2026-08-15", 385.00, null, null,
                "中国铁路济南局集团有限公司青岛站", "01,51,,26929118088001760445,385.00,20260815,,cac8", financePending));
        d.invoices.add(sampleInvoice(8103, row.id, "03-train-xiesiyue-huzhou-qingdao-26339132029000124376.png",
                "TRAIN", "ElectronicTrainTicketFull", "电子发票（铁路电子客票）",
                "26339132029000124376", "2026-08-12", 379.00, null, null,
                "湖杭铁路有限公司", "01,51,,26339132029000124376,379.00,20260812,,f920", financePending));
        d.invoices.add(sampleInvoice(8104, row.id, "04-train-xiesiyue-qingdao-huzhou-26929118088001760268.png",
                "TRAIN", "ElectronicTrainTicketFull", "电子发票（铁路电子客票）",
                "26929118088001760268", "2026-08-15", 400.00, null, null,
                "中国铁路济南局集团有限公司青岛站", "01,51,,26929118088001760268,400.00,20260815,,1789", financePending));
        d.invoices.add(sampleInvoice(8105, row.id, "05-train-mayuqin-qingdao-hefei-26929118088001760127.png",
                "TRAIN", "ElectronicTrainTicketFull", "电子发票（铁路电子客票）",
                "26929118088001760127", "2026-08-15", 363.00, null, null,
                "中国铁路济南局集团有限公司青岛站", "01,51,,26929118088001760127,363.00,20260815,,276e", financePending));
        d.invoices.add(sampleInvoice(8106, row.id, "06-train-mayuqin-huzhou-qingdao-26339132029000124377.png",
                "TRAIN", "ElectronicTrainTicketFull", "电子发票（铁路电子客票）",
                "26339132029000124377", "2026-08-12", 379.00, null, null,
                "湖杭铁路有限公司", "01,51,,26339132029000124377,379.00,20260812,,51d", financePending));
        d.invoices.add(sampleInvoice(8107, row.id, "07-hotel-yuna-26317000002977286516.png",
                "E_INVOICE", "VatElectronicInvoiceFull", "电子发票（普通发票）",
                "26317000002977286516", "2026-08-15", 1404.00, 79.47, 1324.53,
                "上海赫程国际旅行社有限公司", "01,32,,26317000002977286516,1404.00,20260815,,B5E7", financePending));
        d.invoices.add(sampleInvoice(8108, row.id, "08-hotel-mayuqin-xiesiyue-26317000002977286515.png",
                "E_INVOICE", "VatElectronicInvoiceFull", "电子发票（普通发票）",
                "26317000002977286515", "2026-08-15", 1456.00, 82.42, 1373.58,
                "上海赫程国际旅行社有限公司", "01,32,,26317000002977286515,1456.00,20260815,,217D", financePending));
        return d;
    }

    private ClaimDetail buildHuzhouQingdaoDetail(ClaimRow row) {
        ClaimDetail d = new ClaimDetail();
        d.form = row;
        d.applicantName = row.applicantName;
        d.startDate = "2026-08-11";
        d.endDate = "2026-08-12";
        d.remark = "两张铁路电子客票样例，二维码可直接扫码验真。";
        d.legs.add(new LegItem("湖州东站", "青岛北站", "HIGH_RAIL", "2026-08-11"));
        d.expenses.add(new ExpenseItem("TRANSPORT", "2026-08-11", 758.00, "湖州东至青岛北往返"));
        d.invoices.add(sampleInvoice(8201, row.id, "01-train-yuna-huzhou-qingdao-26339132029000124375.png",
                "TRAIN", "ElectronicTrainTicketFull", "电子发票（铁路电子客票）",
                "26339132029000124375", "2026-08-12", 379.00, null, null,
                "湖杭铁路有限公司", "01,51,,26339132029000124375,379.00,20260812,,bd64", false));
        d.invoices.add(sampleInvoice(8202, row.id, "03-train-xiesiyue-huzhou-qingdao-26339132029000124376.png",
                "TRAIN", "ElectronicTrainTicketFull", "电子发票（铁路电子客票）",
                "26339132029000124376", "2026-08-12", 379.00, null, null,
                "湖杭铁路有限公司", "01,51,,26339132029000124376,379.00,20260812,,f920", false));
        return d;
    }

    private ClaimDetail buildHotelOnlyDetail(ClaimRow row) {
        ClaimDetail d = new ClaimDetail();
        d.form = row;
        d.applicantName = row.applicantName;
        d.startDate = "2026-08-11";
        d.endDate = "2026-08-15";
        d.remark = "住宿全电发票样例。";
        d.expenses.add(new ExpenseItem("LODGING", "2026-08-11", 1456.00, "青岛住宿"));
        d.invoices.add(sampleInvoice(8301, row.id, "08-hotel-mayuqin-xiesiyue-26317000002977286515.png",
                "E_INVOICE", "VatElectronicInvoiceFull", "电子发票（普通发票）",
                "26317000002977286515", "2026-08-15", 1456.00, 82.42, 1373.58,
                "上海赫程国际旅行社有限公司", "01,32,,26317000002977286515,1456.00,20260815,,217D", false));
        return d;
    }

    private InvoiceItem sampleInvoice(long id, long claimId, String fileName, String invoiceType,
                                      String subType, String typeLabel, String number, String date,
                                      Double amount, Double tax, Double pretax, String seller,
                                      String qrRaw, boolean financePending) {
        InvoiceItem inv = new InvoiceItem();
        inv.id = id;
        inv.claimId = claimId;
        inv.fileName = fileName;
        inv.invoiceType = invoiceType;
        inv.subType = subType;
        inv.typeLabel = typeLabel;
        inv.invoiceCode = "";
        inv.invoiceNo = number;
        inv.issueDate = date;
        inv.amount = amount;
        inv.taxAmount = tax;
        inv.pretaxAmount = pretax;
        inv.buyerName = "湖州学院";
        inv.sellerName = seller;
        inv.qrRaw = qrRaw;
        inv.source = "OCR";
        inv.ocrStatus = "SUCCESS";
        inv.ocrProvider = "RecognizeGeneralInvoice/2018-11-19";
        inv.ocrRawAmount = InvoiceItemMoney(amount);
        inv.mimeType = "image/png";
        inv.filePath = copySampleInvoice(fileName);
        inv.confirmStatus = financePending ? "PENDING" : "CONFIRMED";
        inv.verifyStatus = "SKIPPED";
        return inv;
    }

    private static String InvoiceItemMoney(Double amount) {
        return amount == null ? "" : String.format(Locale.US, "%.2f", amount);
    }

    private String copySampleInvoice(String fileName) {
        try {
            File dir = new File(ctx.getFilesDir(), "invoices");
            if (!dir.exists() && !dir.mkdirs()) return "";
            File out = new File(dir, fileName);
            if (out.exists() && out.length() > 0) return out.getAbsolutePath();
            try (InputStream in = ctx.getAssets().open("ocr-samples/" + fileName);
                 FileOutputStream fos = new FileOutputStream(out)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            }
            return out.getAbsolutePath();
        } catch (Exception e) {
            return "";
        }
    }
}
