package com.competition.invoice.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * AI 比对审核结果 - AI 比对发票与合同的结论
 */
@Entity
@Table(name = "verification_result")
public class VerificationResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 关联的开票申请ID */
    @Column(nullable = false, unique = true)
    private Long invoiceRequestId;

    /** 税率是否匹配 */
    private Boolean taxRateMatch;

    /** 金额是否匹配 */
    private Boolean amountMatch;

    /** 公司主体是否匹配 */
    private Boolean companyMatch;

    /** 合同中税率 */
    @Column(precision = 5, scale = 2)
    private BigDecimal contractTaxRate;

    /** 发票中税率 */
    @Column(precision = 5, scale = 2)
    private BigDecimal invoiceTaxRate;

    /** 合同金额 */
    @Column(precision = 18, scale = 2)
    private BigDecimal contractAmount;

    /** 发票金额 */
    @Column(precision = 18, scale = 2)
    private BigDecimal invoiceAmount;

    /** 综合判定 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Verdict overallVerdict;

    /** AI 比对置信度 (0.0 - 1.0) */
    @Column(precision = 4, scale = 3)
    private BigDecimal confidence;

    /** 风险项列表（JSON 数组） */
    @Column(columnDefinition = "TEXT")
    private String riskItems;

    /** AI 建议 */
    @Column(columnDefinition = "TEXT")
    private String suggestion;

    /** 比对详细说明 */
    @Column(columnDefinition = "TEXT")
    private String detailNote;

    /** AI 原始返回的完整 JSON */
    @Column(columnDefinition = "TEXT")
    private String rawAiResponse;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public enum Verdict {
        /** 审核通过，可自动开票 */
        PASS,
        /** 存在疑点，需人工复核 */
        REVIEW,
        /** 明显不符，驳回 */
        REJECT
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    // Getters and Setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getInvoiceRequestId() {
        return invoiceRequestId;
    }

    public void setInvoiceRequestId(Long invoiceRequestId) {
        this.invoiceRequestId = invoiceRequestId;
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

    public BigDecimal getContractTaxRate() {
        return contractTaxRate;
    }

    public void setContractTaxRate(BigDecimal contractTaxRate) {
        this.contractTaxRate = contractTaxRate;
    }

    public BigDecimal getInvoiceTaxRate() {
        return invoiceTaxRate;
    }

    public void setInvoiceTaxRate(BigDecimal invoiceTaxRate) {
        this.invoiceTaxRate = invoiceTaxRate;
    }

    public BigDecimal getContractAmount() {
        return contractAmount;
    }

    public void setContractAmount(BigDecimal contractAmount) {
        this.contractAmount = contractAmount;
    }

    public BigDecimal getInvoiceAmount() {
        return invoiceAmount;
    }

    public void setInvoiceAmount(BigDecimal invoiceAmount) {
        this.invoiceAmount = invoiceAmount;
    }

    public Verdict getOverallVerdict() {
        return overallVerdict;
    }

    public void setOverallVerdict(Verdict overallVerdict) {
        this.overallVerdict = overallVerdict;
    }

    public BigDecimal getConfidence() {
        return confidence;
    }

    public void setConfidence(BigDecimal confidence) {
        this.confidence = confidence;
    }

    public String getRiskItems() {
        return riskItems;
    }

    public void setRiskItems(String riskItems) {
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

    public String getRawAiResponse() {
        return rawAiResponse;
    }

    public void setRawAiResponse(String rawAiResponse) {
        this.rawAiResponse = rawAiResponse;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
