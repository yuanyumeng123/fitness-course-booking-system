package com.jsu.gym.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jsu.gym.entity.SysUser;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * SysUser 数据访问层（MyBatis-Plus）
 *
 * @author 龙泽浩 2023400755
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * 排他锁读取用户行（FOR UPDATE）。
     * 用途：排课冲突校验前的锚点锁 —— 先锁教练行再校验时间窗重叠，
     * 串行化同一教练的时段配置操作，封死 check-then-insert 的竞态窗口
     * （uk_coach_slot 唯一索引只能拦截完全相同的开始时间，防不住时间窗重叠）。
     *
     * @return 用户 ID；行不存在时返回 null
     */
    @Select("SELECT user_id FROM sys_user WHERE user_id = #{userId} FOR UPDATE")
    Long lockRow(@Param("userId") Long userId);

    /**
     * 注册审核拒绝：逻辑删除并记录拒绝原因与时间。
     * 使用自定义 SQL 是因为 @TableLogic 字段本身不会出现在 MyBatis-Plus 的更新语句中。
     *
     * @return 影响行数；仅当用户存在、未删除且未被拒绝过时为 1
     */
    @Update("UPDATE sys_user SET deleted = 1, reject_reason = #{reason}, reject_time = NOW() " +
            "WHERE user_id = #{userId} AND deleted = 0 AND reject_reason IS NULL")
    int rejectRegistration(@Param("userId") Long userId, @Param("reason") String reason);

    /**
     * 按用户名查询被拒绝的注册记录（绕过逻辑删除过滤，供登录时向申请人展示拒绝原因）。
     *
     * @return 被拒绝的记录；不存在时返回 null
     */
    @Select("SELECT * FROM sys_user WHERE username = #{username} " +
            "AND deleted = 1 AND reject_reason IS NOT NULL ORDER BY user_id DESC LIMIT 1")
    SysUser selectRejectedByUsername(@Param("username") String username);

    /**
     * 物理删除超过保留期的被拒绝注册记录（保留期内可申诉/查询原因）。
     *
     * @return 物理删除的用户数
     */
    @Delete("DELETE FROM sys_user WHERE deleted = 1 AND reject_time IS NOT NULL AND reject_time < #{threshold}")
    int purgeRejectedExpired(@Param("threshold") LocalDateTime threshold);

    /**
     * 清理指向已物理删除用户的 sys_user_role 孤儿关联行。
     *
     * @return 清理的关联行数
     */
    @Delete("DELETE ur FROM sys_user_role ur LEFT JOIN sys_user u ON ur.user_id = u.user_id " +
            "WHERE u.user_id IS NULL")
    int purgeOrphanUserRoles();
}
