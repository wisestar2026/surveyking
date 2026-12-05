package cn.wisestar.research.card;

import java.util.List;

import javax.validation.Valid;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import cn.wisestar.research.card.dto.CardReorderRequest;
import cn.wisestar.research.card.dto.CardSaveRequest;
import cn.wisestar.research.card.dto.CardView;
import cn.wisestar.research.common.R;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class CardController {

	private final CardService cardService;

	@GetMapping("/lessons/{lessonId}/cards")
	public R<List<CardView>> list(@PathVariable String lessonId) {
		return R.ok(cardService.list(lessonId));
	}

	@PostMapping("/lessons/{lessonId}/cards")
	public R<CardView> create(@PathVariable String lessonId, @RequestBody @Valid CardSaveRequest request) {
		return R.ok(cardService.create(lessonId, request));
	}

	@PutMapping("/cards/{id}")
	public R<CardView> update(@PathVariable String id, @RequestBody @Valid CardSaveRequest request) {
		return R.ok(cardService.update(id, request));
	}

	@DeleteMapping("/cards/{id}")
	public R<Void> delete(@PathVariable String id) {
		cardService.delete(id);
		return R.ok();
	}

	@PostMapping("/cards/reorder")
	public R<Void> reorder(@RequestBody @Valid CardReorderRequest request) {
		cardService.reorder(request);
		return R.ok();
	}

}
