package cn.wisestar.server.impl;

import cn.wisestar.server.core.uitls.AiEndpointUtils;
import cn.wisestar.server.domain.dto.SystemInfo;
import cn.wisestar.server.domain.dto.english.EnglishExplainEnrichRequest;
import cn.wisestar.server.service.EnglishExplainService;
import cn.wisestar.server.service.SystemService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import javax.validation.ValidationException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 英语阅读/完形解析增强实现：正文、题目、选项与答案均不改动，只把每题的解析重写为
 * 覆盖「解题思路 / 逻辑关系 / 为何选它并排除干扰项 / 固定搭配 / 考点」的详细中文解析。
 *
 * <p>采用行式协议输出（{@code 1::解析}），避免长 JSON 转义失败；返回数量或格式不符时抛
 * {@link ValidationException}，由离线批量脚本重试。</p>
 *
 * @author wisestar
 * @date 2026/12/05
 */
@Slf4j
@Service
public class EnglishExplainServiceImpl implements EnglishExplainService {

	private static final String DEFAULT_MODEL = "deepseek-chat";

	private static final Pattern LINE = Pattern.compile("^\\s*(\\d+)\\s*(?:::|：|:)\\s*(.+)$");

	private final SystemService systemService;

	private final ObjectMapper objectMapper;

	private final RestTemplate restTemplate;

	public EnglishExplainServiceImpl(SystemService systemService) {
		this.systemService = systemService;
		this.objectMapper = new ObjectMapper();
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(15_000);
		factory.setReadTimeout(600_000);
		this.restTemplate = new RestTemplate(factory);
	}

