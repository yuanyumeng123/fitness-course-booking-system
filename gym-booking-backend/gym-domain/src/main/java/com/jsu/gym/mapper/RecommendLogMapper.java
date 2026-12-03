package com.jsu.gym.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jsu.gym.entity.RecommendLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * RecommendLog 数据访问层（MyBatis-Plus）
 *
 * @author 龙泽浩 2023400755
 */
@Mapper
public interface RecommendLogMapper extends BaseMapper<RecommendLog> {
}
