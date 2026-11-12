package com.store.management;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Boots the full application (Flyway + JPA + web + actuator) against an in-memory database
 * and exercises the API end to end.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StoreApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void productLifecycleWithInventory() throws Exception {
        String body = """
                {"name":"Integration Laptop","description":"14 inch","sku":"it-laptop-1",
                 "category":"Computers","price":999.90,"quantity":5}""";

        String created = mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("IT-LAPTOP-1"))
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(created).get("id").asLong();

        // Duplicate SKU (case-insensitive) is rejected
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("it-laptop-1", "IT-LAPTOP-1")))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/products/{id}/stock/increase", id)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(15));

        mockMvc.perform(post("/api/products/{id}/stock/decrease", id)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":15}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(0));

        mockMvc.perform(post("/api/products/{id}/stock/decrease", id)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/products/{id}/stock", id).param("quantity", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inStock").value(false))
                .andExpect(jsonPath("$.sufficient").value(false));

        mockMvc.perform(get("/api/products").param("name", "integration").param("category", "computers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(put("/api/products/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("999.90", "899.00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(899.00));

        mockMvc.perform(delete("/api/products/{id}", id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/products/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void categoryLifecycle() throws Exception {
        String created = mockMvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Integration Books\",\"description\":\"Paper and e-books\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(created);
        long id = json.get("id").asLong();

        mockMvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"integration books\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/categories/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Integration Novels\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Integration Novels"));

        mockMvc.perform(delete("/api/categories/{id}", id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/categories/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void healthEndpointReportsDatabaseUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.db.status").value("UP"))
                .andExpect(jsonPath("$.components.db.details").doesNotExist());
    }

    @Test
    void infoEndpointIsExposed() throws Exception {
        mockMvc.perform(get("/actuator/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app.name").value("store-management-api"));
    }

    @Test
    void sensitiveActuatorEndpointsAreNotExposed() throws Exception {
        mockMvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
    }

    @Test
    void openApiDocsAreAvailable() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/products']").exists())
                .andExpect(jsonPath("$.paths['/api/products/{id}/stock/decrease']").exists());
    }
}
