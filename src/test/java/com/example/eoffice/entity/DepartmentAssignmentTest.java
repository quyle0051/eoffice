package com.example.eoffice.entity;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DepartmentAssignmentTest {
    @Test
    void membershipsAndPrivilegesFollowCurrentAppointments() {
        User user = new User();
        Role legacyHead = new Role();
        legacyHead.setName("HEAD");
        user.getRoles().add(legacyHead);
        Department main = new Department();
        Department office = new Department();
        Department other = new Department();
        user.setDepartment(main);
        user.getAdditionalDepartments().add(other);
        user.getDeputyDepartments().add(main);
        user.getClerkDepartments().add(office);

        assertEquals(Set.of(main, office, other), user.assignedDepartments());
        assertEquals(List.of("DEPUTY"), user.effectiveRoles().toList());
        assertEquals(List.of("Văn thư đơn vị"), user.positionsAt(office));
        user.getHeadedDepartments().add(other);
        assertTrue(user.effectiveRoles().anyMatch("HEAD"::equals));
        user.getHeadedDepartments().clear();
        assertFalse(user.effectiveRoles().anyMatch("HEAD"::equals));
        assertTrue(user.assignedDepartments().contains(other));
    }
}
