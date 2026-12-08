package com.jsu.gym.controller;

import com.jsu.gym.common.Result;
import com.jsu.gym.common.log.OperationLog;
import com.jsu.gym.common.security.RequiresPerm;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.dto.WeightConfigRequest;
import com.jsu.gym.dto.vo.MemberWeightVO;
import com.jsu.gym.dto.vo.WeightConfigVO;
import com.jsu.gym.service.WeightConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 推荐权重调优接口（管理后台 - 推荐模块）
 *
 * <p>原 AdminController 拆分而来，HTTP 路由保持不变。</p>
 */
@Tag(name = "09c-推荐权重调优")
@RestController
@RequestMapping("/api/admin/recommend/weights")
@RequiredArgsConstructor
public class AdminWeightController {

    private final WeightConfigService weightConfigService;

    @Operation(summary = "推荐权重配置列表", description = "版本化保留历史，支持对比与回滚")
    @RequiresPerm("recommend:adjust")
    @GetMapping
    public Result<List<WeightConfigVO>> weights() {
        return Result.success(weightConfigService.listAll());
    }

    @Operation(summary = "会员个性化权重列表", description = "注册问卷推导的每位会员专属权重，五项之和恒为 1.00")
    @RequiresPerm("recommend:adjust")
    @GetMapping("/members")
    public Result<List<MemberWeightVO>> memberWeights() {
        return Result.success(weightConfigService.listMemberWeights());
    }

    @Operation(summary = "新增推荐权重配置", description = "五项权重之和必须为 1.0")
    @OperationLog(module = "推荐", operation = "新增权重配置")
    @RequiresPerm("recommend:adjust")
    @PostMapping
    public Result<WeightConfigVO> saveWeights(@Valid @RequestBody WeightConfigRequest req) {
        return Result.success("权重配置已保存", weightConfigService.save(req, UserContext.userId()));
    }

    @Operation(summary = "切换生效的权重版本")
    @OperationLog(module = "推荐", operation = "切换权重版本")
    @RequiresPerm("recommend:adjust")
    @PostMapping("/{configId}/activate")
    public Result<Void> activateWeights(@PathVariable Long configId) {
        weightConfigService.activate(configId);
        return Result.success("权重版本已生效", null);
    }
}
