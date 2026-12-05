package cn.wisestar.research.graph;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import cn.wisestar.research.common.BizException;
import lombok.extern.slf4j.Slf4j;

/**
 * 知识图谱只读客户端：代理 AI 自习室开放接口（/open/research/v1/knowledge/**）。
 *
 * <p>图谱数据唯一真源在主站，本平台只读展示；不落库、不回写。</p>
 */
@Slf4j
@Component
public class ResearchGraphClient {

	private final RestTemplate restTemplate;

	private final String baseUrl;

	private final String token;

	public ResearchGraphClient(RestTemplateBuilder builder, @Value("${research.remote.base-url}") String baseUrl,
			@Value("${research.remote.token}") String token,
			@Value("${research.remote.connect-timeout-ms:1000}") long connectTimeoutMs,
			@Value("${research.remote.read-timeout-ms:3000}") long readTimeoutMs) {
		this.restTemplate = builder.setConnectTimeout(Duration.ofMillis(connectTimeoutMs))
				.setReadTimeout(Duration.ofMillis(readTimeoutMs)).build();
		this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
		this.token = token;
	}

	@SuppressWarnings("unchecked")
	public List<Map<String, Object>> subjects() {
		Object data = get("/open/research/v1/knowledge/subjects", UriComponentsBuilder.newInstance());
		if (!(data instanceof List)) {
			throw new BizException(HttpStatus.BAD_GATEWAY, "学科数据返回格式异常");
		}
		return (List<Map<String, Object>>) data;
	}

	@SuppressWarnings("unchecked")
	public Map<String, Object> graph(String subjectId, String grade, String term) {
		UriComponentsBuilder builder = UriComponentsBuilder.newInstance().queryParam("subjectId", subjectId);
		if (grade != null && !grade.isBlank()) {
			builder.queryParam("grade", grade);
		}
		if (term != null && !term.isBlank()) {
			builder.queryParam("term", term);
		}
		Object data = get("/open/research/v1/knowledge/graph", builder);
		if (!(data instanceof Map)) {
			throw new BizException(HttpStatus.BAD_GATEWAY, "图谱数据返回格式异常");
		}
		return (Map<String, Object>) data;
	}

	@SuppressWarnings("unchecked")
	private Object get(String path, UriComponentsBuilder builder) {
		HttpHeaders headers = new HttpHeaders();
		headers.set("X-Research-Token", token);
		try {
			ResponseEntity<Map> response = restTemplate.exchange(baseUrl + path + builder.build().encode().toUriString(),
					HttpMethod.GET, new HttpEntity<>(headers), Map.class);
			Map<String, Object> body = response.getBody();
			if (body == null) {
				throw new BizException(HttpStatus.BAD_GATEWAY, "主站返回为空");
			}
			Object code = body.get("code");
			if (code instanceof Number && ((Number) code).intValue() != 200) {
				throw new BizException(HttpStatus.BAD_GATEWAY,
						String.valueOf(body.getOrDefault("message", "主站知识图谱接口返回异常")));
			}
			return body.get("data");
		}
		catch (HttpStatusCodeException e) {
			log.warn("主站知识图谱接口失败: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
			throw new BizException(HttpStatus.BAD_GATEWAY, "主站知识图谱接口返回异常");
		}
		catch (ResourceAccessException e) {
			log.warn("主站知识图谱接口不可达: {}", e.getMessage());
			throw new BizException(HttpStatus.SERVICE_UNAVAILABLE, "主站不可用，暂时无法加载知识图谱");
		}
	}

}
