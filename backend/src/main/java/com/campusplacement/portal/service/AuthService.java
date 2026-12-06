package com.campusplacement.portal.service;

import java.util.Map;
import java.util.Optional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusplacement.portal.dto.AuthResponse;
import com.campusplacement.portal.dto.CompleteProfileRequest;
import com.campusplacement.portal.dto.LoginRequest;
import com.campusplacement.portal.dto.RegisterRequest;
import com.campusplacement.portal.entity.Role;
import com.campusplacement.portal.entity.Student;
import com.campusplacement.portal.entity.User;
import com.campusplacement.portal.exception.BadRequestException;
import com.campusplacement.portal.exception.DuplicateResourceException;
import com.campusplacement.portal.exception.InvalidCredentialsException;
import com.campusplacement.portal.exception.ResourceNotFoundException;
import com.campusplacement.portal.repository.CompanyRepository;
import com.campusplacement.portal.repository.StudentRepository;
import com.campusplacement.portal.repository.UserRepository;
import com.campusplacement.portal.security.CurrentUser;
import com.campusplacement.portal.security.JwtService;

@Service
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CompanyRepository companyRepository;

    public AuthService(
            UserRepository userRepository,
            StudentRepository studentRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            CompanyRepository companyRepository) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.companyRepository = companyRepository;
    }

    /**
     * Public self-registration always creates a STUDENT account. A TPO account can
     * only be created by a caller who is already logged in as a TPO (the first TPO
     * is created at startup by {@link com.campusplacement.portal.config.AdminBootstrap}).
     *
     * A student account is linked to an existing student profile only when that
     * profile has the SAME email as the account, so nobody can claim someone
     * else's profile by guessing an id.
     */
    public AuthResponse register(RegisterRequest request) {
        String email = request.getEmail().trim().toLowerCase();
        Role role = request.getRole() == null ? Role.STUDENT : request.getRole();

        if (role == Role.TPO && !CurrentUser.isTpo()) {
            throw new AccessDeniedException("Only an existing TPO can create another TPO account");
        }
        if (role == Role.COMPANY && !CurrentUser.isTpo()) {
            throw new AccessDeniedException("Only a TPO can create company accounts");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with this email already exists: " + email);
        }

        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(role);

        if (role == Role.COMPANY) {
            if (request.getCompanyId() == null) {
                throw new BadRequestException("companyId is required for a company account");
            }
            if (!companyRepository.existsById(request.getCompanyId())) {
                throw new ResourceNotFoundException("Company not found: " + request.getCompanyId());
            }
            user.setCompanyId(request.getCompanyId());
        }

        if (role == Role.STUDENT) {
            Optional<Student> existing = studentRepository.findByEmailIgnoreCase(email);
            if (request.getStudentId() != null
                    && (existing.isEmpty() || !existing.get().getId().equals(request.getStudentId()))) {
                throw new BadRequestException(
                        "You can only link to a student profile that was created with your own email address");
            }
            if (existing.isPresent()) {
                // A TPO already added this student (manually or via CSV) — link to it.
                user.setStudentId(existing.get().getId());
            } else if (request.getName() != null && !request.getName().isBlank()) {
                // Self-registration: create the profile now so the student shows up
                // in the Students list and everywhere else immediately.
                Student student = new Student();
                student.setName(request.getName().trim());
                student.setEmail(email);
                student.setBacklogs(0);
                Student saved = studentRepository.save(student);
                user.setStudentId(saved.getId());
            }
        }

        userRepository.save(user);

        return buildResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.getEmail().trim())
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        return buildResponse(user);
    }

    /**
     * For a STUDENT account that registered before a profile existed (or without
     * one): creates the profile now and links it, without needing a new account.
     */
    public AuthResponse completeProfile(String email, CompleteProfileRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + email));

        if (user.getRole() != Role.STUDENT) {
            throw new DuplicateResourceException("Only student accounts can complete a student profile");
        }
        if (user.getStudentId() != null) {
            throw new DuplicateResourceException("This account already has a linked student profile");
        }

        Student student;
        if (studentRepository.existsByEmail(email)) {
            // A profile with this email exists (e.g. a TPO added it after the account
            // registered) but was never linked — link to it instead of duplicating.
            student = studentRepository.findByEmail(email).orElseThrow();
        } else {
            student = new Student();
            student.setName(request.getName());
            student.setEmail(email);
            student.setBranch(request.getBranch());
            student.setRollNumber(blankToNull(request.getRollNumber()));
            student.setBacklogs(0);
            student = studentRepository.save(student);
        }

        user.setStudentId(student.getId());
        userRepository.save(user);

        return buildResponse(user);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private AuthResponse buildResponse(User user) {
        String token = jwtService.generateToken(user.getEmail(), Map.of(
                "role", user.getRole().name(),
                "studentId", user.getStudentId() == null ? "" : user.getStudentId()
        ));
        return new AuthResponse(token, user.getEmail(), user.getRole(), user.getStudentId(), user.getCompanyId());
    }

}
