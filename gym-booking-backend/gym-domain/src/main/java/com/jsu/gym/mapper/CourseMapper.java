package com.jsu.gym.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jsu.gym.entity.Course;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

/**
 * 课程 数据访问层
 *
 * @author 龙泽浩 2023400755
 */
@Mapper
public interface CourseMapper extends BaseMapper<Course> {

    /** 热度累加：预约成功 +2，评价 +1（评价回流） */
    @Update("UPDATE course SET hot_score = hot_score + #{delta} WHERE course_id = #{courseId}")
    int increaseHotScore(@Param("courseId") Long courseId, @Param("delta") int delta);

    /** 评分回流：按评分数重算平均分（评价回流更新推荐特征） */
    @Update("UPDATE course SET rating_avg = ROUND((rating_avg * rating_count + #{score}) / (rating_count + 1), 2), "
            + "rating_count = rating_count + 1, hot_score = hot_score + 1 WHERE course_id = #{courseId}")
    int applyNewRating(@Param("courseId") Long courseId, @Param("score") int score);

    /** 分类分布统计 */
    @Select("SELECT category AS category, COUNT(1) AS cnt FROM course WHERE deleted = 0 GROUP BY category")
    List<Map<String, Object>> categoryDistribution();

    /** 热度归一化基准：当前最大热度 */
    @Select("SELECT COALESCE(MAX(hot_score), 1) FROM course WHERE deleted = 0 AND status = 1")
    int maxHotScore();
}
