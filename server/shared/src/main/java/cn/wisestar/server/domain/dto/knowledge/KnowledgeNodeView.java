package cn.wisestar.server.domain.dto.knowledge;

import lombok.Data;

/**
 * 知识图谱节点视图（知识点 + 三级归属，供图谱与前置提示复用）。
 *
 * @author wisestar
 * @date 2026/11/30
 */
@Data
public class KnowledgeNodeView {

	private String id;

	private String name;

	private String sectionId;

	private String sectionName;

	private String chapterId;

	private String chapterName;

	/**
	 * 年级（知识点自身未标注时回落到小节/章节）。
	 */
	private String grade;

	/**
	 * 学期（上/下，知识点自身未标注时回落到小节/章节）。
	 */
	private String term;

	/**
	 * 重点程度：key/minor/normal，可为空。
	 */
	private String importance;

	private Integer sort;

}
