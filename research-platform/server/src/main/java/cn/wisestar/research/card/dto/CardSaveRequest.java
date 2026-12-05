package cn.wisestar.research.card.dto;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public record CardSaveRequest(@NotBlank(message = "请填写卡片名称") @Size(max = 200, message = "卡片名称不超过 200 字") String name,
		@Min(value = 0, message = "预计时长不能为负") @Max(value = 600, message = "预计时长不超过 600 分钟") Integer minutes,
		@Size(max = 2000, message = "学情预判不超过 2000 字") String preAssess,
		@Size(max = 2000, message = "学习目标不超过 2000 字") String objectives,
		@Size(max = 2000, message = "题型清单不超过 2000 字") String questionTypes,
		@Size(max = 4000, message = "授课策略不超过 4000 字") String strategies,
		@Size(max = 8000, message = "例题内容过长") String examples,
		@Size(max = 8000, message = "随堂练习内容过长") String exercises,
		@Size(max = 8000, message = "课后作业内容过长") String cardHomework) {
}
