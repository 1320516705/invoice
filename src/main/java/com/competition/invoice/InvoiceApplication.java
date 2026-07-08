package com.competition.invoice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class InvoiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(InvoiceApplication.class, args);
        System.out.println("""

                ╔══════════════════════════════════════════════════════╗
                ║        AI 智能开票审核系统 v1.0                       ║
                ║        AI-Powered Invoice Verification System         ║
                ╠══════════════════════════════════════════════════════╣
                ║  访问地址: http://localhost:8080                      ║
                ║  H2 控制台: http://localhost:8080/h2-console          ║
                ║  API 文档:  http://localhost:8080/api                 ║
                ╚══════════════════════════════════════════════════════╝
                """);
    }
}
