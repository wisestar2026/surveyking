package cn.wisestar.research.lesson;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.TableName;

import cn.wisestar.research.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@TableName("t_research_lesson")
@EqualsAndHashCode(callSuper = false)
public class ResearchLesson extends BaseEntity {

	private String planId;

	private Integer seq;

	private String title;

	private String totalGoal;

	private String subjectRef;

	private String boardOutline;

	private String attachments;

	private String homework;

	private String status;

	private String reviewRemark;

	private String submitBy;

	private LocalDateTime submitAt;

	private String approveBy;

	private LocalDateTime approveAt;

}
