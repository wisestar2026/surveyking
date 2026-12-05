package cn.wisestar.server.domain.dto.knowledge;

import lombok.Data;

/**
 * 知识图谱关系边视图（from -> to）。
 *
 * @author wisestar
 * @date 2026/11/30
 */
@Data
public class KnowledgeEdgeView {

	private String id;

	/**
	 * 起点知识点ID（前置）。
	 */
	private String fromId;

	/**
	 * 终点知识点ID（后继）。
	 */
	private String toId;

	/**
	 * prereq=前置 / related=相关。
	 */
	private String relation;

	/**
	 * 1=必须 / 2=建议。
	 */
	private Integer strength;

	private String note;

}
