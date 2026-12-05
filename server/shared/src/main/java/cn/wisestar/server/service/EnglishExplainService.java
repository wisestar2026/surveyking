package cn.wisestar.server.service;

import cn.wisestar.server.domain.dto.english.EnglishExplainEnrichRequest;

import java.util.List;

/**
 * 英语阅读与完形「解析增强」服务：正文/题目/答案保持不变，只把每题解析重写为
 * 覆盖「思路/逻辑/为何选/固定搭配/考点」的详细中文解析。
 *
 * @author wisestar
 * @date 2026/12/05
 */
public interface EnglishExplainService {

	/**
	 * 按篇增强解析，返回与 request.items 一一对应的详细中文解析。
	 *
	 * @param request 短文 + 待增强题目
	 * @return 与题目顺序一致的解析列表
	 */
	List<String> explain(EnglishExplainEnrichRequest request);

}
