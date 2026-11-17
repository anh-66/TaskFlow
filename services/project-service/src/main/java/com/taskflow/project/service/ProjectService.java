package com.taskflow.project.service;

import com.taskflow.project.dto.ProjectRequest;
import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.project.entity.Project;
import com.taskflow.project.entity.ProjectMember;
import com.taskflow.project.entity.Project.Priority;
import com.taskflow.project.entity.ProjectMember.ProjectMemberRole;
import com.taskflow.project.exception.ResourceNotFoundException;
import com.taskflow.project.repository.ProjectRepository;
import com.taskflow.project.repository.ProjectMemberRepository;
import com.taskflow.project.gateway.OrganizationGateway;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final OrganizationGateway organizationGateway;

    public ProjectService(
            ProjectRepository projectRepository,
            ProjectMemberRepository projectMemberRepository,
            OrganizationGateway organizationGateway) {
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.organizationGateway = organizationGateway;
    }

    @Transactional
    public ProjectResponse createProject(UUID orgId, UUID createdBy, String name,
                                         String description, Priority priority,
                                         LocalDateTime startDate, LocalDateTime endDate) {

        Project project = new Project();
        project.setName(name);
        project.setDescription(description);
        project.setPriority(priority);
        project.setStartDate(startDate);
        project.setEndDate(endDate);
        project.setOrganizationId(orgId);
        project.setCreatedBy(createdBy);

        projectRepository.save(project);

        ProjectMember creatorMember = new ProjectMember();
        creatorMember.setProjectId(project.getId());
        creatorMember.setUserId(createdBy);
        creatorMember.setRole(ProjectMemberRole.PROJECT_MANAGER);
        creatorMember.setStatus(ProjectMember.ProjectMemberStatus.ACTIVE);

        projectMemberRepository.save(creatorMember);

        return ProjectResponse.from(project);
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProjectById(UUID projectId, UUID userId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        return ProjectResponse.from(project);
    }
}
