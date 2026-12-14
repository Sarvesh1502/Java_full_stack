package com.campusplacement.portal.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.campusplacement.portal.entity.ApplicationStatus;
import com.campusplacement.portal.entity.Company;
import com.campusplacement.portal.entity.Job;
import com.campusplacement.portal.entity.JobApplication;
import com.campusplacement.portal.entity.Placement;
import com.campusplacement.portal.entity.Student;
import com.campusplacement.portal.repository.CompanyRepository;
import com.campusplacement.portal.repository.JobApplicationRepository;
import com.campusplacement.portal.repository.JobRepository;
import com.campusplacement.portal.repository.PlacementRepository;
import com.campusplacement.portal.repository.StudentRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class ApplicationManagementIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private CompanyRepository companies;
    @Autowired private JobRepository jobs;
    @Autowired private StudentRepository students;
    @Autowired private JobApplicationRepository applications;
    @Autowired private PlacementRepository placements;

    @Test
    void applicationsContainOnlyAwaitingRecordsAndPlacementsRemainGenuine() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        String tpo = token("tpo@demo.edu", "password123");

        Company company = new Company();
        company.setName("Management " + suffix);
        company = companies.save(company);
        Job job = new Job();
        job.setCompany(company);
        job.setTitle("Management role " + suffix);
        job = jobs.save(job);

        Instant base = Instant.now().minusSeconds(300).truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        Student aStudent = student("A", suffix);
        Student eStudent = student("E", suffix);
        Student bStudent = student("B", suffix);
        Student cStudent = student("C", suffix);
        Student dStudent = student("D", suffix);
        aStudent = students.save(aStudent);
        eStudent = students.save(eStudent);
        bStudent = students.save(bStudent);
        cStudent = students.save(cStudent);
        dStudent = students.save(dStudent);

        JobApplication a = application(aStudent, job, ApplicationStatus.APPLIED, base);
        JobApplication e = application(eStudent, job, ApplicationStatus.INTERVIEW, base);
        JobApplication b = application(bStudent, job, ApplicationStatus.SHORTLISTED, base.plusSeconds(1));
        JobApplication c = application(cStudent, job, ApplicationStatus.REJECTED, base.plusSeconds(2));
        JobApplication d = application(dStudent, job, ApplicationStatus.OFFERED, base.plusSeconds(3));
        Placement existingPlacement = new Placement();
        existingPlacement.setApplication(d);
        existingPlacement.setOfferDate(LocalDate.now());
        existingPlacement = placements.save(existingPlacement);
        long existingPlacementId = existingPlacement.getId();

        String filter = "?jobId=" + job.getId();
        JsonNode activeBefore = getJson("/api/applications" + filter, tpo);
        assertEquals(List.of(a.getId(), e.getId(), b.getId()), ids(activeBefore));
        assertEquals(List.of(a.getId(), e.getId(), b.getId()), ids(getJson("/api/applications" + filter, tpo)));
        MvcResult update = mvc.perform(put("/api/applications/" + a.getId() + "/status")
                .header("Authorization", bearer(tpo)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"SHORTLISTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(a.getId()))
                .andExpect(jsonPath("$.status").value("SHORTLISTED"))
                .andExpect(jsonPath("$.student.name").value(aStudent.getName()))
                .andReturn();
        JsonNode updated = mapper.readTree(update.getResponse().getContentAsString());
        assertEquals(base.toString(), updated.get("appliedAt").asText());
        assertEquals(List.of(a.getId(), e.getId(), b.getId()), ids(getJson("/api/applications" + filter, tpo)));

        // A rejected application is immediately hidden, remains persisted, and cannot be placed.
        mvc.perform(put("/api/applications/" + b.getId() + "/status")
                .header("Authorization", bearer(tpo)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"REJECTED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(b.getId()));
        assertEquals(List.of(a.getId(), e.getId()), ids(getJson("/api/applications" + filter, tpo)));
        assertEquals(ApplicationStatus.REJECTED, applications.findById(b.getId()).orElseThrow().getStatus());
        assertTrue(applications.existsById(b.getId()));
        mvc.perform(post("/api/placements").header("Authorization", bearer(tpo))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"applicationId\":" + b.getId() + ",\"packageLpa\":10.0}"))
                .andExpect(status().isBadRequest());
        assertEquals(ApplicationStatus.SHORTLISTED, applications.findById(a.getId()).orElseThrow().getStatus());

        // Repeating OFFERED updates do not create placements. OFFERED without a
        // placement remains visible and can be recorded through the placement flow.
        for (int i = 0; i < 2; i++) {
            mvc.perform(put("/api/applications/" + a.getId() + "/status")
                    .header("Authorization", bearer(tpo)).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"status\":\"OFFERED\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(a.getId()));
        }
        assertEquals(1, countPlacementsFor(List.of(d.getId(), a.getId())));
        assertTrue(ids(getJson("/api/applications" + filter, tpo)).contains(a.getId()));

        String placementBody = "{\"applicationId\":" + a.getId() + ",\"packageLpa\":12.5,\"offerDate\":\""
                + LocalDate.now() + "\"}";
        mvc.perform(post("/api/placements").header("Authorization", bearer(tpo))
                .contentType(MediaType.APPLICATION_JSON).content(placementBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.application.id").value(a.getId()))
                .andExpect(jsonPath("$.application.student.name").value(aStudent.getName()));
        mvc.perform(post("/api/placements").header("Authorization", bearer(tpo))
                .contentType(MediaType.APPLICATION_JSON).content(placementBody))
                .andExpect(status().isConflict());
        assertEquals(2, countPlacementsFor(List.of(d.getId(), a.getId())));
        assertEquals(List.of(e.getId()), ids(getJson("/api/applications" + filter, tpo)));
        assertEquals(List.of(e.getId()), ids(getJson("/api/applications" + filter, tpo)));

        // Only actual placement records appear in the placement resource; it is
        // never expanded into a synthetic row for every application.
        JsonNode placementRows = getJson("/api/placements", tpo);
        boolean foundExistingPlacement = false;
        boolean foundNewPlacement = false;
        for (JsonNode placementRow : placementRows) {
            if (placementRow.path("id").asLong() == existingPlacementId
                    && placementRow.path("application").path("id").asLong() == d.getId()) {
                foundExistingPlacement = true;
            }
            if (placementRow.path("application").path("id").asLong() == a.getId()) {
                foundNewPlacement = true;
            }
        }
        assertTrue(foundExistingPlacement);
        assertTrue(foundNewPlacement);

        // Student and company roles retain their existing read/write boundaries.
        String studentToken = registerStudent(aStudent.getEmail(), aStudent.getName());
        mvc.perform(get("/api/applications").header("Authorization", bearer(studentToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(a.getId()));
        mvc.perform(put("/api/applications/" + a.getId() + "/status")
                .header("Authorization", bearer(studentToken)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"REJECTED\"}"))
                .andExpect(status().isForbidden());
        String companyToken = registerCompany(tpo, company.getId(), suffix);
        mvc.perform(put("/api/applications/" + a.getId() + "/status")
                .header("Authorization", bearer(companyToken)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"REJECTED\"}"))
                .andExpect(status().isForbidden());
    }

    private Student student(String name, String suffix) {
        Student student = new Student();
        student.setName("Management " + name + " " + suffix);
        student.setEmail(name.toLowerCase() + "." + suffix + "@example.test");
        return student;
    }

    private JobApplication application(Student student, Job job, ApplicationStatus status, Instant appliedAt) {
        JobApplication application = new JobApplication();
        application.setStudent(student);
        application.setJob(job);
        application.setStatus(status);
        application.setAppliedAt(appliedAt);
        application.setUpdatedAt(appliedAt);
        return applications.save(application);
    }

    private int countPlacementsFor(List<Long> applicationIds) {
        return (int) placements.findAll().stream()
                .filter(placement -> applicationIds.contains(placement.getApplication().getId()))
                .count();
    }

    private JsonNode getJson(String path, String token) throws Exception {
        MvcResult result = mvc.perform(get(path).header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString());
    }

    private List<Long> ids(JsonNode array) {
        List<Long> ids = new ArrayList<>();
        array.forEach(node -> ids.add(node.path("id").asLong()));
        return ids;
    }

    private String token(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private String registerStudent(String email, String name) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"secret123\",\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private String registerCompany(String tpo, Long companyId, String suffix) throws Exception {
        String email = "management.company." + suffix + "@example.test";
        mvc.perform(post("/api/auth/register").header("Authorization", bearer(tpo))
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + email
                        + "\",\"password\":\"secret123\",\"role\":\"COMPANY\",\"companyId\":" + companyId + "}"))
                .andExpect(status().isCreated());
        return token(email, "secret123");
    }

    private static String bearer(String token) { return "Bearer " + token; }
}
