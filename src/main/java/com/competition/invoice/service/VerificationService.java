package com.competition.invoice.service;

import com.competition.invoice.config.AIConfig.AnthropicProperties;
import com.competition.invoice.entity.ContractExtraction;
import com.competition.invoice.entity.InvoiceRequest;
import com.competition.invoice.entity.VerificationResult;
import com.competition.invoice.entity.VerificationResult.Verdict;
import com.competition.invoice.repository.VerificationResultRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.*;

/**
 * AI 发票审核比对服务
 * 将合同提取结果与发票申请内容进行逐项比对，给出审核结论
 */
@Service
public class VerificationService {

    private static final Logger log = LoggerFactory.getLogger(VerificationService.class);

    private final RestTemplate restTemplate;
    private final AnthropicProperties properties;
    private final VerificationResultRepository verificationRepo;
    private final AIExtractionService extractionService;
    private final ObjectMapper objectMapper;

    public VerificationService(RestTemplate restTemplate,
                               AnthropicProperties properties,
                               VerificationResultRepository verificationRepo,
                               AIExtractionService extractionService,
                               ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.properties = properties;
        this.verificationRepo = verificationRepo;
        this.extractionService = extractionService;
        this.objectMapper = objectMapper;
    }

    /**
     * 比对合同提取结果与发票申请，返回审核结论
     */
    public VerificationResult verify(InvoiceRequest invoiceRequest, ContractExtraction extraction) {
        log.info("开始 AI 发票比对, requestId={}", invoiceRequest.getId());

        // 构建合同和发票的 JSON 表示
        String contractJson = buildContractJson(extraction);
        String invoiceJson = buildInvoiceJson(invoiceRequest);

        String systemPrompt = extractionService.buildVerificationSystemPrompt();
        String userPrompt = extractionService.buildVerificationUserPrompt(contractJson, invoiceJson);

        String aiResponse;
        if (properties.isDemoMode()) {
            log.info("Demo 模式：使用模拟比对结果");
            aiResponse = getDemoVerificationResponse(invoiceRequest, extraction);
        } else {
            aiResponse = callClaudeAPI(systemPrompt, userPrompt);
        }

        VerificationResult result = parseVerificationResponse(invoiceRequest.getId(), invoiceRequest, extraction, aiResponse);
        verificationRepo.save(result);

        log.info("AI 比对完成: verdict={}, confidence={}, taxRateMatch={}, amountMatch={}",
                result.getOverallVerdict(), result.getConfidence(),
                result.getTaxRateMatch(), result.getAmountMatch());

        return result;
    }

