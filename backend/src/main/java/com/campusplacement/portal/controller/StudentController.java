package com.campusplacement.portal.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.campusplacement.portal.dto.BulkImportResult;
import com.campusplacement.portal.dto.StudentDto;
import com.campusplacement.portal.entity.Student;
import com.campusplacement.portal.security.CurrentUser;
import com.campusplacement.portal.service.StudentService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    public List<Student> getAll() {
        return studentService.findAll();
    }

    /** TPO: any student. STUDENT: only their own profile. */
    @GetMapping("/{id}")
    public Student getById(@PathVariable Long id) {
        CurrentUser.requireTpoOrStudent(id);
        return studentService.findById(id);
    }

    @PostMapping
    public ResponseEntity<Student> create(@Valid @RequestBody StudentDto dto) {
        Student created = studentService.create(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * TPO: full edit. STUDENT: may edit their own phone, skills and resume URL only —
     * academic fields that decide eligibility (CGPA, backlogs, branch, year, roll no.,
     * email) stay under the placement cell's control.
     */
    @PutMapping("/{id}")
    public Student update(@PathVariable Long id, @Valid @RequestBody StudentDto dto) {
        CurrentUser.requireTpoOrStudent(id);
        if (CurrentUser.isTpo()) {
            return studentService.update(id, dto);
        }
        return studentService.updateOwnProfile(id, dto);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        studentService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/bulk-import")
    @PreAuthorize("hasRole('TPO')")
    public BulkImportResult bulkImport(@RequestParam("file") MultipartFile file) {
        return studentService.bulkImport(file);
    }

}
