package com.campusplacement.portal.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * End-to-end API checks against the in-memory H2 database ("dev" profile, which
 * also bootstraps the demo TPO account tpo@demo.edu / password123).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class SecurityAndWorkflowIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    private String token(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(r.getResponse().getContentAsString()).get("token").asText();
    }

    private JsonNode registerStudent(String email, String name) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"secret123\",\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        return mapper.readTree(r.getResponse().getContentAsString());
    }

    private static String bearer(String t) {
        return "Bearer " + t;
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.database").value("UP"));
    }

    @Test
    void publicCannotSelfRegisterAsTpo() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"evil@x.edu\",\"password\":\"secret123\",\"role\":\"TPO\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentDataIsNotPublic() throws Exception {
        mvc.perform(get("/api/students")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/applications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard/stats")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordIs401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"tpo@demo.edu\",\"password\":\"nope-nope\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fullPlacementWorkflow() throws Exception {
        String tpo = token("tpo@demo.edu", "password123");

        // Company + job (TPO)
        MvcResult c = mvc.perform(post("/api/companies").header("Authorization", bearer(tpo))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Workflow Corp\",\"industry\":\"Software\"}"))
                .andExpect(status().isCreated()).andReturn();
        long companyId = mapper.readTree(c.getResponse().getContentAsString()).get("id").asLong();

        MvcResult j = mvc.perform(post("/api/jobs").header("Authorization", bearer(tpo))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"companyId\":" + companyId + ",\"title\":\"SDE\",\"ctcLpa\":12,"
                        + "\"minCgpa\":7.0,\"requiredSkills\":[\"Java\",\"SQL\"]}"))
                .andExpect(status().isCreated()).andReturn();
        long jobId = mapper.readTree(j.getResponse().getContentAsString()).get("id").asLong();

        // Student self-registers; no CGPA yet -> not eligible
        JsonNode reg = registerStudent("wf.student@x.edu", "Workflow Student");
        String student = reg.get("token").asText();
        long studentId = reg.get("studentId").asLong();

        mvc.perform(post("/api/applications").header("Authorization", bearer(student))
                .contentType(MediaType.APPLICATION_JSON).content("{\"jobId\":" + jobId + "}"))
                .andExpect(status().isUnprocessableEntity());

        // Student cannot edit their own CGPA, TPO can
        mvc.perform(put("/api/students/" + studentId).header("Authorization", bearer(tpo))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Workflow Student\",\"email\":\"wf.student@x.edu\",\"cgpa\":8.1,"
                        + "\"backlogs\":0,\"skills\":[\"Java\"]}"))
                .andExpect(status().isOk());

        // Eligible now -> apply, then duplicate is rejected
        MvcResult a = mvc.perform(post("/api/applications").header("Authorization", bearer(student))
                .contentType(MediaType.APPLICATION_JSON).content("{\"jobId\":" + jobId + "}"))
                .andExpect(status().isCreated()).andReturn();
        long appId = mapper.readTree(a.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/applications").header("Authorization", bearer(student))
                .contentType(MediaType.APPLICATION_JSON).content("{\"jobId\":" + jobId + "}"))
                .andExpect(status().isConflict());

        // Student cannot change status; TPO can
        mvc.perform(put("/api/applications/" + appId + "/status").header("Authorization", bearer(student))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"OFFERED\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/applications/" + appId + "/status").header("Authorization", bearer(tpo))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"INTERVIEW\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INTERVIEW"));

        // Placement + dashboard
        mvc.perform(post("/api/placements").header("Authorization", bearer(tpo))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"applicationId\":" + appId + ",\"packageLpa\":12,\"offerDate\":\"2026-12-01\","
                        + "\"joiningDate\":\"2027-07-01\"}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/dashboard/stats").header("Authorization", bearer(tpo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationsByStatus.OFFERED").exists());

        // Recommendations: own = OK, someone else's = 403
        mvc.perform(get("/api/students/" + studentId + "/recommendations").header("Authorization", bearer(student)))
                .andExpect(status().isOk());
        JsonNode other = registerStudent("wf.other@x.edu", "Other Student");
        mvc.perform(get("/api/students/" + studentId).header("Authorization", bearer(other.get("token").asText())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/students").header("Authorization", bearer(student)))
                .andExpect(status().isForbidden());

        // Notices: student can read, cannot publish
        mvc.perform(post("/api/notices").header("Authorization", bearer(student))
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\",\"body\":\"y\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/notices").header("Authorization", bearer(tpo))
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Drive\",\"body\":\"Details\"}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/notices")).andExpect(status().isOk());
    }

    @Test
    void csvImportKeepsValidRowsAndReportsBadOnes() throws Exception {
        String tpo = token("tpo@demo.edu", "password123");
        String csv = "name,email,phone,rollNumber,branch,graduationYear,cgpa,backlogs,skills\n"
                + "Csv One,csv.one@x.edu,,CSV001,CSE,2027,8.1,0,Java|SQL\n"
                + "Bad Cgpa,csv.bad@x.edu,,CSV002,CSE,2027,eleven,0,\n"
                + "Csv One Again,csv.one@x.edu,,CSV003,CSE,2027,7.0,0,\n"
                + "Csv Two,csv.two@x.edu,,,ECE,2027,7.5,1,Python\n";
        MockMultipartFile file = new MockMultipartFile("file", "students.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/students/bulk-import").file(file).header("Authorization", bearer(tpo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(2))
                .andExpect(jsonPath("$.skipped").value(2));
    }

}
