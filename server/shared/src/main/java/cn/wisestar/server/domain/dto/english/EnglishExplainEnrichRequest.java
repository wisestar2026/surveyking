package cn.wisestar.server.domain.dto.english;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 英语阅读/完形「解析增强」请求：正文与题目不变，只让 AI 重写每题的详细中文解析。
 *
 * <p>{@code kind=reading} 时 items 为阅读理解各题（含 stem）；{@code kind=cloze} 时
 * items 为完形各空（no 为空间号，无 stem）。</p>
 *
 * @author wisestar
 * @date 2026/12/05
 */
@Data
public class EnglishExplainEnrichRequest {

	/** reading | cloze */
	private String kind;

	/** 年级（用于控制解析难度与用语） */
	private String grade;

	/** 英文短文（完形保留 {{n}} 占位符） */
	private String passage;

	/** 短文中文参考译文（可选） */
	private String passageZh;

	/** 待重写解析的题目/空位，顺序即输出顺序 */
	private List<Item> items = new ArrayList<>();

	/** 单个题目/空位 */
	@Data
	public static class Item {

		/** 完形空号（兼容旧字段，阅读理解可为空） */
		private Integer no;

		/** 题干（阅读理解用；完形可空） */
		private String stem;

		/** 选项文本（4 个） */
		private List<String> options = new ArrayList<>();

		/** 正确选项下标（0-3） */
		private Integer answerIndex;

	}

}
