package com.example.knowledge;

import io.github.cdimascio.dotenv.Dotenv;
import io.github.cdimascio.dotenv.DotenvEntry;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 应用启动类。
 *
 * 关键自动配置排除：
 *   OpenAiEmbeddingAutoConfiguration：DeepSeek 仅提供 Chat，不提供 Embedding，
 *   避免 OpenAI starter 注册 openAiEmbeddingModel 后误调 DeepSeek /v1/embeddings。
 *
 * Milvus 当前只引入 spring-ai-milvus-store，不引入 starter，因此不会触发 VectorStore 自动配置。
 * 项目使用 Milvus SDK V2 自定义建表、Partition Key 与插入/检索逻辑。
 *
 * 环境变量加载：
 *   启动时优先从项目根目录的 .env 文件加载环境变量到 System Property，
 *   供 application.yml 通过 ${VAR:default} 语法引用。
 *   注意：.env 文件不应提交到版本控制，请使用 .env.example 作为模板。
 */
@SpringBootApplication(exclude = {
        org.springframework.ai.model.openai.autoconfigure.OpenAiEmbeddingAutoConfiguration.class
})
@EnableAsync
@MapperScan("com.example.knowledge.mapper")
public class MultiTenantKnowledgeBaseApplication {

    public static void main(String[] args) {
        loadDotenv();
        SpringApplication.run(MultiTenantKnowledgeBaseApplication.class, args);
    }

    private static void loadDotenv() {
        try {
            Dotenv dotenv = Dotenv.configure()
                    .directory(".")
                    .ignoreIfMalformed()
                    .ignoreIfMissing()
                    .load();

            dotenv.entries().forEach(entry ->
                    System.setProperty(entry.getKey(), entry.getValue())
            );

            // 仅打印已加载的 key 名，不打印 value，避免日志泄露密钥
            if (!dotenv.entries().isEmpty()) {
                System.out.println("[dotenv] 已从 .env 加载环境变量: "
                        + dotenv.entries().stream().map(DotenvEntry::getKey).toList());
            }
        } catch (Exception e) {
            System.err.println("[dotenv] 加载 .env 失败: " + e.getMessage());
        }
    }
}
