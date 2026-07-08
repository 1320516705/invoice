package com.competition.invoice.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * 合同解析服务 - 负责 PDF 文件存储和文本提取
 */
@Service
public class ContractParserService {

    private static final Logger log = LoggerFactory.getLogger(ContractParserService.class);
    private static final String UPLOAD_DIR = System.getProperty("user.dir") + "/uploads/contracts";

    static {
        // 修复 PDFBox 在 macOS 上扫描系统字体时的兼容性问题
        System.setProperty("pdfbox.fontcache", System.getProperty("java.io.tmpdir") + "/pdfbox-cache");
    }

    /**
     * 保存上传的合同文件到本地，返回文件路径
     */
    public ContractFile saveContract(MultipartFile file) throws IOException {
        Path uploadPath = Paths.get(UPLOAD_DIR);
        Files.createDirectories(uploadPath);

        String originalName = file.getOriginalFilename();
        String extension = getFileExtension(originalName);
        String storedName = UUID.randomUUID().toString() + extension;
        Path filePath = uploadPath.resolve(storedName);

        file.transferTo(filePath.toFile());

        log.info("合同文件已保存: {} -> {}", originalName, filePath);
        return new ContractFile(filePath.toString(), originalName);
    }

    /**
     * 从 PDF 文件中提取纯文本内容
     */
    public String extractText(String filePath) throws IOException {
        File file = new File(filePath);
        if (!file.exists()) {
            throw new IOException("合同文件不存在: " + filePath);
        }

        log.info("开始解析合同 PDF: {}", filePath);
        try (PDDocument document = Loader.loadPDF(file)) {
            if (document.isEncrypted()) {
                log.warn("合同 PDF 已加密，尝试直接读取");
            }

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setAddMoreFormatting(true);

            String text = stripper.getText(document);

            // 清理多余空白
            text = text.replaceAll("\\r\\n", "\n")
                       .replaceAll("\\r", "\n")
                       .replaceAll("\\n{3,}", "\n\n")
                       .trim();

            log.info("合同文本提取完成，共 {} 字符", text.length());

            if (text.length() < 10) {
                log.warn("合同文本过短，可能是扫描件或图片PDF，建议使用 OCR");
            }

            return text;
        }
    }

    private String getFileExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return ".pdf";
        }
        return filename.substring(filename.lastIndexOf("."));
    }

    /**
     * 合同文件信息
     */
    public record ContractFile(String filePath, String originalFileName) {}
}
