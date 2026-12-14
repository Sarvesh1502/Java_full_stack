package com.campusplacement.portal.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.campusplacement.portal.dto.BulkImportResult;
import com.campusplacement.portal.dto.StudentDto;
import com.campusplacement.portal.entity.Student;
import com.campusplacement.portal.exception.BadRequestException;
import com.campusplacement.portal.exception.DuplicateResourceException;
import com.campusplacement.portal.exception.ResourceNotFoundException;
import com.campusplacement.portal.repository.JobApplicationRepository;
import com.campusplacement.portal.repository.StudentRepository;
import com.campusplacement.portal.repository.UserRepository;

@Service
@Transactional
public class StudentService {

    static final String CSV_HEADER = "name,email,phone,rollNumber,branch,graduationYear,cgpa,backlogs,skills";
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MAX_ROWS = 5000;

    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final JobApplicationRepository applicationRepository;

    public StudentService(
            StudentRepository studentRepository,
            UserRepository userRepository,
            JobApplicationRepository applicationRepository) {
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.applicationRepository = applicationRepository;
    }

    @Transactional(readOnly = true)
    public List<Student> findAll() {
        return studentRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Student findById(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + id));
    }

    public Student create(StudentDto dto) {
        String email = dto.getEmail().trim();
        if (studentRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("A student with this email already exists: " + email);
        }
        String roll = blankToNull(dto.getRollNumber());
        if (roll != null && studentRepository.existsByRollNumber(roll)) {
            throw new DuplicateResourceException("A student with this roll number already exists: " + roll);
        }
        Student student = new Student();
        applyDto(student, dto);
        return studentRepository.save(student);
    }

    public Student update(Long id, StudentDto dto) {
        Student student = findById(id);
        String email = dto.getEmail().trim();
        if (!student.getEmail().equalsIgnoreCase(email) && studentRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("A student with this email already exists: " + email);
        }
        String roll = blankToNull(dto.getRollNumber());
        if (roll != null && !roll.equals(student.getRollNumber()) && studentRepository.existsByRollNumber(roll)) {
            throw new DuplicateResourceException("A student with this roll number already exists: " + roll);
        }
        applyDto(student, dto);
        return studentRepository.save(student);
    }

    /**
     * A student editing their own profile: only contact details, skills and resume
     * link change. Academic data used for eligibility is left exactly as the TPO set it.
     */
    public Student updateOwnProfile(Long id, StudentDto dto) {
        Student student = findById(id);
        student.setPhone(blankToNull(dto.getPhone()));
        if (dto.getSkills() != null) {
            student.setSkills(JobService.cleanTags(dto.getSkills()));
        }
        student.setResumeUrl(blankToNull(dto.getResumeUrl()));
        return studentRepository.save(student);
    }

    public void delete(Long id) {
        Student student = findById(id);
        if (!applicationRepository.findByStudentIdOrderByAppliedAtAscIdAsc(id).isEmpty()) {
            throw new DuplicateResourceException(
                    "This student has job applications. Delete or withdraw them before deleting the student.");
        }
        // Unlink any login that pointed at this profile so it can be completed again later.
        userRepository.findAll().stream()
                .filter(u -> id.equals(u.getStudentId()))
                .forEach(u -> {
                    u.setStudentId(null);
                    userRepository.save(u);
                });
        studentRepository.delete(student);
    }

    /**
     * Bulk-imports students from a CSV file with the header
     * {@value #CSV_HEADER}. Skills within a row are pipe-separated ("Java|React|SQL").
     * Fields may be quoted ("Doe, Jane").
     *
     * Every row is validated first and saved in its own transaction
     * (propagation NOT_SUPPORTED here + the repository's own transactional save),
     * so one bad row is reported and skipped without rolling back the valid ones.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public BulkImportResult bulkImport(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please choose a non-empty CSV file");
        }
        String filename = file.getOriginalFilename();
        if (filename != null && !filename.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new BadRequestException("Only .csv files are supported");
        }

        int imported = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();
        Set<String> emailsInFile = new HashSet<>();
        Set<String> rollsInFile = new HashSet<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {

            String header = reader.readLine();
            if (header == null) {
                throw new BadRequestException("The CSV file is empty");
            }
            header = header.replace("﻿", "").trim(); // strip Excel's UTF-8 BOM
            List<String> headerCols = parseCsvLine(header);
            if (headerCols.size() < 2
                    || !headerCols.get(0).trim().equalsIgnoreCase("name")
                    || !headerCols.get(1).trim().equalsIgnoreCase("email")) {
                throw new BadRequestException("Invalid CSV header. Expected: " + CSV_HEADER);
            }

            String line;
            int rowNum = 1;
            while ((line = reader.readLine()) != null) {
                rowNum++;
                if (line.isBlank()) continue;
                if (rowNum > MAX_ROWS + 1) {
                    errors.add("Stopped after " + MAX_ROWS + " rows; split larger files");
                    break;
                }

                List<String> cols = parseCsvLine(line);
                String rowError = null;
                Student student = new Student();
                try {
                    String name = col(cols, 0);
                    String email = col(cols, 1);
                    if (name == null || email == null) {
                        rowError = "name and email are required";
                    } else if (!EMAIL.matcher(email).matches()) {
                        rowError = "invalid email (" + email + ")";
                    } else if (!emailsInFile.add(email.toLowerCase(Locale.ROOT))) {
                        rowError = "email repeated in this file (" + email + ")";
                    } else if (studentRepository.existsByEmailIgnoreCase(email)) {
                        rowError = "email already exists (" + email + ")";
                    }

                    String roll = col(cols, 3);
                    if (rowError == null && roll != null) {
                        if (!rollsInFile.add(roll)) {
                            rowError = "roll number repeated in this file (" + roll + ")";
                        } else if (studentRepository.existsByRollNumber(roll)) {
                            rowError = "roll number already exists (" + roll + ")";
                        }
                    }

                    if (rowError == null) {
                        Integer gradYear = intOrNull(col(cols, 5), "graduationYear");
                        Double cgpa = doubleOrNull(col(cols, 6), "cgpa");
                        Integer backlogs = intOrNull(col(cols, 7), "backlogs");
                        if (cgpa != null && (cgpa < 0 || cgpa > 10)) {
                            rowError = "cgpa must be between 0 and 10";
                        } else if (backlogs != null && backlogs < 0) {
                            rowError = "backlogs cannot be negative";
                        } else if (gradYear != null && (gradYear < 1990 || gradYear > 2100)) {
                            rowError = "graduationYear looks invalid (" + gradYear + ")";
                        } else {
                            student.setName(name);
                            student.setEmail(email);
                            student.setPhone(col(cols, 2));
                            student.setRollNumber(roll);
                            student.setBranch(col(cols, 4));
                            student.setGraduationYear(gradYear);
                            student.setCgpa(cgpa);
                            student.setBacklogs(backlogs != null ? backlogs : 0);
                            student.setSkills(skillsFrom(col(cols, 8)));
                        }
                    }
                } catch (BadRequestException e) {
                    rowError = e.getMessage();
                }

                if (rowError != null) {
                    errors.add("Row " + rowNum + ": " + rowError);
                    skipped++;
                    continue;
                }

                try {
                    studentRepository.save(student); // own transaction per row
                    imported++;
                } catch (RuntimeException e) {
                    errors.add("Row " + rowNum + ": could not be saved (duplicate or invalid data)");
                    skipped++;
                }
            }
        } catch (IOException e) {
            throw new BadRequestException("Could not read the CSV file");
        }

        return new BulkImportResult(imported, skipped, errors);
    }

    /** Minimal RFC-4180 style parser: commas inside double quotes, "" as an escaped quote. */
    static List<String> parseCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cur.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                out.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString());
        return out;
    }

    private static String col(List<String> cols, int i) {
        return i < cols.size() ? blankToNull(cols.get(i)) : null;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static Integer intOrNull(String s, String field) {
        if (s == null) return null;
        try {
            return Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            throw new BadRequestException(field + " must be a whole number (got '" + s + "')");
        }
    }

    private static Double doubleOrNull(String s, String field) {
        if (s == null) return null;
        try {
            return Double.valueOf(s.trim());
        } catch (NumberFormatException e) {
            throw new BadRequestException(field + " must be a number (got '" + s + "')");
        }
    }

    private static Set<String> skillsFrom(String s) {
        if (s == null || s.isBlank()) return new HashSet<>();
        return JobService.cleanTags(new HashSet<>(Arrays.asList(s.split("\\|"))));
    }

    private void applyDto(Student student, StudentDto dto) {
        student.setName(dto.getName().trim());
        student.setEmail(dto.getEmail().trim());
        student.setPhone(blankToNull(dto.getPhone()));
        student.setRollNumber(blankToNull(dto.getRollNumber()));
        student.setBranch(blankToNull(dto.getBranch()));
        student.setGraduationYear(dto.getGraduationYear());
        student.setCgpa(dto.getCgpa());
        student.setBacklogs(dto.getBacklogs() != null ? dto.getBacklogs() : 0);
        student.setSkills(dto.getSkills() != null ? JobService.cleanTags(dto.getSkills()) : student.getSkills());
        student.setResumeUrl(blankToNull(dto.getResumeUrl()));
    }

}
