package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jsu.gym.common.BusinessException;
import com.jsu.gym.common.CacheHelper;
import com.jsu.gym.common.PageResult;
import com.jsu.gym.common.RedisKeys;
import com.jsu.gym.common.ResultCode;
import com.jsu.gym.common.enums.UserType;
import com.jsu.gym.common.security.PasswordUtil;
import com.jsu.gym.dto.vo.RoleVO;
import com.jsu.gym.dto.vo.UserVO;
import com.jsu.gym.entity.SysPermission;
import com.jsu.gym.entity.SysRole;
import com.jsu.gym.entity.SysRolePermission;
import com.jsu.gym.entity.SysUser;
import com.jsu.gym.entity.SysUserRole;
import com.jsu.gym.mapper.SysPermissionMapper;
import com.jsu.gym.mapper.SysRoleMapper;
import com.jsu.gym.mapper.SysRolePermissionMapper;
import com.jsu.gym.mapper.SysUserMapper;
import com.jsu.gym.mapper.SysUserRoleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户与权限管理：列表查询、角色分配、启停用、口令重置。
 * 与身份认证共用同一套 RBAC 表（sys_user / sys_role / sys_permission 及关联表），
 * 保证前端展示的权限与后端实际鉴权同源，不存在两套定义。
 *
 * @author 龙泽浩 2023400755
 */
