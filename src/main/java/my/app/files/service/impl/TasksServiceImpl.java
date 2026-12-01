package my.app.files.service.impl;

import jakarta.persistence.EntityNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import my.app.files.dto.task.CreateTaskRequestDto;
import my.app.files.dto.task.TaskActivityDto;
import my.app.files.dto.task.TaskDto;
import my.app.files.dto.task.TaskStatisticsDto;
import my.app.files.dto.task.UpdateTaskRequestDto;
import my.app.files.mapper.TaskMapper;
import my.app.files.model.Label;
import my.app.files.model.Project;
import my.app.files.model.Task;
import my.app.files.model.TaskStatus;
import my.app.files.model.User;
import my.app.files.repository.LabelRepository;
import my.app.files.repository.ProjectRepository;
import my.app.files.repository.TaskRepository;
import my.app.files.repository.UserRepository;
import my.app.files.service.TasksService;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
@Service
@Transactional
public class TasksServiceImpl implements TasksService {
    private final Clock clock;
    private final TaskRepository taskRepository;
    private final TaskMapper taskMapper;
    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final LabelRepository labelRepository;

    @Override
    @Transactional
    public TaskDto createANewTask(CreateTaskRequestDto createTaskRequestDto, String userEmail) {
        Task task = taskMapper.toEntity(createTaskRequestDto);

        if (task.getStatus() == null) {
            task.setStatus(TaskStatus.NOT_STARTED);

        }
        Instant now = clock.instant();
        task.setCreatedAt(now);
        task.syncCompletedAt(now);

        Optional.ofNullable(createTaskRequestDto.getAssigneeId())
                .map(this::getUserById)
                .ifPresent(task::setAssignee);

        task.setProject(getOwnedProject(createTaskRequestDto.getProjectId(), userEmail));

        Optional.ofNullable(createTaskRequestDto.getLabelIds())
                .map(labelRepository::findAllById)
                .ifPresent(labels -> task.setLabels(new HashSet<>(labels)));

        return taskMapper.toDto(taskRepository.save(task));
    }

    @Override
    public List<TaskDto> retrieveTasksForAProject(Pageable pageable, Long projectId,
                                                  String userEmail) {
        getOwnedProject(projectId, userEmail);
        return taskRepository.findAllByProjectId(projectId, pageable)
                .map(taskMapper::toDto)
                .getContent();
    }

    @Override
    public List<TaskDto> getMyTasks(String userEmail, Pageable pageable) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));

        return taskRepository.findByAssigneeId(user.getId(), pageable)
                .map(taskMapper::toDto)
                .getContent();
    }

    @Override
    @Transactional
    public TaskDto retrieveTaskDetails(Long id, String userEmail) {
        return taskMapper.toDto(getOwnedTask(id, userEmail));
    }

    @Override
    @Transactional
    public void updateTask(Long id, UpdateTaskRequestDto updateTaskRequestDto,
                           String userEmail) {
        Task task = getOwnedTask(id, userEmail);
        taskMapper.updateTaskFromDto(updateTaskRequestDto, task);
        task.syncCompletedAt(clock.instant());

        Optional.ofNullable(updateTaskRequestDto.getAssigneeId())
                .map(this::getUserById)
                .ifPresent(task::setAssignee);

        taskRepository.save(task);
    }

    @Override
    @Transactional
    public void deleteTask(Long id, String userEmail) {
        taskRepository.delete(getOwnedTask(id, userEmail));
    }

    @Override
    public TaskStatisticsDto getMyStatistics(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));

        List<Task> userTasks = taskRepository.findAllTasksByAssigneeId(user.getId());
        TaskStatisticsDto stats = new TaskStatisticsDto();

        stats.setTotalTasks((long) userTasks.size());

        stats.setNotStartedTasks(countByStatus(userTasks, TaskStatus.NOT_STARTED));
        stats.setInProgressTasks(countByStatus(userTasks, TaskStatus.IN_PROGRESS));
        stats.setCompletedTasks(countByStatus(userTasks, TaskStatus.COMPLETED));
        return stats;
    }

    @Override
    @Transactional
    public TaskDto assignLabelToTask(Long taskId, Long labelId, String userEmail) {
        Task task = getOwnedTask(taskId, userEmail);
        Label label = getLabelById(labelId);

        task.getLabels().add(label);
        taskRepository.save(task);

        return taskMapper.toDto(task);
    }

    @Override
    @Transactional
    public TaskDto removeLabelFromTask(Long taskId, Long labelId, String userEmail) {
        Task task = getOwnedTask(taskId, userEmail);
        Label label = getLabelById(labelId);

        task.getLabels().remove(label);
        taskRepository.save(task);

        return taskMapper.toDto(task);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskActivityDto> getMyActivity(String userEmail, int days, ZoneId zone) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));

        LocalDate today = LocalDate.now(clock.withZone(zone));
        LocalDate firstDay = today.minusDays(days - 1L);
        Instant from = firstDay.atStartOfDay(zone).toInstant();

        List<Task> tasks = taskRepository.findActivityOfAssignee(user.getId(), from);
        Map<LocalDate, Long> created = countByDay(tasks, Task::getCreatedAt, zone);
        Map<LocalDate, Long> completed = countByDay(tasks, Task::getCompletedAt, zone);

        // One entry per day, days without activity included as zeros
        return firstDay.datesUntil(today.plusDays(1))
                .map(day -> new TaskActivityDto(day,
                        created.getOrDefault(day, 0L),
                        completed.getOrDefault(day, 0L)))
                .toList();
    }

    private Map<LocalDate, Long> countByDay(List<Task> tasks,
                                            Function<Task, Instant> timestamp, ZoneId zone) {
        return tasks.stream()
                .map(timestamp)
                .filter(Objects::nonNull)
                .map(instant -> LocalDate.ofInstant(instant, zone))
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    }

    private User getUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
    }

    private Label getLabelById(Long labelId) {
        return labelRepository.findById(labelId)
                .orElseThrow(() -> new EntityNotFoundException("Label not found"));
    }

    private long countByStatus(List<Task> tasks, TaskStatus status) {
        return tasks.stream().filter(t -> t.getStatus() == status).count();
    }

    private Task getOwnedTask(Long id, String userEmail) {
        return taskRepository.findByIdAndProjectUserEmail(id, userEmail)
                .orElseThrow(() -> new EntityNotFoundException("Task not found"));
    }

    private Project getOwnedProject(Long projectId, String userEmail) {
        return projectRepository.findByIdAndUserEmail(projectId, userEmail)
                .orElseThrow(() -> new EntityNotFoundException("Project not found"));
    }
}
