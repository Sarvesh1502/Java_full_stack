package com.campusplacement.portal.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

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
import com.campusplacement.portal.entity.Job;
import com.campusplacement.portal.entity.Student;
import com.campusplacement.portal.repository.StudentRepository;
import com.campusplacement.portal.service.JobService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class AcademicAdditionalFieldsIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private StudentRepository students;
    @Autowired private JobService jobs;

    @Test
    void partialAcademicChangesAreValidatedReviewedAndRaceSafe() throws Exception {
        String tpo = token("tpo@demo.edu", "password123");
        JsonNode primary = register("academic.extra.primary@x.edu", "Primary Student");
        JsonNode existing = register("academic.extra.existing@x.edu", "Existing Roll Holder");
        String primaryToken = primary.get("token").asText();
        long primaryId = primary.get("studentId").asLong();
        long existingId = existing.get("studentId").asLong();
        setAcademicProfile(tpo, primaryId, "academic.extra.primary@x.edu", "ST-100", 7.5, 1, 2027);
        setAcademicProfile(tpo, existingId, "academic.extra.existing@x.edu", "ST-200", 8.0, 0, 2026);

        mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", bearer(primaryToken))
                .contentType(MediaType.APPLICATION_JSON).content("{\"backlogs\":-1}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", bearer(primaryToken))
                .contentType(MediaType.APPLICATION_JSON).content("{\"backlogs\":1.5}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", bearer(primaryToken))
                .contentType(MediaType.APPLICATION_JSON).content("{\"graduationYear\":2101}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", bearer(primaryToken))
                .contentType(MediaType.APPLICATION_JSON).content("{\"graduationYear\":1989}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", bearer(primaryToken))
                .contentType(MediaType.APPLICATION_JSON).content("{\"graduationYear\":2027.5}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", bearer(primaryToken))
                .contentType(MediaType.APPLICATION_JSON).content("{\"rollNumber\":\"ST-200\"}"))
                .andExpect(status().isConflict());

        MvcResult partial = mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", bearer(primaryToken))
                .contentType(MediaType.APPLICATION_JSON).content("{\"rollNumber\":\"ST-300\",\"backlogs\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requestedRollNumber").value("ST-300"))
                .andExpect(jsonPath("$.requestedBacklogs").value(2))
                .andExpect(jsonPath("$.requestedBranch").value(nullValue()))
                .andExpect(jsonPath("$.requestedCgpa").value(nullValue()))
                .andExpect(jsonPath("$.requestedGraduationYear").value(nullValue()))
                .andReturn();
        long partialId = mapper.readTree(partial.getResponse().getContentAsString()).get("id").asLong();
        Student approvedStudent = students.findById(primaryId).orElseThrow();
        Job placement = new Job();
        placement.setMinCgpa(7.0);
        placement.setMaxBacklogs(1);
        placement.setEligibleBranches(java.util.Set.of("CSE"));
        placement.setEligibleGraduationYear(2027);
        assertTrue(jobs.isEligible(approvedStudent, placement),
                "pending backlogs proposal must not change placement eligibility");
        mvc.perform(put("/api/students/academic-change-requests/" + partialId + "/approve")
                .header("Authorization", bearer(primaryToken)))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/students/academic-change-requests/" + partialId + "/approve")
                .header("Authorization", bearer(tpo)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(get("/api/students/" + primaryId).header("Authorization", bearer(primaryToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rollNumber").value("ST-300"))
                .andExpect(jsonPath("$.backlogs").value(2))
                .andExpect(jsonPath("$.branch").value("CSE"))
                .andExpect(jsonPath("$.cgpa").value(7.5))
                .andExpect(jsonPath("$.graduationYear").value(2027));

        // Rejection records the proposal and reason without changing any student field.
        MvcResult graduationRequest = mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", bearer(primaryToken))
                .contentType(MediaType.APPLICATION_JSON).content("{\"graduationYear\":2028}"))
                .andExpect(status().isCreated()).andReturn();
        long graduationRequestId = mapper.readTree(graduationRequest.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(put("/api/students/academic-change-requests/" + graduationRequestId + "/reject")
                .header("Authorization", bearer(tpo)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Upload the official transcript.\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rejectionReason").value("Upload the official transcript."));
        mvc.perform(get("/api/students/" + primaryId).header("Authorization", bearer(primaryToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.graduationYear").value(2027));

        // Two requests can be submitted while the roll is free; the database unique
        // constraint and approval-time recheck allow only one simultaneous approval.
        JsonNode racerA = register("academic.extra.racer.a@x.edu", "Racer A");
        JsonNode racerB = register("academic.extra.racer.b@x.edu", "Racer B");
        long racerAId = racerA.get("studentId").asLong();
        long racerBId = racerB.get("studentId").asLong();
        setAcademicProfile(tpo, racerAId, "academic.extra.racer.a@x.edu", "RACE-A", 7.0, 0, 2027);
        setAcademicProfile(tpo, racerBId, "academic.extra.racer.b@x.edu", "RACE-B", 7.0, 0, 2027);
        long raceRequestA = submitRollRequest(racerA.get("token").asText(), "RACE-SHARED");
        long raceRequestB = submitRollRequest(racerB.get("token").asText(), "RACE-SHARED");

        var pool = Executors.newFixedThreadPool(2);
        List<Integer> statuses = new ArrayList<>();
        try {
            var a = pool.submit(() -> approveStatus(tpo, raceRequestA));
            var b = pool.submit(() -> approveStatus(tpo, raceRequestB));
            statuses.add(a.get(30, TimeUnit.SECONDS));
            statuses.add(b.get(30, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
        assertTrue(statuses.contains(200), "one roll number approval should succeed");
        assertTrue(statuses.contains(409), "the competing roll number approval should conflict");
    }

    private long submitRollRequest(String token, String rollNumber) throws Exception {
        MvcResult result = mvc.perform(post("/api/students/me/academic-change-requests").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content("{\"rollNumber\":\"" + rollNumber + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private int approveStatus(String tpo, long requestId) throws Exception {
        return mvc.perform(put("/api/students/academic-change-requests/" + requestId + "/approve")
                .header("Authorization", bearer(tpo))).andReturn().getResponse().getStatus();
    }

    private void setAcademicProfile(String tpo, long id, String email, String rollNumber,
            double cgpa, int backlogs, int graduationYear) throws Exception {
        mvc.perform(put("/api/students/" + id).header("Authorization", bearer(tpo))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Student\",\"email\":\"" + email
                        + "\",\"rollNumber\":\"" + rollNumber + "\",\"branch\":\"CSE\",\"cgpa\":" + cgpa
                        + ",\"backlogs\":" + backlogs + ",\"graduationYear\":" + graduationYear + "}"))
                .andExpect(status().isOk());
    }

    private JsonNode register(String email, String name) throws Exception {
        MvcResult response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"secret123\",\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        return mapper.readTree(response.getResponse().getContentAsString());
    }

    private String token(String email, String password) throws Exception {
        MvcResult response = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(response.getResponse().getContentAsString()).get("token").asText();
    }

    private static String bearer(String token) { return "Bearer " + token; }
}