@Service
@RequiredArgsConstructor
public class UserManageService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final CacheHelper cacheHelper;

    /* ---------------- 用户列表 ---------------- */
    public PageResult<UserVO> page(String keyword, String userType, Integer status,
                                   int pageNum, int pageSize) {
        LambdaQueryWrapper<SysUser> w = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            w.and(q -> q.like(SysUser::getUsername, keyword)
                    .or().like(SysUser::getRealName, keyword));
        }
        if (userType != null && !userType.isBlank()) {
            w.eq(SysUser::getUserType, userType);
        }
        if (status != null) {
            w.eq(SysUser::getStatus, status);
        }
        w.orderByAsc(SysUser::getUserId);
        Page<SysUser> page = userMapper.selectPage(new Page<>(pageNum, pageSize), w);

        // 一次性把角色与权限查出来，避免逐行查询造成 N+1
        List<Long> ids = page.getRecords().stream().map(SysUser::getUserId).toList();
        Map<Long, List<SysUserRole>> userRoleMap = new HashMap<>();
        Map<Long, SysRole> roleCache = new HashMap<>();
        Map<Long, Set<String>> permsByRole = new HashMap<>();

        if (!ids.isEmpty()) {
            List<SysUserRole> urs = userRoleMapper.selectList(
                    new LambdaQueryWrapper<SysUserRole>().in(SysUserRole::getUserId, ids));
            userRoleMap = urs.stream().collect(Collectors.groupingBy(SysUserRole::getUserId));

            Set<Long> roleIds = urs.stream().map(SysUserRole::getRoleId).collect(Collectors.toSet());
            if (!roleIds.isEmpty()) {
                for (SysRole r : roleMapper.selectBatchIds(roleIds)) {
                    roleCache.put(r.getRoleId(), r);
                }
                List<SysRolePermission> rps = rolePermissionMapper.selectList(
                        new LambdaQueryWrapper<SysRolePermission>().in(SysRolePermission::getRoleId, roleIds));
                Set<Long> permIds = rps.stream().map(SysRolePermission::getPermissionId).collect(Collectors.toSet());
                Map<Long, String> permCode = new HashMap<>();
                if (!permIds.isEmpty()) {
                    for (SysPermission p : permissionMapper.selectBatchIds(permIds)) {
                        permCode.put(p.getPermissionId(), p.getPermCode());
                    }
                }
                for (SysRolePermission rp : rps) {
                    String code = permCode.get(rp.getPermissionId());
                    if (code != null) {
                        permsByRole.computeIfAbsent(rp.getRoleId(), k -> new LinkedHashSet<>()).add(code);
                    }
                }
            }
        }

        final Map<Long, List<SysUserRole>> urm = userRoleMap;
        final Map<Long, SysRole> rc = roleCache;
        final Map<Long, Set<String>> pbr = permsByRole;

        return PageResult.of(page, u -> toVO(u, urm.getOrDefault(u.getUserId(), Collections.emptyList()),
                rc, pbr));
    }

    private UserVO toVO(SysUser u, List<SysUserRole> urs, Map<Long, SysRole> roleCache,
                        Map<Long, Set<String>> permsByRole) {
        UserVO vo = new UserVO();
        vo.setUserId(u.getUserId());
        vo.setUsername(u.getUsername());
        vo.setRealName(u.getRealName());
        vo.setMaskedPhone(maskPhone(u.getPhone()));
        vo.setUserType(u.getUserType());
        vo.setUserTypeLabel(UserType.labelOf(u.getUserType()));
        vo.setStatus(u.getStatus());
        vo.setStatusLabel(u.getStatus() != null && u.getStatus() == 1 ? "启用" : "禁用");
        vo.setLastLogin(u.getLastLogin());
        vo.setCreateTime(u.getCreateTime());

        List<String> codes = new ArrayList<>();
        List<String> names = new ArrayList<>();
        Set<String> perms = new LinkedHashSet<>();
        for (SysUserRole ur : urs) {
            SysRole r = roleCache.get(ur.getRoleId());
            if (r == null) {
                continue;
            }
            codes.add(r.getRoleCode());
            names.add(r.getRoleName());
            perms.addAll(permsByRole.getOrDefault(r.getRoleId(), Collections.emptySet()));
        }
        vo.setRoles(codes);
        vo.setRoleNames(names);
        vo.setPermissions(new ArrayList<>(perms));
        return vo;
    }

    /** 手机号脱敏：仅保留前 3 位与后 4 位，符合最小必要原则 */
    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        if (phone.contains("*")) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /* ---------------- 角色与权限矩阵 ---------------- */
    public List<RoleVO> listRoles() {
        List<SysRole> roles = roleMapper.selectList(
                new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getRoleId));
        List<SysPermission> allPerms = permissionMapper.selectList(null);
        Map<Long, SysPermission> permById = allPerms.stream()
                .collect(Collectors.toMap(SysPermission::getPermissionId, p -> p, (a, b) -> a));

        List<SysRolePermission> rps = rolePermissionMapper.selectList(null);
        Map<Long, List<SysRolePermission>> byRole = rps.stream()
                .collect(Collectors.groupingBy(SysRolePermission::getRoleId));

        List<SysUserRole> userRoles = userRoleMapper.selectList(null);
        Map<Long, Long> userCount = userRoles.stream()
                .collect(Collectors.groupingBy(SysUserRole::getRoleId, Collectors.counting()));

        List<RoleVO> out = new ArrayList<>();
        for (SysRole r : roles) {
            RoleVO vo = new RoleVO();
            vo.setRoleId(r.getRoleId());
            vo.setRoleCode(r.getRoleCode());
            vo.setRoleName(r.getRoleName());
            vo.setDescription(r.getDescription());
            vo.setStatus(r.getStatus());
            vo.setUserCount(userCount.getOrDefault(r.getRoleId(), 0L).intValue());

            List<String> codes = new ArrayList<>();
            List<String> names = new ArrayList<>();
            for (SysRolePermission rp : byRole.getOrDefault(r.getRoleId(), Collections.emptyList())) {
                SysPermission p = permById.get(rp.getPermissionId());
                if (p != null) {
                    codes.add(p.getPermCode());
                    names.add(p.getPermName());
                }
            }
            vo.setPermissions(codes);
            vo.setPermissionNames(names);
            out.add(vo);
        }
        return out;
    }

    /** 全部权限字典（供分配角色时展示，按权限类型分组由前端处理） */
    public List<SysPermission> listPermissions() {
        return permissionMapper.selectList(
                new LambdaQueryWrapper<SysPermission>().orderByAsc(SysPermission::getSort));
    }

    /* ---------------- 注册审核 ---------------- */

    /** 待审核注册申请列表：MEMBER 类型、禁用态且从未登录过（排除管理员手工禁用的普通用户） */
    public PageResult<UserVO> pageRegistrations(int pageNum, int pageSize) {
        LambdaQueryWrapper<SysUser> w = new LambdaQueryWrapper<>();
        w.eq(SysUser::getUserType, UserType.MEMBER.name())
                .eq(SysUser::getStatus, 0)
                .isNull(SysUser::getLastLogin)
                .orderByAsc(SysUser::getUserId);
        Page<SysUser> page = userMapper.selectPage(new Page<>(pageNum, pageSize), w);
        List<Long> ids = page.getRecords().stream().map(SysUser::getUserId).toList();
        Map<Long, List<SysUserRole>> urm = ids.isEmpty() ? Map.of() : userRoleMapper.selectList(
                        new LambdaQueryWrapper<SysUserRole>().in(SysUserRole::getUserId, ids)).stream()
                .collect(Collectors.groupingBy(SysUserRole::getUserId));
        return PageResult.of(page, u -> toVO(u, urm.getOrDefault(u.getUserId(), Collections.emptyList()),
                Map.of(), Map.of()));
    }

    /** 审核注册申请：通过 → 启用账号；拒绝 → 逻辑删除并记录原因（保留 2 天后由定时任务物理删除） */
    @Transactional(rollbackFor = Exception.class)
    public void reviewRegistration(Long userId, boolean approved, String reason) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        if (user.getRejectReason() != null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "该注册申请已被拒绝，请勿重复审核");
        }
        if (!UserType.MEMBER.name().equals(user.getUserType())
                || user.getStatus() == null || user.getStatus() != 0
                || user.getLastLogin() != null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "该用户不是待审核的注册申请");
        }
        if (approved) {
            SysUser upd = new SysUser();
            upd.setUserId(userId);
            upd.setStatus(1);
            userMapper.updateById(upd);
            return;
        }
        if (reason == null || reason.isBlank()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "拒绝原因不能为空");
        }
        userMapper.rejectRegistration(userId, reason.trim());
        // 拒绝时清除可能存在的登录令牌，保证账号立即不可用
        cacheHelper.delete(RedisKeys.loginToken(userId));
    }

    /* ---------------- 变更操作 ---------------- */
    @Transactional(rollbackFor = Exception.class)
    public void updateRoles(Long userId, List<Long> roleIds) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        if (roleIds == null || roleIds.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请至少分配一个角色");
        }
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        Set<Long> distinct = new LinkedHashSet<>(roleIds);
        for (Long rid : distinct) {
            SysUserRole ur = new SysUserRole();
            ur.setUserId(userId);
            ur.setRoleId(rid);
            userRoleMapper.insert(ur);
        }
        // 角色变更会影响权限范围，清除令牌强制重新登录后生效
        cacheHelper.delete(RedisKeys.loginToken(userId));
    }

    @Transactional(rollbackFor = Exception.class)
    public void toggleStatus(Long userId, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "状态取值只能是 0（禁用）或 1（启用）");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        SysUser upd = new SysUser();
        upd.setUserId(userId);
        upd.setStatus(status);
        userMapper.updateById(upd);
        // 禁用账号时清除其登录令牌，使在线会话立即失效（配合拦截器的 Redis 登录态校验）
        if (status == 0) {
            cacheHelper.delete(RedisKeys.loginToken(userId));
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long userId, String newPassword) {
        if (newPassword == null || newPassword.length() < 8) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "新口令长度至少 8 位");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        if (!PasswordUtil.isStrengthEnough(newPassword)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "新口令强度不足，建议同时包含字母与数字");
        }
        SysUser upd = new SysUser();
        upd.setUserId(userId);
        upd.setPassword(PasswordUtil.encode(newPassword));
        userMapper.updateById(upd);
    }

    /** 用户类型字典（前端下拉用） */
    public List<Map<String, Object>> userTypes() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (UserType t : UserType.values()) {
            Map<String, Object> m = new HashMap<>();
            m.put("value", t.name());
            m.put("label", t.getLabel());
            out.add(m);
        }
        return out;
    }
}
