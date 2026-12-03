package com.jsu.gym.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jsu.gym.entity.CourseSchedule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 课程时段 数据访问层
 * 关键设计：名额扣减采用「条件更新 + 乐观锁」，数据库层面保证并发下不超订
 *
 * @author 龙泽浩 2023400755
 */
@Mapper
public interface CourseScheduleMapper extends BaseMapper<CourseSchedule> {

    /**
     * 原子占用名额：仅当剩余名额 > 0 且时段开放时更新成功
     *
     * @return 影响行数，0 表示名额已满（并发抢占失败）
     */
    @Update("UPDATE course_schedule SET booked_count = booked_count + 1, version = version + 1 "
            + "WHERE schedule_id = #{scheduleId} AND status = 1 AND booked_count < capacity")
    int increaseBookedCount(@Param("scheduleId") Long scheduleId);

    /** 释放名额（取消/驳回时调用） */
    @Update("UPDATE course_schedule SET booked_count = CASE WHEN booked_count > 0 "
            + "THEN booked_count - 1 ELSE 0 END, version = version + 1 WHERE schedule_id = #{scheduleId}")
    int decreaseBookedCount(@Param("scheduleId") Long scheduleId);

    /** 场地冲突检测 R1：同一场地在时间窗内是否已有开放时段 */
    @Select("SELECT COUNT(1) FROM course_schedule WHERE venue_id = #{venueId} AND status <> 0 "
            + "AND start_time < #{endTime} AND end_time > #{startTime} "
            + "AND (#{excludeId} IS NULL OR schedule_id <> #{excludeId})")
    int countVenueOverlap(@Param("venueId") Long venueId,
                          @Param("startTime") LocalDateTime startTime,
                          @Param("endTime") LocalDateTime endTime,
                          @Param("excludeId") Long excludeId);

    /** 教练冲突检测 R2：同一教练在时间窗内是否已有其他课程 */
    @Select("SELECT COUNT(1) FROM course_schedule WHERE coach_id = #{coachId} AND status <> 0 "
            + "AND start_time < #{endTime} AND end_time > #{startTime} "
            + "AND (#{excludeId} IS NULL OR schedule_id <> #{excludeId})")
    int countCoachOverlap(@Param("coachId") Long coachId,
                          @Param("startTime") LocalDateTime startTime,
                          @Param("endTime") LocalDateTime endTime,
                          @Param("excludeId") Long excludeId);

    /** 利用率统计：按课程维度 */
    @Select("SELECT c.course_id AS targetId, c.course_name AS targetName, "
            + "COUNT(s.schedule_id) AS scheduleCount, "
            + "COALESCE(SUM(s.capacity),0) AS capacityTotal, "
            + "COALESCE(SUM(s.booked_count),0) AS bookedTotal "
            + "FROM course_schedule s JOIN course c ON c.course_id = s.course_id "
            + "WHERE s.start_time >= #{from} AND s.start_time < #{to} "
            + "GROUP BY c.course_id, c.course_name ORDER BY bookedTotal DESC")
    List<Map<String, Object>> utilizationByCourse(@Param("from") LocalDateTime from,
                                                 @Param("to") LocalDateTime to);

    /** 利用率统计：按教练维度 */
    @Select("SELECT s.coach_id AS targetId, u.real_name AS targetName, "
            + "COUNT(s.schedule_id) AS scheduleCount, "
            + "COALESCE(SUM(s.capacity),0) AS capacityTotal, "
            + "COALESCE(SUM(s.booked_count),0) AS bookedTotal "
            + "FROM course_schedule s LEFT JOIN sys_user u ON u.user_id = s.coach_id "
            + "WHERE s.start_time >= #{from} AND s.start_time < #{to} "
            + "GROUP BY s.coach_id, u.real_name ORDER BY bookedTotal DESC")
    List<Map<String, Object>> utilizationByCoach(@Param("from") LocalDateTime from,
                                                @Param("to") LocalDateTime to);

    /** 利用率统计：按场地维度 */
    @Select("SELECT s.venue_id AS targetId, v.venue_name AS targetName, "
            + "COUNT(s.schedule_id) AS scheduleCount, "
            + "COALESCE(SUM(s.capacity),0) AS capacityTotal, "
            + "COALESCE(SUM(s.booked_count),0) AS bookedTotal "
            + "FROM course_schedule s LEFT JOIN gym_venue v ON v.venue_id = s.venue_id "
            + "WHERE s.start_time >= #{from} AND s.start_time < #{to} "
            + "GROUP BY s.venue_id, v.venue_name ORDER BY bookedTotal DESC")
    List<Map<String, Object>> utilizationByVenue(@Param("from") LocalDateTime from,
                                                @Param("to") LocalDateTime to);

    /** 候选时段：未来 N 天、开放、尚有余量的时段（推荐候选集来源） */
    @Select("SELECT s.* FROM course_schedule s JOIN course c ON c.course_id = s.course_id "
            + "WHERE s.status = 1 AND c.status = 1 AND c.deleted = 0 "
            + "AND s.start_time >= #{from} AND s.start_time < #{to} "
            + "AND s.booked_count < s.capacity ORDER BY s.start_time")
    List<CourseSchedule> selectCandidates(@Param("from") LocalDateTime from,
                                         @Param("to") LocalDateTime to);
}
