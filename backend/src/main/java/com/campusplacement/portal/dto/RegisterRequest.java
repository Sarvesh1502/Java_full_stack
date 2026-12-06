package com.campusplacement.portal.dto;

import com.campusplacement.portal.entity.Role;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class RegisterRequest {

    @NotBlank(message = "email is required")
    @Email(message = "email must be valid")
    private String email;

    @NotBlank(message = "password is required")
    @Size(min = 6, max = 100, message = "password must be 6-100 characters")
    private String password;

    /** Optional; defaults to STUDENT. TPO is only accepted when the caller is already a TPO. */
    private Role role;

    /** Optional when role is STUDENT: links this login to an existing student profile. */
    private Long studentId;

    /** Required when role = COMPANY (only a TPO may create such accounts). */
    private Long companyId;

    /**
     * Optional when role is STUDENT and studentId is not given: a new student
     * profile is created with this name and the account's email, and linked
     * automatically. Ignored if studentId is provided.
     */
    @Size(max = 120, message = "name must be at most 120 characters")
    private String name;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

}
