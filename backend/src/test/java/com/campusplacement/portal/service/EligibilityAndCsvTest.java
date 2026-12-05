package com.campusplacement.portal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.campusplacement.portal.entity.Job;
import com.campusplacement.portal.entity.Student;

/** Pure unit tests: no Spring context, no database. */
class EligibilityAndCsvTest {

    private final JobService jobService = new JobService(null, null);

    private static Student student(double cgpa, int backlogs, String branch, int year) {
        Student s = new Student();
        s.setCgpa(cgpa);
        s.setBacklogs(backlogs);
        s.setBranch(branch);
        s.setGraduationYear(year);
        return s;
    }

    private static Job job(Double minCgpa, Integer maxBacklogs, Set<String> branches, Integer year) {
        Job j = new Job();
        j.setMinCgpa(minCgpa);
        j.setMaxBacklogs(maxBacklogs);
        j.setEligibleBranches(branches);
        j.setEligibleGraduationYear(year);
        return j;
    }

    @Test
    void eligibleWhenAllCriteriaMet() {
        Job j = job(7.0, 0, Set.of("CSE", "ISE"), 2027);
        assertTrue(jobService.isEligible(student(8.2, 0, "CSE", 2027), j));
    }

    @Test
    void branchComparisonIsCaseInsensitive() {
        Job j = job(null, null, Set.of("CSE"), null);
        assertTrue(jobService.isEligible(student(6.0, 0, "cse", 2027), j));
    }

    @Test
    void reportsEveryFailedCriterion() {
        Job j = job(7.5, 0, Set.of("ECE"), 2026);
        List<String> reasons = jobService.ineligibilityReasons(student(6.9, 2, "CSE", 2027), j);
        assertEquals(4, reasons.size());
        assertFalse(jobService.isEligible(student(6.9, 2, "CSE", 2027), j));
    }

    @Test
    void noCriteriaMeansEveryoneIsEligible() {
        assertTrue(jobService.isEligible(student(0.0, 5, null, 2030), job(null, null, Set.of(), null)));
    }

    @Test
    void csvParserHandlesQuotesAndEmptyColumns() {
        List<String> cols = StudentService.parseCsvLine("\"Doe, Jane\",jane@x.edu,,R1,CSE,2027,8.5,0,Java|SQL");
        assertEquals(9, cols.size());
        assertEquals("Doe, Jane", cols.get(0));
        assertEquals("", cols.get(2));
        assertEquals("Java|SQL", cols.get(8));
    }

    @Test
    void csvParserHandlesEscapedQuotes() {
        List<String> cols = StudentService.parseCsvLine("\"He said \"\"hi\"\"\",a@b.co");
        assertEquals("He said \"hi\"", cols.get(0));
        assertEquals("a@b.co", cols.get(1));
    }

    @Test
    void cleanTagsTrimsAndDeduplicatesCaseInsensitively() {
        Set<String> cleaned = JobService.cleanTags(Set.of(" Java", "java", "SQL ", " "));
        assertEquals(2, cleaned.size());
    }

}
