package com.fundtrack.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;

/** End-to-end HTTP tests: security, validation, JSON shapes, and file upload. */
@SpringBootTest(properties = "app.storage.local-dir=target/test-uploads")
@AutoConfigureMockMvc
class ApiIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String login(String username) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"demo1234\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("token").asText();
    }

    @Test
    void loginReturnsTokenAndUser() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"jpatel\",\"password\":\"demo1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", not(emptyString())))
                .andExpect(jsonPath("$.user.role").value("APPROVER"));
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"jpatel\",\"password\":\"nope\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid username or password"));
    }

    @Test
    void apiRequiresAToken() throws Exception {
        mvc.perform(get("/api/requests")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/requests").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthCheckIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void requesterSeesOnlyOwnRequests() throws Exception {
        mvc.perform(get("/api/requests").header("Authorization", login("arivera")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].requesterName", everyItem(is("Alex Rivera"))));
    }

    @Test
    void approverCanFilterByStatus() throws Exception {
        mvc.perform(get("/api/requests").param("status", "SUBMITTED").header("Authorization", login("jpatel")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(3))))
                .andExpect(jsonPath("$[*].status", everyItem(is("SUBMITTED"))));
    }

    @Test
    void invalidRequestReturnsFieldErrors() throws Exception {
        mvc.perform(post("/api/requests").header("Authorization", login("arivera"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"programId\":1,\"amount\":0,\"fiscalYear\":2027,\"justification\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.amount").exists())
                .andExpect(jsonPath("$.errors.justification").exists());
    }

    @Test
    void dashboardSummarizesBudgets() throws Exception {
        mvc.perform(get("/api/dashboard").header("Authorization", login("jpatel")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.programs", hasSize(greaterThanOrEqualTo(4))))
                .andExpect(jsonPath("$.totalAllocated").isNumber())
                .andExpect(jsonPath("$.countsByStatus.APPROVED").isNumber());
    }

    @Test
    void createSubmitUploadAndAnalyze() throws Exception {
        String token = login("arivera");
        String created = mvc.perform(post("/api/requests").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Network switches\",\"programId\":1,\"amount\":25000,"
                                + "\"fiscalYear\":2027,\"justification\":\"Replace failing core switches before Q2.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.allowedActions", hasItems("EDIT", "SUBMIT")))
                .andReturn().getResponse().getContentAsString();
        JsonNode node = json.readTree(created);
        long id = node.get("id").asLong();

        MockMultipartFile file = new MockMultipartFile("file", "quote.pdf", "application/pdf", "%PDF-1.4 test".getBytes());
        String uploaded = mvc.perform(multipart("/api/requests/{id}/attachments", id).file(file)
                        .header("Authorization", token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.filename").value("quote.pdf"))
                .andReturn().getResponse().getContentAsString();
        long attachmentId = json.readTree(uploaded).get("id").asLong();

        mvc.perform(get("/api/requests/{id}/attachments/{a}", id, attachmentId).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(content().bytes("%PDF-1.4 test".getBytes()));

        mvc.perform(post("/api/requests/{id}/submit", id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.history[*].action", contains("CREATED", "ATTACHMENT_ADDED", "SUBMITTED")));

        mvc.perform(post("/api/requests/{id}/analysis", id).header("Authorization", login("jpatel")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("rules"))
                .andExpect(jsonPath("$.missingItems", hasItem(startsWith("Cost basis"))));
    }

    @Test
    void rejectsUnsupportedFileTypes() throws Exception {
        MockMultipartFile exe = new MockMultipartFile("file", "run.exe", "application/x-msdownload", new byte[]{1, 2});
        mvc.perform(multipart("/api/requests/{id}/attachments", 1).file(exe).header("Authorization", login("arivera")))
                .andExpect(status().isBadRequest());
    }
}
