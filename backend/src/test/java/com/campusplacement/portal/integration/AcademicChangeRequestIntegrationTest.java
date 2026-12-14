package com.campusplacement.portal.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class AcademicChangeRequestIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;

    private String token(String email, String password) throws Exception {
        MvcResult response = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(response.getResponse().getContentAsString()).get("token").asText();
    }

    private JsonNode register(String email, String name) throws Exception {
        MvcResult response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"secret123\",\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        return mapper.readTree(response.getResponse().getContentAsString());
    }

    private static String auth(String token) { return "Bearer " + token; }

    @Test
    void approvalAndRejectionWorkflowUsesOnlyApprovedAcademicValues() throws Exception {
        String tpo = token("tpo@demo.edu", "password123");
        JsonNode registration = register("academic.workflow@x.edu", "Academic Workflow");
        String student = registration.get("token").asText();
        long studentId = registration.get("studentId").asLong();

        mvc.perform(put("/api/students/" + studentId).header("Authorization", auth(tpo))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Academic Workflow\",\"email\":\"academic.workflow@x.edu\",\"branch\":\"CSE\",\"cgpa\":7.0,\"backlogs\":0}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/students").header("Authorization", auth(tpo)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Branch Catalog\",\"email\":\"branch.catalog@x.edu\",\"branch\":\"ECE\"}"))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", auth(student))
                .contentType(MediaType.APPLICATION_JSON).content("{\"branch\":\"ECE\",\"cgpa\":11.0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", auth(student))
                .contentType(MediaType.APPLICATION_JSON).content("{\"branch\":\"UNKNOWN\",\"cgpa\":9.0}"))
                .andExpect(status().isBadRequest());

        // Even a forged legacy profile PUT from the student cannot change approved academic values.
        mvc.perform(put("/api/students/" + studentId).header("Authorization", auth(student))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Academic Workflow\",\"email\":\"academic.workflow@x.edu\",\"branch\":\"ECE\",\"cgpa\":9.0,\"phone\":\"123\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.branch").value("CSE")).andExpect(jsonPath("$.cgpa").value(7.0));

        JsonNode otherRegistration = register("academic.other@x.edu", "Other Student");
        mvc.perform(put("/api/students/" + studentId).header("Authorization", auth(otherRegistration.get("token").asText()))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Academic Workflow\",\"email\":\"academic.workflow@x.edu\",\"branch\":\"ECE\",\"cgpa\":10.0}"))
                .andExpect(status().isForbidden());

        MvcResult submitted = mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", auth(student))
                .contentType(MediaType.APPLICATION_JSON).content("{\"branch\":\"ECE\",\"cgpa\":9.0}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING")).andReturn();
        long requestId = mapper.readTree(submitted.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", auth(student))
                .contentType(MediaType.APPLICATION_JSON).content("{\"branch\":\"ECE\",\"cgpa\":9.1}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/students/academic-change-requests/" + requestId + "/approve").header("Authorization", auth(student)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/students/academic-change-requests").header("Authorization", auth(student)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/students/academic-change-requests").header("Authorization", auth(tpo)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].studentId").value(studentId));

        MvcResult company = mvc.perform(post("/api/companies").header("Authorization", auth(tpo)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Academic Workflow Corp\",\"industry\":\"Software\"}"))
                .andExpect(status().isCreated()).andReturn();
        long companyId = mapper.readTree(company.getResponse().getContentAsString()).get("id").asLong();
        MvcResult job = mvc.perform(post("/api/jobs").header("Authorization", auth(tpo)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"companyId\":" + companyId + ",\"title\":\"Eligibility Check\",\"ctcLpa\":10,\"minCgpa\":8.0,\"eligibleBranches\":[\"ECE\"]}"))
                .andExpect(status().isCreated()).andReturn();
        long jobId = mapper.readTree(job.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(post("/api/applications").header("Authorization", auth(student)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"jobId\":" + jobId + "}"))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(put("/api/students/academic-change-requests/" + requestId + "/approve").header("Authorization", auth(tpo)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(get("/api/students/" + studentId).header("Authorization", auth(student)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.branch").value("ECE")).andExpect(jsonPath("$.cgpa").value(9.0));
        mvc.perform(post("/api/applications").header("Authorization", auth(student)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"jobId\":" + jobId + "}"))
                .andExpect(status().isCreated());

        MvcResult second = mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", auth(student))
                .contentType(MediaType.APPLICATION_JSON).content("{\"branch\":\"CSE\",\"cgpa\":6.0}"))
                .andExpect(status().isCreated()).andReturn();
        long rejectedId = mapper.readTree(second.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(put("/api/students/academic-change-requests/" + rejectedId + "/reject").header("Authorization", auth(tpo))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"   \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/students/academic-change-requests/" + rejectedId + "/reject").header("Authorization", auth(tpo))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Please provide an official transcript.\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Please provide an official transcript."));
        mvc.perform(get("/api/students/" + studentId).header("Authorization", auth(student)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.branch").value("ECE")).andExpect(jsonPath("$.cgpa").value(9.0));
    }
}
