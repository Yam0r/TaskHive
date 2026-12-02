package my.app.files.dto.task;

import java.time.LocalDate;

public record TaskActivityDto(LocalDate date, long created, long completed) {
}
