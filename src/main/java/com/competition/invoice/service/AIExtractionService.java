package com.competition.invoice.service;

import com.competition.invoice.config.AIConfig.AnthropicProperties;
import com.competition.invoice.entity.ContractExtraction;
import com.competition.invoice.repository.ContractExtractionRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * AI 合同提取服务
 * 将合同文本发送给 Claude，提取税率、金额等结构化字段
 *
 * 这是系统的核心——Prompt 工程决定提取准确率
 */
@Service
public class AIExtractionService {

    private static final Logger log = LoggerFactory.getLogger(AIExtractionService.class);

    private final RestTemplate restTemplate;
    private final AnthropicProperties properties;
    private final ContractExtractionRepository extractionRepo;
    private final ObjectMapper objectMapper;

    public AIExtractionService(RestTemplate restTemplate,
                               AnthropicProperties properties,
                               ContractExtractionRepository extractionRepo,
                               ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.properties = properties;
        this.extractionRepo = extractionRepo;
        this.objectMapper = objectMapper;
    }

    /**
     * 从合同文本中提取结构化信息
     */
    public ContractExtraction extract(Long invoiceRequestId, String contractText) {
        log.info("开始 AI 合同提取, requestId={}, textLength={}", invoiceRequestId, contractText.length());

        // 截断过长文本，保留前后关键部分（合同首部和尾部通常包含主体和金额信息）
        String processedText = truncateContractText(contractText);

        String systemPrompt = buildExtractionSystemPrompt();
        String userPrompt = buildExtractionUserPrompt(processedText);

        String aiResponse;
        if (properties.isDemoMode()) {
            log.info("Demo 模式：使用模拟 AI 响应");
            aiResponse = getDemoExtractionResponse();
        } else {
            aiResponse = callClaudeAPI(systemPrompt, userPrompt);
        }

        ContractExtraction extraction = parseExtractionResponse(invoiceRequestId, aiResponse);
        extractionRepo.save(extraction);

        log.info("AI 合同提取完成: taxRate={}, amount={}, confidence={}",
                extraction.getTaxRate(), extraction.getContractAmount(), extraction.getExtractionConfidence());

        return extraction;
    }

    /**
     * 构建提取 System Prompt
     */
    private String buildExtractionSystemPrompt() {
        return """
                你是一位资深的财务审计专家和合同审核员，拥有10年以上的合同审核经验。

                你的任务是从合同文本中精确提取关键财务信息，特别是与税务、发票相关的条款。

                **重要规则：**
                1. 仔细阅读合同全文，重点关注"价款与税费"、"发票条款"、"结算方式"等章节
                2. 税率信息可能以多种形式出现：百分比、文字描述（"增值税一般纳税人适用税率13%"、"小规模3%"）、或隐含在价款计算中
                3. 严格区分**含税价**和**不含税价**——合同金额字段请提取**含税总价**（如能判断的话）
                4. 如果合同中明确提到"不含税"，请标注 amountIncludesTax = "否"
                5. 公司名称请提取完整的工商注册名称，不要缩写
                6. 对你提取的每个关键字段，务必找到对应的合同原文作为支撑（keyClauseText）
                7. 如果某个字段在合同中找不到，填 null，不要编造
                8. extractionConfidence 是你对整体提取结果的信心评分（0.0-1.0）

                **中国增值税税率参考（辅助判断）：**
                - 13%：一般纳税人销售货物、加工修理修配劳务、有形动产租赁
                - 9%：农产品、自来水、暖气、图书、交通运输、邮政、建筑、不动产租赁、转让土地使用权
                - 6%：现代服务业（信息技术、金融、咨询等）、生活服务、无形资产转让
                - 3%：小规模纳税人（2023年后可减按1%）
                - 0%：出口货物、国际运输等
                """;
    }

    /**
     * 构建提取 User Prompt
     */
    private String buildExtractionUserPrompt(String contractText) {
        return """
                请从以下合同文本中提取关键财务和税务信息，以 JSON 格式返回。

                ```json
                {
                  "sellerName": "销售方（乙方）公司全称",
                  "buyerName": "购买方（甲方）公司全称",
                  "contractAmount": 合同总金额（数字，含税价优先）,
                  "taxRate": 增值税税率（数字，如13、9、6、3、0，不含%号）,
                  "taxType": "增值税纳税人类型，如：一般纳税人/小规模纳税人",
                  "goodsOrService": "合同标的——商品或服务的具体描述",
                  "contractDate": "合同签订日期，格式YYYY-MM-DD",
                  "amountIncludesTax": "是/否/不确定",
                  "keyClauseText": "与税率相关的关键条款原文摘录（用于审核溯源）",
                  "extractionConfidence": 0.95
                }
                ```

                === 合同文本开始 ===
                """ + contractText + """
                === 合同文本结束 ===

                请直接返回 JSON，不要加任何其他说明文字。
                """;
    }

