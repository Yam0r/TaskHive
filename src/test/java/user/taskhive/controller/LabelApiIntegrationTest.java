package user.taskhive.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = {"classpath:database/clear-all.sql", "classpath:database/test-data.sql"},
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(scripts = "classpath:database/clear-all.sql",
        executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
class LabelApiIntegrationTest {
    private static final String ADMIN = "admin@example.com";
    private static final String USER = "testuser@example.com";
    private static final String ASSIGN_LABEL_QUERY =
            "INSERT INTO task_labels (task_id, label_id) VALUES (?, ?)";
    private static final String COUNT_LABELS_QUERY = "SELECT COUNT(*) FROM labels";
    private static final String COUNT_TASK_LABELS_QUERY = "SELECT COUNT(*) FROM task_labels";
    private static final String COUNT_TASKS_QUERY = "SELECT COUNT(*) FROM tasks";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @WithMockUser(username = ADMIN, roles = "ADMIN")
    void deleteLabel_AssignedToTask_RemovesLabelAndLinksButKeepsTask() throws Exception {
        jdbcTemplate.update(ASSIGN_LABEL_QUERY, 1L, 1L);

        mockMvc.perform(delete("/labels/1"))
                .andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForObject(COUNT_LABELS_QUERY, Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject(COUNT_TASK_LABELS_QUERY, Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject(COUNT_TASKS_QUERY, Integer.class)).isEqualTo(1);
    }

    @Test
    @WithMockUser(username = USER, roles = "USER")
    void deleteLabel_AsRegularUser_ReturnsForbiddenAndKeepsLabel() throws Exception {
        mockMvc.perform(delete("/labels/1"))
                .andExpect(status().isForbidden());

        assertThat(jdbcTemplate.queryForObject(COUNT_LABELS_QUERY, Integer.class)).isEqualTo(1);
    }
}
