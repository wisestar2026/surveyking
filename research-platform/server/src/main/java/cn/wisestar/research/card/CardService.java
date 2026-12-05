package cn.wisestar.research.card;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import cn.wisestar.research.card.dto.CardReorderRequest;
import cn.wisestar.research.card.dto.CardSaveRequest;
import cn.wisestar.research.card.dto.CardView;
import cn.wisestar.research.common.BizException;
import cn.wisestar.research.lesson.LessonService;
import cn.wisestar.research.lesson.ResearchLesson;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CardService {

	private final ResearchLessonCardMapper cardMapper;

	private final LessonService lessonService;

	public List<CardView> list(String lessonId) {
		lessonService.requireAccessible(lessonId);
		return activeCards(lessonId).stream().map(CardView::of).toList();
	}

	@Transactional
	public CardView create(String lessonId, CardSaveRequest request) {
		ResearchLesson lesson = lessonService.requireEditable(lessonId);
		ResearchLessonCard card = new ResearchLessonCard();
		card.setLessonId(lessonId);
		card.setSortNo(nextSort(lessonId));
		apply(card, request);
		cardMapper.insert(card);
		lessonService.revertToDraftIfFinal(lesson);
		return CardView.of(card);
	}

	@Transactional
	public CardView update(String id, CardSaveRequest request) {
		ResearchLessonCard card = requireCard(id);
		ResearchLesson lesson = lessonService.requireEditable(card.getLessonId());
		apply(card, request);
		cardMapper.updateById(card);
		lessonService.revertToDraftIfFinal(lesson);
		return CardView.of(card);
	}

	@Transactional
	public void delete(String id) {
		ResearchLessonCard card = requireCard(id);
		ResearchLesson lesson = lessonService.requireEditable(card.getLessonId());
		cardMapper.deleteById(id);
		resequence(card.getLessonId());
		lessonService.revertToDraftIfFinal(lesson);
	}

	@Transactional
	public void reorder(CardReorderRequest request) {
		ResearchLesson lesson = lessonService.requireEditable(request.lessonId());
		List<ResearchLessonCard> existing = activeCards(request.lessonId());
		List<String> existingIds = existing.stream().map(ResearchLessonCard::getId).toList();
		if (existingIds.size() != request.ids().size()
				|| !new HashSet<>(existingIds).equals(new HashSet<>(request.ids()))) {
			throw new BizException("卡片列表已变化，请刷新后重试");
		}
		Map<String, ResearchLessonCard> byId = existing.stream()
				.collect(Collectors.toMap(ResearchLessonCard::getId, card -> card));
		for (int i = 0; i < request.ids().size(); i++) {
			ResearchLessonCard card = byId.get(request.ids().get(i));
			card.setSortNo(i + 1);
			cardMapper.updateById(card);
		}
		lessonService.revertToDraftIfFinal(lesson);
	}

	private ResearchLessonCard requireCard(String id) {
		ResearchLessonCard card = cardMapper.selectById(id);
		if (card == null) {
			throw new BizException(HttpStatus.NOT_FOUND, "知识点卡片不存在或已删除");
		}
		return card;
	}

	private List<ResearchLessonCard> activeCards(String lessonId) {
		return cardMapper.selectList(Wrappers.<ResearchLessonCard>lambdaQuery()
				.eq(ResearchLessonCard::getLessonId, lessonId).orderByAsc(ResearchLessonCard::getSortNo));
	}

	private int nextSort(String lessonId) {
		List<ResearchLessonCard> list = cardMapper.selectList(Wrappers.<ResearchLessonCard>lambdaQuery()
				.eq(ResearchLessonCard::getLessonId, lessonId).orderByDesc(ResearchLessonCard::getSortNo));
		return list.isEmpty() ? 1 : list.get(0).getSortNo() + 1;
	}

	private void resequence(String lessonId) {
		List<ResearchLessonCard> list = activeCards(lessonId);
		for (int i = 0; i < list.size(); i++) {
			ResearchLessonCard card = list.get(i);
			if (!Integer.valueOf(i + 1).equals(card.getSortNo())) {
				card.setSortNo(i + 1);
				cardMapper.updateById(card);
			}
		}
	}

	private void apply(ResearchLessonCard card, CardSaveRequest request) {
		card.setName(request.name().trim());
		card.setMinutes(request.minutes() == null ? 0 : request.minutes());
		card.setPreAssess(request.preAssess());
		card.setObjectives(request.objectives());
		card.setQuestionTypes(request.questionTypes());
		card.setStrategies(request.strategies());
		card.setExamples(request.examples());
		card.setExercises(request.exercises());
		card.setCardHomework(request.cardHomework());
		card.setCompleted(isCompleted(card) ? 1 : 0);
	}

	private boolean isCompleted(ResearchLessonCard card) {
		return StringUtils.hasText(card.getName()) && card.getMinutes() != null && card.getMinutes() > 0
				&& StringUtils.hasText(card.getPreAssess()) && StringUtils.hasText(card.getObjectives())
				&& StringUtils.hasText(card.getQuestionTypes()) && StringUtils.hasText(card.getStrategies());
	}

}
