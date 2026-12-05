package cn.wisestar.research.lesson;

public final class LessonStatus {

	public static final String DRAFT = "DRAFT";

	public static final String PENDING = "PENDING";

	public static final String FINAL = "FINAL";

	private LessonStatus() {
	}

	public static String name(String status) {
		return switch (status == null ? "" : status) {
			case DRAFT -> "草稿";
			case PENDING -> "待审核";
			case FINAL -> "已定稿";
			default -> status;
		};
	}

}
