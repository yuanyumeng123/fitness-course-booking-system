package com.jsu.gym.controller;

import com.jsu.gym.common.PageResult;
import com.jsu.gym.common.Result;
import com.jsu.gym.common.log.OperationLog;
import com.jsu.gym.common.security.RequiresPerm;
import com.jsu.gym.dto.vo.OperationLogVO;
import com.jsu.gym.dto.vo.RoleVO;
import com.jsu.gym.dto.vo.UserVO;
import com.jsu.gym.entity.SysPermission;
import com.jsu.gym.service.OperationLogService;
import com.jsu.gym.service.UserManageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 系统管理端接口：操作日志、用户与权限（RBAC 可视化）
 *
 * <p>原 AdminController 拆分而来，HTTP 路由保持不变。</p>
 */
@Tag(name = "09d-系统管理")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final OperationLogService operationLogService;
    private final UserManageService userManageService;

    /* ---------------- 操作日志 ---------------- */
    @Operation(summary = "操作日志查询")
    @RequiresPerm("log:view")
    @GetMapping("/logs")
    public Result<PageResult<OperationLogVO>> logs(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String resultStatus,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.success(operationLogService.pageQuery(module, username, resultStatus,
                from == null || from.isBlank() ? null : LocalDate.parse(from),
                to == null || to.isBlank() ? null : LocalDate.parse(to),
                pageNum, pageSize));
    }

    /* ---------------- 用户与权限（RBAC 可视化） ---------------- */
    @Operation(summary = "用户列表", description = "支持按关键词/用户类型/状态组合分页查询，手机号脱敏")
    @RequiresPerm("user:manage")
    @GetMapping("/users")
    public Result<PageResult<UserVO>> users(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String userType,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.success(userManageService.page(keyword, userType, status, pageNum, pageSize));
    }

    @Operation(summary = "角色与权限矩阵", description = "展示每个角色拥有的权限，与实际鉴权同源")
    @RequiresPerm("user:manage")
    @GetMapping("/roles")
    public Result<List<RoleVO>> roles() {
        return Result.success(userManageService.listRoles());
    }

    @Operation(summary = "权限字典")
    @RequiresPerm("user:manage")
    @GetMapping("/permissions")
    public Result<List<SysPermission>> permissions() {
        return Result.success(userManageService.listPermissions());
    }

    @Operation(summary = "用户类型字典")
    @RequiresPerm("user:manage")
    @GetMapping("/user-types")
    public Result<List<Map<String, Object>>> userTypes() {
        return Result.success(userManageService.userTypes());
    }

    @Operation(summary = "分配用户角色")
    @OperationLog(module = "权限", operation = "分配用户角色")
    @RequiresPerm("user:manage")
    @PutMapping("/users/{userId}/roles")
    public Result<Void> updateUserRoles(@PathVariable Long userId, @RequestBody Map<String, List<Long>> body) {
        userManageService.updateRoles(userId, body.get("roleIds"));
        return Result.success("角色已更新", null);
    }

    @Operation(summary = "启用/禁用用户")
    @OperationLog(module = "权限", operation = "变更用户状态")
    @RequiresPerm("user:manage")
    @PutMapping("/users/{userId}/status")
    public Result<Void> toggleUserStatus(@PathVariable Long userId, @RequestParam Integer status) {
        userManageService.toggleStatus(userId, status);
        return Result.success(status == 1 ? "账号已启用" : "账号已禁用", null);
    }

    @Operation(summary = "注册申请列表", description = "待审核的会员注册申请（未登录过的禁用态会员账号）")
    @RequiresPerm("user:manage")
    @GetMapping("/registrations")
    public Result<PageResult<UserVO>> registrations(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.success(userManageService.pageRegistrations(pageNum, pageSize));
    }

    @Operation(summary = "审核注册申请", description = "通过则启用账号；拒绝则逻辑删除并记录原因，保留 2 天供申诉后物理删除")
    @OperationLog(module = "权限", operation = "审核注册申请")
    @RequiresPerm("user:manage")
    @PutMapping("/users/{userId}/review")
    public Result<Void> reviewRegistration(@PathVariable Long userId,
                                           @RequestBody Map<String, String> body) {
        boolean approved = Boolean.parseBoolean(body.getOrDefault("approved", "false"));
        userManageService.reviewRegistration(userId, approved, body.get("reason"));
        return Result.success(approved ? "注册申请已通过，账号已启用" : "注册申请已拒绝", null);
    }

    @Operation(summary = "重置用户口令", description = "新口令以 BCrypt 加密存储")
    @OperationLog(module = "权限", operation = "重置用户口令")
    @RequiresPerm("user:manage")
    @PutMapping("/users/{userId}/password")
    public Result<Void> resetUserPassword(@PathVariable Long userId,
                                          @RequestBody Map<String, String> body) {
        userManageService.resetPassword(userId, body.get("newPassword"));
        return Result.success("口令已重置", null);
    }
}
