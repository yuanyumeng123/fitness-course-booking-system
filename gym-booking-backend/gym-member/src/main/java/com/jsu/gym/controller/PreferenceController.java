package com.jsu.gym.controller;

import com.jsu.gym.common.Result;
import com.jsu.gym.common.log.OperationLog;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.dto.PreferenceRequest;
import com.jsu.gym.dto.vo.PreferenceVO;
import com.jsu.gym.service.PreferenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 会员偏好接口：推荐算法因素 1 的特征来源
 */
@Tag(name = "06-会员偏好")
@RestController
@RequestMapping("/api/member/preference")
@RequiredArgsConstructor
public class PreferenceController {

    private final PreferenceService preferenceService;

    @Operation(summary = "查询我的健身偏好")
    @GetMapping
    public Result<PreferenceVO> get() {
        return Result.success(preferenceService.get(UserContext.userId()));
    }

    @Operation(summary = "保存我的健身偏好")
    @OperationLog(module = "偏好", operation = "保存健身偏好")
    @PutMapping
    public Result<PreferenceVO> save(@Valid @RequestBody PreferenceRequest req) {
        return Result.success("偏好已保存，推荐结果将随之更新",
                preferenceService.save(UserContext.userId(), req));
    }
}
