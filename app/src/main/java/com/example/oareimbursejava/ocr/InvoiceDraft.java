package com.example.oareimbursejava.ocr;

import com.example.oareimbursejava.model.Models.InvoiceItem;

import java.util.Locale;

/**
 * 一张发票的结构化识别结果。纯数据对象，不依赖任何 UI 或 Android 组件，
 * 便于在 Activity、View、单元测试之间传递。
 */
public final class InvoiceDraft {

    public String subType = "";      // VatSpecialInvoice / VatElectronicInvoiceFull / ElectronicTrainTicketFull …
    public String typeLabel = "";    // 票种中文名
    public String code = "";         // 发票代码（全电票为空）
    public String number = "";       // 发票号码
    public String issueDate = "";    // 统一成 yyyy-MM-dd
    public String checkCode = "";    // 校验码后 6 位
    public String seller = "";
    public String sellerTaxNo = "";
    public String buyer = "";
    public String buyerTaxNo = "";
    public Double total;             // 价税合计
    public Double tax;               // 税额
    public Double pretax;            // 不含税金额
    public String qrRaw = "";        // 票面二维码原始串
    public String rawAmount = "";    // 识别到的金额原文本，留痕用
    public float confidence = 0f;
    public String source = "OCR";    // OCR | SCAN | MANUAL

    /** 把识别结果灌进报销单的发票对象，同时保留识别原值。 */
    public void applyTo(InvoiceItem inv) {
        if (!subType.isEmpty()) inv.subType = subType;
        if (!typeLabel.isEmpty()) inv.typeLabel = typeLabel;
        if (!code.isEmpty()) inv.invoiceCode = code;
        if (!number.isEmpty()) inv.invoiceNo = number;
        if (!issueDate.isEmpty()) inv.issueDate = issueDate;
        if (!checkCode.isEmpty()) inv.checkCode = checkCode;
        if (!seller.isEmpty()) inv.sellerName = seller;
        if (!sellerTaxNo.isEmpty()) inv.sellerTaxNo = sellerTaxNo;
        if (!buyer.isEmpty()) inv.buyerName = buyer;
        if (total != null) inv.amount = total;
        inv.taxAmount = tax;
        inv.pretaxAmount = pretax;
        if (!qrRaw.isEmpty()) inv.qrRaw = qrRaw;
        inv.ocrRawAmount = rawAmount != null && !rawAmount.isEmpty() ? rawAmount : money(total);
        inv.source = source;
        inv.ocrStatus = "SUCCESS";
        inv.invoiceType = mapInvoiceType();
    }

    private String mapInvoiceType() {
        if (subType.contains("Train")) return "TRAIN";
        if (subType.contains("Flight")) return "FLIGHT";
        if (subType.contains("Quota")) return "QUOTA";
        if (subType.contains("Full")) return "E_INVOICE";
        if (subType.contains("Vat")) return "VAT";
        return "OTHER";
    }

    public static String money(Double v) {
        return v == null ? "" : String.format(Locale.CHINA, "%.2f", v);
    }

    public String summary() {
        StringBuilder sb = new StringBuilder();
        sb.append(typeLabel.isEmpty() ? (subType.isEmpty() ? "发票" : subType) : typeLabel);
        if (!number.isEmpty()) sb.append(" · ").append(number);
        if (total != null) sb.append(" · ¥").append(money(total));
        return sb.toString();
    }
}
