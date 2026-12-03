package com.jsu.gym.controller;

import com.jsu.gym.common.PageResult;
import com.jsu.gym.common.Result;
import com.jsu.gym.common.log.OperationLog;
import com.jsu.gym.common.security.RequiresPerm;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.dto.EvaluationReplyRequest;
import com.jsu.gym.dto.EvaluationRequest;
import com.jsu.gym.dto.vo.EvaluationVO;
import com.jsu.gym.entity.Booking;
import com.jsu.gym.service.EvaluationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 评价接口：服务评价 → 评分回流
 */
@Tag(name = "05-服务评价")
@RestController
@RequestMapping("/api/evaluations")
@RequiredArgsConstructor
public class EvaluationController {

    private final EvaluationService evaluationService;

    @Operation(summary = "提交课程评价", description = "仅已核销的预约可评价，评分将回流更新课程评分与热度")
    @OperationLog(module = "评价", operation = "提交评价")
    @RequiresPerm("evaluation:add")
    @PostMapping
    public Result<Long> submit(@Valid @RequestBody EvaluationRequest req) {
        return Result.success("评价提交成功，感谢反馈", evaluationService.submit(req));
    }

    @Operation(summary = "课程/教练评价列表", description = "公开接口，匿名评价隐藏会员姓名")
    @GetMapping
    public Result<PageResult<EvaluationVO>> page(@RequestParam(required = false) Long courseId,
                                                 @RequestParam(required = false) Long coachId,
                                                 @RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize) {
        return Result.success(evaluationService.pageByCourse(courseId, coachId, pageNum, pageSize));
    }

    @Operation(summary = "教练回复评价")
    @OperationLog(module = "评价", operation = "回复评价")
    @RequiresPerm("booking:audit")
    @PostMapping("/reply")
    public Result<Void> reply(@Valid @RequestBody EvaluationReplyRequest req) {
        evaluationService.reply(req);
        return Result.success("回复成功", null);
    }

    @Operation(summary = "我的待评价列表")
    @GetMapping("/pending")
    public Result<List<Booking>> pending() {
        return Result.success(evaluationService.pendingEvaluations(UserContext.userId()));
    }

    @Operation(summary = "我提交的评价分页", description = "登录即可，按当前会员过滤")
    @GetMapping("/mine")
    public Result<PageResult<EvaluationVO>> mine(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize) {
        return Result.success(evaluationService.pageMine(UserContext.userId(), pageNum, pageSize));
    }
}
