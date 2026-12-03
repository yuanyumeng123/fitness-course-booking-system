package com.jsu.gym.controller;

import com.jsu.gym.common.PageResult;
import com.jsu.gym.common.Result;
import com.jsu.gym.common.log.OperationLog;
import com.jsu.gym.common.security.RequiresPerm;
import com.jsu.gym.dto.BookingAuditRequest;
import com.jsu.gym.dto.BookingCreateRequest;
import com.jsu.gym.dto.BookingQuery;
import com.jsu.gym.dto.vo.BookingVO;
import com.jsu.gym.dto.vo.ConflictCheckVO;
import com.jsu.gym.service.BookingService;
import com.jsu.gym.service.ScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 预约接口：申请 → 冲突校验 → 审核 → 取消
 */
@Tag(name = "03-预约管理")
@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;
    private final ScheduleService scheduleService;

    @Operation(summary = "发起预约申请", description = "内部执行 R1-R7 冲突校验，通过后原子占用名额")
    @OperationLog(module = "预约", operation = "发起预约")
    @RequiresPerm("booking:create")
    @PostMapping
    public Result<BookingVO> create(@Valid @RequestBody BookingCreateRequest req) {
        return Result.success("预约申请已提交，等待教练审核", bookingService.create(req));
    }

    @Operation(summary = "我的预约列表", description = "支持状态/时间范围/单号组合分页查询")
    @GetMapping("/my")
    public Result<PageResult<BookingVO>> myBookings(BookingQuery query) {
        return Result.success(bookingService.myBookings(query));
    }

    @Operation(summary = "预约详情")
    @GetMapping("/{bookingId}")
    public Result<BookingVO> detail(@PathVariable Long bookingId) {
        return Result.success(bookingService.detail(bookingId));
    }

    @Operation(summary = "取消预约", description = "释放名额，状态流转受状态机约束")
    @OperationLog(module = "预约", operation = "取消预约")
    @PostMapping("/{bookingId}/cancel")
    public Result<Void> cancel(@PathVariable Long bookingId,
                               @RequestParam(required = false) String reason) {
        bookingService.cancel(bookingId, reason);
        return Result.success("已取消预约", null);
    }

    @Operation(summary = "预约管理列表", description = "教练查看本人课程预约，管理员查看全部")
    @RequiresPerm({"booking:audit", "booking:manage"})
    @GetMapping("/manage")
    public Result<PageResult<BookingVO>> manage(BookingQuery query) {
        return Result.success(bookingService.pageQuery(query));
    }

    @Operation(summary = "审核预约申请", description = "教练确认或驳回；驳回自动释放名额")
    @OperationLog(module = "预约", operation = "审核预约")
    @RequiresPerm("booking:audit")
    @PostMapping("/audit")
    public Result<Void> audit(@Valid @RequestBody BookingAuditRequest req) {
        bookingService.audit(req);
        return Result.success(Boolean.TRUE.equals(req.getApproved()) ? "已确认预约" : "已驳回预约", null);
    }

    @Operation(summary = "预约前冲突预检")
    @GetMapping("/precheck/{scheduleId}")
    public Result<ConflictCheckVO> precheck(@PathVariable Long scheduleId) {
        return Result.success(scheduleService.preCheck(scheduleId,
                com.jsu.gym.common.security.UserContext.userId()));
    }
}
