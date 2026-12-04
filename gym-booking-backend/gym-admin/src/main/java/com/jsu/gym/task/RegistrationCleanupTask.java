package com.jsu.gym.task;

import com.jsu.gym.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 注册审核保留期清理任务。
 *
 * <p>被拒绝的注册申请先做逻辑删除并记录拒绝原因（保留期内申请人可登录查看原因并申诉），
 * 超过 {@code AuthService.REGISTER_RETENTION_DAYS} 天保留期后由本任务物理删除，
 * 同时清理 sys_user_role 中的孤儿关联行。</p>
 *
 * @author 龙泽浩 2023400755
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RegistrationCleanupTask {

    /** 保留期天数（与登录提示口径一致） */
    private static final int RETENTION_DAYS = 2;

    private final SysUserMapper userMapper;

    /** 每天凌晨 3 点执行：物理删除超过保留期的被拒注册记录 */
    @Scheduled(cron = "0 0 3 * * ?", zone = "Asia/Shanghai")
    public void purgeExpiredRejections() {
        LocalDateTime threshold = LocalDateTime.now().minusDays(RETENTION_DAYS);
        int users = userMapper.purgeRejectedExpired(threshold);
        if (users == 0) {
            return;
        }
        int orphans = userMapper.purgeOrphanUserRoles();
        log.info("注册保留期清理：物理删除被拒注册 {} 个（保留期 {} 天），清理孤儿角色关联 {} 行",
                users, RETENTION_DAYS, orphans);
    }
}
