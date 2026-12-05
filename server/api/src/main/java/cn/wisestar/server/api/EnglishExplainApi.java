package cn.wisestar.server.api;

import cn.wisestar.server.domain.dto.english.EnglishExplainEnrichRequest;
import cn.wisestar.server.service.EnglishExplainService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 英语阅读/完形解析增强接口（仅用于离线批量重写解析，正文与题目保持不变）。
 *
 * <p>复用既有权限点 {@code english:word:ai}，与 AI 内容生成同属内容准备能力。</p>
 *
 * @author wisestar
 * @date 2026/12/05
 */
@RestController
@RequestMapping("${api.prefix}/english/ai")
@RequiredArgsConstructor
public class EnglishExplainApi {

	private final EnglishExplainService explainService;

	/**
	 * 按篇重写解析：传入短文与题目，返回与题目顺序一致的详细中文解析。
	 */
	@PostMapping("/explain")
	@PreAuthorize("hasAuthority('english:word:ai')")
	public List<String> explain(@RequestBody EnglishExplainEnrichRequest request) {
		return explainService.explain(request);
	}

}
