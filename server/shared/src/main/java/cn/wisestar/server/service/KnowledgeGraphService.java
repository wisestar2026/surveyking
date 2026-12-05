package cn.wisestar.server.service;

import cn.wisestar.server.domain.dto.knowledge.KnowledgeEdgeRequest;
import cn.wisestar.server.domain.dto.knowledge.KnowledgeGraphCheckView;
import cn.wisestar.server.domain.dto.knowledge.KnowledgeGraphQuery;
import cn.wisestar.server.domain.dto.knowledge.KnowledgeGraphView;
import cn.wisestar.server.domain.dto.knowledge.SectionPrerequisiteView;

import java.util.List;

/**
 * 知识点关系图谱服务（前置/相关关系）。
 *
 * <p>图谱以知识点为节点、t_knowledge_edge 为边，方向 from -> to 表示
 * 「学 to 之前先完成 from」。管理端编辑、开放接口只读、学员端前置提示共用。</p>
 *
 * @author wisestar
 * @date 2026/11/30
 */
public interface KnowledgeGraphService {

	/**
	 * 按学科（可选年级/学期）加载图谱。
	 *
	 * @param query 学科 + 可选年级/学期
	 * @return 节点与边视图
	 */
	KnowledgeGraphView loadGraph(KnowledgeGraphQuery query);

	/**
	 * 保存关系边（同 from/to/relation 视为更新）。
	 *
	 * <p>会校验自环、跨学科、以及是否形成前置环路；成环直接抛异常回滚。</p>
	 *
	 * @param request 关系边请求
	 * @return 关系边 id
	 */
	String saveEdge(KnowledgeEdgeRequest request);

	/**
	 * 删除关系边（逻辑删除）。
	 *
	 * @param request 至少包含 id
	 */
	void deleteEdge(KnowledgeEdgeRequest request);

	/**
	 * 校验图谱：自环、跨学科、端点缺失、前置环路。
	 *
	 * @param query 学科 + 可选年级/学期（subjectId 为空时校验全量）
	 * @return 校验结果与问题列表
	 */
	KnowledgeGraphCheckView validateGraph(KnowledgeGraphQuery query);

	/**
	 * 小节前置知识点（学员端提示用，含当前学员掌握度）。
	 *
	 * @param sectionId 小节 id
	 * @param userId    学员 id
	 * @return 前置知识点列表
	 */
	List<SectionPrerequisiteView> sectionPrerequisites(String sectionId, String userId);

}
