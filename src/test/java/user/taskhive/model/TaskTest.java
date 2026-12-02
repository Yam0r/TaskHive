package user.taskhive.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import my.app.files.model.Task;
import my.app.files.model.TaskStatus;
import org.junit.jupiter.api.Test;

class TaskTest {
    private static final Instant NOW = Instant.parse("2026-11-28T10:00:00Z");

    @Test
    void syncCompletedAt_CompletedTask_SetsTimestamp() {
        Task task = new Task();
        task.setStatus(TaskStatus.COMPLETED);

        task.syncCompletedAt(NOW);

        assertThat(task.getCompletedAt()).isEqualTo(NOW);
    }

    @Test
    void syncCompletedAt_AlreadyCompleted_KeepsFirstTimestamp() {
        Task task = new Task();
        task.setStatus(TaskStatus.COMPLETED);
        task.setCompletedAt(NOW);

        task.syncCompletedAt(NOW.plusSeconds(3600));

        assertThat(task.getCompletedAt()).isEqualTo(NOW);
    }

    @Test
    void syncCompletedAt_Reopened_ClearsTimestamp() {
        Task task = new Task();
        task.setStatus(TaskStatus.IN_PROGRESS);
        task.setCompletedAt(NOW);

        task.syncCompletedAt(NOW);

        assertThat(task.getCompletedAt()).isNull();
    }
}
