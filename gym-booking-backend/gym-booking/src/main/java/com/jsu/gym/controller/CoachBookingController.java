package com.jsu.gym.controller;

import com.jsu.gym.common.Result;
import com.jsu.gym.common.security.RequiresPerm;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 教练端预约审核辅助接口（预约模块）
 *
 * <p>原 CoachController 拆分而来，HTTP 路由保持不变。</p>
 */
@Tag(name = "08c-待审预约")
@RestController
@RequestMapping("/api/coach/pending-count")
@RequiredArgsConstructor
public class CoachBookingController {

    private final BookingService bookingService;

    @Operation(summary = "待审核预约数量")
    @RequiresPerm("booking:audit")
    @GetMapping
    public Result<Integer> pendingCount() {
        return Result.success(bookingService.pendingCount(UserContext.userId()));
    }
}
