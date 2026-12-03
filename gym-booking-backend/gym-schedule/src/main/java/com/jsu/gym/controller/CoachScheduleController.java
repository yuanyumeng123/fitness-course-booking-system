package com.jsu.gym.controller;

import com.jsu.gym.common.Result;
import com.jsu.gym.common.log.OperationLog;
import com.jsu.gym.common.security.RequiresPerm;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.dto.ScheduleSaveRequest;
import com.jsu.gym.dto.vo.ScheduleVO;
import com.jsu.gym.service.CourseService;
import com.jsu.gym.service.ScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * 教练端排课接口：开放时段配置、我的排期
 *
 * <p>原 CoachController 拆分而来，HTTP 路由保持不变。</p>
 */
@Tag(name = "08a-排课与时段")
@RestController
@RequestMapping("/api/coach/schedules")
@RequiredArgsConstructor
public class CoachScheduleController {

    private final ScheduleService scheduleService;
    private final CourseService courseService;

    @Operation(summary = "新增开放时段", description = "配置期即执行场地/教练冲突校验")
    @OperationLog(module = "时段", operation = "新增开放时段")
    @RequiresPerm("schedule:add")
    @PostMapping
    public Result<Long> createSchedule(@Valid @RequestBody ScheduleSaveRequest req) {
        return Result.success("时段创建成功", scheduleService.create(req));
    }

    @Operation(summary = "修改开放时段", description = "已有预约的时段不允许直接修改")
    @OperationLog(module = "时段", operation = "修改开放时段")
    @RequiresPerm("schedule:add")
    @PutMapping("/{scheduleId}")
    public Result<Void> updateSchedule(@PathVariable Long scheduleId,
                                       @Valid @RequestBody ScheduleSaveRequest req) {
        scheduleService.update(scheduleId, req);
        return Result.success("时段已更新", null);
    }

    @Operation(summary = "关闭开放时段")
    @OperationLog(module = "时段", operation = "关闭开放时段")
    @RequiresPerm("schedule:add")
    @DeleteMapping("/{scheduleId}")
    public Result<Void> closeSchedule(@PathVariable Long scheduleId,
                                      @RequestParam(required = false) String reason) {
        scheduleService.close(scheduleId, reason);
        return Result.success("时段已关闭", null);
    }

    @Operation(summary = "我的排期")
    @RequiresPerm("schedule:add")
    @GetMapping("/mine")
    public Result<List<ScheduleVO>> mySchedules(@RequestParam(required = false) String date) {
        LocalDate d = date == null || date.isBlank() ? LocalDate.now() : LocalDate.parse(date);
        return Result.success(courseService.mySchedules(UserContext.userId(), d));
    }
}
