package cn.wisestar.server.api;

import cn.wisestar.server.core.uitls.SecurityContextUtils;
import cn.wisestar.server.domain.dto.knowledge.KnowledgeEdgeRequest;
import cn.wisestar.server.domain.dto.knowledge.KnowledgeGraphCheckView;
import cn.wisestar.server.domain.dto.knowledge.KnowledgeGraphQuery;
import cn.wisestar.server.domain.dto.knowledge.KnowledgeGraphView;
import cn.wisestar.server.domain.dto.knowledge.SectionPrerequisiteView;
import cn.wisestar.server.service.KnowledgeGraphService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 知识点关系图谱接口（管理端编辑 + 学员端前置提示）。
 *
 * <p><b>所属模块</b>：api 模块（Web 接口层）。</p>
 * <p><b>数据流</b>：管理端「知识管理 → 知识图谱」读取 {@code /graph} 画分层 DAG，
 * 保存/删除边后调用 {@code /validate} 自检成环与跨学科；学员端学习页调用
 * {@code /section-prerequisites} 拿到本节前置知识点与本人掌握度，只提示不拦截。</p>
 *
 * @author wisestar
 * @date 2026/11/30
 */
@RestController
@RequestMapping("${api.prefix}/knowledge-graph")
@RequiredArgsConstructor
public class KnowledgeGraphApi {

	private final KnowledgeGraphService knowledgeGraphService;

	/**
	 * 读取某学科（可选年级/学期）的知识图谱节点与关系边。
	 */
	@GetMapping("/graph")
	@PreAuthorize("hasAnyAuthority('knowledge:graph:view','knowledge:list')")
	public KnowledgeGraphView graph(KnowledgeGraphQuery query) {
		return knowledgeGraphService.loadGraph(query);
	}

	/**
	 * 保存关系边（同 from/to/relation 幂等更新，成环直接拒绝）。
	 */
	@PostMapping("/edge/save")
	@PreAuthorize("hasAuthority('knowledge:graph:edit')")
	public String saveEdge(@RequestBody KnowledgeEdgeRequest request) {
		return knowledgeGraphService.saveEdge(request);
	}

	/**
	 * 删除关系边（逻辑删除）。
	 */
	@PostMapping("/edge/delete")
	@PreAuthorize("hasAuthority('knowledge:graph:edit')")
	public void deleteEdge(@RequestBody KnowledgeEdgeRequest request) {
		knowledgeGraphService.deleteEdge(request);
	}

	/**
	 * 图谱自检：自环/端点缺失/跨学科/前置环路。
	 */
	@GetMapping("/validate")
	@PreAuthorize("hasAnyAuthority('knowledge:graph:view','knowledge:list')")
	public KnowledgeGraphCheckView validate(KnowledgeGraphQuery query) {
		return knowledgeGraphService.validateGraph(query);
	}

	/**
	 * 学员端小节前置知识点（含本人掌握度，只提示不拦截）。
	 */
	@GetMapping("/section-prerequisites")
	@PreAuthorize("isAuthenticated()")
	public List<SectionPrerequisiteView> sectionPrerequisites(@RequestParam String sectionId) {
		return knowledgeGraphService.sectionPrerequisites(sectionId, SecurityContextUtils.getUserId());
	}

}
