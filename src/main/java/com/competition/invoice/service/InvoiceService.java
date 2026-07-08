package com.competition.invoice.service;

import com.competition.invoice.dto.InvoiceSubmitRequest;
import com.competition.invoice.dto.VerificationResponse;
import com.competition.invoice.entity.ContractExtraction;
import com.competition.invoice.entity.InvoiceRequest;
import com.competition.invoice.entity.InvoiceRequest.Status;
import com.competition.invoice.entity.VerificationResult;
import com.competition.invoice.entity.VerificationResult.Verdict;
import com.competition.invoice.repository.ContractExtractionRepository;
import com.competition.invoice.repository.InvoiceRequestRepository;
import com.competition.invoice.repository.VerificationResultRepository;
import com.competition.invoice.service.ContractParserService.ContractFile;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * 发票业务编排服务
 * 协调合同解析 → AI 提取 → AI 比对 → 审核决策的完整流程
 */
@Service
public class InvoiceService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceService.class);

    private final InvoiceRequestRepository invoiceRepo;
    private final ContractExtractionRepository extractionRepo;
    private final VerificationResultRepository verificationRepo;
    private final ContractParserService contractParser;
    private final AIExtractionService extractionService;
    private final VerificationService verificationService;
    private final ObjectMapper objectMapper;

    public InvoiceService(InvoiceRequestRepository invoiceRepo,
                          ContractExtractionRepository extractionRepo,
                          VerificationResultRepository verificationRepo,
                          ContractParserService contractParser,
                          AIExtractionService extractionService,
                          VerificationService verificationService,
                          ObjectMapper objectMapper) {
        this.invoiceRepo = invoiceRepo;
        this.extractionRepo = extractionRepo;
        this.verificationRepo = verificationRepo;
        this.contractParser = contractParser;
        this.extractionService = extractionService;
        this.verificationService = verificationService;
        this.objectMapper = objectMapper;
    }

    /**
     * 完整的开票申请 + AI 审核流程
     *
     * 流程：
     * 1. 保存发票申请
     * 2. 保存并解析合同 PDF
     * 3. AI 提取合同关键字段
     * 4. AI 比对发票与合同
     * 5. 根据比对结果自动决定状态
     */
    @Transactional
    public VerificationResponse processInvoiceRequest(InvoiceSubmitRequest submitRequest,
                                                       MultipartFile contractFile) throws IOException {
        // Step 1: 创建开票申请
        InvoiceRequest invoiceRequest = new InvoiceRequest();
        invoiceRequest.setBuyerName(submitRequest.getBuyerName());
        invoiceRequest.setSellerName(submitRequest.getSellerName());
        invoiceRequest.setInvoiceAmount(submitRequest.getInvoiceAmount());
        invoiceRequest.setTaxRate(submitRequest.getTaxRate());
        invoiceRequest.setGoodsDescription(submitRequest.getGoodsDescription());
        invoiceRequest.setInvoiceType(
                submitRequest.getInvoiceType() != null ? submitRequest.getInvoiceType() : "增值税专用发票"
        );
        invoiceRequest.setCreatedBy(
                submitRequest.getCreatedBy() != null ? submitRequest.getCreatedBy() : "销售代表"
        );
        invoiceRequest.setStatus(Status.PENDING);

        // Step 2: 保存合同文件
        ContractFile file = contractParser.saveContract(contractFile);
        invoiceRequest.setContractFilePath(file.filePath());
        invoiceRequest.setContractFileName(file.originalFileName());

        invoiceRequest = invoiceRepo.save(invoiceRequest);
        log.info("开票申请已保存, id={}", invoiceRequest.getId());

        // Step 3: 提取合同文本
        String contractText;
        try {
            contractText = contractParser.extractText(file.filePath());
        } catch (IOException e) {
            log.error("合同文本提取失败", e);
            invoiceRequest.setStatus(Status.MANUAL_REVIEW);
            invoiceRepo.save(invoiceRequest);
            return buildErrorResponse(invoiceRequest, "合同文件无法解析，可能是扫描件或加密文件，请上传可读取的 PDF");
        }

        if (contractText.length() < 20) {
            invoiceRequest.setStatus(Status.MANUAL_REVIEW);
            invoiceRepo.save(invoiceRequest);
            return buildErrorResponse(invoiceRequest, "合同文本内容过少，可能为图片扫描件，建议先进行 OCR 识别后重新上传");
        }

        // Step 4: AI 提取合同关键字段
        ContractExtraction extraction;
        try {
            extraction = extractionService.extract(invoiceRequest.getId(), contractText);
        } catch (Exception e) {
            log.error("AI 合同提取失败", e);
            invoiceRequest.setStatus(Status.MANUAL_REVIEW);
            invoiceRepo.save(invoiceRequest);
            return buildErrorResponse(invoiceRequest, "AI 合同提取异常: " + e.getMessage());
        }

        invoiceRequest.setStatus(Status.AI_VERIFIED);

        // Step 5: AI 比对
        VerificationResult verification;
        try {
            verification = verificationService.verify(invoiceRequest, extraction);
        } catch (Exception e) {
            log.error("AI 比对失败", e);
            invoiceRequest.setStatus(Status.MANUAL_REVIEW);
            invoiceRepo.save(invoiceRequest);
            return buildErrorResponse(invoiceRequest, "AI 比对异常: " + e.getMessage());
        }

        // Step 6: 根据比对结果决定最终状态
        Status finalStatus = verificationService.determineStatus(verification);
        invoiceRequest.setStatus(finalStatus);
        invoiceRequest.setReviewedAt(LocalDateTime.now());
        invoiceRepo.save(invoiceRequest);

        log.info("审核流程完成, requestId={}, status={}, verdict={}",
                invoiceRequest.getId(), finalStatus, verification.getOverallVerdict());

        // Step 7: 构建响应
        return buildResponse(invoiceRequest, extraction, verification);
    }

    /**
     * 获取审核详情
     */
    public VerificationResponse getVerificationDetail(Long requestId) {
        InvoiceRequest invoice = invoiceRepo.findById(requestId)
                .orElseThrow(() -> new RuntimeException("开票申请不存在: " + requestId));

        Optional<ContractExtraction> extractionOpt = extractionRepo.findByInvoiceRequestId(requestId);
        Optional<VerificationResult> verificationOpt = verificationRepo.findByInvoiceRequestId(requestId);

        if (extractionOpt.isPresent() && verificationOpt.isPresent()) {
            return buildResponse(invoice, extractionOpt.get(), verificationOpt.get());
        } else if (extractionOpt.isPresent()) {
            return buildPendingResponse(invoice, extractionOpt.get());
        } else {
            return buildPendingResponse(invoice, null);
        }
    }

    /**
     * 获取所有开票申请列表
     */
    public List<VerificationResponse> getAllRequests() {
        List<InvoiceRequest> requests = invoiceRepo.findAllByOrderByCreatedAtDesc();
        return requests.stream()
                .map(r -> {
                    try {
                        return getVerificationDetail(r.getId());
                    } catch (Exception e) {
                        return buildMinimalResponse(r);
                    }
                })
                .toList();
    }

    /**
     * 构建完整审核响应
     */
    private VerificationResponse buildResponse(InvoiceRequest invoice,
                                                ContractExtraction extraction,
                                                VerificationResult verification) {
        VerificationResponse resp = buildBaseResponse(invoice);

        // 合同提取信息
        resp.setContractTaxRate(extraction.getTaxRate());
        resp.setContractAmount(extraction.getContractAmount());
        resp.setContractTaxType(extraction.getTaxType());
        resp.setKeyClauseText(extraction.getKeyClauseText());
        resp.setExtractionConfidence(extraction.getExtractionConfidence());

        // 比对结果
        resp.setOverallVerdict(verification.getOverallVerdict().name());
        resp.setConfidence(verification.getConfidence());
        resp.setTaxRateMatch(verification.getTaxRateMatch());
        resp.setAmountMatch(verification.getAmountMatch());
        resp.setCompanyMatch(verification.getCompanyMatch());
        resp.setDetailNote(verification.getDetailNote());
        resp.setSuggestion(verification.getSuggestion());

        // 风险项
        if (verification.getRiskItems() != null) {
            try {
                String[] risks = objectMapper.readValue(verification.getRiskItems(), String[].class);
                resp.setRiskItems(Arrays.asList(risks));
            } catch (Exception e) {
                resp.setRiskItems(List.of());
            }
        } else {
            resp.setRiskItems(List.of());
        }

        return resp;
    }

    private VerificationResponse buildPendingResponse(InvoiceRequest invoice, ContractExtraction extraction) {
        VerificationResponse resp = buildBaseResponse(invoice);
        resp.setOverallVerdict("PENDING");
        if (extraction != null) {
            resp.setContractTaxRate(extraction.getTaxRate());
            resp.setContractAmount(extraction.getContractAmount());
            resp.setContractTaxType(extraction.getTaxType());
            resp.setKeyClauseText(extraction.getKeyClauseText());
            resp.setExtractionConfidence(extraction.getExtractionConfidence());
        }
        return resp;
    }

    private VerificationResponse buildMinimalResponse(InvoiceRequest invoice) {
        VerificationResponse resp = new VerificationResponse();
        resp.setRequestId(invoice.getId());
        resp.setStatus(invoice.getStatus().name());
        resp.setBuyerName(invoice.getBuyerName());
        resp.setSubmittedAt(invoice.getCreatedAt());
        resp.setOverallVerdict(invoice.getStatus().name());
        resp.setRiskItems(List.of());
        return resp;
    }

    private VerificationResponse buildErrorResponse(InvoiceRequest invoice, String errorMsg) {
        VerificationResponse resp = buildBaseResponse(invoice);
        resp.setOverallVerdict("ERROR");
        resp.setSuggestion(errorMsg);
        resp.setRiskItems(List.of(errorMsg));
        return resp;
    }

    private VerificationResponse buildBaseResponse(InvoiceRequest invoice) {
        VerificationResponse resp = new VerificationResponse();
        resp.setRequestId(invoice.getId());
        resp.setStatus(invoice.getStatus().name());
        resp.setBuyerName(invoice.getBuyerName());
        resp.setSellerName(invoice.getSellerName());
        resp.setInvoiceAmount(invoice.getInvoiceAmount());
        resp.setInvoiceTaxRate(invoice.getTaxRate());
        resp.setGoodsDescription(invoice.getGoodsDescription());
        resp.setContractFileName(invoice.getContractFileName());
        resp.setSubmittedAt(invoice.getCreatedAt());
        return resp;
    }
}
