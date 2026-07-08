package com.competition.invoice.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 开票申请表 - 销售提交的开票申请
 */
@Entity
@Table(name = "invoice_request")
public class InvoiceRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 购买方名称 */
    @Column(nullable = false, length = 200)
    private String buyerName;

    /** 销售方名称 */
    @Column(nullable = false, length = 200)
    private String sellerName;

    /** 开票金额（含税） */
    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal invoiceAmount;

    /** 销售自己填写的税率（%） */
    @Column(precision = 5, scale = 2)
    private BigDecimal taxRate;

    /** 商品/服务描述 */
    @Column(length = 1000)
    private String goodsDescription;

    /** 发票类型：增值税专用发票/增值税普通发票 */
    @Column(length = 50)
    private String invoiceType;

    /** 合同文件在服务器上的路径 */
    @Column(length = 500)
    private String contractFilePath;

    /** 合同原始文件名 */
    @Column(length = 300)
    private String contractFileName;

    /** 状态 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Status status = Status.PENDING;

    /** 提交人 */
    @Column(length = 100)
    private String createdBy;

    /** 提交时间 */
    @Column(nullable = false)
    private LocalDateTime createdAt;

    /** 审核完成时间 */
    private LocalDateTime reviewedAt;

    public enum Status {
        /** 待审核 */
        PENDING,
        /** AI 已分析，等待决策 */
        AI_VERIFIED,
        /** 自动通过 */
        APPROVED,
        /** 已驳回 */
        REJECTED,
        /** 需人工复核 */
        MANUAL_REVIEW
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = Status.PENDING;
        }
    }

    // Getters and Setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate) {
        this.taxRate = taxRate;
    }

    public String getGoodsDescription() {
        return goodsDescription;
    }

    public void setGoodsDescription(String goodsDescription) {
        this.goodsDescription = goodsDescription;
    }

    public String getInvoiceType() {
        return invoiceType;
    }

    public void setInvoiceType(String invoiceType) {
        this.invoiceType = invoiceType;
    }

    public String getContractFilePath() {
        return contractFilePath;
    }

    public void setContractFilePath(String contractFilePath) {
        this.contractFilePath = contractFilePath;
    }

    public String getContractFileName() {
        return contractFileName;
    }

    public void setContractFileName(String contractFileName) {
        this.contractFileName = contractFileName;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(LocalDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }
}
