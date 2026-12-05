package cn.wisestar.server.domain.dto.knowledge;

import lombok.Data;

/**
 * 小节前置知识点视图（学员端「学本节前建议先完成」提示）。
 *
 * <p>聚合该小节内所有知识点的入边：列出前置知识点及其掌握度，
 * 学员端只做提示与跳转，不阻断学习。</p>
 *
 * @author wisestar
 * @date 2026/11/30
 */
@Data
public class SectionPrerequisiteView {

	/**
	 * 前置知识点ID。
	 */
	private String knowledgePointId;

	private String name;

	private String sectionId;

	private String sectionName;

	private String chapterId;

	private String chapterName;

	/**
	 * 需要它的本小节知识点ID（toId）。
	 */
	private String targetKnowledgePointId;

	/**
	 * 需要它的本小节知识点名称。
	 */
	private String targetKnowledgePointName;

	/**
	 * 当前学员对该前置知识点的掌握度（0-100，无记录为 0）。
	 */
	private Integer mastery;

	/**
	 * 掌握度是否达标（>=60）。
	 */
	private Boolean mastered;

	/**
	 * 1=必须 / 2=建议。
	 */
	private Integer strength;

	private String relation;

}
