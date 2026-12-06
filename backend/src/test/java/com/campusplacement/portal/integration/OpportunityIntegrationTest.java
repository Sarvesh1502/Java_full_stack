package com.campusplacement.portal.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Job opportunity posts + likes, end to end on H2 ("dev" profile; demo TPO tpo@demo.edu / password123).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class OpportunityIntegrationTest {

    private static final String FUTURE = LocalDate.now().plusDays(20).toString();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    private JsonNode json(MvcResult r) throws Exception {
        return mapper.readTree(r.getResponse().getContentAsString());
    }

    private String login(String email, String password) throws Exception {
        return json(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn()).get("token").asText();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder b, String token) {
        return token == null ? b : b.header("Authorization", "Bearer " + token);
    }

    private long createCompany(String tpo, String name) throws Exception {
        return json(mvc.perform(as(post("/api/companies"), tpo).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"industry\":\"Software\"}"))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
    }

    private static String postBody(Long companyId, String title, String deadline) {
        return "{" + (companyId == null ? "" : "\"companyId\":" + companyId + ",")
                + "\"title\":\"" + title + "\",\"description\":\"Build services.\","
                + "\"requiredSkills\":[\"Java\",\"SQL\"],\"ctcLpa\":8.5,\"location\":\"Bengaluru\","
                + "\"employmentType\":\"FULL_TIME\",\"applicationDeadline\":\"" + deadline + "\","
                + "\"openings\":3,\"externalApplyUrl\":\"https://careers.example.com/1\"}";
    }

    private long createPost(String token, Long companyId, String title) throws Exception {
        return json(mvc.perform(as(post("/api/opportunities"), token).contentType(MediaType.APPLICATION_JSON)
                .content(postBody(companyId, title, FUTURE)))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
    }

    @Test
    void permissionsLikesAndValidation() throws Exception {
        String tpo = login("tpo@demo.edu", "password123");
        long acme = createCompany(tpo, "Opp Acme");
        long globex = createCompany(tpo, "Opp Globex");

        // TPO creates a COMPANY login for Acme; students/anonymous cannot.
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"hr@acme.example\",\"password\":\"secret1234\",\"role\":\"COMPANY\",\"companyId\":" + acme + "}"))
                .andExpect(status().isForbidden());
        mvc.perform(as(post("/api/auth/register"), tpo).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"hr@acme.example\",\"password\":\"secret1234\",\"role\":\"COMPANY\",\"companyId\":" + acme + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("COMPANY"))
                .andExpect(jsonPath("$.companyId").value(acme));
        String company = login("hr@acme.example", "secret1234");

        String student = json(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"opp.student@x.edu\",\"password\":\"secret123\",\"name\":\"Opp Student\"}"))
                .andExpect(status().isCreated()).andReturn()).get("token").asText();

        // --- create
        mvc.perform(post("/api/opportunities").contentType(MediaType.APPLICATION_JSON)
                .content(postBody(acme, "Anon", FUTURE))).andExpect(status().isUnauthorized());
        mvc.perform(as(post("/api/opportunities"), student).contentType(MediaType.APPLICATION_JSON)
                .content(postBody(acme, "By student", FUTURE))).andExpect(status().isForbidden());

        long tpoPost = createPost(tpo, globex, "TPO post for Globex");
        // A company always posts for its own company, even if it sends another companyId.
        long companyPost = json(mvc.perform(as(post("/api/opportunities"), company).contentType(MediaType.APPLICATION_JSON)
                .content(postBody(globex, "Company post", FUTURE)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.companyId").value(acme))
                .andExpect(jsonPath("$.postedBy").value("Opp Acme"))
                .andExpect(jsonPath("$.canManage").value(true))
                .andReturn()).get("id").asLong();

        // --- validation
        mvc.perform(as(post("/api/opportunities"), tpo).contentType(MediaType.APPLICATION_JSON)
                .content(postBody(acme, "", FUTURE))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists());
        mvc.perform(as(post("/api/opportunities"), tpo).contentType(MediaType.APPLICATION_JSON)
                .content(postBody(acme, "Past", LocalDate.now().minusDays(1).toString())))
                .andExpect(status().isBadRequest());
        mvc.perform(as(post("/api/opportunities"), tpo).contentType(MediaType.APPLICATION_JSON)
                .content(postBody(acme, "Bad type", FUTURE).replace("FULL_TIME", "FOREVER")))
                .andExpect(status().isBadRequest());
        mvc.perform(as(post("/api/opportunities"), tpo).contentType(MediaType.APPLICATION_JSON)
                .content(postBody(null, "No company", FUTURE))).andExpect(status().isBadRequest());

        // --- edit / delete permissions
        mvc.perform(as(put("/api/opportunities/" + tpoPost), company).contentType(MediaType.APPLICATION_JSON)
                .content(postBody(null, "Hijack", FUTURE))).andExpect(status().isForbidden());
        mvc.perform(as(put("/api/opportunities/" + companyPost), student).contentType(MediaType.APPLICATION_JSON)
                .content(postBody(null, "Student edit", FUTURE))).andExpect(status().isForbidden());
        mvc.perform(as(put("/api/opportunities/" + companyPost), company).contentType(MediaType.APPLICATION_JSON)
                .content(postBody(null, "Company post (edited)", FUTURE)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Company post (edited)"));
        mvc.perform(as(put("/api/opportunities/" + companyPost), tpo).contentType(MediaType.APPLICATION_JSON)
                .content(postBody(null, "Edited by TPO", FUTURE))).andExpect(status().isOk());
        mvc.perform(as(delete("/api/opportunities/" + tpoPost), company)).andExpect(status().isForbidden());
        mvc.perform(as(delete("/api/opportunities/" + tpoPost), student)).andExpect(status().isForbidden());
        mvc.perform(as(put("/api/opportunities/999999"), tpo).contentType(MediaType.APPLICATION_JSON)
                .content(postBody(acme, "Missing", FUTURE))).andExpect(status().isNotFound());

        // --- likes
        mvc.perform(post("/api/opportunities/" + tpoPost + "/like")).andExpect(status().isUnauthorized());
        mvc.perform(as(post("/api/opportunities/" + tpoPost + "/like"), student))
                .andExpect(status().isOk()).andExpect(jsonPath("$.likeCount").value(1)).andExpect(jsonPath("$.likedByMe").value(true));
        mvc.perform(as(post("/api/opportunities/" + tpoPost + "/like"), student))   // duplicate
                .andExpect(status().isOk()).andExpect(jsonPath("$.likeCount").value(1));
        mvc.perform(as(post("/api/opportunities/" + tpoPost + "/like"), company))
                .andExpect(status().isOk()).andExpect(jsonPath("$.likeCount").value(2));
        mvc.perform(as(post("/api/opportunities/" + tpoPost + "/like"), tpo))
                .andExpect(status().isOk()).andExpect(jsonPath("$.likeCount").value(3));
        mvc.perform(as(delete("/api/opportunities/" + tpoPost + "/like"), student))
                .andExpect(status().isOk()).andExpect(jsonPath("$.likeCount").value(2)).andExpect(jsonPath("$.likedByMe").value(false));
        mvc.perform(as(delete("/api/opportunities/" + tpoPost + "/like"), student))  // not liked: no-op
                .andExpect(status().isOk()).andExpect(jsonPath("$.likeCount").value(2));
        mvc.perform(as(post("/api/opportunities/999999/like"), student)).andExpect(status().isNotFound());

        // counts and per-user state survive a "refresh" (new GET)
        mvc.perform(as(get("/api/opportunities/" + tpoPost), company))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.likeCount").value(2))
                .andExpect(jsonPath("$.likedByMe").value(true))
                .andExpect(jsonPath("$.canManage").value(false));
        mvc.perform(as(get("/api/opportunities/" + tpoPost), student))
                .andExpect(jsonPath("$.likedByMe").value(false));
        mvc.perform(get("/api/opportunities")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + tpoPost + ")].likeCount").value(2));

        // existing Jobs API still works and does not leak the poster's email
        mvc.perform(get("/api/jobs/" + tpoPost)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("TPO post for Globex"))
                .andExpect(jsonPath("$.postedBy").doesNotExist());

        // delete a liked post: likes go with it
        mvc.perform(as(delete("/api/opportunities/" + tpoPost), tpo)).andExpect(status().isNoContent());
        mvc.perform(get("/api/opportunities/" + tpoPost)).andExpect(status().isNotFound());
        mvc.perform(as(delete("/api/opportunities/" + companyPost), company)).andExpect(status().isNoContent());
    }

}
