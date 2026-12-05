package cn.wisestar.research.card.dto;

import java.util.List;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;

public record CardReorderRequest(@NotBlank(message = "缺少课次标识") String lessonId,
		@NotEmpty(message = "卡片顺序不能为空") List<String> ids) {
}
