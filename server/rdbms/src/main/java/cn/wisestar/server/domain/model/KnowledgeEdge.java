package cn.wisestar.server.domain.model;

import cn.wisestar.server.core.model.BaseModel;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 知识点关系边实体（对应数据库表 t_knowledge_edge）。
 *
 * <p><b>方向语义</b>：fromId -> toId 表示「学 toId 之前需要先完成 fromId」，
 * relation=prereq 为前置关系，related 为相关关系（弱关联）。
 * 边的两端都指向 t_knowledge_point.id，边的学科/年级/章节由知识点联表推导，
 * 表中不冗余存储，避免知识点迁移后失配。</p>
 *
 * @author wisestar
 * @date 2026/11/30
 */
@Data
@TableName("t_knowledge_edge")
@EqualsAndHashCode(callSuper = false)
public class KnowledgeEdge extends BaseModel {

	/**
	 * 起点知识点ID（前置，t_knowledge_point.id）。
	 */
	private String fromId;

	/**
	 * 终点知识点ID（后继，t_knowledge_point.id）。
	 */
	private String toId;

	/**
	 * 关系类型：prereq=前置（默认）/ related=相关。
	 */
	private String relation;

	/**
	 * 强度：1=必须掌握（默认）/ 2=建议了解。
	 */
	private Integer strength;

	/**
	 * 备注（可为空）。
	 */
	private String note;

}
