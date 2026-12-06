package com.campusplacement.portal.dto;

import com.campusplacement.portal.entity.Role;

public class AuthResponse {

    private String token;
    private String email;
    private Role role;
    private Long studentId;
    private Long companyId;

    public AuthResponse(String token, String email, Role role, Long studentId) {
        this(token, email, role, studentId, null);
    }

    public AuthResponse(String token, String email, Role role, Long studentId, Long companyId) {
        this.token = token;
        this.email = email;
        this.role = role;
        this.studentId = studentId;
        this.companyId = companyId;
    }

    /** Set for COMPANY accounts: the company they publish posts for. */
    public Long getCompanyId() {
        return companyId;
    }

    public String getToken() {
        return token;
    }

    public String getEmail() {
        return email;
    }

    public Role getRole() {
        return role;
    }

    public Long getStudentId() {
        return studentId;
    }

}
