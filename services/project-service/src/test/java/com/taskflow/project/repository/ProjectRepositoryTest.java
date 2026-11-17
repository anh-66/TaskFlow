package com.taskflow.project.repository;

import com.taskflow.project.entity.MemberStatus;
import com.taskflow.project.entity.Project;
import com.taskflow.project.entity.ProjectMember;
import com.taskflow.project.entity.ProjectRole;
import com.taskflow.project.entity.ProjectStatus;
import com.taskflow.project.entity.Priority;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class ProjectRepositoryTest {

    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>(DockerImageName.parse("mysql:8.0.36"))
            .withDatabaseName("project_db")
            .withUsername("project_user")
            .withPassword("project_pass_2026");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("taskflow.internal-api-token", () -> "test-internal-token");
        registry.add("JWT_PUBLIC_KEY_PATH", () -> "d:/taskflow-config/jwt-public-key.pem");
    }

    private static final UUID ORG_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID OTHER_ORG_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID USER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        projectMemberRepository.deleteAll();
        projectRepository.deleteAll();
    }

    @Test
    void findByOrganizationIdAndStatus_shouldReturnPagedProjectsFilteredByStatus() {
        Project active1 = newProject(ORG_ID, "Active Project 1", ProjectStatus.ACTIVE);
        Project active2 = newProject(ORG_ID, "Active Project 2", ProjectStatus.ACTIVE);
        Project archived = newProject(ORG_ID, "Archived Project", ProjectStatus.ARCHIVED);
        Project otherOrg = newProject(OTHER_ORG_ID, "Other Org Project", ProjectStatus.ACTIVE);
        projectRepository.saveAll(List.of(active1, active2, archived, otherOrg));

        Page<Project> result = projectRepository.findByOrganizationIdAndStatus(
                ORG_ID, ProjectStatus.ACTIVE, PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent()).extracting(Project::getName)
                .containsExactlyInAnyOrder("Active Project 1", "Active Project 2");
        assertThat(result.getTotalPages()).isEqualTo(1);
    }

    @Transactional
    @Test
    void findByMembers_UserIdAndMembers_StatusAndOrganizationId_shouldReturnPagedProjectsAndAvoidNPlusOne() {
        Project project = newProject(ORG_ID, "Project A", ProjectStatus.ACTIVE);
        projectRepository.save(project);
        projectMemberRepository.save(newMember(project, USER_ID, ProjectRole.PROJECT_MANAGER, MemberStatus.ACTIVE));
        projectMemberRepository.save(newMember(project, UUID.randomUUID(), ProjectRole.MEMBER, MemberStatus.ACTIVE));
        Project otherOrgProject = newProject(OTHER_ORG_ID, "Other Org Project", ProjectStatus.ACTIVE);
        projectRepository.save(otherOrgProject);
        projectMemberRepository.save(newMember(otherOrgProject, USER_ID, ProjectRole.MEMBER, MemberStatus.ACTIVE));

        entityManager.flush();
        entityManager.clear();

        Page<Project> result = projectRepository.findByMembers_UserIdAndMembers_StatusAndOrganizationId(
                USER_ID, MemberStatus.ACTIVE, ORG_ID, PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);
        Project found = result.getContent().get(0);
        assertThat(found.getName()).isEqualTo("Project A");
        assertThat(found.getMembers()).hasSize(2);
        assertThat(found.getMembers()).extracting(ProjectMember::getUserId).contains(USER_ID);
    }

    @Test
    void findByProjectIdAndUserId_shouldReturnMembership() {
        Project project = newProject(ORG_ID, "Project A", ProjectStatus.ACTIVE);
        projectRepository.save(project);
        ProjectMember member = newMember(project, USER_ID, ProjectRole.MEMBER, MemberStatus.ACTIVE);
        projectMemberRepository.save(member);

        Optional<ProjectMember> result = projectMemberRepository.findByProjectIdAndUserId(project.getId(), USER_ID);

        assertThat(result).isPresent();
        assertThat(result.get().getRole()).isEqualTo(ProjectRole.MEMBER);
        assertThat(result.get().getStatus()).isEqualTo(MemberStatus.ACTIVE);
    }

    @Test
    void countByProjectIdAndRole_shouldCountProjectManagers() {
        Project project = newProject(ORG_ID, "Project A", ProjectStatus.ACTIVE);
        projectRepository.save(project);
        projectMemberRepository.save(newMember(project, USER_ID, ProjectRole.PROJECT_MANAGER, MemberStatus.ACTIVE));
        projectMemberRepository.save(newMember(project, UUID.randomUUID(), ProjectRole.PROJECT_MANAGER, MemberStatus.ACTIVE));
        projectMemberRepository.save(newMember(project, UUID.randomUUID(), ProjectRole.MEMBER, MemberStatus.ACTIVE));
        Project otherProject = newProject(ORG_ID, "Project B", ProjectStatus.ACTIVE);
        projectRepository.save(otherProject);
        projectMemberRepository.save(newMember(otherProject, UUID.randomUUID(), ProjectRole.PROJECT_MANAGER, MemberStatus.ACTIVE));

        long count = projectMemberRepository.countByProjectIdAndRole(project.getId(), ProjectRole.PROJECT_MANAGER);

        assertThat(count).isEqualTo(2);
    }

    private Project newProject(UUID organizationId, String name, ProjectStatus status) {
        Project p = new Project();
        p.setOrganizationId(organizationId);
        p.setName(name);
        p.setDescription("desc");
        p.setStatus(status);
        p.setPriority(Priority.MEDIUM);
        p.setStartDate(LocalDateTime.now(ZoneOffset.UTC).toLocalDate());
        p.setEndDate(LocalDateTime.now(ZoneOffset.UTC).plusDays(7).toLocalDate());
        p.setCreatedBy(UUID.randomUUID());
        return p;
    }

    private ProjectMember newMember(Project project, UUID userId, ProjectRole role, MemberStatus status) {
        ProjectMember m = new ProjectMember();
        m.setProject(project);
        m.setUserId(userId);
        m.setRole(role);
        m.setStatus(status);
        return m;
    }
}