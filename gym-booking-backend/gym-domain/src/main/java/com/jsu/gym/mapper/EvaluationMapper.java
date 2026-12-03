package com.jsu.gym.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jsu.gym.entity.Evaluation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 服务评价 数据访问层
 *
 * @author 龙泽浩 2023400755
 */
@Mapper
public interface EvaluationMapper extends BaseMapper<Evaluation> {

    /** 全站平均评分（统计看板） */
    @Select("SELECT COALESCE(AVG(score), 0) FROM evaluation WHERE status = 1")
    Double avgScore();

    /** 教练评分（推荐因素 5 的归一化基准：满分 5 分） */
    @Select("SELECT COALESCE(AVG(score), 5) FROM evaluation WHERE coach_id = #{coachId} AND status = 1")
    Double avgScoreByCoach(@Param("coachId") Long coachId);

    /** 评分分布：1-5 星各多少条（统计可视化） */
    @Select("SELECT score AS score, COUNT(1) AS cnt FROM evaluation WHERE status = 1 "
            + "GROUP BY score ORDER BY score")
    List<Map<String, Object>> scoreDistribution();

    /** 时间范围内的评价数（利用率统计） */
    @Select("SELECT COUNT(1) FROM evaluation WHERE create_time >= #{from} AND create_time < #{to}")
    long countBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
