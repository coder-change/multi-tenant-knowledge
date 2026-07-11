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

class VolcengineEmbeddingModelTest {

    private MockWebServer server;
    private VolcengineEmbeddingModel model;

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        server.start();

        VolcengineEmbeddingProperties props = new VolcengineEmbeddingProperties();
        props.setApiKey("test-key");
        props.setBaseUrl(server.url("/").toString());
        props.setModel("doubao-embedding-vision-251215");
        props.setDimension(2048);

        model = new VolcengineEmbeddingModel(RestClient.builder(), props);
    }

    @AfterEach
    void tearDown() throws Exception {
        server.shutdown();
    }

    @Test
    void call_singleText_returnsEmbedding() throws Exception {
        // 模拟火山引擎 multimodal 响应：{data:{embedding:[0.1,0.2]}}
        String body = "{\"data\":{\"embedding\":[0.1,0.2],\"object\":\"embedding\"},\"model\":\"doubao-embedding-vision-251215\"}";
        server.enqueue(new MockResponse().setHeader("Content-Type", "application/json").setBody(body));

        EmbeddingResponse response = model.call(new EmbeddingRequest(List.of("hello"), null));

        assertEquals(1, response.getResults().size());
        assertArrayEquals(new float[]{0.1f, 0.2f}, response.getResults().get(0).getOutput(), 0.0001f);

        // 验证请求路径与 Authorization 头
        RecordedRequest req = server.takeRequest();
        assertEquals("/api/v3/embeddings/multimodal", req.getPath());
        assertEquals("Bearer test-key", req.getHeader("Authorization"));
    }

    @Test
    void call_multipleTexts_callsApiOncePerText() throws Exception {
        String body = "{\"data\":{\"embedding\":[0.1],\"object\":\"embedding\"}}";
        server.enqueue(new MockResponse().setHeader("Content-Type", "application/json").setBody(body));
        server.enqueue(new MockResponse().setHeader("Content-Type", "application/json").setBody(body));

        EmbeddingResponse response = model.call(new EmbeddingRequest(List.of("a", "b"), null));

        assertEquals(2, response.getResults().size());
        assertEquals(2, server.getRequestCount(), "两个文本应触发两次 API 调用");
    }

    @Test
    void dimensions_returnsConfiguredValue() {
        assertEquals(2048, model.dimensions());
    }

    @Test
    void call_emptyTexts_returnsEmpty() {
        EmbeddingResponse response = model.call(new EmbeddingRequest(List.of(), null));
        assertTrue(response.getResults().isEmpty());
    }
}