    /**
     * 构建合同信息 JSON
     */
    private String buildContractJson(ContractExtraction e) {
        try {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("sellerName", e.getSellerName());
            map.put("buyerName", e.getBuyerName());
            map.put("contractAmount", e.getContractAmount());
            map.put("taxRate", e.getTaxRate());
            map.put("taxType", e.getTaxType());
            map.put("goodsOrService", e.getGoodsOrService());
            map.put("contractDate", e.getContractDate() != null ? e.getContractDate().toString() : null);
            map.put("amountIncludesTax", e.getAmountIncludesTax());
            map.put("extractionConfidence", e.getExtractionConfidence());
            return objectMapper.writeValueAsString(map);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }

    /**
     * 构建发票信息 JSON
     */
    private String buildInvoiceJson(InvoiceRequest r) {
        try {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("buyerName", r.getBuyerName());
            map.put("sellerName", r.getSellerName());
            map.put("invoiceAmount", r.getInvoiceAmount());
            map.put("taxRate", r.getTaxRate());
            map.put("goodsDescription", r.getGoodsDescription());
            map.put("invoiceType", r.getInvoiceType());
            return objectMapper.writeValueAsString(map);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }

    /**
     * 调用 Claude API 进行比对
     */
    private String callClaudeAPI(String systemPrompt, String userMessage) {
        String url = properties.getBaseUrl() + "/v1/messages";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-api-key", properties.getApiKey());
        headers.set("anthropic-version", "2023-06-01");

        Map<String, Object> requestBody = Map.of(
                "model", properties.getModel(),
                "max_tokens", properties.getMaxTokens(),
                "system", systemPrompt,
                "messages", List.of(
                        Map.of("role", "user", "content", userMessage)
                )
        );

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

        try {
            log.info("调用 Claude API 进行比对, model={}", properties.getModel());
            ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                // 兼容 Claude 和 DeepSeek：找 content 数组中 type="text" 的元素
                return extractTextContent(root);
            } else {
                throw new RuntimeException("Claude API 返回异常: " + response.getStatusCode());
            }
        } catch (Exception e) {
            log.error("调用 Claude API 比对失败", e);
            throw new RuntimeException("AI 比对服务调用失败: " + e.getMessage(), e);
        }
    }

    /**
     * 解析 AI 比对结果为实体
     */
    private VerificationResult parseVerificationResponse(Long requestId, InvoiceRequest invoice,
                                                          ContractExtraction extraction, String aiResponse) {
        VerificationResult result = new VerificationResult();
        result.setInvoiceRequestId(requestId);
        result.setContractTaxRate(extraction.getTaxRate());
        result.setInvoiceTaxRate(invoice.getTaxRate());
        result.setContractAmount(extraction.getContractAmount());
        result.setInvoiceAmount(invoice.getInvoiceAmount());
        result.setRawAiResponse(aiResponse);

        try {
            String jsonStr = extractJsonFromResponse(aiResponse);
            JsonNode root = objectMapper.readTree(jsonStr);

            result.setTaxRateMatch(nullableBoolean(root, "taxRateMatch"));
            result.setAmountMatch(nullableBoolean(root, "amountMatch"));
            result.setCompanyMatch(nullableBoolean(root, "companyMatch"));

            String verdict = nullableText(root, "overallVerdict");
            result.setOverallVerdict(parseVerdict(verdict));

            JsonNode confNode = root.get("confidence");
            if (confNode != null && confNode.isNumber()) {
                result.setConfidence(BigDecimal.valueOf(confNode.asDouble()));
            }

            // 风险项
            JsonNode risks = root.get("riskItems");
            if (risks != null && risks.isArray()) {
                result.setRiskItems(risks.toString());
            }

            result.setSuggestion(nullableText(root, "suggestion"));

            // 综合明细说明
            StringBuilder detail = new StringBuilder();
            appendDetail(detail, root, "taxRateNote");
            appendDetail(detail, root, "amountNote");
            appendDetail(detail, root, "companyNote");
            result.setDetailNote(detail.toString());

        } catch (Exception e) {
            log.error("解析 AI 比对结果失败", e);
            result.setOverallVerdict(Verdict.REVIEW);
            result.setConfidence(BigDecimal.ZERO);
            result.setDetailNote("AI 解析异常: " + e.getMessage());
        }

        return result;
    }

    /**
     * 根据比对结果决定最终状态
     */
    public InvoiceRequest.Status determineStatus(VerificationResult result) {
        return switch (result.getOverallVerdict()) {
            case PASS -> InvoiceRequest.Status.APPROVED;
            case REJECT -> InvoiceRequest.Status.REJECTED;
            case REVIEW -> InvoiceRequest.Status.MANUAL_REVIEW;
        };
    }

    private Verdict parseVerdict(String verdict) {
        if (verdict == null) return Verdict.REVIEW;
        return switch (verdict.toUpperCase()) {
            case "PASS" -> Verdict.PASS;
            case "REJECT" -> Verdict.REJECT;
            default -> Verdict.REVIEW;
        };
    }

    /**
     * 从 AI API 响应中提取文本内容
     * 兼容 Claude（content[0] 通常是 text）和 DeepSeek（content[0] 是 thinking，需找 type="text"）
     */
    private String extractTextContent(JsonNode root) {
        JsonNode contentArray = root.path("content");
        if (contentArray.isArray()) {
            for (JsonNode item : contentArray) {
                if ("text".equals(item.path("type").asText())) {
                    return item.path("text").asText();
                }
            }
            if (contentArray.size() > 0) {
                return contentArray.get(0).path("text").asText();
            }
        }
        return "";
    }

    private String extractJsonFromResponse(String response) {
        String trimmed = response.trim();
        if (trimmed.startsWith("```json")) {
            int start = trimmed.indexOf("\n") + 1;
            int end = trimmed.lastIndexOf("```");
            if (end > start) return trimmed.substring(start, end).trim();
        } else if (trimmed.startsWith("```")) {
            int start = trimmed.indexOf("\n") + 1;
            int end = trimmed.lastIndexOf("```");
            if (end > start) return trimmed.substring(start, end).trim();
        }
        int jsonStart = trimmed.indexOf("{");
        int jsonEnd = trimmed.lastIndexOf("}");
        if (jsonStart >= 0 && jsonEnd > jsonStart) {
            return trimmed.substring(jsonStart, jsonEnd + 1);
        }
        return trimmed;
    }

    private void appendDetail(StringBuilder sb, JsonNode root, String field) {
        String val = nullableText(root, field);
        if (val != null && !val.isBlank()) {
            if (!sb.isEmpty()) sb.append("\n");
            sb.append(val);
        }
    }

    private String nullableText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.asText().isBlank()) return null;
        return value.asText().trim();
    }

    private Boolean nullableBoolean(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) return null;
        return value.asBoolean();
    }

    /**
     * Demo 模式模拟比对结果
     */
    private String getDemoVerificationResponse(InvoiceRequest invoice, ContractExtraction extraction) {
        boolean taxMatch = extraction.getTaxRate() != null &&
                extraction.getTaxRate().compareTo(invoice.getTaxRate()) == 0;
        boolean amountMatch = extraction.getContractAmount() != null &&
                extraction.getContractAmount().compareTo(invoice.getInvoiceAmount()) == 0;

        String verdict = (taxMatch && amountMatch) ? "PASS" : "REVIEW";
        String suggestion = (taxMatch && amountMatch)
                ? "审核通过。合同税率与发票税率一致，" + extraction.getTaxRate() + "%，金额匹配。建议自动开票。"
                : "存在差异需人工复核。请核对合同条款确认税率是否正确。";

        return """
                {
                  "taxRateMatch": %s,
                  "contractTaxRate": %s,
                  "invoiceTaxRate": %s,
                  "taxRateNote": "合同税率%s%%，发票税率%s%%，%s一致",
                  "amountMatch": %s,
                  "contractAmount": %s,
                  "invoiceAmount": %s,
                  "amountNote": "合同金额%s元，发票金额%s元，%s",
                  "companyMatch": true,
                  "companyNote": "合同甲乙双方与发票买卖双方名称匹配",
                  "overallVerdict": "%s",
                  "confidence": 0.95,
                  "riskItems": [],
                  "suggestion": "%s",
                  "detailNote": "本合同为一般纳税人适用税率，发票信息与合同条款一致。关键条款已提取备查。"
                }
                """.formatted(
                taxMatch,
                extraction.getTaxRate(),
                invoice.getTaxRate(),
                extraction.getTaxRate(), invoice.getTaxRate(), taxMatch ? "" : "不",
                amountMatch,
                extraction.getContractAmount(),
                invoice.getInvoiceAmount(),
                extraction.getContractAmount(), invoice.getInvoiceAmount(),
                amountMatch ? "金额匹配" : "金额不一致需关注",
                verdict,
                suggestion
        );
    }
}
