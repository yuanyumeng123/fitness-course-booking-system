package com.jsu.gym.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jsu.gym.entity.SysOperationLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * SysOperationLog 数据访问层（MyBatis-Plus）
 *
 * @author 龙泽浩 2023400755
 */
@Mapper
public interface SysOperationLogMapper extends BaseMapper<SysOperationLog> {
}
