package com.jsu.gym.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jsu.gym.entity.LearningRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * LearningRecord 数据访问层（MyBatis-Plus）
 *
 * @author 龙泽浩 2023400755
 */
@Mapper
public interface LearningRecordMapper extends BaseMapper<LearningRecord> {
}
