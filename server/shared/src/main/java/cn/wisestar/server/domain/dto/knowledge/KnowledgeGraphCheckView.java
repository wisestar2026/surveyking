package cn.wisestar.server.domain.dto.knowledge;

import lombok.Data;

import java.util.List;

/**
 * 知识图谱校验结果。
 *
 * @author wisestar
 * @date 2026/11/30
 */
@Data
public class KnowledgeGraphCheckView {

	/**
	 * 无任何问题时为 true。
	 */
	private boolean ok;

	private Integer nodeCount;

	private Integer edgeCount;

	private List<KnowledgeGraphIssueView> issues;

}
