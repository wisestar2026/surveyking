package cn.wisestar.research.graph;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cn.wisestar.research.common.R;
import lombok.RequiredArgsConstructor;

/**
 * 知识图谱只读接口（教研平台前端用）。
 *
 * <p>数据经 OpenResearchApi 代理自 AI 自习室，编辑入口仍在主站后台。</p>
 */
@RestController
@RequestMapping("/graph")
@RequiredArgsConstructor
public class GraphController {

	private final ResearchGraphClient graphClient;

	@GetMapping("/subjects")
	public R<List<Map<String, Object>>> subjects() {
		return R.ok(graphClient.subjects());
	}

	@GetMapping
	public R<Map<String, Object>> graph(@RequestParam String subjectId,
			@RequestParam(required = false) String grade, @RequestParam(required = false) String term) {
		return R.ok(graphClient.graph(subjectId, grade, term));
	}

}