    /**
     * 构建比对 System Prompt
     */
    public String buildVerificationSystemPrompt() {
        return """
                你是一位严谨的财务审计专家，负责审核发票开具申请是否与合同约定一致。

                你将收到两份信息：
                1. **合同提取信息**：AI 从合同中自动识别的关键字段
                2. **发票申请信息**：销售人员提交的开票内容

                请逐项比对，判断是否一致，并给出最终审核结论。

                **比对规则：**
                - 税率比对：合同税率与发票税率是否一致（允许小规模纳税人1%/3%的政策性差异，需在note中说明）
                - 金额比对：发票金额是否在合同金额范围内（允许±5%的合理偏差，如分批开票）
                - 主体比对：合同甲乙双方名称与发票买卖双方是否匹配（允许合理的简称）
                - 如果合同提取的某个字段为null，说明合同中未找到该信息，不算不匹配

                **审核结论标准：**
                - PASS（自动通过）：所有关键字段一致，置信度≥0.85
                - REVIEW（人工复核）：存在疑点但可能合理，置信度0.5-0.85
                - REJECT（驳回）：存在明显不符，如税率不一致或发票金额远超合同金额
                """;
    }

    /**
     * 构建比对 User Prompt
     */
    public String buildVerificationUserPrompt(String contractJson, String invoiceJson) {
        return """
                请比对手合同提取信息和发票申请信息，以 JSON 格式返回审核结论。

                **合同提取信息：**
                ```json
                """ + contractJson + """
                ```

                **发票申请信息：**
                ```json
                """ + invoiceJson + """
                ```

                请按以下格式返回（只返回 JSON，不要其他文字）：

                ```json
                {
                  "taxRateMatch": true,
                  "contractTaxRate": 13,
                  "invoiceTaxRate": 13,
                  "taxRateNote": "合同与发票税率一致，均为13%",

                  "amountMatch": true,
                  "contractAmount": 100000,
                  "invoiceAmount": 100000,
                  "amountNote": "发票金额与合同金额一致",

                  "companyMatch": true,
                  "companyNote": "合同甲乙双方与发票买卖双方名称匹配",

                  "overallVerdict": "PASS",
                  "confidence": 0.95,
                  "riskItems": [],
                  "suggestion": "审核通过，建议自动开票。合同税率13%与发票税率13%一致，金额匹配。",
                  "detailNote": "逐项比对详细说明..."
                }
                ```""";
    }

    /**
     * 调用 Claude API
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
            log.info("调用 Claude API, model={}", properties.getModel());
            ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                // 兼容 Claude 和 DeepSeek：找 content 数组中 type="text" 的元素
                String text = extractTextContent(root);
                log.info("AI API 返回成功, 响应长度={}", text.length());
                return text;
            } else {
                throw new RuntimeException("Claude API 返回异常: " + response.getStatusCode());
            }
        } catch (Exception e) {
            log.error("调用 Claude API 失败", e);
            throw new RuntimeException("AI 服务调用失败: " + e.getMessage(), e);
        }
    }

    /**
     * 解析 AI 返回的 JSON 为 ContractExtraction 实体
     */
    private ContractExtraction parseExtractionResponse(Long invoiceRequestId, String aiResponse) {
        ContractExtraction extraction = new ContractExtraction();
        extraction.setInvoiceRequestId(invoiceRequestId);
        extraction.setRawAiResponse(aiResponse);

        try {
            // 尝试从响应中提取 JSON（可能被 markdown 代码块包裹）
            String jsonStr = extractJsonFromResponse(aiResponse);
            JsonNode root = objectMapper.readTree(jsonStr);

            extraction.setSellerName(nullableText(root, "sellerName"));
            extraction.setBuyerName(nullableText(root, "buyerName"));
            extraction.setContractAmount(nullableBigDecimal(root, "contractAmount"));
            extraction.setTaxRate(nullableBigDecimal(root, "taxRate"));
            extraction.setTaxType(nullableText(root, "taxType"));
            extraction.setGoodsOrService(nullableText(root, "goodsOrService"));

            String dateStr = nullableText(root, "contractDate");
            if (dateStr != null && !dateStr.isBlank()) {
                try {
                    extraction.setContractDate(LocalDate.parse(dateStr, DateTimeFormatter.ISO_DATE));
                } catch (Exception e) {
                    log.warn("合同日期解析失败: {}", dateStr);
                }
            }

            extraction.setAmountIncludesTax(nullableText(root, "amountIncludesTax"));
            extraction.setKeyClauseText(nullableText(root, "keyClauseText"));

            JsonNode confidenceNode = root.get("extractionConfidence");
            if (confidenceNode != null && confidenceNode.isNumber()) {
                extraction.setExtractionConfidence(BigDecimal.valueOf(confidenceNode.asDouble()));
            }

        } catch (Exception e) {
            log.error("解析 AI 提取结果失败", e);
            extraction.setExtractionConfidence(BigDecimal.ZERO);
            extraction.setRawAiResponse(aiResponse + "\n\n[解析异常: " + e.getMessage() + "]");
        }

        return extraction;
    }

