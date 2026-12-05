package cn.wisestar.research.lesson;

import java.util.List;

import javax.validation.Valid;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cn.wisestar.research.common.PageResult;
import cn.wisestar.research.common.R;
import cn.wisestar.research.flow.ResearchFlowLog;
import cn.wisestar.research.lesson.dto.LessonReorderRequest;
import cn.wisestar.research.lesson.dto.LessonReviewRequest;
import cn.wisestar.research.lesson.dto.LessonSaveRequest;
import cn.wisestar.research.lesson.dto.LessonView;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/lessons")
@RequiredArgsConstructor
public class LessonController {

	private final LessonService lessonService;

	@GetMapping
	public R<PageResult<LessonView>> list(@RequestParam String planId, @RequestParam(defaultValue = "1") long current,
			@RequestParam(defaultValue = "10") long pageSize, @RequestParam(required = false) String status,
			@RequestParam(required = false) String keyword) {
		return R.ok(lessonService.list(planId, current, pageSize, status, keyword));
	}

	@GetMapping("/{id}")
	public R<LessonView> detail(@PathVariable String id) {
		return R.ok(lessonService.detail(id));
	}

	@PostMapping
	public R<LessonView> create(@RequestParam String planId, @RequestBody @Valid LessonSaveRequest request) {
		return R.ok(lessonService.create(planId, request));
	}

	@PutMapping("/{id}")
	public R<LessonView> update(@PathVariable String id, @RequestBody @Valid LessonSaveRequest request) {
		return R.ok(lessonService.update(id, request));
	}

	@DeleteMapping("/{id}")
	public R<Void> delete(@PathVariable String id) {
		lessonService.delete(id);
		return R.ok();
	}

	@PostMapping("/reorder")
	public R<Void> reorder(@RequestBody @Valid LessonReorderRequest request) {
		lessonService.reorder(request);
		return R.ok();
	}

	@PostMapping("/{id}/submit")
	public R<LessonView> submit(@PathVariable String id) {
		return R.ok(lessonService.submit(id));
	}

	@PostMapping("/{id}/review")
	public R<LessonView> review(@PathVariable String id, @RequestBody @Valid LessonReviewRequest request) {
		return R.ok(lessonService.review(id, request));
	}

	@PostMapping("/{id}/withdraw")
	public R<LessonView> withdraw(@PathVariable String id) {
		return R.ok(lessonService.withdraw(id));
	}

	@GetMapping("/{id}/logs")
	public R<List<ResearchFlowLog>> logs(@PathVariable String id) {
		return R.ok(lessonService.logs(id));
	}

}
