package com.jsu.gym.controller;

import com.jsu.gym.common.Result;
import com.jsu.gym.common.log.OperationLog;
import com.jsu.gym.common.security.RequiresPerm;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.dto.RecommendFeedbackRequest;
import com.jsu.gym.dto.vo.RecommendItemVO;
import com.jsu.gym.entity.RecommendLog;
import com.jsu.gym.service.RecommendService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 智能推荐接口（核心智能化功能）
 */
@Tag(name = "07-智能推荐")
@RestController
@RequestMapping("/api/recommend")
@RequiredArgsConstructor
public class RecommendController {

    private final RecommendService recommendService;

    @Operation(summary = "获取个性化课程推荐",
            description = "五因素加权（偏好匹配/行为相似/时间吻合/课程热度/教练评分），"
                    + "返回综合分、五因素明细与自然语言推荐依据")
    @RequiresPerm("recommend:view")
    @GetMapping("/courses")
    public Result<List<RecommendItemVO>> recommend(@RequestParam(required = false) Integer topN) {
        return Result.success(recommendService.recommendForCurrentUser(topN));
    }

    @Operation(summary = "查看某课程的推荐依据", description = "用于「为什么推荐给我」弹窗，保证算法可解释")
    @GetMapping("/explain/{courseId}")
    public Result<RecommendItemVO> explain(@PathVariable Long courseId) {
        return Result.success(recommendService.explain(UserContext.userId(), courseId));
    }

    @Operation(summary = "推荐结果人工调整（采纳/不感兴趣）",
            description = "反馈会回写到会员偏好特征，下一轮推荐随之变化")
    @OperationLog(module = "推荐", operation = "推荐人工调整")
    @PostMapping("/feedback")
    public Result<Void> feedback(@Valid @RequestBody RecommendFeedbackRequest req) {
        recommendService.feedback(req);
        return Result.success("反馈已记录，推荐结果将随之优化", null);
    }

    @Operation(summary = "我的推荐记录（含人工调整痕迹）")
    @GetMapping("/logs")
    public Result<List<RecommendLog>> logs(@RequestParam(defaultValue = "20") int limit) {
        return Result.success(recommendService.recentLogs(UserContext.userId(), limit));
    }
}
