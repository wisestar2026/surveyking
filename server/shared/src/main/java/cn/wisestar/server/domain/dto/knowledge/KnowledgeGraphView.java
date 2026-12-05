package cn.wisestar.server.domain.dto.knowledge;

import lombok.Data;

import java.util.List;

/**
 * 知识图谱视图（节点 + 关系边）。
 *
 * <p>管理端编辑、学员端前置提示、教研平台只读展示共用同一结构。</p>
 *
 * @author wisestar
 * @date 2026/11/30
 */
@Data
public class KnowledgeGraphView {

	private String subjectId;

	private List<KnowledgeNodeView> nodes;

	private List<KnowledgeEdgeView> edges;

	/**
	 * 当前过滤范围内的节点数（便于前端直接展示）。
	 */
	private Integer nodeCount;

	/**
	 * 当前过滤范围内的关系边数。
	 */
	private Integer edgeCount;

}
