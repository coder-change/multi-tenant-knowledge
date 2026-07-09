package com.example.knowledge.config;

import io.milvus.v2.client.ConnectConfig;
import io.milvus.v2.client.MilvusClientV2;
import io.milvus.v2.common.DataType;
import io.milvus.v2.common.IndexParam;
import io.milvus.v2.service.collection.request.AddFieldReq;
import io.milvus.v2.service.collection.request.CreateCollectionReq;
import io.milvus.v2.service.collection.request.HasCollectionReq;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Configuration
public class MilvusConfig {

    @Value("${spring.ai.vectorstore.milvus.client.host:localhost}")
    private String host;

    @Value("${spring.ai.vectorstore.milvus.client.port:19530}")
    private int port;

    @Value("${spring.ai.vectorstore.milvus.collection.name:rag_chunks}")
    private String collectionName;

    @Value("${spring.ai.vectorstore.milvus.index.metric-type:COSINE}")
    private String metricType;

    @Value("${spring.ai.vectorstore.milvus.collection.dimension:2048}")
    private int dimension;

    @Bean
    public MilvusClientV2 milvusClient() {
        ConnectConfig connectConfig = ConnectConfig.builder()
                .uri("http://" + host + ":" + port)
                .build();

        MilvusClientV2 client = new MilvusClientV2(connectConfig);
        log.info("Milvus 客户端已连接: {}:{}", host, port);

        initCollection(client);

        return client;
    }

    private void initCollection(MilvusClientV2 client) {
        try {
            boolean exists = client.hasCollection(HasCollectionReq.builder()
                    .collectionName(collectionName)
                    .build());

            if (exists) {
                log.info("Milvus Collection 已存在: {}", collectionName);
                return;
            }

            List<AddFieldReq> fields = new ArrayList<>();

            fields.add(AddFieldReq.builder()
                    .fieldName("id")
                    .dataType(DataType.VarChar)
                    .isPrimaryKey(true)
                    .maxLength(64)
                    .build());

            fields.add(AddFieldReq.builder()
                    .fieldName("vector")
                    .dataType(DataType.FloatVector)
                    .dimension(dimension)   // 取自 spring.ai.vectorstore.milvus.collection.dimension
                    .build());

            fields.add(AddFieldReq.builder()
                    .fieldName("tenant_id")
                    .dataType(DataType.VarChar)
                    .maxLength(64)
                    .isPartitionKey(true)
                    .build());

            fields.add(AddFieldReq.builder()
                    .fieldName("document_id")
                    .dataType(DataType.VarChar)
                    .maxLength(64)
                    .build());

            fields.add(AddFieldReq.builder()
                    .fieldName("content")
                    .dataType(DataType.VarChar)
                    .maxLength(8192)
                    .build());

            // 用 CollectionSchema.addField() 组装 schema
            CreateCollectionReq.CollectionSchema schema = CreateCollectionReq.CollectionSchema.builder().build();
            for (AddFieldReq field : fields) {
                schema.addField(field);
            }

            // 向量字段索引
            IndexParam vectorIndex = IndexParam.builder()
                    .fieldName("vector")
                    .indexType(IndexParam.IndexType.IVF_FLAT)
                    .metricType(IndexParam.MetricType.COSINE)
                    .extraParams(java.util.Map.of("nlist", 1024))
                    .build();

            CreateCollectionReq createReq = CreateCollectionReq.builder()
                    .collectionName(collectionName)
                    .collectionSchema(schema)
                    .indexParams(List.of(vectorIndex))
                    .numShards(1)
                    .build();

            client.createCollection(createReq);
            log.info("Milvus Collection 创建成功: {}, dimension={}", collectionName, dimension);

        } catch (Exception e) {
            log.error("Milvus Collection 初始化失败", e);
        }
    }
}
