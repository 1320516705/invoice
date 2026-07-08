package com.competition.invoice.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * AI 合同提取结果 - AI 从合同中识别出的结构化字段
 */
@Entity
@Table(name = "contract_extraction")
public class ContractExtraction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 关联的开票申请ID */
    @Column(nullable = false)
    private Long invoiceRequestId;

    /** 合同中识别出的销售方（乙方） */
    @Column(length = 200)
    private String sellerName;

    /** 合同中识别出的购买方（甲方） */
    @Column(length = 200)
    private String buyerName;

    /** 合同金额 */
    @Column(precision = 18, scale = 2)
    private BigDecimal contractAmount;

    /** 合同中识别出的税率（%） */
    @Column(precision = 5, scale = 2)
    private BigDecimal taxRate;

    /** 增值税类型 */
    @Column(length = 50)
    private String taxType;

    /** 商品/服务描述 */
    @Column(length = 1000)
    private String goodsOrService;

    /** 合同签订日期 */
    private LocalDate contractDate;

    /** 合同金额是否含税 */
    @Column(length = 10)
    private String amountIncludesTax;

    /** 与税率相关的关键条款原文（可溯源） */
    @Column(columnDefinition = "TEXT")
    private String keyClauseText;

    /** AI 提取置信度 (0.0 - 1.0) */
    @Column(precision = 4, scale = 3)
    private BigDecimal extractionConfidence;

    /** AI 原始返回的完整 JSON */
    @Column(columnDefinition = "TEXT")
    private String rawAiResponse;

    @Column(nullable = false)
    private LocalDateTime createdAt;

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

    public String getSellerName() {
        return sellerName;
    }

    public void setSellerName(String sellerName) {
        this.sellerName = sellerName;
    }

    public String getBuyerName() {
        return buyerName;
    }

    public void setBuyerName(String buyerName) {
        this.buyerName = buyerName;
    }

    public BigDecimal getContractAmount() {
        return contractAmount;
    }

    public void setContractAmount(BigDecimal contractAmount) {
        this.contractAmount = contractAmount;
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate) {
        this.taxRate = taxRate;
    }

    public String getTaxType() {
        return taxType;
    }

    public void setTaxType(String taxType) {
        this.taxType = taxType;
    }

    public String getGoodsOrService() {
        return goodsOrService;
    }

    public void setGoodsOrService(String goodsOrService) {
        this.goodsOrService = goodsOrService;
    }

    public LocalDate getContractDate() {
        return contractDate;
    }

    public void setContractDate(LocalDate contractDate) {
        this.contractDate = contractDate;
    }

    public String getAmountIncludesTax() {
        return amountIncludesTax;
    }

    public void setAmountIncludesTax(String amountIncludesTax) {
        this.amountIncludesTax = amountIncludesTax;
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
