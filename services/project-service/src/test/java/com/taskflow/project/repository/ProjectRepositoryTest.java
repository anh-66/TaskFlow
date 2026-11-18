package com.taskflow.project.repository;

import com.taskflow.project.entity.Project;
import com.taskflow.project.entity.ProjectMember;
import com.taskflow.project.entity.ProjectStatus;

import com.taskflow.project.entity.ProjectMember.ProjectMemberStatus;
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

    @Test
    void findByOrganizationId_shouldReturnAllProjectsOfOrg() {
        Project p1 = newProject(ORG_ID, "Project 1", ProjectStatus.ACTIVE);
        Project p2 = newProject(ORG_ID, "Project 2", ProjectStatus.ARCHIVED);
        Project otherOrg = newProject(OTHER_ORG_ID, "Other Org", ProjectStatus.ACTIVE);
        projectRepository.saveAll(List.of(p1, p2, otherOrg));

        Page<Project> result = projectRepository.findByOrganizationId(ORG_ID, PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent()).extracting(Project::getName)
                .containsExactlyInAnyOrder("Project 1", "Project 2");
    }

    @Test
    void findByIdInAndOrganizationId_shouldReturnOnlyMatchingProjects() {
        Project p1 = newProject(ORG_ID, "Project 1", ProjectStatus.ACTIVE);
        Project p2 = newProject(ORG_ID, "Project 2", ProjectStatus.ACTIVE);
        Project p3 = newProject(ORG_ID, "Project 3", ProjectStatus.ACTIVE);
        projectRepository.saveAll(List.of(p1, p2, p3));

        Page<Project> result = projectRepository.findByIdInAndOrganizationId(
                List.of(p1.getId(), p3.getId()), ORG_ID, PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent()).extracting(Project::getName)
                .containsExactlyInAnyOrder("Project 1", "Project 3");
    }

    @Transactional
    @Test
    void findByProjectIdInAndUserIdAndStatus_shouldReturnMembersBatch_noNPlusOne() {
        Project p1 = newProject(ORG_ID, "Project 1", ProjectStatus.ACTIVE);
        Project p2 = newProject(ORG_ID, "Project 2", ProjectStatus.ACTIVE);
        projectRepository.saveAll(List.of(p1, p2));

        projectMemberRepository.save(newMember(p1, USER_ID));
        projectMemberRepository.save(newMember(p2, UUID.randomUUID()));

        entityManager.flush();
        entityManager.clear();

        List<ProjectMember> members = projectMemberRepository.findByProjectIdInAndUserIdAndStatus(
                List.of(p1.getId(), p2.getId()), USER_ID, ProjectMemberStatus.ACTIVE);

        assertThat(members).hasSize(1);
        assertThat(members.get(0).getProjectId()).isEqualTo(p1.getId());
    }

    private Project newProject(UUID organizationId, String name, ProjectStatus status) {
        Project p = new Project();
        p.setOrganizationId(organizationId);
        p.setName(name);
        p.setDescription("desc");
        p.setStatus(status);
        p.setPriority(Project.Priority.MEDIUM);
        p.setStartDate(LocalDateTime.now(ZoneOffset.UTC));
        p.setEndDate(LocalDateTime.now(ZoneOffset.UTC).plusDays(7));
        p.setCreatedBy(UUID.randomUUID());
        return p;
    }

    private ProjectMember newMember(Project project, UUID userId) {
        ProjectMember m = new ProjectMember();
        m.setProjectId(project.getId());
        m.setUserId(userId);
        m.setRole(ProjectMember.ProjectMemberRole.MEMBER);
        m.setStatus(ProjectMemberStatus.ACTIVE);
        return m;
    }
}
