package com.competition.invoice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 审核结果响应 - 返回给前端的完整审核信息
 */
public class VerificationResponse {

    private Long requestId;
    private String status;
    private String buyerName;
    private String sellerName;
    private BigDecimal invoiceAmount;
    private BigDecimal invoiceTaxRate;
    private String goodsDescription;
    private String contractFileName;
    private LocalDateTime submittedAt;

    // 合同提取结果
    private BigDecimal contractTaxRate;
    private BigDecimal contractAmount;
    private String contractTaxType;
    private String keyClauseText; // 关键条款原文（可溯源）
    private BigDecimal extractionConfidence;

    // 比对结果
    private String overallVerdict;      // PASS / REVIEW / REJECT
    private BigDecimal confidence;
    private Boolean taxRateMatch;
    private Boolean amountMatch;
    private Boolean companyMatch;
    private List<String> riskItems;
    private String suggestion;
    private String detailNote;

    // Getters and Setters

    public Long getRequestId() {
        return requestId;
    }

    public void setRequestId(Long requestId) {
        this.requestId = requestId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getBuyerName() {
        return buyerName;
    }

    public void setBuyerName(String buyerName) {
        this.buyerName = buyerName;
    }

    public String getSellerName() {
        return sellerName;
    }

    public void setSellerName(String sellerName) {
        this.sellerName = sellerName;
    }

    public BigDecimal getInvoiceAmount() {
        return invoiceAmount;
    }

    public void setInvoiceAmount(BigDecimal invoiceAmount) {
        this.invoiceAmount = invoiceAmount;
    }

    public BigDecimal getInvoiceTaxRate() {
        return invoiceTaxRate;
    }

    public void setInvoiceTaxRate(BigDecimal invoiceTaxRate) {
        this.invoiceTaxRate = invoiceTaxRate;
    }

    public String getGoodsDescription() {
        return goodsDescription;
    }

    public void setGoodsDescription(String goodsDescription) {
        this.goodsDescription = goodsDescription;
    }

    public String getContractFileName() {
        return contractFileName;
    }

    public void setContractFileName(String contractFileName) {
        this.contractFileName = contractFileName;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public BigDecimal getContractTaxRate() {
        return contractTaxRate;
    }

    public void setContractTaxRate(BigDecimal contractTaxRate) {
        this.contractTaxRate = contractTaxRate;
    }

    public BigDecimal getContractAmount() {
        return contractAmount;
    }

    public void setContractAmount(BigDecimal contractAmount) {
        this.contractAmount = contractAmount;
    }

    public String getContractTaxType() {
        return contractTaxType;
    }

    public void setContractTaxType(String contractTaxType) {
        this.contractTaxType = contractTaxType;
    }

    public String getKeyClauseText() {
        return keyClauseText;
    }

    public void setKeyClauseText(String keyClauseText) {
        this.keyClauseText = keyClauseText;
    }

    public BigDecimal getExtractionConfidence() {
        return extractionConfidence;
    }

    public void setExtractionConfidence(BigDecimal extractionConfidence) {
        this.extractionConfidence = extractionConfidence;
    }

    public String getOverallVerdict() {
        return overallVerdict;
    }

    public void setOverallVerdict(String overallVerdict) {
        this.overallVerdict = overallVerdict;
    }

    public BigDecimal getConfidence() {
        return confidence;
    }

    public void setConfidence(BigDecimal confidence) {
        this.confidence = confidence;
    }

    public Boolean getTaxRateMatch() {
        return taxRateMatch;
    }

    public void setTaxRateMatch(Boolean taxRateMatch) {
        this.taxRateMatch = taxRateMatch;
    }

    public Boolean getAmountMatch() {
        return amountMatch;
    }

    public void setAmountMatch(Boolean amountMatch) {
        this.amountMatch = amountMatch;
    }

    public Boolean getCompanyMatch() {
        return companyMatch;
    }

    public void setCompanyMatch(Boolean companyMatch) {
        this.companyMatch = companyMatch;
    }

    public List<String> getRiskItems() {
        return riskItems;
    }

    public void setRiskItems(List<String> riskItems) {
        this.riskItems = riskItems;
    }

    public String getSuggestion() {
        return suggestion;
    }

    public void setSuggestion(String suggestion) {
        this.suggestion = suggestion;
    }

    public String getDetailNote() {
        return detailNote;
    }

    public void setDetailNote(String detailNote) {
        this.detailNote = detailNote;
    }
}
