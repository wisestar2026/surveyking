package cn.wisestar.server.domain.dto.knowledge;

import lombok.Data;

/**
 * 知识图谱查询条件。
 *
 * <p>subjectId 必填（图谱按学科成图）；grade/term 可选，用于收敛到某学期。
 * 过滤口径：章节优先按 grade/term 过滤，章节未标注年级/册别时保留。</p>
 *
 * @author wisestar
 * @date 2026/11/30
 */
@Data
public class KnowledgeGraphQuery {

	/**
	 * 学科ID（t_subject.id）。
	 */
	private String subjectId;

	/**
	 * 年级（如 一年级，选填）。
	 */
	private String grade;

	/**
	 * 学期（上/下，选填）。
	 */
	private String term;

}
