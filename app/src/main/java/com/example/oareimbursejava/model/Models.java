package com.example.oareimbursejava.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class Models {

    public static final String DEMO_PASSWORD = "Campus@2026";

    /* ---------------- 颜色令牌（严格对应 styles.css :root） ---------------- */
    public static final int PRIMARY = 0xFF1E5C4F;
    public static final int PRIMARY_D = 0xFF174A40;
    public static final int PRIMARY_L = 0xFFE7EFEB;
    public static final int GREEN = 0xFF3E7D5C;
    public static final int GREEN_L = 0xFFE9F1EA;
    public static final int ORANGE = 0xFFB7791F;
    public static final int ORANGE_L = 0xFFF6EEDD;
    public static final int RED = 0xFFB4463C;
    public static final int RED_L = 0xFFF7E7E2;
    public static final int PURPLE = 0xFF6E5F4E;
    public static final int PURPLE_L = 0xFFEDE9E1;
    public static final int CYAN = 0xFF31707E;
    public static final int CYAN_L = 0xFFE4EDEA;
    public static final int INK = 0xFF22312B;
    public static final int INK_2 = 0xFF5C6B63;
    public static final int INK_3 = 0xFF93A097;
    public static final int LINE = 0xFFE4E1D6;
    public static final int LINE_2 = 0xFFD8D4C6;
    public static final int BG = 0xFFF5F3EC;
    public static final int CARD = 0xFFFFFFFF;
    public static final int SUBTLE = 0xFFFDFCF8;
    public static final int MUTED = 0xFFF1EEE4;
    public static final int TAG_GRAY_BG = 0xFFF0EDE3;
    public static final int TOAST_BG = 0xFF2A3833;
    public static final int MARK_BG = 0xFFF1E5B8;
    public static final int MARK_FG = 0xFF6B5310;

    public static final Map<String, int[]> COLORS = new HashMap<>();
    static {
        COLORS.put("blue",   new int[]{0xFFE7EFEB, 0xFF1E5C4F, 0xFFD5E3DD});
        COLORS.put("green",  new int[]{0xFFE9F1EA, 0xFF3E7D5C, 0xFFD6E5D8});
        COLORS.put("orange", new int[]{0xFFF6EEDD, 0xFFB7791F, 0xFFEBDFC5});
        COLORS.put("purple", new int[]{0xFFEDE9E1, 0xFF6E5F4E, 0xFFE0DACF});
        COLORS.put("cyan",   new int[]{0xFFE4EDEA, 0xFF31707E, 0xFFD3E1DE});
        COLORS.put("red",    new int[]{0xFFF7E7E2, 0xFFB4463C, 0xFFEDD5CF});
        COLORS.put("gray",   new int[]{0xFFF0EDE3, 0xFF5C6B63, 0xFFE4E1D6});
    }

    public static int[] colorPair(String key) {
        int[] p = COLORS.get(key);
        return p != null ? p : COLORS.get("blue");
    }

    /* ---------------- 状态映射 ---------------- */
    public static class StatusInfo {
        public final String label;
        public final String colorKey;
        public StatusInfo(String label, String colorKey) {
            this.label = label;
            this.colorKey = colorKey;
        }
    }

    public static final Map<String, StatusInfo> STATUS = new LinkedHashMap<>();
    static {
        STATUS.put("DRAFT",     new StatusInfo("草稿", "gray"));
        STATUS.put("APPROVING", new StatusInfo("审批中", "blue"));
        STATUS.put("APPROVED",  new StatusInfo("已通过", "green"));
        STATUS.put("RETURNED",  new StatusInfo("已退回", "orange"));
        STATUS.put("REJECTED",  new StatusInfo("已驳回", "red"));
        STATUS.put("CANCELLED", new StatusInfo("已取消", "gray"));
    }

    public static StatusInfo statusOf(String s) {
        StatusInfo info = STATUS.get(s);
        return info != null ? info : new StatusInfo(s == null ? "" : s, "gray");
    }

    /* ---------------- 单据类型 ---------------- */
    public static class ClaimTypeInfo {
        public final String code;
        public final String label;
        public final String icon;
        public final String color;
        public final boolean disabled;
        public final String desc;
        public final String freq;
        public final String studentChain;
        public final String teacherChain;

        public ClaimTypeInfo(String code, String label, String icon, String color, boolean disabled,
                             String desc, String freq, String studentChain, String teacherChain) {
            this.code = code;
            this.label = label;
            this.icon = icon;
            this.color = color;
            this.disabled = disabled;
            this.desc = desc;
            this.freq = freq;
            this.studentChain = studentChain;
            this.teacherChain = teacherChain;
        }

        public String chainFor(String identity) {
            return "student".equals(identity) ? studentChain : teacherChain;
        }
    }

    public static final Map<String, ClaimTypeInfo> TYPES = new LinkedHashMap<>();
    static {
        TYPES.put("TRAVEL_APPLY", new ClaimTypeInfo(
                "TRAVEL_APPLY", "出差申请", "airplane", "blue", false,
                "先申请后报销：填写项目、事由、出差人与行程，审批通过后才能报销", "",
                "部门领导 → 学院审批", "部门领导 → 学院审批"));
        TYPES.put("TRAVEL_CLAIM", new ClaimTypeInfo(
                "TRAVEL_CLAIM", "差旅报销", "receipt", "green", false,
                "关联已通过的出差申请，填写费用明细与发票，领导审批 → 财务复核", "",
                "部门领导 → 财务复核", "部门领导 → 财务复核"));
        TYPES.put("FUND", new ClaimTypeInfo(
                "FUND", "科研 / 项目基金", "experiment", "purple", false,
                "科研经费、项目基金相关支出报销，支持多项目关联（学生需经项目指导老师确认）", "",
                "指导老师 → 学院审批 → 财务复核", "学院审批 → 财务复核"));
        TYPES.put("PURCHASE", new ClaimTypeInfo(
                "PURCHASE", "大批物资采购", "box", "orange", false,
                "设备、耗材等大额物资集中采购报销，附采购清单（学生需经指导老师确认）", "",
                "指导老师 → 部门领导 → 资产管理员 → 财务复核", "部门领导 → 资产管理员 → 财务复核"));
        TYPES.put("ACTIVITY", new ClaimTypeInfo(
                "ACTIVITY", "学生活动 / 竞赛经费", "trophy", "cyan", false,
                "学科竞赛、社团活动、学生工作经费（学生需经指导老师确认）", "",
                "指导老师 → 学工处 → 财务复核", "学工处 → 财务复核"));
    }

    public static final Map<String, String> CLAIM_TYPE_LABEL = new HashMap<>();
    static {
        CLAIM_TYPE_LABEL.put("TRAVEL_APPLY", "出差申请");
        CLAIM_TYPE_LABEL.put("TRAVEL_CLAIM", "差旅报销");
        CLAIM_TYPE_LABEL.put("FUND", "科研/项目基金");
        CLAIM_TYPE_LABEL.put("PURCHASE", "大批物资采购");
        CLAIM_TYPE_LABEL.put("ACTIVITY", "学生活动/竞赛经费");
    }

    public static final Map<String, String> ROLE_LABEL = new HashMap<>();
    static {
        ROLE_LABEL.put("APPLICANT", "申请人");
        ROLE_LABEL.put("APPROVER", "部门领导");
        ROLE_LABEL.put("COLLEGE", "学院审批");
        ROLE_LABEL.put("FINANCE", "财务");
        ROLE_LABEL.put("ADMIN", "管理员");
    }

    /* ---------------- 演示账号 & 用户 ---------------- */
    public static class DemoAccount {
        public final String u;
        public final String name;
        public final String chipLabel;
        public final String desc;
        public final String identity;
        public DemoAccount(String u, String name, String chipLabel, String desc, String identity) {
            this.u = u;
            this.name = name;
            this.chipLabel = chipLabel;
            this.desc = desc;
            this.identity = identity;
        }
    }

    public static final List<DemoAccount> DEMO_ACCOUNTS = Arrays.asList(
            new DemoAccount("zhang", "张同学", "张同学 · 申请人", "学生（申请人）", "student"),
            new DemoAccount("wang",  "王老师", "王老师 · 申请人", "教师 / 项目负责人", "teacher"),
            new DemoAccount("li",    "李主任", "李主任 · 部门领导", "部门领导（审批人）", "leader"),
            new DemoAccount("zhou",  "周院长", "周院长 · 学院审批", "学院审批人", "leader"),
            new DemoAccount("chen",  "陈会计", "陈会计 · 财务", "财务审批人", "finance"),
            new DemoAccount("admin", "管理员", "管理员", "平台管理员", "admin")
    );

    public static class User {
        public final long id;
        public final String username;
        public final String realName;
        public final String deptName;
        public final List<String> roles;
        public final String identity;

        public User(long id, String username, String realName, String deptName, List<String> roles, String identity) {
            this.id = id;
            this.username = username;
            this.realName = realName;
            this.deptName = deptName;
            this.roles = roles;
            this.identity = identity;
        }

        public boolean hasRole(String... targets) {
            for (String t : targets) {
                if (roles.contains(t)) return true;
            }
            return false;
        }

        public boolean isApprover() {
            return hasRole("APPROVER", "COLLEGE", "FINANCE", "ADMIN");
        }

        public boolean isFinance() {
            return hasRole("FINANCE", "ADMIN");
        }

        /**
         * 顶栏副标题用的短角色名：按 identity 优先。
         * 王老师既是学生单据的指导老师、数据上又挂着 APPLICANT 角色，
         * 直接取 roles.get(0) 会显示成"申请人"，这里按身份映射。
         */
        public String roleShort() {
            if ("teacher".equals(identity)) return "指导教师";
            if ("finance".equals(identity)) return "财务";
            if ("admin".equals(identity)) return "管理员";
            if ("leader".equals(identity)) return hasRole("COLLEGE") ? "学院审批" : "部门领导";
            if ("student".equals(identity)) return "申请人";
            return roles.isEmpty() ? "" : ROLE_LABEL.getOrDefault(roles.get(0), roles.get(0));
        }

        public String roleLine() {
            StringBuilder sb = new StringBuilder();
            if (deptName != null && !deptName.isEmpty()) sb.append(deptName).append(" · ");
            for (int i = 0; i < roles.size(); i++) {
                if (i > 0) sb.append(" / ");
                String r = roles.get(i);
                sb.append(ROLE_LABEL.containsKey(r) ? ROLE_LABEL.get(r) : r);
            }
            return sb.toString();
        }
    }

    public static final Map<String, User> MOCK_USERS = new LinkedHashMap<>();
    static {
        MOCK_USERS.put("zhang", new User(1, "zhang", "张同学", "电子信息学院", Collections.singletonList("APPLICANT"), "student"));
        MOCK_USERS.put("wang",  new User(2, "wang",  "王老师", "电子信息学院", Collections.singletonList("APPLICANT"), "teacher"));
        MOCK_USERS.put("li",    new User(3, "li",    "李主任", "电子信息学院", Collections.singletonList("APPROVER"),  "leader"));
        MOCK_USERS.put("zhou",  new User(4, "zhou",  "周院长", "学院办公室",   Collections.singletonList("COLLEGE"),   "leader"));
        MOCK_USERS.put("chen",  new User(5, "chen",  "陈会计", "财务处",       Collections.singletonList("FINANCE"),   "finance"));
        MOCK_USERS.put("admin", new User(99,"admin", "管理员", "信息中心",     Collections.singletonList("ADMIN"),     "admin"));
    }

    /* ---------------- 流程节点 ---------------- */
    public static final Map<String, String> NODE_LABEL = new HashMap<>();
    static {
        NODE_LABEL.put("TEACHER_SPONSOR", "指导老师");
        NODE_LABEL.put("LEADER", "部门领导");
        NODE_LABEL.put("COLLEGE", "学院审批");
        NODE_LABEL.put("FINANCE", "财务复核");
        NODE_LABEL.put("ASSET", "资产管理员");
        NODE_LABEL.put("STUDENT_AFFAIR", "学工处");
    }

    public static class Assignee {
        public final String name;
        public final String username;
        public final String node;
        public Assignee(String name, String username, String node) {
            this.name = name;
            this.username = username;
            this.node = node;
        }
    }

    public static final Map<String, Assignee> NODE_ASSIGNEE = new HashMap<>();
    static {
        NODE_ASSIGNEE.put("TEACHER_SPONSOR", new Assignee("王老师", "wang", "TEACHER_SPONSOR"));
        NODE_ASSIGNEE.put("LEADER",          new Assignee("李主任", "li",   "LEADER"));
        NODE_ASSIGNEE.put("COLLEGE",         new Assignee("周院长", "zhou", "COLLEGE"));
        NODE_ASSIGNEE.put("FINANCE",         new Assignee("陈会计", "chen", "FINANCE"));
        NODE_ASSIGNEE.put("ASSET",           new Assignee("李主任", "li",   "ASSET"));
        NODE_ASSIGNEE.put("STUDENT_AFFAIR",  new Assignee("李主任", "li",   "STUDENT_AFFAIR"));
    }

    public static final List<String> BANKS = Arrays.asList(
            "请选择收款银行",
            "中国人民银行", "中国工商银行", "中国农业银行", "中国银行", "中国建设银行",
            "交通银行", "中国邮政储蓄银行", "招商银行", "中信银行", "中国光大银行",
            "华夏银行", "中国民生银行", "广发银行", "平安银行", "兴业银行",
            "浦发银行", "浙商银行", "渤海银行", "恒丰银行", "江苏银行",
            "杭州银行", "宁波银行", "南京银行", "上海银行", "北京银行",
            "湖州银行", "嘉兴银行", "绍兴银行", "金华银行", "台州银行",
            "浙江农商联合银行", "网商银行", "微众银行"
    );

    public static final Map<String, StatusInfo> OCR_STATUS = new HashMap<>();
    static {
        OCR_STATUS.put("PENDING", new StatusInfo("排队中", "blue"));
        OCR_STATUS.put("SUCCESS", new StatusInfo("识别成功", "green"));
        OCR_STATUS.put("FAILED",  new StatusInfo("识别失败", "red"));
    }

    /* ---------------- 业务实体 ---------------- */
    public static class ClaimRow {
        public long id;
        public Long todoId;
        public String claimNo = "";
        public String claimType = "TRAVEL_APPLY";
        public String typeLabel = "出差申请";
        public String status = "APPROVING";
        public String currentNode;
        public Double amount;
        public String createdAt = "";
        public String applicantName = "";
        public String applicantUsername = "";
        public int version = 1;
        public String reason = "";
        public String currentAssigneeName = "";
        public String currentAssigneeUsername = "";
        public String sponsor = "";
        public boolean timeout = false;
        public String lastReturnComment = "";

        public ClaimRow copy() {
            ClaimRow c = new ClaimRow();
            c.id = id;
            c.todoId = todoId;
            c.claimNo = claimNo;
            c.claimType = claimType;
            c.typeLabel = typeLabel;
            c.status = status;
            c.currentNode = currentNode;
            c.amount = "TRAVEL_APPLY".equals(claimType) ? null : amount;
            c.createdAt = createdAt;
            c.applicantName = applicantName;
            c.applicantUsername = applicantUsername;
            c.version = version;
            c.reason = reason;
            c.currentAssigneeName = currentAssigneeName;
            c.currentAssigneeUsername = currentAssigneeUsername;
            c.sponsor = sponsor;
            c.timeout = timeout;
            c.lastReturnComment = lastReturnComment;
            return c;
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                if (todoId != null) o.put("todoId", todoId);
                o.put("claimNo", claimNo);
                o.put("claimType", claimType);
                o.put("typeLabel", typeLabel);
                o.put("status", status);
                o.put("currentNode", currentNode == null ? JSONObject.NULL : currentNode);
                o.put("amount", ("TRAVEL_APPLY".equals(claimType) || amount == null) ? JSONObject.NULL : amount);
                o.put("createdAt", createdAt);
                o.put("applicantName", applicantName);
                o.put("applicantUsername", applicantUsername);
                o.put("version", version);
                o.put("reason", reason);
                o.put("currentAssigneeName", currentAssigneeName);
                o.put("currentAssigneeUsername", currentAssigneeUsername);
                o.put("sponsor", sponsor);
                o.put("timeout", timeout);
                o.put("lastReturnComment", lastReturnComment);
            } catch (Exception ignored) {}
            return o;
        }

        public static ClaimRow fromJson(JSONObject o) {
            ClaimRow r = new ClaimRow();
            r.id = o.optLong("id");
            if (!o.isNull("todoId")) r.todoId = o.optLong("todoId");
            r.claimNo = o.optString("claimNo", "");
            r.claimType = o.optString("claimType", "TRAVEL_APPLY");
            r.typeLabel = o.optString("typeLabel", CLAIM_TYPE_LABEL.getOrDefault(r.claimType, r.claimType));
            r.status = o.optString("status", "APPROVING");
            r.currentNode = o.isNull("currentNode") ? null : o.optString("currentNode", null);
            if ("TRAVEL_APPLY".equals(r.claimType) || o.isNull("amount")) r.amount = null;
            else r.amount = o.optDouble("amount", 0);
            r.createdAt = o.optString("createdAt", "");
            r.applicantName = o.optString("applicantName", "");
            r.applicantUsername = o.optString("applicantUsername", "");
            r.version = o.optInt("version", 1);
            r.reason = o.optString("reason", "");
            r.currentAssigneeName = o.optString("currentAssigneeName", "");
            r.currentAssigneeUsername = o.optString("currentAssigneeUsername", "");
            r.sponsor = o.optString("sponsor", "");
            r.timeout = o.optBoolean("timeout", false);
            r.lastReturnComment = o.optString("lastReturnComment", "");
            return r;
        }
    }

    public static class PersonItem {
        public Long userId;
        public String guestName = "";
        public String personType = "";
        public boolean isApplicant;

        public PersonItem() {}
        public PersonItem(Long userId, String guestName, String personType, boolean isApplicant) {
            this.userId = userId;
            this.guestName = guestName == null ? "" : guestName;
            this.personType = personType == null ? "" : personType;
            this.isApplicant = isApplicant;
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                if (userId != null) o.put("userId", userId);
                o.put("guestName", guestName);
                o.put("personType", personType);
                o.put("isApplicant", isApplicant ? 1 : 0);
            } catch (Exception ignored) {}
            return o;
        }

        public static PersonItem fromJson(JSONObject o) {
            PersonItem p = new PersonItem();
            if (!o.isNull("userId")) p.userId = o.optLong("userId");
            p.guestName = o.optString("guestName", "");
            p.personType = o.optString("personType", "");
            p.isApplicant = o.optInt("isApplicant", o.optBoolean("isApplicant", false) ? 1 : 0) == 1;
            return p;
        }
    }

    public static class LegItem {
        public String fromPlace = "";
        public String toPlace = "";
        public String transportCode = "";
        public String departDate = "";

        public LegItem() {}
        public LegItem(String fromPlace, String toPlace, String transportCode, String departDate) {
            this.fromPlace = fromPlace == null ? "" : fromPlace;
            this.toPlace = toPlace == null ? "" : toPlace;
            this.transportCode = transportCode == null ? "" : transportCode;
            this.departDate = departDate == null ? "" : departDate;
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("fromPlace", fromPlace);
                o.put("toPlace", toPlace);
                o.put("transportCode", transportCode);
                o.put("departDate", departDate);
            } catch (Exception ignored) {}
            return o;
        }

        public static LegItem fromJson(JSONObject o) {
            return new LegItem(
                    o.optString("fromPlace", ""),
                    o.optString("toPlace", ""),
                    o.optString("transportCode", ""),
                    o.optString("departDate", ""));
        }
    }

    public static class ExpenseItem {
        public String expenseTypeCode = "";
        public String occurredOn = "";
        public Double amount;
        public String remark = "";

        public ExpenseItem() {}
        public ExpenseItem(String expenseTypeCode, String occurredOn, Double amount, String remark) {
            this.expenseTypeCode = expenseTypeCode == null ? "" : expenseTypeCode;
            this.occurredOn = occurredOn == null ? "" : occurredOn;
            this.amount = amount;
            this.remark = remark == null ? "" : remark;
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("expenseTypeCode", expenseTypeCode);
                o.put("occurredOn", occurredOn);
                if (amount != null) o.put("amount", amount);
                o.put("remark", remark);
            } catch (Exception ignored) {}
            return o;
        }

        public static ExpenseItem fromJson(JSONObject o) {
            Double amt = o.isNull("amount") ? null : o.optDouble("amount");
            return new ExpenseItem(
                    o.optString("expenseTypeCode", ""),
                    o.optString("occurredOn", ""),
                    amt,
                    o.optString("remark", ""));
        }
    }

    public static class InvoiceItem {
        public long id;
        public long claimId;
        public Long fileId;
        public String fileName = "";
        public String invoiceType = "VAT";
        public String subType = "";        // 腾讯云 SubType，如 VatElectronicInvoiceFull
        public String typeLabel = "";      // 票种中文名
        public String invoiceCode = "";
        public String invoiceNo = "";
        public String issueDate = "";
        public Double amount;              // 价税合计
        public Double taxAmount;           // 税额
        public Double pretaxAmount;        // 不含税金额
        public String checkCode = "";      // 校验码后 6 位
        public String buyerName = "××大学";
        public String sellerName = "";
        public String sellerTaxNo = "";
        public String confirmStatus = "PENDING"; // PENDING | CONFIRMED
        public String verifyStatus = "SKIPPED";  // SKIPPED | SUCCESS | FAILED
        public String verifyMessage = "";

        /* ---- 识别链路的可审计字段（P0-OCR-07） ---- */
        public String ocrStatus = "MANUAL";  // PENDING | SUCCESS | FAILED | MANUAL
        public String ocrProvider = "";      // 接口名 + 耗时
        public String ocrRawAmount = "";     // 识别原值，供审计比对
        public String source = "MANUAL";     // OCR | SCAN | MANUAL
        public String qrRaw = "";            // 票面/二维码原始串
        public String filePath = "";         // 私有目录附件路径
        public String mimeType = "";         // application/pdf / image/jpeg

        public boolean isFullElectronic() {
            return (invoiceNo != null && invoiceNo.trim().length() == 20)
                    && (invoiceCode == null || invoiceCode.trim().isEmpty());
        }

        /** 券面要素是否齐全（全电票允许没有发票代码）。 */
        public String missingField() {
            if (invoiceNo == null || invoiceNo.trim().isEmpty()) return "发票号码";
            if ((invoiceCode == null || invoiceCode.trim().isEmpty())
                    && invoiceNo.trim().length() != 20) return "发票代码";
            if (issueDate == null || issueDate.trim().isEmpty()) return "开票日期";
            if (amount == null || amount <= 0) return "发票金额";
            return "";
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                o.put("claimId", claimId);
                if (fileId != null) o.put("fileId", fileId);
                o.put("fileName", fileName);
                o.put("invoiceType", invoiceType);
                o.put("subType", subType);
                o.put("typeLabel", typeLabel);
                o.put("invoiceCode", invoiceCode);
                o.put("invoiceNo", invoiceNo);
                o.put("issueDate", issueDate);
                if (amount != null) o.put("amount", amount);
                if (taxAmount != null) o.put("taxAmount", taxAmount);
                if (pretaxAmount != null) o.put("pretaxAmount", pretaxAmount);
                o.put("checkCode", checkCode);
                o.put("buyerName", buyerName);
                o.put("sellerName", sellerName);
                o.put("sellerTaxNo", sellerTaxNo);
                o.put("confirmStatus", confirmStatus);
                o.put("verifyStatus", verifyStatus);
                o.put("verifyMessage", verifyMessage);
                o.put("ocrStatus", ocrStatus);
                o.put("ocrProvider", ocrProvider);
                o.put("ocrRawAmount", ocrRawAmount);
                o.put("source", source);
                o.put("qrRaw", qrRaw);
                o.put("filePath", filePath);
                o.put("mimeType", mimeType);
            } catch (Exception ignored) {}
            return o;
        }

        public static InvoiceItem fromJson(JSONObject o) {
            InvoiceItem inv = new InvoiceItem();
            inv.id = o.optLong("id", System.currentTimeMillis());
            inv.claimId = o.optLong("claimId");
            if (!o.isNull("fileId")) inv.fileId = o.optLong("fileId");
            inv.fileName = o.optString("fileName", "");
            inv.invoiceType = o.optString("invoiceType", "VAT");
            inv.subType = o.optString("subType", "");
            inv.typeLabel = o.optString("typeLabel", "");
            inv.invoiceCode = o.optString("invoiceCode", "");
            inv.invoiceNo = o.optString("invoiceNo", "");
            inv.issueDate = o.optString("issueDate", "");
            inv.amount = o.isNull("amount") ? null : o.optDouble("amount");
            inv.taxAmount = o.isNull("taxAmount") ? null : o.optDouble("taxAmount");
            inv.pretaxAmount = o.isNull("pretaxAmount") ? null : o.optDouble("pretaxAmount");
            inv.checkCode = o.optString("checkCode", "");
            inv.buyerName = o.optString("buyerName", "××大学");
            inv.sellerName = o.optString("sellerName", "");
            inv.sellerTaxNo = o.optString("sellerTaxNo", "");
            inv.confirmStatus = o.optString("confirmStatus", "PENDING");
            inv.verifyStatus = o.optString("verifyStatus", "SKIPPED");
            inv.verifyMessage = o.optString("verifyMessage", "");
            inv.ocrStatus = o.optString("ocrStatus", "MANUAL");
            inv.ocrProvider = o.optString("ocrProvider", "");
            inv.ocrRawAmount = o.optString("ocrRawAmount", "");
            inv.source = o.optString("source", "MANUAL");
            inv.qrRaw = o.optString("qrRaw", "");
            inv.filePath = o.optString("filePath", "");
            inv.mimeType = o.optString("mimeType", "");
            return inv;
        }
    }

    /** OCR 识别记录（替代原先的 mock 数据，供调试台展示）。 */
    public static class OcrRecord {
        public long id;
        public String fileName = "";
        public String provider = "";
        public String status = "PENDING";   // PENDING | SUCCESS | FAILED
        public String invoiceNo = "";
        public String typeLabel = "";
        public long durationMs;
        public String requestId = "";
        public String message = "";
        public String operator = "";
        public String createdAt = "";

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                o.put("fileName", fileName);
                o.put("provider", provider);
                o.put("status", status);
                o.put("invoiceNo", invoiceNo);
                o.put("typeLabel", typeLabel);
                o.put("durationMs", durationMs);
                o.put("requestId", requestId);
                o.put("message", message);
                o.put("operator", operator);
                o.put("createdAt", createdAt);
            } catch (Exception ignored) {}
            return o;
        }

        public static OcrRecord fromJson(JSONObject o) {
            OcrRecord r = new OcrRecord();
            r.id = o.optLong("id", System.currentTimeMillis());
            r.fileName = o.optString("fileName", "");
            r.provider = o.optString("provider", "");
            r.status = o.optString("status", "PENDING");
            r.invoiceNo = o.optString("invoiceNo", "");
            r.typeLabel = o.optString("typeLabel", "");
            r.durationMs = o.optLong("durationMs", 0);
            r.requestId = o.optString("requestId", "");
            r.message = o.optString("message", "");
            r.operator = o.optString("operator", "");
            r.createdAt = o.optString("createdAt", "");
            return r;
        }
    }

    public static class TimelineNode {
        public String nodeCode = "";
        public String nodeName = "";
        public String assigneeName = "";
        public String actedAt = "";
        public String state = "TODO"; // DONE | ACTIVE | RETURN | REJECT | TODO
        public String comment = "";
        public int stayHours = 0;

        public TimelineNode(String nodeCode, String nodeName, String assigneeName, String actedAt, String state, String comment) {
            this.nodeCode = nodeCode;
            this.nodeName = nodeName;
            this.assigneeName = assigneeName == null ? "" : assigneeName;
            this.actedAt = actedAt == null ? "" : actedAt;
            this.state = state;
            this.comment = comment == null ? "" : comment;
        }
    }

    public static class ChainPreviewNode {
        public final String nodeCode;
        public final String nodeName;
        public final String realName;
        public ChainPreviewNode(String nodeCode, String nodeName, String realName) {
            this.nodeCode = nodeCode;
            this.nodeName = nodeName;
            this.realName = realName;
        }
    }

    public static class ClaimDetail {
        public ClaimRow form;
        public String applicantName = "";
        public Long projectId;
        public String projectCode = "HX-2026-027";
        public String projectName = "智能传感网络校企联合项目";
        public String startDate = "2026-09-25";
        public String endDate = "2026-09-27";
        public String remark = "按学校差旅标准执行";
        public Long sourceApplyId;
        public String sourceApplyClaimNo = "SQ-2026-0901";
        public String payeeBank = "中国建设银行（城西支行）";
        public String payeeAccount = "";
        public String payeeAccountMasked = "**** 6688";
        public List<PersonItem> persons = new ArrayList<>();
        public List<LegItem> legs = new ArrayList<>();
        public List<ExpenseItem> expenses = new ArrayList<>();
        public List<InvoiceItem> invoices = new ArrayList<>();
        public List<TimelineNode> timeline = new ArrayList<>();
        public String lastReturnComment = "";

        public JSONObject toExtraJson() {
            JSONObject o = new JSONObject();
            try {
                if (projectId != null) o.put("projectId", projectId);
                o.put("projectCode", projectCode);
                o.put("projectName", projectName);
                o.put("startDate", startDate);
                o.put("endDate", endDate);
                o.put("remark", remark);
                if (sourceApplyId != null) o.put("sourceApplyId", sourceApplyId);
                o.put("sourceApplyClaimNo", sourceApplyClaimNo);
                o.put("payeeBank", payeeBank);
                o.put("payeeAccount", payeeAccount);
                o.put("payeeAccountMasked", payeeAccountMasked);
                o.put("lastReturnComment", lastReturnComment);
                JSONArray pa = new JSONArray();
                for (PersonItem p : persons) pa.put(p.toJson());
                o.put("persons", pa);
                JSONArray la = new JSONArray();
                for (LegItem l : legs) la.put(l.toJson());
                o.put("legs", la);
                JSONArray ea = new JSONArray();
                for (ExpenseItem e : expenses) ea.put(e.toJson());
                o.put("expenses", ea);
                JSONArray ia = new JSONArray();
                for (InvoiceItem i : invoices) ia.put(i.toJson());
                o.put("invoices", ia);
            } catch (Exception ignored) {}
            return o;
        }
    }

    public static class NotifyItem {
        public long id;
        public String title;
        public String content;
        public boolean readFlag;
        public String createdAt;
        public String eventKey;
        public String bizType;
        public Long bizId;

        public NotifyItem(long id, String title, String content, boolean readFlag, String createdAt,
                          String eventKey, String bizType, Long bizId) {
            this.id = id;
            this.title = title;
            this.content = content;
            this.readFlag = readFlag;
            this.createdAt = createdAt;
            this.eventKey = eventKey;
            this.bizType = bizType;
            this.bizId = bizId;
        }
    }

    public static class ProjectItem {
        public final long id;
        public final String code;
        public final String name;
        public ProjectItem(long id, String code, String name) {
            this.id = id;
            this.code = code;
            this.name = name;
        }
    }

    public static class DictItem {
        public final String dictType;
        public final String dictCode;
        public final String dictLabel;
        public DictItem(String dictType, String dictCode, String dictLabel) {
            this.dictType = dictType;
            this.dictCode = dictCode;
            this.dictLabel = dictLabel;
        }
    }

    public static class TravelApplyBrief {
        public final long id;
        public final String claimNo;
        public final String reason;
        public final String status;
        public final String startDate;
        public final String endDate;
        public TravelApplyBrief(long id, String claimNo, String reason, String status, String startDate, String endDate) {
            this.id = id;
            this.claimNo = claimNo;
            this.reason = reason;
            this.status = status;
            this.startDate = startDate;
            this.endDate = endDate;
        }
    }

    public static class OcrResultRow {
        public final String attachmentId;
        public final String provider;
        public final String status;
        public final String invoiceNo;
        public final Double amount;
        public final String failReason;
        public final String createdAt;
        public OcrResultRow(String attachmentId, String provider, String status, String invoiceNo,
                            Double amount, String failReason, String createdAt) {
            this.attachmentId = attachmentId;
            this.provider = provider;
            this.status = status;
            this.invoiceNo = invoiceNo;
            this.amount = amount;
            this.failReason = failReason;
            this.createdAt = createdAt;
        }
    }

    /* ---------------- FAQ 知识库（逐字对应 app.js） ---------------- */
    public static class FaqItem {
        public final String q;
        public final String a;
        public final List<String> kw;
        public final String cat;
        public FaqItem(String q, String a, List<String> kw, String cat) {
            this.q = q;
            this.a = a;
            this.kw = kw;
            this.cat = cat;
        }
    }

    public static class FaqCategory {
        public final String icon;
        public final String name;
        public final int count;
        public final String desc;
        public FaqCategory(String icon, String name, int count, String desc) {
            this.icon = icon;
            this.name = name;
            this.count = count;
            this.desc = desc;
        }
    }

    public static final List<FaqItem> FAQ_KNOWLEDGE = Arrays.asList(
            new FaqItem("我是新生，不清楚报销流程怎么办？",
                    "在「发起报销」页面选择出差申请或差旅报销，系统会自动显示完整审批链路，并在每一步给出填写指引；也可以点击右上角盾牌图标观看新手引导。",
                    Arrays.asList("流程","新生","新手","怎么报销","步骤"), "流程引导"),
            new FaqItem("报销单据从提交到办结需要多久？",
                    "一期核心时效目标为 1-5 个工作日；差旅报销链路为 部门领导 → 财务复核，各节点处理时限在链路中全程公开，超时系统自动催办。",
                    Arrays.asList("多久","时间","时效","办结","审批周期","几天"), "流程引导"),
            new FaqItem("为什么我报销前要先申请出差？",
                    "一期采用\"先申请后报销\"：出差申请（项目、事由、出差人、行程）经 部门领导 → 学院审批通过后，才能新建差旅报销并关联该申请。",
                    Arrays.asList("先申请","出差申请","流程","为什么","关联"), "流程引导"),
            new FaqItem("发票需要自己查验真伪吗？",
                    "不需要。上传发票后系统通过 OCR 自动识别发票代码、号码、金额、日期等要素（一期 OCR 为测试通道，识别失败可手动填写），财务复核时逐张确认。",
                    Arrays.asList("发票","验真","真伪","OCR","识别","查验"), "票据与OCR"),
            new FaqItem("系统支持哪些票据格式？",
                    "支持增值税普通/专用发票、火车票、机票行程单、定额发票、电子发票（PDF/图片）等，上传格式支持 jpg / png / pdf，单文件不超过 10MB。",
                    Arrays.asList("票据","格式","支持哪些","PDF","图片","电子发票"), "票据与OCR"),
            new FaqItem("OCR 识别不准确怎么办？",
                    "OCR 结果可手动修正；识别失败时手动填写发票号码、代码、金额、开票日期即可，不影响提交。",
                    Arrays.asList("OCR","识别不准","修改","修正","错误"), "票据与OCR"),
            new FaqItem("单据被退回后，需要重新跑一遍吗？",
                    "不需要。退回单据会保留原内容，在「我的单据 - 已退回」中点击「继续编辑」即可补充修改后重新提交，审批记录全程保留。",
                    Arrays.asList("驳回","退回","修改","重提","重新提交","被打回"), "驳回与修改"),
            new FaqItem("驳回和退回有什么区别？",
                    "退回（RETURNED）后可修改重提；驳回（REJECTED）为终态，需重新发起。两类操作审批人都必须填写意见。",
                    Arrays.asList("驳回","退回","区别","重提"), "驳回与修改"),
            new FaqItem("报销款打到哪里？",
                    "打到你在报销单中填写的本人银行卡（开户行 + 卡号）。一期流程到财务复核通过即办结（APPROVED），打款环节二期上线。",
                    Arrays.asList("打款","银行卡","转账","开户行","卡号"), "财务与打款"),
            new FaqItem("可以撤回已提交的单据吗？",
                    "一期暂未提供撤回功能；如已提交且需要修改，可联系当前审批人退回后再继续编辑。",
                    Arrays.asList("撤回","撤销","取消提交"), "安全与隐私"),
            new FaqItem("科研基金、大批采购、学生活动怎么报销？",
                    "在\"发起报销\"中选择对应类型即可。科研/项目基金需先关联项目编号；大批物资采购需附采购清单；学生活动/竞赛经费需指导老师签字后提交。",
                    Arrays.asList("科研","采购","活动","基金","竞赛"), "流程引导")
    );

    public static final List<FaqCategory> FAQ_CATEGORIES = Arrays.asList(
            new FaqCategory("clipboard", "流程引导", 4, "从发起到办结的完整步骤与时效"),
            new FaqCategory("receipt",   "票据与OCR", 3, "发票上传、识别、验真相关问题"),
            new FaqCategory("edit",      "驳回与修改", 2, "被退回后如何在线修改重新提交"),
            new FaqCategory("bank",      "财务与打款", 1, "银行卡填写与办结状态"),
            new FaqCategory("lock",      "安全与隐私", 1, "撤回与数据说明")
    );

    public static final List<String> FAQ_HOT_TAGS = Arrays.asList(
            "发票验真", "驳回修改", "大额报销", "审批多久", "OCR识别", "催办", "转账打款"
    );

    /* ---------------- 公共算法与格式化工具 ---------------- */
    private static final DecimalFormat MONEY_FMT = new DecimalFormat("#,##0.00");

    public static String money(Double n) {
        if (n == null) return "—";
        return "¥" + MONEY_FMT.format(n);
    }

    public static String fmtTime(String t) {
        if (t == null || t.isEmpty()) return "—";
        String s = t.replace('T', ' ');
        return s.length() > 16 ? s.substring(0, 16) : s;
    }

    public static String fmtNow() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(new Date());
    }

    public static String todayStr() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date());
    }

    public static boolean luhnValid(String num) {
        if (num == null) return false;
        String s = num.replaceAll("\\s", "");
        if (!s.matches("^\\d+$")) return false;
        int sum = 0;
        for (int i = 0; i < s.length(); i++) {
            int d = s.charAt(s.length() - 1 - i) - '0';
            if (i % 2 == 1) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            sum += d;
        }
        return sum % 10 == 0;
    }

    public static String normReasonText(String s) {
        if (s == null) return "";
        String cleaned = s.replaceAll("出差申请|差旅费?|报销|费用|申请|相关|赴|参加|的|与?", "");
        return cleaned.replaceAll("[^\\u4e00-\\u9fa5A-Za-z0-9]", "");
    }

    public static List<String> reasonBigrams(String s) {
        String t = normReasonText(s);
        Set<String> set = new LinkedHashSet<>();
        for (int i = 0; i < t.length() - 1; i++) {
            set.add(t.substring(i, i + 2));
        }
        return new ArrayList<>(set);
    }

    public static List<String> claimChain(ClaimRow r) {
        User u = MOCK_USERS.get(r.applicantUsername);
        String idt = (u != null && u.identity != null) ? u.identity : "teacher";
        boolean needAdvisor = ("FUND".equals(r.claimType) || "PURCHASE".equals(r.claimType) || "ACTIVITY".equals(r.claimType))
                && "student".equals(idt);
        if ("TRAVEL_APPLY".equals(r.claimType)) return Arrays.asList("LEADER", "COLLEGE");
        if ("FUND".equals(r.claimType)) return needAdvisor
                ? Arrays.asList("TEACHER_SPONSOR", "COLLEGE", "FINANCE")
                : Arrays.asList("COLLEGE", "FINANCE");
        if ("PURCHASE".equals(r.claimType)) return needAdvisor
                ? Arrays.asList("TEACHER_SPONSOR", "LEADER", "ASSET", "FINANCE")
                : Arrays.asList("LEADER", "ASSET", "FINANCE");
        if ("ACTIVITY".equals(r.claimType)) return needAdvisor
                ? Arrays.asList("TEACHER_SPONSOR", "STUDENT_AFFAIR", "FINANCE")
                : Arrays.asList("STUDENT_AFFAIR", "FINANCE");
        return Arrays.asList("LEADER", "FINANCE");
    }

    public static Assignee nextAssignee(String claimType, String applicantIdentity) {
        String idt = (applicantIdentity != null && !applicantIdentity.isEmpty()) ? applicantIdentity : "teacher";
        boolean needSponsor = ("FUND".equals(claimType) || "PURCHASE".equals(claimType) || "ACTIVITY".equals(claimType))
                && "student".equals(idt);
        if (needSponsor) return new Assignee("王老师", "wang", "TEACHER_SPONSOR");
        if ("FUND".equals(claimType)) return new Assignee("周院长", "zhou", "COLLEGE");
        if ("PURCHASE".equals(claimType)) return new Assignee("李主任", "li", "LEADER");
        if ("ACTIVITY".equals(claimType)) return new Assignee("李主任", "li", "STUDENT_AFFAIR");
        return new Assignee("李主任", "li", "LEADER");
    }

    public static List<ChainPreviewNode> mockChainPreview(String claimType, String identity) {
        String idt = (identity != null && !identity.isEmpty()) ? identity : "teacher";
        boolean needSponsor = ("FUND".equals(claimType) || "PURCHASE".equals(claimType) || "ACTIVITY".equals(claimType))
                && "student".equals(idt);
        List<ChainPreviewNode> nodes = new ArrayList<>();
        if (needSponsor) {
            String sponsorLabel = "FUND".equals(claimType) ? "指导老师（项目负责人）" : "指导老师";
            nodes.add(new ChainPreviewNode("TEACHER_SPONSOR", sponsorLabel, NODE_ASSIGNEE.get("TEACHER_SPONSOR").name));
        }
        if ("TRAVEL_APPLY".equals(claimType)) {
            nodes.add(new ChainPreviewNode("LEADER", NODE_LABEL.get("LEADER"), NODE_ASSIGNEE.get("LEADER").name));
            nodes.add(new ChainPreviewNode("COLLEGE", NODE_LABEL.get("COLLEGE"), NODE_ASSIGNEE.get("COLLEGE").name));
        } else if ("TRAVEL_CLAIM".equals(claimType)) {
            nodes.add(new ChainPreviewNode("LEADER", NODE_LABEL.get("LEADER"), NODE_ASSIGNEE.get("LEADER").name));
            nodes.add(new ChainPreviewNode("FINANCE", NODE_LABEL.get("FINANCE"), NODE_ASSIGNEE.get("FINANCE").name));
        } else if ("FUND".equals(claimType)) {
            nodes.add(new ChainPreviewNode("COLLEGE", NODE_LABEL.get("COLLEGE"), NODE_ASSIGNEE.get("COLLEGE").name));
            nodes.add(new ChainPreviewNode("FINANCE", NODE_LABEL.get("FINANCE"), NODE_ASSIGNEE.get("FINANCE").name));
        } else if ("PURCHASE".equals(claimType)) {
            nodes.add(new ChainPreviewNode("LEADER", NODE_LABEL.get("LEADER"), NODE_ASSIGNEE.get("LEADER").name));
            nodes.add(new ChainPreviewNode("ASSET", NODE_LABEL.get("ASSET"), NODE_ASSIGNEE.get("ASSET").name));
            nodes.add(new ChainPreviewNode("FINANCE", NODE_LABEL.get("FINANCE"), NODE_ASSIGNEE.get("FINANCE").name));
        } else if ("ACTIVITY".equals(claimType)) {
            nodes.add(new ChainPreviewNode("STUDENT_AFFAIR", NODE_LABEL.get("STUDENT_AFFAIR"), NODE_ASSIGNEE.get("STUDENT_AFFAIR").name));
            nodes.add(new ChainPreviewNode("FINANCE", NODE_LABEL.get("FINANCE"), NODE_ASSIGNEE.get("FINANCE").name));
        }
        return nodes;
    }

    public static List<Object> pageList(int cur, int pages) {
        List<Object> out = new ArrayList<>();
        if (pages <= 7) {
            for (int i = 1; i <= pages; i++) out.add(i);
            return out;
        }
        Set<Integer> s = new LinkedHashSet<>();
        int[] candidates = new int[]{1, cur - 1, cur, cur + 1, pages};
        for (int p : candidates) {
            if (p >= 1 && p <= pages) s.add(p);
        }
        List<Integer> sorted = new ArrayList<>(s);
        Collections.sort(sorted);
        int prev = 0;
        for (int p : sorted) {
            if (p - prev > 1) out.add("…");
            out.add(p);
            prev = p;
        }
        return out;
    }
}
