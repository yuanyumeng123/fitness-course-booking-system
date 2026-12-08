package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jsu.gym.common.BusinessException;
import com.jsu.gym.common.CacheHelper;
import com.jsu.gym.common.RedisKeys;
import com.jsu.gym.common.ResultCode;
import com.jsu.gym.common.enums.UserType;
import com.jsu.gym.common.security.*;
import com.jsu.gym.dto.ChangePasswordRequest;
import com.jsu.gym.dto.LoginRequest;
import com.jsu.gym.dto.QuestionnaireRequest;
import com.jsu.gym.dto.RegisterRequest;
import com.jsu.gym.dto.vo.LoginVO;
import com.jsu.gym.dto.vo.UserVO;
import com.jsu.gym.entity.*;
import com.jsu.gym.mapper.*;
import com.jsu.gym.util.QuestionnaireSupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 认证与账号服务：登录、登出、当前用户、修改密码
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    /** 连续登录失败达阈值后临时锁定账号（按用户名计数，防范在线口令爆破） */
    private static final int MAX_LOGIN_FAILS = 5;
    private static final Duration LOGIN_FAIL_WINDOW = Duration.ofMinutes(15);

    /** 注册被拒后的保留期（天数）：保留期内可登录查看拒绝原因并申诉，到期由定时任务物理删除 */
    public static final int REGISTER_RETENTION_DAYS = 2;

    /**
     * Redis 降级期间的进程内登录失败计数兜底。
     * 没有它，降级窗口内 increment 恒返回 -1、计数恒为 0，爆破防护会完全失效；
     * 代价是仅进程级有效（重启清零、多实例不共享），作为降级期兜底可接受。
     * key: username, value: 窗口内的失败时间戳集合
     */
    private final Map<String, ArrayDeque<Long>> localFailTimes = new ConcurrentHashMap<>();

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final JwtUtil jwtUtil;
    private final CacheHelper cacheHelper;
    private final MemberPreferenceMapper preferenceMapper;
    private final QuestionnaireAnswerMapper questionnaireAnswerMapper;

    /** 登录：失败锁定检查 → 校验密码 → 装配权限 → 签发 JWT → 写入 Redis（支持主动失效） */
    public LoginVO login(LoginRequest req) {
        // 连续失败达阈值后临时锁定；Redis 正常时计数在缓存中，降级时退回进程内计数
        String failKey = RedisKeys.loginFail(req.getUsername());
        if (failCount(failKey) >= MAX_LOGIN_FAILS) {
            throw new BusinessException(ResultCode.ACCOUNT_LOCKED,
                    "登录失败次数过多，账号已临时锁定，请 " + LOGIN_FAIL_WINDOW.toMinutes() + " 分钟后重试");
        }
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, req.getUsername()));
        if (user == null) {
            // 账号不存在：若为被拒绝的注册申请（保留期内），校验口令通过后告知拒绝原因便于申诉
            SysUser rejected = userMapper.selectRejectedByUsername(req.getUsername());
            if (rejected != null && PasswordUtil.matches(req.getPassword(), rejected.getPassword())) {
                LocalDateTime deadline = rejected.getRejectTime() == null ? null
                        : rejected.getRejectTime().plusDays(REGISTER_RETENTION_DAYS);
                String msg = "注册申请已被拒绝：" + rejected.getRejectReason()
                        + (deadline == null ? "" : "（如有异议请在 " + deadline.toLocalDate() + " 前联系管理员申诉）");
                throw new BusinessException(ResultCode.REGISTER_REJECTED, msg);
            }
            recordFail(failKey);
            throw new BusinessException(ResultCode.LOGIN_FAILED);
        }
        if (!PasswordUtil.matches(req.getPassword(), user.getPassword())) {
            recordFail(failKey);
            throw new BusinessException(ResultCode.LOGIN_FAILED);
        }
        // 登录成功，清除失败计数（含降级期的进程内计数）
        clearFails(failKey);
        if (user.getStatus() == null || user.getStatus() != 1) {
            // 从未登录过的禁用账号视为待审核的注册申请
            if (user.getLastLogin() == null) {
                // status=0 同时覆盖"待审核注册"与"管理员手工禁用"，且无独立字段可区分，提示需两者兼顾
                throw new BusinessException(ResultCode.REGISTER_PENDING,
                        "账号正在等待管理员审核或已被禁用，请联系管理员确认");
            }
            throw new BusinessException(ResultCode.ACCOUNT_DISABLED);
        }

        LoginUser lu = buildLoginUser(user);
        String token = jwtUtil.issue(lu);
        // 令牌写入缓存，支持登出后立即失效；Redis 不可用时自动降级（仅依赖 JWT 自身有效期）
        cacheHelper.set(RedisKeys.loginToken(user.getUserId()), token,
                Duration.ofMinutes(jwtUtil.getExpireMinutes()));

        SysUser upd = new SysUser();
        upd.setUserId(user.getUserId());
        upd.setLastLogin(LocalDateTime.now());
        userMapper.updateById(upd);
        log.info("用户登录成功: {} ({})", user.getUsername(), user.getUserType());

        LoginVO vo = new LoginVO();
        vo.setToken(token);
        vo.setExpiresIn(jwtUtil.getExpireMinutes() * 60);
        vo.setUser(toUserVO(user, lu));
        return vo;
    }

    /**
     * 会员自助注册：创建待审核账号（status=0）并绑定会员角色，管理员审核通过后方可登录。
     * 同名账号若处于被拒保留期，唯一键约束会拒绝重复注册（前端提示账号已存在）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void register(RegisterRequest req) {
        if (!PasswordUtil.isStrengthEnough(req.getPassword())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "密码强度不足：需 8-32 位且同时包含字母与数字");
        }
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, req.getUsername().trim()));
        if (exists != null && exists > 0) {
            throw new BusinessException(ResultCode.DATA_DUPLICATED, "该账号已被占用");
        }
        // 活跃账号查不到但处于被拒保留期的账号仍占用唯一键，提前给出可理解的提示
        if (userMapper.selectRejectedByUsername(req.getUsername().trim()) != null) {
            throw new BusinessException(ResultCode.DATA_DUPLICATED,
                    "该账号已被占用（可能存在被拒绝的历史注册申请，如有异议请联系管理员申诉）");
        }
        SysRole memberRole = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, "MEMBER"));
        if (memberRole == null) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "会员角色未初始化，请联系管理员");
        }
        SysUser user = new SysUser();
        user.setUsername(req.getUsername().trim());
        user.setPassword(PasswordUtil.encode(req.getPassword()));
        user.setRealName(req.getRealName().trim());
        user.setPhone(req.getPhone());
        user.setUserType(UserType.MEMBER.name());
        user.setStatus(0);
        user.setGender(0);
        userMapper.insert(user);

        SysUserRole ur = new SysUserRole();
        ur.setUserId(user.getUserId());
        ur.setRoleId(memberRole.getRoleId());
        userRoleMapper.insert(ur);

        // 注册问卷：写入偏好表（推荐特征）+ 问卷答案表（原始答案，统计分析）
        QuestionnaireRequest q = req.getQuestionnaire();
        if (q != null) {
            MemberPreference pref = new MemberPreference();
            pref.setMemberId(user.getUserId());
            QuestionnaireSupport.applyToPreference(pref, q);
            // 根据问卷推导会员个性化推荐权重（管理端可查看，推荐时优先使用）
            QuestionnaireSupport.PersonalWeight pw = QuestionnaireSupport.deriveWeights(q);
            pref.setPersonalWPreference(pw.preference());
            pref.setPersonalWBehavior(pw.behavior());
            pref.setPersonalWTime(pw.time());
            pref.setPersonalWHot(pw.hot());
            pref.setPersonalWCoach(pw.coach());
            preferenceMapper.insert(pref);
            List<QuestionnaireAnswer> answers = QuestionnaireSupport.buildAnswers(user.getUserId(), q);
            for (QuestionnaireAnswer answer : answers) {
                questionnaireAnswerMapper.insert(answer);
            }
        }
        log.info("新会员注册申请: {}，问卷={}", user.getUsername(), q != null ? "已提交" : "未提交");
    }

    public void logout() {
        LoginUser lu = UserContext.get();
        if (lu != null) {
            cacheHelper.delete(RedisKeys.loginToken(lu.getUserId()));
        }
    }

    public UserVO currentUser() {
        LoginUser lu = UserContext.mustGet();
        SysUser user = userMapper.selectById(lu.getUserId());
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return toUserVO(user, lu);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changePassword(ChangePasswordRequest req) {
        LoginUser lu = UserContext.mustGet();
        SysUser user = userMapper.selectById(lu.getUserId());
        if (user == null || !PasswordUtil.matches(req.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.LOGIN_FAILED, "原密码不正确");
        }
        if (req.getNewPassword().equals(req.getOldPassword())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "新密码不能与原密码相同");
        }
        // 与管理端重置口令保持同一强度标准（8-32 位且同时包含字母与数字）
        if (!PasswordUtil.isStrengthEnough(req.getNewPassword())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "新密码强度不足：需 8-32 位且同时包含字母与数字");
        }
        SysUser upd = new SysUser();
        upd.setUserId(user.getUserId());
        upd.setPassword(PasswordUtil.encode(req.getNewPassword()));
        userMapper.updateById(upd);
        cacheHelper.delete(RedisKeys.loginToken(user.getUserId()));
        log.info("用户修改密码: {}", user.getUsername());
    }

    /** 装配登录态：角色编码 + 权限编码（超管拥有全部权限） */
    public LoginUser buildLoginUser(SysUser user) {
        LoginUser lu = new LoginUser();
        lu.setUserId(user.getUserId());
        lu.setUsername(user.getUsername());
        lu.setRealName(user.getRealName());
        lu.setUserType(user.getUserType());

        List<SysUserRole> urs = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getUserId, user.getUserId()));
        Set<Long> roleIds = urs.stream().map(SysUserRole::getRoleId).collect(Collectors.toSet());
        Set<String> roles = new HashSet<>();
        Set<String> perms = new HashSet<>();
        if (!roleIds.isEmpty()) {
            for (SysRole r : roleMapper.selectBatchIds(roleIds)) {
                roles.add(r.getRoleCode());
            }
            List<SysRolePermission> rps = rolePermissionMapper.selectList(
                    new LambdaQueryWrapper<SysRolePermission>().in(SysRolePermission::getRoleId, roleIds));
            Set<Long> permIds = rps.stream().map(SysRolePermission::getPermissionId)
                    .collect(Collectors.toSet());
            if (!permIds.isEmpty()) {
                for (SysPermission p : permissionMapper.selectBatchIds(permIds)) {
                    perms.add(p.getPermCode());
                }
            }
        }
        lu.setRoles(roles);
        lu.setPermissions(perms);
        return lu;
    }

    /** 读取当前失败计数（Redis 正常时读缓存；降级时读进程内兜底计数） */
    private int failCount(String key) {
        Object v = cacheHelper.get(key);
        if (v instanceof Number n) {
            return n.intValue();
        }
        if (!cacheHelper.isAvailable()) {
            ArrayDeque<Long> dq = localFailTimes.get(key);
            if (dq == null) {
                return 0;
            }
            synchronized (dq) {
                pruneExpired(dq);
                return dq.size();
            }
        }
        return 0;
    }

    /** 记录一次失败：优先写 Redis；Redis 不可用（increment 返回 -1）时退回进程内计数 */
    private void recordFail(String key) {
        long n = cacheHelper.increment(key, LOGIN_FAIL_WINDOW);
        if (n < 0) {
            long now = System.currentTimeMillis();
            ArrayDeque<Long> dq = localFailTimes.computeIfAbsent(key, k -> new ArrayDeque<>());
            synchronized (dq) {
                pruneExpired(dq);
                dq.addLast(now);
            }
        }
    }

    /** 清除失败计数（登录成功时调用，含降级期的进程内计数） */
    private void clearFails(String key) {
        cacheHelper.delete(key);
        localFailTimes.remove(key);
    }

    /** 移除滑动窗口之外的过期失败时间戳 */
    private void pruneExpired(ArrayDeque<Long> dq) {
        long threshold = System.currentTimeMillis() - LOGIN_FAIL_WINDOW.toMillis();
        while (!dq.isEmpty() && dq.peekFirst() < threshold) {
            dq.pollFirst();
        }
    }

    public UserVO toUserVO(SysUser user, LoginUser lu) {
        UserVO vo = new UserVO();
        vo.setUserId(user.getUserId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setMaskedPhone(DataMaskUtil.maskPhone(user.getPhone()));
        vo.setUserType(user.getUserType());
        vo.setRoles(new ArrayList<>(lu.getRoles()));
        vo.setPermissions(new ArrayList<>(lu.getPermissions()));
        return vo;
    }
}
