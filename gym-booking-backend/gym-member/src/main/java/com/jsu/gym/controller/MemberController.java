package com.jsu.gym.controller;

import com.jsu.gym.common.Result;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 会员个人数据接口
 */
@Tag(name = "10-会员个人数据")
@RestController
@RequestMapping("/api/member")
@RequiredArgsConstructor
public class MemberController {

    private final StatsService statsService;

    @Operation(summary = "我的运动统计", description = "累计预约、完成课程、签到次数、偏好完善状态")
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.success(statsService.memberStats(UserContext.userId()));
    }
}
