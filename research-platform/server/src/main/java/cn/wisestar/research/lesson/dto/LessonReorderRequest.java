package cn.wisestar.research.lesson.dto;

import java.util.List;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;

public record LessonReorderRequest(@NotBlank(message = "缺少方案标识") String planId,
		@NotEmpty(message = "课次顺序不能为空") List<String> ids) {
}
