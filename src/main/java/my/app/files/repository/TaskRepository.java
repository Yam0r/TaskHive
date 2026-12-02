package my.app.files.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import my.app.files.model.Task;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskRepository extends JpaRepository<Task, Long> {
    Page<Task> findAllByProjectId(Long projectId, Pageable pageable);

    Page<Task> findByAssigneeId(Long assigneeId, Pageable pageable);

    List<Task> findAllTasksByAssigneeId(Long assigneeId);

    Optional<Task> findByIdAndProjectUserEmail(Long id, String email);

    @Query("""
            select t from Task t
            where t.assignee.id = :assigneeId
              and (t.createdAt >= :from or t.completedAt >= :from)
            """)
    List<Task> findActivityOfAssignee(@Param("assigneeId") Long assigneeId,
                                      @Param("from") Instant from);
}
