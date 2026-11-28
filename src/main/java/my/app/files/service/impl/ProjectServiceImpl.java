package my.app.files.service.impl;

import jakarta.persistence.EntityNotFoundException;

import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import my.app.files.dto.project.CreateProjectRequestDto;
import my.app.files.dto.project.ProjectDto;
import my.app.files.dto.project.UpdateProjectRequestDto;
import my.app.files.mapper.ProjectMapper;
import my.app.files.model.Project;
import my.app.files.model.User;
import my.app.files.repository.ProjectRepository;
import my.app.files.repository.UserRepository;
import my.app.files.service.ProjectService;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
@Service
@Transactional
public class ProjectServiceImpl implements ProjectService {
    private final ProjectRepository projectRepository;
    private final ProjectMapper projectMapper;
    private final UserRepository userRepository;

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
    }

    @Override
    public ProjectDto createANewProject(CreateProjectRequestDto requestDto, String userEmail) {
        Project project = projectMapper.toProject(requestDto);
        if (project.getStartDate() == null) {
            project.setStartDate(LocalDate.now());
        }
        project.setUser(getUserByEmail(userEmail));
        return projectMapper.toProjectDto(projectRepository.save(project));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectDto> retrieveUsersProjects(Pageable pageable, String userEmail) {
        User user = getUserByEmail(userEmail);
        return projectRepository.findByUserId(user.getId(), pageable).stream()
                .map(projectMapper::toProjectDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectDto retrieveProjectDetails(Long id, String userEmail) {
        return projectMapper.toProjectDto(getOwnedProject(id, userEmail));
    }

    @Override
    public void updateProject(Long id, UpdateProjectRequestDto requestDto, String userEmail) {
        Project project = getOwnedProject(id, userEmail);
        projectMapper.updateProjectFromDto(requestDto, project);
        projectRepository.save(project);
    }

    @Override
    public void deleteProject(Long id, String userEmail) {
        projectRepository.delete(getOwnedProject(id, userEmail));
    }

    private Project getOwnedProject(Long id, String userEmail) {
        return projectRepository.findByIdAndUserEmail(id, userEmail)
                .orElseThrow(() -> new EntityNotFoundException("Project not found with id: " + id));
    }
}
