package com.apiforge.workspace.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** REST contract of the Workspace Service (MockMvc). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CollectionApiIT {

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper om;

    private String createCollection(String name) throws Exception {
        String body = mvc.perform(post("/api/v1/collections").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"description\":\"d\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn().getResponse().getContentAsString();
        return om.readTree(body).get("id").asText();
    }

    private static String requestJson(String name, String url) {
        return "{\"name\":\"" + name + "\",\"type\":\"REST\",\"method\":\"GET\",\"url\":\"" + url + "\"}";
    }

    @Test
    void createGetUpdateDeleteCollection() throws Exception {
        String id = createCollection("crud-" + UUID.randomUUID());

        mvc.perform(get("/api/v1/collections/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));

        mvc.perform(put("/api/v1/collections/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"renamed-" + id + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("renamed-" + id));

        mvc.perform(delete("/api/v1/collections/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/collections/" + id)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void duplicateName_returns409() throws Exception {
        String name = "dup-" + UUID.randomUUID();
        createCollection(name);
        mvc.perform(post("/api/v1/collections").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name.toUpperCase() + "\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void blankName_returns400WithDetails() throws Exception {
        mvc.perform(post("/api/v1/collections").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]").exists());
    }

    @Test
    void unknownCollection_returns404_andInvalidUuid_returns400() throws Exception {
        mvc.perform(get("/api/v1/collections/" + UUID.randomUUID())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/collections/not-a-uuid")).andExpect(status().isBadRequest());
    }

    @Test
    void requestsLifecycle() throws Exception {
        String cid = createCollection("req-" + UUID.randomUUID());

        String created = mvc.perform(post("/api/v1/collections/" + cid + "/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("health", "{{baseUrl}}/health")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.position").value(1))
                .andReturn().getResponse().getContentAsString();
        String rid = om.readTree(created).get("id").asText();

        mvc.perform(get("/api/v1/collections/" + cid + "/requests")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mvc.perform(put("/api/v1/collections/" + cid + "/requests/" + rid)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("health-2", "http://sandbox/health")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("health-2"));

        mvc.perform(delete("/api/v1/collections/" + cid + "/requests/" + rid)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/collections/" + cid + "/requests/" + rid)).andExpect(status().isNotFound());
    }

    @Test
    void invalidRequestBody_returns400() throws Exception {
        String cid = createCollection("bad-" + UUID.randomUUID());
        mvc.perform(post("/api/v1/collections/" + cid + "/requests").contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("x", "ftp://nope")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/collections/" + cid + "/requests").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"x\",\"type\":\"REST\",\"method\":\"FETCH\",\"url\":\"http://a\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/collections/" + cid + "/requests").contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void environments_createAndList() throws Exception {
        String name = "env-" + UUID.randomUUID();
        mvc.perform(post("/api/v1/environments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"variables\":{\"baseUrl\":\"http://sandbox\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.variables.baseUrl").value("http://sandbox"));
        mvc.perform(get("/api/v1/environments")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/environments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/environments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"bad-" + name + "\",\"variables\":{\"a b\":\"x\"}}"))
                .andExpect(status().isBadRequest());
    }
}
