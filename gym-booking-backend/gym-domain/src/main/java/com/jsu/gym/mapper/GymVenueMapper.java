package com.jsu.gym.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jsu.gym.entity.GymVenue;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * GymVenue 数据访问层（MyBatis-Plus）
 *
 * @author 龙泽浩 2023400755
 */
@Mapper
public interface GymVenueMapper extends BaseMapper<GymVenue> {

    /**
     * 排他锁读取场地行（FOR UPDATE）。
     * 用途：排课冲突校验前的锚点锁 —— 与教练行锁配合（先教练后场地的固定加锁顺序），
     * 串行化同一场地的时段配置操作，封死 check-then-insert 的竞态窗口。
     *
     * @return 场地 ID；行不存在时返回 null
     */
    @Select("SELECT venue_id FROM gym_venue WHERE venue_id = #{venueId} FOR UPDATE")
    Long lockRow(@Param("venueId") Long venueId);
}
