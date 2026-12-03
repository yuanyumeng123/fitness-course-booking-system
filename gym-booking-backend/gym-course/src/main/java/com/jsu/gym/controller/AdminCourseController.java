package com.jsu.gym.controller;

import com.jsu.gym.common.Result;
import com.jsu.gym.common.log.OperationLog;
import com.jsu.gym.common.security.RequiresPerm;
import com.jsu.gym.dto.CourseSaveRequest;
import com.jsu.gym.service.CourseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 课程管理端接口（管理后台 - 课程模块）
 *
 * <p>原 AdminController 拆分而来，HTTP 路由保持不变。</p>
 */
@Tag(name = "09a-课程管理")
@RestController
@RequestMapping("/api/admin/courses")
@RequiredArgsConstructor
public class AdminCourseController {

    private final CourseService courseService;

    @Operation(summary = "新增课程")
    @OperationLog(module = "课程", operation = "新增课程")
    @RequiresPerm("course:add")
    @PostMapping
    public Result<Long> createCourse(@Valid @RequestBody CourseSaveRequest req) {
        return Result.success("课程已创建", courseService.createCourse(req));
    }

    @Operation(summary = "修改课程")
    @OperationLog(module = "课程", operation = "修改课程")
    @RequiresPerm("course:add")
    @PutMapping("/{courseId}")
    public Result<Void> updateCourse(@PathVariable Long courseId,
                                     @Valid @RequestBody CourseSaveRequest req) {
        courseService.updateCourse(courseId, req);
        return Result.success("课程已更新", null);
    }

    @Operation(summary = "上架/下架课程")
    @OperationLog(module = "课程", operation = "变更课程状态")
    @RequiresPerm("course:add")
    @PutMapping("/{courseId}/status")
    public Result<Void> changeStatus(@PathVariable Long courseId, @RequestParam Integer status) {
        courseService.changeStatus(courseId, status);
        return Result.success(status == 1 ? "课程已上架" : "课程已下架", null);
    }
}
