package com.example.knowledge.service;

import com.example.knowledge.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Slf4j
@Service
public class StorageService {

    @Value("${rag.document.storage-path}")
    private String basePath;

    public String store(MultipartFile file, String tenantId) {
        String dateDir = LocalDate.now().format(DateTimeFormatter.ISO_DATE);
        String fileName = UUID.randomUUID().toString() + "_" +
                StringUtils.cleanPath(file.getOriginalFilename());

        Path targetPath = Paths.get(basePath, tenantId, dateDir, fileName);

        try {
            Files.createDirectories(targetPath.getParent());
            file.transferTo(targetPath);
            log.info("文件已存储: {}", targetPath);
            return targetPath.toString();
        } catch (IOException e) {
            throw new BusinessException("文件存储失败", e);
        }
    }

    public byte[] read(String path) {
        try {
            return Files.readAllBytes(Paths.get(path));
        } catch (IOException e) {
            throw new BusinessException("文件读取失败: " + path, e);
        }
    }

    public void delete(String path) {
        try {
            Files.deleteIfExists(Paths.get(path));
        } catch (IOException e) {
            log.warn("文件删除失败: {}", path, e);
        }
    }
}
