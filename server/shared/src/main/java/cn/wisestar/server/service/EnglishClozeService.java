package cn.wisestar.server.service;

import cn.wisestar.server.domain.dto.english.EnglishClozeView;

import java.util.List;

/**
 * 英语单元完形填空服务（按单元读取多篇完形短文与空位选项，缺失时生成并缓存）。
 *
 * @author wisestar
 * @date 2026/12/01
 */
public interface EnglishClozeService {

	/**
	 * 读取单元完形填空文章列表。
	 *
	 * <p>优先读取已固化的多篇完形内容；单元无内容时生成 2 篇并缓存。</p>
	 *
	 * @param version 教材版本
	 * @param grade   年级
	 * @param term    册别
	 * @param unit    单元
	 * @return 按文章序号升序的完形文章
	 */
	List<EnglishClozeView> getClozes(String version, String grade, String term, String unit);

	/**
	 * 批量生成并固化单元完形填空文章（后台内容准备）。
	 *
	 * <p>逐篇调用 AI 生成，每篇固定 15 个空，结果整体写入该单元的
	 * {@code cloze_content} 覆盖旧内容。</p>
	 *
	 * @param version 教材版本
	 * @param grade   年级
	 * @param term    册别
	 * @param unit    单元
	 * @param count   生成篇数（1~3，默认 2）
	 * @return 生成并按文章序号排序的文章列表
	 */
	List<EnglishClozeView> generateArticles(String version, String grade, String term, String unit, int count);

}
