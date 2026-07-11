package com.example.knowledge.config.embedding;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OpenAiCompatibleEmbeddingModelTest {

    private MockWebServer server;
    private OpenAiCompatibleEmbeddingModel model;

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        server.start();

        OpenAiCompatibleEmbeddingProperties props = new OpenAiCompatibleEmbeddingProperties();
        props.setApiKey("test-key");
        props.setBaseUrl(server.url("/").toString());
        props.setModel("text-embedding-v3");
        props.setDimension(1024);

        model = new OpenAiCompatibleEmbeddingModel(RestClient.builder(), props);
    }

    @AfterEach
    void tearDown() throws Exception {
        server.shutdown();
    }

    @Test
    void call_batch_returnsMultipleEmbeddings() throws Exception {
        // 标准 OpenAI 批量响应：data 是数组，按 index 对齐
        String body = "{\"data\":[" +
                "{\"embedding\":[0.1,0.2],\"index\":0}," +
                "{\"embedding\":[0.3,0.4],\"index\":1}" +
                "],\"model\":\"text-embedding-v3\"}";
        server.enqueue(new MockResponse().setHeader("Content-Type", "application/json").setBody(body));

        EmbeddingResponse response = model.call(new EmbeddingRequest(List.of("a", "b"), null));

        assertEquals(2, response.getResults().size());
        assertArrayEquals(new float[]{0.1f, 0.2f}, response.getResults().get(0).getOutput(), 0.0001f);
        assertArrayEquals(new float[]{0.3f, 0.4f}, response.getResults().get(1).getOutput(), 0.0001f);

        RecordedRequest req = server.takeRequest();
        assertEquals("/v1/embeddings", req.getPath());
        assertEquals("Bearer test-key", req.getHeader("Authorization"));
        // 验证请求体是批量格式 input:[...]
        String reqBody = req.getBody().readUtf8();
        assertTrue(reqBody.contains("\"input\""), "请求体应含 input 数组字段");
        assertEquals(1, server.getRequestCount(), "批量应一次调用");
    }

    @Test
    void call_singleText_works() throws Exception {
        String body = "{\"data\":[{\"embedding\":[0.5],\"index\":0}],\"model\":\"x\"}";
        server.enqueue(new MockResponse().setHeader("Content-Type", "application/json").setBody(body));

        EmbeddingResponse response = model.call(new EmbeddingRequest(List.of("solo"), null));
        assertEquals(1, response.getResults().size());
    }

    @Test
    void dimensions_returnsConfiguredValue() {
        assertEquals(1024, model.dimensions());
    }

    @Test
    void call_emptyTexts_returnsEmpty() {
        EmbeddingResponse response = model.call(new EmbeddingRequest(List.of(), null));
        assertTrue(response.getResults().isEmpty());
    }
}
