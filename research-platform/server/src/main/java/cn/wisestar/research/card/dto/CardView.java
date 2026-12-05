package cn.wisestar.research.card.dto;

import java.time.LocalDateTime;

import cn.wisestar.research.card.ResearchLessonCard;

public record CardView(String id, String lessonId, Integer sortNo, String name, Integer minutes, String preAssess,
		String objectives, String questionTypes, String strategies, String examples, String exercises,
		String cardHomework, boolean completed, LocalDateTime createAt, LocalDateTime updateAt) {

	public static CardView of(ResearchLessonCard card) {
		return new CardView(card.getId(), card.getLessonId(), card.getSortNo(), card.getName(), card.getMinutes(),
				card.getPreAssess(), card.getObjectives(), card.getQuestionTypes(), card.getStrategies(),
				card.getExamples(), card.getExercises(), card.getCardHomework(),
				card.getCompleted() != null && card.getCompleted() == 1, card.getCreateAt(), card.getUpdateAt());
	}

}
