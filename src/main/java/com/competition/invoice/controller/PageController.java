package com.competition.invoice.controller;

import com.competition.invoice.dto.VerificationResponse;
import com.competition.invoice.service.InvoiceService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * 页面 Controller - Thymeleaf 服务端渲染
 */
@Controller
public class PageController {

    private final InvoiceService invoiceService;

    public PageController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    /**
     * 首页 - 开票申请提交页面
     */
    @GetMapping("/")
    public String index() {
        return "index";
    }

    /**
     * 审核列表页
     */
    @GetMapping("/review")
    public String reviewList(Model model) {
        List<VerificationResponse> requests = invoiceService.getAllRequests();
        model.addAttribute("requests", requests);

        // 统计
        long passCount = requests.stream().filter(r -> "PASS".equals(r.getOverallVerdict())).count();
        long reviewCount = requests.stream().filter(r -> "REVIEW".equals(r.getOverallVerdict())).count();
        long rejectCount = requests.stream().filter(r -> "REJECT".equals(r.getOverallVerdict())).count();
        long pendingCount = requests.stream().filter(r -> "PENDING".equals(r.getOverallVerdict())).count();

        model.addAttribute("passCount", passCount);
        model.addAttribute("reviewCount", reviewCount);
        model.addAttribute("rejectCount", rejectCount);
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("totalCount", requests.size());

        return "review";
    }

    /**
     * 审核详情页
     */
    @GetMapping("/review/{id}")
    public String reviewDetail(@PathVariable Long id, Model model) {
        try {
            VerificationResponse detail = invoiceService.getVerificationDetail(id);
            model.addAttribute("detail", detail);
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
        }
        return "detail";
    }
}
