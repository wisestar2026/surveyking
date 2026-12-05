package cn.wisestar.server.impl;

import cn.wisestar.server.domain.dto.knowledge.KnowledgeEdgeRequest;
import cn.wisestar.server.domain.dto.knowledge.KnowledgeEdgeView;
import cn.wisestar.server.domain.dto.knowledge.KnowledgeGraphCheckView;
import cn.wisestar.server.domain.dto.knowledge.KnowledgeGraphIssueView;
import cn.wisestar.server.domain.dto.knowledge.KnowledgeGraphQuery;
import cn.wisestar.server.domain.dto.knowledge.KnowledgeGraphView;
import cn.wisestar.server.domain.dto.knowledge.KnowledgeNodeView;
import cn.wisestar.server.domain.dto.knowledge.SectionPrerequisiteView;
import cn.wisestar.server.domain.model.Chapter;
import cn.wisestar.server.domain.model.KnowledgeEdge;
import cn.wisestar.server.domain.model.KnowledgePoint;
import cn.wisestar.server.domain.model.Section;
import cn.wisestar.server.domain.model.Subject;
import cn.wisestar.server.domain.model.UserKnowledgeProgress;
import cn.wisestar.server.mapper.ChapterMapper;
import cn.wisestar.server.mapper.KnowledgeEdgeMapper;
import cn.wisestar.server.mapper.KnowledgePointMapper;
import cn.wisestar.server.mapper.SectionMapper;
import cn.wisestar.server.mapper.SubjectMapper;
import cn.wisestar.server.mapper.UserKnowledgeProgressMapper;
import cn.wisestar.server.service.BaseService;
import cn.wisestar.server.service.KnowledgeGraphService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import javax.validation.ValidationException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 知识点关系图谱服务实现。
 *
 * <p>数据流：t_knowledge_point（节点）→ 联表 t_section / t_chapter 补三级归属；
 * t_knowledge_edge（边）→ 过滤到当前节点集合后输出。写边时先做归属校验，
 * 再对前置子图做 DFS 环检测，成环抛 ValidationException 由事务回滚。</p>
 *
 * @author wisestar
 * @date 2026/11/30
 */
