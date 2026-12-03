package com.jsu.gym.controller;

import com.jsu.gym.common.PageResult;
import com.jsu.gym.common.Result;
import com.jsu.gym.dto.CourseQuery;
import com.jsu.gym.dto.vo.CoachVO;
import com.jsu.gym.dto.ScheduleQuery;
import com.jsu.gym.dto.vo.CourseVO;
import com.jsu.gym.dto.vo.ScheduleVO;
import com.jsu.gym.entity.GymVenue;
import com.jsu.gym.service.CourseService;
import com.jsu.gym.service.VenueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 课程与开放时段查询接口（会员端）
 *
 * <p>原 CourseController 拆分而来（预约前预检迁至排课模块），HTTP 路由保持不变。</p>
 */
@Tag(name = "02-课程与时段")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;
    private final VenueService venueService;

    @Operation(summary = "课程组合条件分页查询",
            description = "支持关键词/分类/难度/目标/教练/最低评分/指定日期有课，字段可自由组合")
    @GetMapping("/courses")
    public Result<PageResult<CourseVO>> pageCourses(CourseQuery query) {
        return Result.success(courseService.pageQuery(query));
    }

    @Operation(summary = "课程详情")
    @GetMapping("/courses/{courseId}")
    public Result<CourseVO> courseDetail(@PathVariable Long courseId) {
        return Result.success(courseService.detail(courseId));
    }

    @Operation(summary = "课程开放时段查询")
    @GetMapping("/courses/{courseId}/schedules")
    public Result<List<ScheduleVO>> courseSchedules(@PathVariable Long courseId,
                                                    @RequestParam(required = false) String date) {
        ScheduleQuery q = new ScheduleQuery();
        q.setCourseId(courseId);
        if (date != null && !date.isBlank()) {
            q.setDate(java.time.LocalDate.parse(date));
        }
        return Result.success(courseService.listSchedules(q));
    }

    @Operation(summary = "全部开放时段查询", description = "按日期/区间 + 教练/场地 + 只看可预约")
    @GetMapping("/schedules")
    public Result<List<ScheduleVO>> listSchedules(ScheduleQuery query) {
        return Result.success(courseService.listSchedules(query));
    }

    @Operation(summary = "可用场地列表")
    @GetMapping("/venues")
    public Result<List<GymVenue>> venues() {
        return Result.success(venueService.listAvailable());
    }

    @Operation(summary = "在岗教练列表", description = "下拉选择数据源：仅返回 id/账号/姓名，不含手机号等敏感信息")
    @GetMapping("/coaches")
    public Result<List<CoachVO>> coaches() {
        return Result.success(courseService.listCoaches());
    }
}
