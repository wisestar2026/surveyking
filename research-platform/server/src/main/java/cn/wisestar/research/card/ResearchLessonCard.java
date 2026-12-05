package cn.wisestar.research.card;

import com.baomidou.mybatisplus.annotation.TableName;

import cn.wisestar.research.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@TableName("t_research_lesson_card")
@EqualsAndHashCode(callSuper = false)
public class ResearchLessonCard extends BaseEntity {

	private String lessonId;

	private Integer sortNo;

	private String name;

	private Integer minutes;

	private String preAssess;

	private String objectives;

	private String questionTypes;

	private String strategies;

	private String examples;

	private String exercises;

	private String cardHomework;

	private Integer completed;

}
