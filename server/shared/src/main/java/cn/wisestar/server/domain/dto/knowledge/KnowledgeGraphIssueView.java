package cn.wisestar.server.domain.dto.knowledge;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 知识图谱校验问题（环/自环/跨学科等）。
 *
 * @author wisestar
 * @date 2026/11/30
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeGraphIssueView {

	/**
	 * 问题类型：cycle=成环 / self=自环 / cross_subject=跨学科 / orphan=端点不存在。
	 */
	private String type;

	/**
	 * 可直接展示给管理端的中文说明。
	 */
	private String message;

	private String fromId;

	private String toId;

}
