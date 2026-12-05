package cn.wisestar.server.domain.dto.knowledge;

import lombok.Data;

/**
 * 知识点关系边保存/删除请求。
 *
 * <p>relation 为空按 prereq 处理，strength 为空按 1（必须）处理；
 * 同一对知识点同一 relation 重复保存时更新强度与备注。</p>
 *
 * @author wisestar
 * @date 2026/11/30
 */
@Data
public class KnowledgeEdgeRequest {

	/**
	 * 关系ID（删除时必传）。
	 */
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
	 * prereq=前置（默认）/ related=相关。
	 */
	private String relation;

	/**
	 * 1=必须（默认）/ 2=建议。
	 */
	private Integer strength;

	private String note;

}