    /**
     * 从 AI 响应中提取 JSON 字符串（处理 markdown 代码块包裹的情况）
     */
    private String extractJsonFromResponse(String response) {
        String trimmed = response.trim();

        // 处理 ```json ... ``` 包裹的情况
        if (trimmed.startsWith("```json")) {
            int start = trimmed.indexOf("\n") + 1;
            int end = trimmed.lastIndexOf("```");
            if (end > start) {
                return trimmed.substring(start, end).trim();
            }
        } else if (trimmed.startsWith("```")) {
            int start = trimmed.indexOf("\n") + 1;
            int end = trimmed.lastIndexOf("```");
            if (end > start) {
                return trimmed.substring(start, end).trim();
            }
        }

        // 尝试找到 JSON 的起始和结束
        int jsonStart = trimmed.indexOf("{");
        int jsonEnd = trimmed.lastIndexOf("}");
        if (jsonStart >= 0 && jsonEnd > jsonStart) {
            return trimmed.substring(jsonStart, jsonEnd + 1);
        }

        return trimmed;
    }

    /**
     * 从 AI API 响应中提取文本内容
     * 兼容 Claude（content[0] 通常是 text）和 DeepSeek（content[0] 是 thinking，content[1] 才是 text）
     */
    private String extractTextContent(JsonNode root) {
        JsonNode contentArray = root.path("content");
        if (contentArray.isArray()) {
            for (JsonNode item : contentArray) {
                if ("text".equals(item.path("type").asText())) {
                    return item.path("text").asText();
                }
            }
            // 兜底：取第一个元素的 text
            if (contentArray.size() > 0) {
                return contentArray.get(0).path("text").asText();
            }
        }
        return "";
    }

    /**
     * 截断过长的合同文本，保留关键部分
     * 策略：保留前40%和后20%，中间截断（合同首部通常包含主体和总则，尾部包含价款和签章）
     */
    private String truncateContractText(String text) {
        int maxChars = 8000; // Claude 单条消息建议不超过一定长度
        if (text.length() <= maxChars) {
            return text;
        }

        int headLen = (int) (maxChars * 0.6);
        int tailLen = (int) (maxChars * 0.4);

        String head = text.substring(0, headLen);
        String tail = text.substring(text.length() - tailLen);

        return head + "\n\n... [中间内容已省略] ...\n\n" + tail;
    }

    // === 辅助方法 ===

    private String nullableText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.asText().isBlank()) {
            return null;
        }
        return value.asText().trim();
    }

    private BigDecimal nullableBigDecimal(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        try {
            return new BigDecimal(value.asText().trim());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Demo 模式返回模拟数据
     */
    private String getDemoExtractionResponse() {
        return """
                {
                  "sellerName": "北京智达科技有限公司",
                  "buyerName": "上海明远商贸有限公司",
                  "contractAmount": 113000,
                  "taxRate": 13,
                  "taxType": "一般纳税人",
                  "goodsOrService": "企业数字化管理系统开发与实施服务",
                  "contractDate": "2026-06-15",
                  "amountIncludesTax": "是",
                  "keyClauseText": "第五条 价款与税费\\n本合同总价款为人民币113,000元（含税），其中不含税金额为100,000元，增值税税额为13,000元，适用增值税税率13%。乙方应向甲方开具增值税专用发票。",
                  "extractionConfidence": 0.95
                }
                """;
    }
}