@Service
@Transactional
@RequiredArgsConstructor
public class KnowledgeGraphServiceImpl extends BaseService<KnowledgeEdgeMapper, KnowledgeEdge>
		implements KnowledgeGraphService {

	/**
	 * 前置关系类型。
	 */
	private static final String RELATION_PREREQ = "prereq";

	/**
	 * 相关关系类型。
	 */
	private static final String RELATION_RELATED = "related";

	/**
	 * 判定前置知识点「已掌握」的掌握度阈值（与学员端提示一致）。
	 */
	private static final int MASTERED_THRESHOLD = 60;

	private final KnowledgePointMapper knowledgePointMapper;

	private final SectionMapper sectionMapper;

	private final ChapterMapper chapterMapper;

	private final SubjectMapper subjectMapper;

	private final UserKnowledgeProgressMapper progressMapper;

	@Override
	public KnowledgeGraphView loadGraph(KnowledgeGraphQuery query) {
		if (query == null || !StringUtils.hasText(query.getSubjectId())) {
			throw new ValidationException("请先选择学科");
		}
		GraphContext ctx = buildContext(query);
		List<KnowledgeEdge> edges = listEdgesIn(ctx.nodeIds);
		KnowledgeGraphView view = new KnowledgeGraphView();
		view.setSubjectId(query.getSubjectId());
		view.setNodes(ctx.nodes);
		view.setEdges(edges.stream().map(this::toEdgeView).collect(Collectors.toList()));
		view.setNodeCount(ctx.nodes.size());
		view.setEdgeCount(view.getEdges().size());
		return view;
	}

	@Override
	public String saveEdge(KnowledgeEdgeRequest request) {
		if (request == null || !StringUtils.hasText(request.getFromId())
				|| !StringUtils.hasText(request.getToId())) {
			throw new ValidationException("请选择前置知识点与后继知识点");
		}
		if (request.getFromId().equals(request.getToId())) {
			throw new ValidationException("前置知识点不能与后继知识点相同");
		}
		String relation = StringUtils.hasText(request.getRelation()) ? request.getRelation() : RELATION_PREREQ;
		if (!RELATION_PREREQ.equals(relation) && !RELATION_RELATED.equals(relation)) {
			throw new ValidationException("关系类型只能为前置或相关");
		}
		Integer strength = request.getStrength() == null ? 1 : request.getStrength();
		if (strength != 1 && strength != 2) {
			throw new ValidationException("强度只能为 1（必须）或 2（建议）");
		}
		Map<String, KnowledgePoint> points = knowledgePointMapper
			.selectBatchIds(List.of(request.getFromId(), request.getToId()))
			.stream()
			.collect(Collectors.toMap(KnowledgePoint::getId, Function.identity()));
		if (points.size() != 2) {
			throw new ValidationException("前置或后继知识点不存在");
		}
		Map<String, String> subjectOfPoint = subjectOfPoints(points.values());
		String fromSubject = subjectOfPoint.get(request.getFromId());
		String toSubject = subjectOfPoint.get(request.getToId());
		if (fromSubject == null || toSubject == null) {
			throw new ValidationException("知识点未归属到学科，无法建立关系");
		}
		if (!fromSubject.equals(toSubject)) {
			throw new ValidationException("仅支持同一学科内的知识点建立关系");
		}

		KnowledgeEdge existing = baseMapper.selectAny(request.getFromId(), request.getToId(), relation);
		KnowledgeEdge edge = existing == null ? new KnowledgeEdge() : existing;
		edge.setFromId(request.getFromId());
		edge.setToId(request.getToId());
		edge.setRelation(relation);
		edge.setStrength(strength);
		edge.setNote(request.getNote());

		KnowledgeGraphQuery subjectQuery = new KnowledgeGraphQuery();
		subjectQuery.setSubjectId(fromSubject);
		GraphContext ctx = buildContext(subjectQuery);
		List<KnowledgeEdgeView> prereqEdges = listEdgesIn(ctx.nodeIds).stream()
			.filter(item -> RELATION_PREREQ.equals(item.getRelation()))
			.filter(item -> existing == null || !existing.getId().equals(item.getId()))
			.map(this::toEdgeView)
			.collect(Collectors.toList());
		if (RELATION_PREREQ.equals(relation)) {
			KnowledgeEdgeView candidate = toEdgeView(edge);
			KnowledgeGraphIssueView cycle = detectCycle(prereqEdges, candidate, ctx.nodeMap);
			if (cycle != null) {
				throw new ValidationException("保存失败：会形成前置环路 " + cycle.getMessage());
			}
		}

		if (existing == null) {
			save(edge);
		}
		else {
			baseMapper.revive(edge);
		}
		return edge.getId();
	}

	@Override
	public void deleteEdge(KnowledgeEdgeRequest request) {
		if (request == null || !StringUtils.hasText(request.getId())) {
			throw new ValidationException("请指定要删除的关系");
		}
		if (getById(request.getId()) == null) {
			throw new ValidationException("关系不存在或已删除");
		}
		removeById(request.getId());
	}

	@Override
	public KnowledgeGraphCheckView validateGraph(KnowledgeGraphQuery query) {
		List<KnowledgeGraphIssueView> issues = new ArrayList<>();
		int nodeCount = 0;
		int edgeCount = 0;
		List<KnowledgeGraphView> graphs = new ArrayList<>();
		if (query != null && StringUtils.hasText(query.getSubjectId())) {
			graphs.add(loadGraph(query));
		}
		else {
			for (Subject subject : subjectMapper.selectList(Wrappers.<Subject>lambdaQuery())) {
				KnowledgeGraphQuery item = new KnowledgeGraphQuery();
				item.setSubjectId(subject.getId());
				if (query != null) {
					item.setGrade(query.getGrade());
					item.setTerm(query.getTerm());
				}
				try {
					graphs.add(loadGraph(item));
				}
				catch (ValidationException ignored) {
					// 学科下暂无节点时跳过
				}
			}
		}
		for (KnowledgeGraphView graph : graphs) {
			nodeCount += graph.getNodeCount();
			edgeCount += graph.getEdgeCount();
			Map<String, KnowledgeNodeView> nodeMap = graph.getNodes()
				.stream()
				.collect(Collectors.toMap(KnowledgeNodeView::getId, Function.identity(), (a, b) -> a));
			List<KnowledgeEdgeView> prereqEdges = graph.getEdges()
				.stream()
				.filter(item -> RELATION_PREREQ.equals(item.getRelation()))
				.collect(Collectors.toList());
			List<KnowledgeGraphIssueView> cycles = detectCycles(prereqEdges, nodeMap);
			if (!cycles.isEmpty()) {
				issues.add(cycles.get(0));
			}
		}
		issues.addAll(checkGlobalEdges());
		KnowledgeGraphCheckView check = new KnowledgeGraphCheckView();
		check.setNodeCount(nodeCount);
		check.setEdgeCount(edgeCount);
		check.setIssues(issues);
		check.setOk(issues.isEmpty());
		return check;
	}

	@Override
	public List<SectionPrerequisiteView> sectionPrerequisites(String sectionId, String userId) {
		if (!StringUtils.hasText(sectionId)) {
			throw new ValidationException("请指定小节");
		}
		List<KnowledgePoint> targets = knowledgePointMapper.selectList(
				Wrappers.<KnowledgePoint>lambdaQuery().eq(KnowledgePoint::getSectionId, sectionId));
		if (targets.isEmpty()) {
			return new ArrayList<>();
		}
		Map<String, String> targetNames = targets.stream()
			.collect(Collectors.toMap(KnowledgePoint::getId, KnowledgePoint::getName));
		List<KnowledgeEdge> edges = list(Wrappers.<KnowledgeEdge>lambdaQuery()
			.in(KnowledgeEdge::getToId, targetNames.keySet())
			.eq(KnowledgeEdge::getRelation, RELATION_PREREQ)
			.orderByAsc(KnowledgeEdge::getStrength));
		if (edges.isEmpty()) {
			return new ArrayList<>();
		}
		Set<String> fromIds = edges.stream().map(KnowledgeEdge::getFromId).collect(Collectors.toCollection(LinkedHashSet::new));
		Map<String, KnowledgePoint> points = knowledgePointMapper.selectBatchIds(fromIds)
			.stream()
			.collect(Collectors.toMap(KnowledgePoint::getId, Function.identity()));
		Map<String, Section> sections = loadSections(points.values().stream()
			.map(KnowledgePoint::getSectionId)
			.filter(StringUtils::hasText)
			.collect(Collectors.toSet()));
		Map<String, Chapter> chapters = loadChapters(sections.values().stream()
			.map(Section::getChapterId)
			.filter(StringUtils::hasText)
			.collect(Collectors.toSet()));
		Map<String, Integer> masteryMap = new HashMap<>();
		if (StringUtils.hasText(userId)) {
			for (UserKnowledgeProgress progress : progressMapper.selectList(Wrappers.<UserKnowledgeProgress>lambdaQuery()
				.eq(UserKnowledgeProgress::getUserId, userId)
				.in(UserKnowledgeProgress::getKnowledgePointId, fromIds))) {
				masteryMap.merge(progress.getKnowledgePointId(),
						progress.getMastery() == null ? 0 : progress.getMastery(), Math::max);
			}
		}

		Map<String, SectionPrerequisiteView> merged = new LinkedHashMap<>();
		for (KnowledgeEdge edge : edges) {
			KnowledgePoint point = points.get(edge.getFromId());
			if (point == null) {
				continue;
			}
			SectionPrerequisiteView view = new SectionPrerequisiteView();
			view.setKnowledgePointId(point.getId());
			view.setName(point.getName());
			view.setSectionId(point.getSectionId());
			Section section = sections.get(point.getSectionId());
			if (section != null) {
				view.setSectionName(section.getName());
				view.setChapterId(section.getChapterId());
				Chapter chapter = chapters.get(section.getChapterId());
				if (chapter != null) {
					view.setChapterName(chapter.getName());
				}
			}
			view.setTargetKnowledgePointId(edge.getToId());
			view.setTargetKnowledgePointName(targetNames.get(edge.getToId()));
			Integer mastery = masteryMap.getOrDefault(point.getId(), 0);
			view.setMastery(mastery);
			view.setMastered(mastery >= MASTERED_THRESHOLD);
			view.setStrength(edge.getStrength());
			view.setRelation(edge.getRelation());
			String key = point.getId() + "#" + edge.getToId() + "#" + edge.getStrength();
			merged.putIfAbsent(key, view);
		}
		return new ArrayList<>(merged.values());
	}

	/**
	 * 构建某学科（可带年级/学期过滤）的节点集合，并缓存三级归属。
	 */
	private GraphContext buildContext(KnowledgeGraphQuery query) {
		List<Chapter> chapters = chapterMapper.selectList(Wrappers.<Chapter>lambdaQuery()
			.eq(Chapter::getSubjectId, query.getSubjectId())
			.eq(StringUtils.hasText(query.getGrade()), Chapter::getGrade, query.getGrade())
			.eq(StringUtils.hasText(query.getTerm()), Chapter::getTerm, query.getTerm()));
		Map<String, Chapter> chapterMap = chapters.stream()
			.collect(Collectors.toMap(Chapter::getId, Function.identity(), (a, b) -> a));
		if (chapterMap.isEmpty()) {
			GraphContext empty = new GraphContext();
			empty.nodes = new ArrayList<>();
			empty.nodeIds = new HashSet<>();
			empty.nodeMap = new HashMap<>();
			return empty;
		}
		List<Section> sections = sectionMapper.selectList(
				Wrappers.<Section>lambdaQuery().in(Section::getChapterId, chapterMap.keySet()));
		Map<String, Section> sectionMap = sections.stream()
			.collect(Collectors.toMap(Section::getId, Function.identity(), (a, b) -> a));
		if (sectionMap.isEmpty()) {
			GraphContext empty = new GraphContext();
			empty.nodes = new ArrayList<>();
			empty.nodeIds = new HashSet<>();
			empty.nodeMap = new HashMap<>();
			return empty;
		}
		List<KnowledgePoint> points = knowledgePointMapper.selectList(
				Wrappers.<KnowledgePoint>lambdaQuery().in(KnowledgePoint::getSectionId, sectionMap.keySet()));
		List<KnowledgeNodeView> nodes = new ArrayList<>();
		Map<String, KnowledgeNodeView> nodeMap = new LinkedHashMap<>();
		for (KnowledgePoint point : points) {
			if (StringUtils.hasText(query.getGrade()) && StringUtils.hasText(point.getGrade())
					&& !query.getGrade().equals(point.getGrade())) {
				continue;
			}
			if (StringUtils.hasText(query.getTerm()) && StringUtils.hasText(point.getTerm())
					&& !query.getTerm().equals(point.getTerm())) {
				continue;
			}
			Section section = sectionMap.get(point.getSectionId());
			if (section == null) {
				continue;
			}
			Chapter chapter = chapterMap.get(section.getChapterId());
			KnowledgeNodeView node = new KnowledgeNodeView();
			node.setId(point.getId());
			node.setName(point.getName());
			node.setSectionId(section.getId());
			node.setSectionName(section.getName());
			node.setChapterId(chapter == null ? null : chapter.getId());
			node.setChapterName(chapter == null ? null : chapter.getName());
			node.setGrade(firstText(point.getGrade(), section.getGrade(), chapter == null ? null : chapter.getGrade()));
			node.setTerm(firstText(point.getTerm(), section.getTerm(), chapter == null ? null : chapter.getTerm()));
			node.setImportance(firstText(point.getImportance(), section.getImportance(),
					chapter == null ? null : chapter.getImportance()));
			node.setSort(point.getSort());
			nodes.add(node);
			nodeMap.put(node.getId(), node);
		}
		GraphContext ctx = new GraphContext();
		ctx.nodes = nodes;
		ctx.nodeIds = nodeMap.keySet();
		ctx.nodeMap = nodeMap;
		return ctx;
	}

	private List<KnowledgeEdge> listEdgesIn(Collection<String> nodeIds) {
		if (CollectionUtils.isEmpty(nodeIds)) {
			return new ArrayList<>();
		}
		return list(Wrappers.<KnowledgeEdge>lambdaQuery()
			.in(KnowledgeEdge::getFromId, nodeIds)
			.in(KnowledgeEdge::getToId, nodeIds));
	}

	/**
	 * 全量边自检：自环、端点缺失、跨学科。
	 */
	private List<KnowledgeGraphIssueView> checkGlobalEdges() {
		List<KnowledgeGraphIssueView> issues = new ArrayList<>();
		List<KnowledgeEdge> all = list(Wrappers.<KnowledgeEdge>lambdaQuery());
		if (all.isEmpty()) {
			return issues;
		}
		Set<String> ids = all.stream()
			.flatMap(item -> java.util.stream.Stream.of(item.getFromId(), item.getToId()))
			.collect(Collectors.toSet());
		Map<String, KnowledgePoint> points = knowledgePointMapper.selectBatchIds(ids)
			.stream()
			.collect(Collectors.toMap(KnowledgePoint::getId, Function.identity()));
		Map<String, String> subjectOfPoint = subjectOfPoints(points.values());
		for (KnowledgeEdge edge : all) {
			if (edge.getFromId().equals(edge.getToId())) {
				issues.add(new KnowledgeGraphIssueView("self", "知识点指向自身：" + edge.getFromId(),
						edge.getFromId(), edge.getToId()));
				continue;
			}
			if (!points.containsKey(edge.getFromId()) || !points.containsKey(edge.getToId())) {
				issues.add(new KnowledgeGraphIssueView("orphan", "关系端点知识点已不存在（关系 " + edge.getId() + "）",
						edge.getFromId(), edge.getToId()));
				continue;
			}
			String fromSubject = subjectOfPoint.get(edge.getFromId());
			String toSubject = subjectOfPoint.get(edge.getToId());
			if (fromSubject != null && toSubject != null && !fromSubject.equals(toSubject)) {
				issues.add(new KnowledgeGraphIssueView("cross_subject", "关系跨学科（关系 " + edge.getId() + "）",
						edge.getFromId(), edge.getToId()));
			}
		}
		return issues;
	}

	/**
	 * 在前置子图上追加候选边后检测成环。
	 *
	 * @return 成环问题，未成环返回 null
	 */
	private KnowledgeGraphIssueView detectCycle(List<KnowledgeEdgeView> edges, KnowledgeEdgeView candidate,
			Map<String, KnowledgeNodeView> nodeMap) {
		List<KnowledgeEdgeView> merged = new ArrayList<>(edges);
		merged.add(candidate);
		List<KnowledgeGraphIssueView> cycles = detectCycles(merged, nodeMap);
		return cycles.isEmpty() ? null : cycles.get(0);
	}

	/**
	 * DFS 三色标记检测前置环，返回路径说明。
	 */
	private List<KnowledgeGraphIssueView> detectCycles(List<KnowledgeEdgeView> edges,
			Map<String, KnowledgeNodeView> nodeMap) {
		List<KnowledgeGraphIssueView> issues = new ArrayList<>();
		if (edges.isEmpty()) {
			return issues;
		}
		Map<String, List<String>> adjacency = new LinkedHashMap<>();
		for (KnowledgeEdgeView edge : edges) {
			adjacency.computeIfAbsent(edge.getFromId(), key -> new ArrayList<>()).add(edge.getToId());
		}
		Map<String, Integer> color = new HashMap<>();
		List<String> path = new ArrayList<>();
		for (String nodeId : adjacency.keySet()) {
			if (!color.containsKey(nodeId)) {
				dfsCycle(nodeId, adjacency, color, path, nodeMap, issues);
			}
			if (!issues.isEmpty()) {
				break;
			}
		}
		return issues;
	}

	private void dfsCycle(String nodeId, Map<String, List<String>> adjacency, Map<String, Integer> color,
			List<String> path, Map<String, KnowledgeNodeView> nodeMap, List<KnowledgeGraphIssueView> issues) {
		color.put(nodeId, 1);
		path.add(nodeId);
		for (String next : adjacency.getOrDefault(nodeId, new ArrayList<>())) {
			if (issues.size() > 0) {
				return;
			}
			Integer state = color.get(next);
			if (state == null) {
				dfsCycle(next, adjacency, color, path, nodeMap, issues);
			}
			else if (state == 1) {
				int start = path.indexOf(next);
				List<String> cycle = start >= 0 ? new ArrayList<>(path.subList(start, path.size())) : new ArrayList<>();
				cycle.add(next);
				String text = cycle.stream()
					.map(id -> {
						KnowledgeNodeView node = nodeMap.get(id);
						return node == null ? id : node.getName();
					})
					.collect(Collectors.joining(" → "));
				issues.add(new KnowledgeGraphIssueView("cycle", text, next, nodeId));
			}
		}
		path.remove(path.size() - 1);
		color.put(nodeId, 2);
	}

	/**
	 * 知识点 → 学科 id 映射（经 小节 → 章节 推导）。
	 */
	private Map<String, String> subjectOfPoints(Collection<KnowledgePoint> points) {
		Map<String, String> result = new HashMap<>();
		Set<String> sectionIds = points.stream()
			.map(KnowledgePoint::getSectionId)
			.filter(StringUtils::hasText)
			.collect(Collectors.toSet());
		Map<String, Section> sections = loadSections(sectionIds);
		Map<String, Chapter> chapters = loadChapters(sections.values().stream()
			.map(Section::getChapterId)
			.filter(StringUtils::hasText)
			.collect(Collectors.toSet()));
		for (KnowledgePoint point : points) {
			Section section = sections.get(point.getSectionId());
			if (section == null) {
				continue;
			}
			Chapter chapter = chapters.get(section.getChapterId());
			if (chapter != null) {
				result.put(point.getId(), chapter.getSubjectId());
			}
		}
		return result;
	}

	private Map<String, Section> loadSections(Collection<String> ids) {
		if (CollectionUtils.isEmpty(ids)) {
			return new HashMap<>();
		}
		return sectionMapper.selectBatchIds(ids)
			.stream()
			.collect(Collectors.toMap(Section::getId, Function.identity(), (a, b) -> a));
	}

	private Map<String, Chapter> loadChapters(Collection<String> ids) {
		if (CollectionUtils.isEmpty(ids)) {
			return new HashMap<>();
		}
		return chapterMapper.selectBatchIds(ids)
			.stream()
			.collect(Collectors.toMap(Chapter::getId, Function.identity(), (a, b) -> a));
	}

	private KnowledgeEdgeView toEdgeView(KnowledgeEdge edge) {
		KnowledgeEdgeView view = new KnowledgeEdgeView();
		view.setId(edge.getId());
		view.setFromId(edge.getFromId());
		view.setToId(edge.getToId());
		view.setRelation(edge.getRelation());
		view.setStrength(edge.getStrength());
		view.setNote(edge.getNote());
		return view;
	}

	private String firstText(String first, String second, String third) {
		if (StringUtils.hasText(first)) {
			return first;
		}
		if (StringUtils.hasText(second)) {
			return second;
		}
		return third;
	}

	/**
	 * 图构建上下文（节点、节点 id 集合、id → 节点映射）。
	 */
	private static class GraphContext {

		private List<KnowledgeNodeView> nodes;

		private Collection<String> nodeIds;

		private Map<String, KnowledgeNodeView> nodeMap;

	}

}
