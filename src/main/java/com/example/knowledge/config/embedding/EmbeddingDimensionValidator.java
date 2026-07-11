package com.example.knowledge.config.embedding;

import io.milvus.v2.client.MilvusClientV2;
import io.milvus.v2.service.collection.request.CreateCollectionReq.FieldSchema;
import io.milvus.v2.service.collection.request.DescribeCollectionReq;
import io.milvus.v2.service.collection.response.DescribeCollectionResp;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 启动时校验 Milvus Collection 向量字段实际维度与当前 EmbeddingModel 维度一致。
 * <p>
 * 校验两层：
 * <ol>
 *   <li>embedding model 维度 vs application.yml 配置维度</li>
 *   <li>embedding model 维度 vs Milvus Collection 实际 vector 字段维度</li>
 * </ol>
 * 避免因旧 Collection 残留导致运行时插入报 {@code Incorrect dimension}。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmbeddingDimensionValidator {

    private final EmbeddingModel embeddingModel;
    private final MilvusClientV2 milvusClient;

    @Value("${spring.ai.vectorstore.milvus.collection.name:rag_chunks}")
    private String collectionName;

    @Value("${spring.ai.vectorstore.milvus.collection.dimension:2048}")
    private int configDimension;

    @PostConstruct
    void validate() {
        int modelDim = embeddingModel.dimensions();

        // 1. embedding model 维度 vs 配置维度
        if (modelDim != configDimension) {
            throw new IllegalStateException(String.format(
                    "配置维度不一致：embedding model 输出维度=%d，" +
                    "但 spring.ai.vectorstore.milvus.collection.dimension=%d。" +
                    "请将两处配置统一后重启。",
                    modelDim, configDimension));
        }

        // 2. 从 Milvus 查询 Collection 实际 vector 字段维度
        try {
            DescribeCollectionResp desc = milvusClient.describeCollection(
                    DescribeCollectionReq.builder().collectionName(collectionName).build());

            if (desc == null || desc.getCollectionSchema() == null) {
                log.warn("无法获取 Milvus Collection 描述，跳过实际维度校验: collection={}", collectionName);
                return;
            }

            List<FieldSchema> fields = desc.getCollectionSchema().getFieldSchemaList();
            if (fields == null || fields.isEmpty()) {
                log.warn("Milvus Collection schema 为空，跳过实际维度校验: collection={}", collectionName);
                return;
            }

            for (FieldSchema field : fields) {
                if (!"vector".equals(field.getName())) continue;

                Integer actualDim = field.getDimension();
                if (actualDim == null) continue;

                if (actualDim != modelDim) {
                    throw new IllegalStateException(String.format(
                            "维度不一致：Milvus Collection '%s' 的 vector 字段实际维度=%d，" +
                            "但当前 embedding provider (%s) 输出维度=%d。" +
                            "请删除旧 Collection 后重启重建：通过 Milvus Attu UI " +
                            "或 docker compose down -v && docker compose up。",
                            collectionName, actualDim,
                            embeddingModel.getClass().getSimpleName(), modelDim));
                }

                log.info("维度校验通过：Milvus Collection 实际维度={}, embeddingModel 输出维度={}, 配置维度={}",
                        actualDim, modelDim, configDimension);
                return;
            }

            log.warn("未在 Milvus Collection 中找到 vector 字段，跳过实际维度校验: collection={}", collectionName);

        } catch (IllegalStateException e) {
            throw e; // 维度不匹配，直接抛出阻止启动
        } catch (Exception e) {
            log.warn("查询 Milvus Collection 维度失败（Milvus 可能未就绪），仅校验配置维度: {}", e.toString());
            log.info("维度校验通过（仅配置值）：Milvus 配置维度={}, embeddingModel={}", configDimension, modelDim);
        }
    }
}