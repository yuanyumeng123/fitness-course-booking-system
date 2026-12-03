package com.jsu.gym.controller;

import com.jsu.gym.common.Result;
import com.jsu.gym.common.security.RequiresPerm;
import com.jsu.gym.dto.vo.StatsOverviewVO;
import com.jsu.gym.dto.vo.UtilizationVO;
import com.jsu.gym.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 运营统计可视化接口（管理后台 - 统计模块）
 *
 * <p>原 AdminController 拆分而来，HTTP 路由保持不变。</p>
 */
@Tag(name = "09b-统计可视化")
@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
public class AdminStatsController {

    private final StatsService statsService;

    @Operation(summary = "统计概览看板")
    @RequiresPerm("stats:view")
    @GetMapping("/overview")
    public Result<StatsOverviewVO> overview() {
        return Result.success(statsService.overview());
    }

    @Operation(summary = "利用率统计", description = "维度 COURSE / COACH / VENUE，默认近 30 天")
    @RequiresPerm("stats:view")
    @GetMapping("/utilization")
    public Result<List<UtilizationVO>> utilization(
            @RequestParam(defaultValue = "VENUE") String dimension,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        LocalDate f = from == null || from.isBlank() ? LocalDate.now().minusDays(30) : LocalDate.parse(from);
        LocalDate t = to == null || to.isBlank() ? LocalDate.now().plusDays(1) : LocalDate.parse(to);
        return Result.success(statsService.utilization(dimension,
                f.atStartOfDay(), t.atStartOfDay()));
    }

    @Operation(summary = "预约趋势（折线图数据）")
    @RequiresPerm("stats:view")
    @GetMapping("/trend")
    public Result<List<Map<String, Object>>> trend(@RequestParam(defaultValue = "14") int days) {
        return Result.success(statsService.bookingTrend(days));
    }

    @Operation(summary = "课程分类分布（饼图数据）")
    @RequiresPerm("stats:view")
    @GetMapping("/category")
    public Result<List<Map<String, Object>>> category() {
        return Result.success(statsService.categoryDistribution());
    }

    @Operation(summary = "评分分布（柱状图数据）")
    @RequiresPerm("stats:view")
    @GetMapping("/score")
    public Result<List<Map<String, Object>>> score() {
        return Result.success(statsService.scoreDistribution());
    }
}
