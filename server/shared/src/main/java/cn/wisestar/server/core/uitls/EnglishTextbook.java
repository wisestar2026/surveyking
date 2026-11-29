package cn.wisestar.server.core.uitls;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 英语教材版本与年级的合法组合（EnglishTextbook）。
 *
 * <p>平台只维护两套英语教材：小学外研版（三、四、五、六年级）与初中人教版
 * （七、八、九年级）。前端下拉与后端权限/内容查询都用本类判定，避免出现
 * 「外研版 + 七年级」「人教版 + 三年级」这类非法组合。</p>
 *
 * @author wisestar
 */
public final class EnglishTextbook {

	/** 外研版（小学） */
	public static final String WAIYAN = "外研版";

	/** 人教版（初中） */
	public static final String RENJIAO = "人教版";

	/** 英语学科名称 */
	public static final String SUBJECT_NAME = "英语";

	/** 外研版年级 */
	public static final List<String> PRIMARY_GRADES = Collections
			.unmodifiableList(Arrays.asList("三年级", "四年级", "五年级", "六年级"));

	/** 人教版年级 */
	public static final List<String> JUNIOR_GRADES = Collections
			.unmodifiableList(Arrays.asList("七年级", "八年级", "九年级"));

	private EnglishTextbook() {
	}

	/**
	 * 版本对应的合法年级；未知版本返回空列表。
	 */
	public static List<String> gradesOf(String version) {
		if (WAIYAN.equals(version)) {
			return PRIMARY_GRADES;
		}
		if (RENJIAO.equals(version)) {
			return JUNIOR_GRADES;
		}
		return Collections.emptyList();
	}

	/**
	 * 年级对应的合法版本；未知年级返回空列表。
	 */
	public static List<String> versionsOf(String grade) {
		if (PRIMARY_GRADES.contains(grade)) {
			return Collections.singletonList(WAIYAN);
		}
		if (JUNIOR_GRADES.contains(grade)) {
			return Collections.singletonList(RENJIAO);
		}
		return Collections.emptyList();
	}

	/**
	 * 版本+年级是否为合法组合；任一为空视为未限定（兼容历史数据）。
	 */
	public static boolean isValidPair(String version, String grade) {
		if (version == null || version.isBlank() || grade == null || grade.isBlank()) {
			return true;
		}
		return gradesOf(version).contains(grade);
	}

	/**
	 * 是否英语学科。
	 */
	public static boolean isEnglishSubject(String subjectName) {
		return SUBJECT_NAME.equals(subjectName);
	}

}