	@Override
	public List<String> explain(EnglishExplainEnrichRequest request) {
		if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
			throw new ValidationException("缺少需要增强解析的题目");
		}
		boolean cloze = "cloze".equalsIgnoreCase(request.getKind());
		String kindLabel = cloze ? "完形填空" : "阅读理解";
		String userPrompt = buildUserPrompt(kindLabel, cloze, request);
		String raw = postChat(SYSTEM_PROMPT, userPrompt, 0.35);
		List<String> result = parse(raw, request.getItems().size());
		if (result.size() != request.getItems().size()) {
			throw new ValidationException("解析增强数量不一致：期望 " + request.getItems().size() + " 条，实际 " + result.size());
		}
		return result;
	}

	private String buildUserPrompt(String kindLabel, boolean cloze, EnglishExplainEnrichRequest request) {
		List<EnglishExplainEnrichRequest.Item> items = request.getItems();
		StringBuilder sb = new StringBuilder();
		sb.append("请为下面这篇").append(kindLabel).append("的 ").append(items.size()).append(" 个")
				.append(cloze ? "空" : "题").append("各写一条详细中文解析。\n");
		if (StringUtils.hasText(request.getGrade())) {
			sb.append("【年级】").append(request.getGrade()).append("\n");
		}
		sb.append("【短文】\n").append(request.getPassage()).append("\n");
		if (StringUtils.hasText(request.getPassageZh())) {
			sb.append("【参考译文】\n").append(request.getPassageZh()).append("\n");
		}
		sb.append("【题目】\n");
		for (int i = 0; i < items.size(); i++) {
			EnglishExplainEnrichRequest.Item item = items.get(i);
			List<String> options = item.getOptions() == null ? Collections.emptyList() : item.getOptions();
			sb.append(i + 1).append(". ");
			if (StringUtils.hasText(item.getStem())) {
				sb.append("题干：").append(item.getStem()).append("；");
			}
			sb.append("选项：");
			for (int j = 0; j < options.size(); j++) {
				sb.append((char) ('A' + j)).append(". ").append(options.get(j));
				if (j < options.size() - 1) {
					sb.append(" / ");
				}
			}
			Integer answerIndex = item.getAnswerIndex();
			if (answerIndex != null && answerIndex >= 0 && answerIndex < options.size()) {
				sb.append("；正确答案：").append((char) ('A' + answerIndex));
			}
			sb.append("\n");
		}
		sb.append("\n每条解析只写一行，必须写全五段：①思路（如何定位原文关键词/句子或上下文线索）；"
				+ "②逻辑（因果、转折、并列、时间、复指等关系）；③为何选（说明正确项理由，并点明一到两个主要干扰项为什么错）；"
				+ "④搭配（写出本题涉及的固定搭配、短语、句型或词义辨析，没有就写“无固定搭配”）；"
				+ "⑤考点（细节理解/主旨/推理判断/词义辨析/固定搭配/语法/上下文逻辑等）。\n");
		sb.append("每条解析总字数 120-220 字，必须引用原文关键词或原句，禁止“根据上下文可知”这类空话。"
				+ "严格按下面格式逐行输出，共 ").append(items.size())
				.append(" 行，顺序与题目一致，不要任何额外文字、不要代码块：\n");
		for (int i = 1; i <= items.size(); i++) {
			sb.append(i).append("::解析内容\n");
		}
		return sb.toString();
	}

	private String postChat(String systemPrompt, String userPrompt, double temperature) {
		SystemInfo.AiSetting aiSetting = systemService.getSystemAiSetting();
		if (aiSetting == null || aiSetting.getEnabled() == null || !aiSetting.getEnabled()) {
			throw new ValidationException("AI 服务未启用：请先在系统设置中开启 AI");
		}
		String token = aiSetting.getToken();
		if (!StringUtils.hasText(token)) {
			throw new ValidationException("AI Token 未配置：请先在系统设置中填写 AI 平台 Token");
		}
		String model = (aiSetting.getModels() != null && !aiSetting.getModels().isEmpty())
				? aiSetting.getModels().get(0) : DEFAULT_MODEL;
		try {
			HttpHeaders headers = new HttpHeaders();
			headers.setContentType(MediaType.APPLICATION_JSON);
			headers.setBearerAuth(token.trim());
			List<Map<String, String>> messages = new ArrayList<>();
			messages.add(message("system", systemPrompt));
			messages.add(message("user", userPrompt));
			Map<String, Object> body = new HashMap<>();
			body.put("model", model);
			body.put("messages", messages);
			body.put("temperature", temperature);
			body.put("max_tokens", 8192);
			body.put("stream", false);
			AiEndpointUtils.applyReasoningControl(body, model);
			JsonNode resp = objectMapper.readTree(restTemplate.postForObject(
					AiEndpointUtils.resolveChatUrl(aiSetting.getBaseUrl()),
					new HttpEntity<>(body, headers), String.class));
			JsonNode choices = resp.path("choices");
			if (choices.isArray() && choices.size() > 0) {
				String content = choices.get(0).path("message").path("content").asText("");
				if (StringUtils.hasText(content)) {
					return content;
				}
			}
			throw new ValidationException("AI 返回内容为空，请稍后重试");
		}
		catch (ValidationException e) {
			throw e;
		}
		catch (Exception e) {
			log.error("english explain enrich failed: {}", e.getMessage(), e);
			throw new ValidationException("解析增强失败：" + e.getMessage());
		}
	}

	private List<String> parse(String raw, int count) {
		String text = raw == null ? "" : raw.trim();
		text = text.replaceAll("^```[a-zA-Z]*", "").replaceAll("```$", "").trim();
		Map<Integer, String> map = new HashMap<>();
		for (String line : text.split("\\r?\\n")) {
			Matcher matcher = LINE.matcher(line);
			if (matcher.matches()) {
				try {
					int no = Integer.parseInt(matcher.group(1));
					String value = matcher.group(2).trim();
					if (!value.isEmpty()) {
						map.put(no, value);
					}
				}
				catch (NumberFormatException ignore) {
					// 忽略非编号行
				}
			}
		}
		List<String> result = new ArrayList<>();
		for (int i = 1; i <= count; i++) {
			String value = map.get(i);
			if (value == null) {
				throw new ValidationException("解析增强返回不完整：缺少第 " + i + " 条");
			}
			result.add(value);
		}
		return result;
	}

	private Map<String, String> message(String role, String content) {
		Map<String, String> map = new HashMap<>();
		map.put("role", role);
		map.put("content", content);
		return map;
	}

	private static final String SYSTEM_PROMPT = "你是一名资深中小学英语教研员，负责为 3-9 年级英语阅读理解和"
			+ "完形填空撰写可直接展示给学生的详细中文解析。每条解析必须按五个小标签分段、写在同一行内："
			+ "①思路：怎样定位到原文关键词、句子或上下文线索；②逻辑：因果、转折、并列、时间顺序、复指等关系；"
			+ "③为何选：说明正确项理由，并点出一到两个主要干扰项为什么错；④搭配：写出本题涉及的固定搭配、"
			+ "短语、句型或词义辨析，没有就写“无固定搭配”；⑤考点：细节理解/主旨/推理判断/词义辨析/固定搭配/"
			+ "语法/上下文逻辑等。每条解析总字数 120-220 字，必须引用原文关键词或原句，中文具体准确，"
			+ "杜绝“根据上下文可知”这类空话；每条只占一行，不加多余编号，不使用 Markdown。";

}
