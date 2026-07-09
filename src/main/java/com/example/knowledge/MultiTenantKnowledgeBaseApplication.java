package com.example.knowledge;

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
 */
@SpringBootApplication(exclude = {
        org.springframework.ai.model.openai.autoconfigure.OpenAiEmbeddingAutoConfiguration.class
})
@EnableAsync
@MapperScan("com.example.knowledge.mapper")
public class MultiTenantKnowledgeBaseApplication {

    public static void main(String[] args) {
        SpringApplication.run(MultiTenantKnowledgeBaseApplication.class, args);
    }
}
