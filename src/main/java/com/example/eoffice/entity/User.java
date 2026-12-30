package com.example.eoffice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "user")
@org.hibernate.annotations.DynamicUpdate
@Getter
@Setter
@NoArgsConstructor
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false, length = 255)
    private String fullName;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    /** Luu ma BCrypt, khong bao gio luu mat khau goc. */
    @Column(nullable = false, length = 255)
    private String password;

    @Column(length = 20)
    private String phone;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @ManyToMany
    @JoinTable(name = "user_additional_departments", joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "department_id"))
    @org.hibernate.annotations.BatchSize(size = 64)
    private Set<Department> additionalDepartments = new HashSet<>();

    @OneToMany(mappedBy = "head")
    @org.hibernate.annotations.BatchSize(size = 64)
    private Set<Department> headedDepartments = new HashSet<>();

    @ManyToMany(mappedBy = "deputies")
    @org.hibernate.annotations.BatchSize(size = 64)
    private Set<Department> deputyDepartments = new HashSet<>();

    @ManyToMany(mappedBy = "clerks")
    @org.hibernate.annotations.BatchSize(size = 64)
    private Set<Department> clerkDepartments = new HashSet<>();

    public Set<Department> assignedDepartments() {
        Set<Department> result = new HashSet<>(additionalDepartments);
        if (department != null) {
            result.add(department);
        }
        result.addAll(headedDepartments);
        result.addAll(deputyDepartments);
        result.addAll(clerkDepartments);
        return result;
    }

    public java.util.List<String> positionsAt(Department unit) {
        var positions = new java.util.ArrayList<String>();
        if (headedDepartments.contains(unit)) {
            positions.add("Trưởng phòng");
        }
        if (deputyDepartments.contains(unit)) {
            positions.add("Phó phòng");
        }
        if (clerkDepartments.contains(unit)) {
            positions.add("Văn thư đơn vị");
        }
        return positions;
    }

    public static boolean isDepartmentRole(String name) {
        return "HEAD".equals(name) || "DEPUTY".equals(name);
    }

    public java.util.stream.Stream<String> systemRoles() {
        return roles.stream().map(Role::getName).filter(name -> !isDepartmentRole(name));
    }

    public java.util.stream.Stream<String> effectiveRoles() {
        var positions = java.util.stream.Stream.of(
                headedDepartments.isEmpty() ? null : "HEAD",
                deputyDepartments.isEmpty() ? null : "DEPUTY").filter(java.util.Objects::nonNull);
        return java.util.stream.Stream.concat(systemRoles(), positions);
    }

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status = UserStatus.ACTIVE;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "user_role",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();
}
