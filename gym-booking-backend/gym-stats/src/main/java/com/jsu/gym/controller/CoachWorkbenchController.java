package com.jsu.gym.controller;

import com.jsu.gym.common.Result;
import com.jsu.gym.common.security.RequiresPerm;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 教练工作台接口（统计模块）
 *
 * <p>原 CoachController 拆分而来，HTTP 路由保持不变。</p>
 */
@Tag(name = "08b-教练工作台")
@RestController
@RequestMapping("/api/coach/workbench")
@RequiredArgsConstructor
public class CoachWorkbenchController {

    private final StatsService statsService;

    @Operation(summary = "教练工作台数据", description = "待审核数、今日排期、今日利用率")
    @RequiresPerm("schedule:add")
    @GetMapping
    public Result<Map<String, Object>> workbench() {
        return Result.success(statsService.coachWorkbench(UserContext.userId()));
    }
}
