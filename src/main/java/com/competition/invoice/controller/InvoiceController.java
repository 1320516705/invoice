package com.competition.invoice.controller;

import com.competition.invoice.dto.InvoiceSubmitRequest;
import com.competition.invoice.dto.VerificationResponse;
import com.competition.invoice.service.InvoiceService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 开票审核 REST API
 */
@RestController
@RequestMapping("/api")
public class InvoiceController {

    private static final Logger log = LoggerFactory.getLogger(InvoiceController.class);

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    /**
     * 提交开票申请 + 上传合同 → AI 自动审核
     *
     * POST /api/invoice/submit
     * Content-Type: multipart/form-data
     *
     * 表单字段：
     * - buyerName: 购买方名称
     * - sellerName: 销售方名称
     * - invoiceAmount: 开票金额
     * - taxRate: 税率
     * - goodsDescription: 商品/服务描述
     * - invoiceType: 发票类型
     * - createdBy: 提交人
     * - contractFile: 合同文件（PDF）
     */
    @PostMapping("/invoice/submit")
    public ResponseEntity<?> submitInvoice(
            @Valid @ModelAttribute InvoiceSubmitRequest request,
            @RequestParam("contractFile") MultipartFile contractFile) {

        if (contractFile.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", "请上传合同文件"));
        }

        log.info("收到开票申请: buyer={}, amount={}, taxRate={}%, file={}",
                request.getBuyerName(), request.getInvoiceAmount(),
                request.getTaxRate(), contractFile.getOriginalFilename());

        try {
            VerificationResponse result = invoiceService.processInvoiceRequest(request, contractFile);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "审核完成",
                    "data", result
            ));
        } catch (Exception e) {
            log.error("处理开票申请失败", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("success", false, "message", "处理失败: " + e.getMessage()));
        }
    }

    /**
     * 获取审核详情
     */
    @GetMapping("/invoice/{id}")
    public ResponseEntity<?> getInvoiceDetail(@PathVariable Long id) {
        try {
            VerificationResponse detail = invoiceService.getVerificationDetail(id);
            return ResponseEntity.ok(Map.of("success", true, "data", detail));
        } catch (Exception e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    /**
     * 获取所有开票申请列表
     */
    @GetMapping("/invoices")
    public ResponseEntity<?> getAllInvoices() {
        List<VerificationResponse> list = invoiceService.getAllRequests();
        return ResponseEntity.ok(Map.of("success", true, "data", list));
    }

    /**
     * 健康检查
     */
    @GetMapping("/health")
    public ResponseEntity<?> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "AI 智能开票审核系统",
                "version", "1.0.0"
        ));
    }
}
