package com.jsu.gym.controller;

import com.jsu.gym.common.Result;
import com.jsu.gym.common.log.OperationLog;
import com.jsu.gym.dto.ChangePasswordRequest;
import com.jsu.gym.dto.LoginRequest;
import com.jsu.gym.dto.RegisterRequest;
import com.jsu.gym.dto.vo.LoginVO;
import com.jsu.gym.dto.vo.UserVO;
import com.jsu.gym.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 认证接口
 */
@Tag(name = "01-认证与账号")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "登录", description = "账号密码登录，返回 JWT 令牌与权限集合")
    @OperationLog(module = "认证", operation = "用户登录", saveParam = false)
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginRequest req) {
        return Result.success("登录成功", authService.login(req));
    }

    @Operation(summary = "会员注册", description = "自助注册会员账号，创建后为待审核状态，需管理员审核通过方可登录")
    @OperationLog(module = "认证", operation = "会员注册", saveParam = false)
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterRequest req) {
        authService.register(req);
        return Result.success("注册申请已提交，请等待管理员审核", null);
    }

    @Operation(summary = "登出")
    @OperationLog(module = "认证", operation = "用户登出", saveParam = false)
    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout();
        return Result.success();
    }

    @Operation(summary = "当前登录用户信息")
    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.success(authService.currentUser());
    }

    @Operation(summary = "修改密码")
    @OperationLog(module = "认证", operation = "修改密码", saveParam = false)
    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        authService.changePassword(req);
        return Result.success("密码修改成功，请重新登录", null);
    }
}
