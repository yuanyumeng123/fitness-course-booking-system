package com.jsu.gym.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jsu.gym.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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
}
