package com.jsu.gym.controller;

import com.jsu.gym.common.Result;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.dto.vo.ConflictCheckVO;
import com.jsu.gym.service.ScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 预约前冲突预检接口（排课模块）
 *
 * <p>原 CourseController 拆分而来，HTTP 路由保持不变。预检不落库，仅返回规则命中结果。</p>
 */
@Tag(name = "02a-预约前预检")
@RestController
@RequestMapping("/api/schedules")
@RequiredArgsConstructor
public class SchedulePrecheckController {

    private final ScheduleService scheduleService;

    @Operation(summary = "预约前冲突预检", description = "不落库，返回规则命中结果，供前端提前提示")
    @GetMapping("/{scheduleId}/precheck")
    public Result<ConflictCheckVO> precheck(@PathVariable Long scheduleId) {
        return Result.success(scheduleService.preCheck(scheduleId, UserContext.userId()));
    }
}
