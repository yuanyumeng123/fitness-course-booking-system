package com.jsu.gym.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jsu.gym.entity.Booking;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 预约 数据访问层
 *
 * @author 龙泽浩 2023400755
 */
@Mapper
public interface BookingMapper extends BaseMapper<Booking> {

    /** 会员时间冲突检测 R3：同一会员在时间窗内是否已有占用名额的预约 */
    @Select("SELECT COUNT(1) FROM booking b JOIN course_schedule s ON s.schedule_id = b.schedule_id "
            + "WHERE b.member_id = #{memberId} AND b.deleted = 0 "
            + "AND b.status IN ('PENDING','CONFIRMED','FINISHED') "
            + "AND s.start_time < #{endTime} AND s.end_time > #{startTime}")
    int countMemberOverlap(@Param("memberId") Long memberId,
                           @Param("startTime") LocalDateTime startTime,
                           @Param("endTime") LocalDateTime endTime);

    /** 已过期未核销的确认预约（爽约扫描）：结束时间早于截止线的 CONFIRMED 记录 */
    @Select("SELECT b.* FROM booking b JOIN course_schedule s ON s.schedule_id = b.schedule_id "
            + "WHERE b.status = 'CONFIRMED' AND b.deleted = 0 AND s.end_time < #{deadline}")
    List<Booking> selectExpiredConfirmed(@Param("deadline") LocalDateTime deadline);

    /**
     * 条件状态流转（CAS）：仅当当前状态仍为 from 时才更新为 to，返回影响行数。
     * 防止并发下同一预约被重复取消/审核/核销，导致名额被重复释放。
     */
    @Update("<script>"
            + "UPDATE booking"
            + "<set>"
            + "status = #{to},"
            + "<if test='cancelTime != null'>cancel_time = #{cancelTime},</if>"
            + "<if test='cancelReason != null'>cancel_reason = #{cancelReason},</if>"
            + "<if test='auditTime != null'>audit_time = #{auditTime},</if>"
            + "<if test='auditorId != null'>auditor_id = #{auditorId},</if>"
            + "<if test='auditRemark != null'>audit_remark = #{auditRemark},</if>"
            + "</set>"
            + "WHERE booking_id = #{bookingId} AND status = #{from} AND deleted = 0"
            + "</script>")
    int casUpdateStatus(@Param("bookingId") Long bookingId,
                        @Param("from") String from, @Param("to") String to,
                        @Param("cancelTime") LocalDateTime cancelTime,
                        @Param("cancelReason") String cancelReason,
                        @Param("auditTime") LocalDateTime auditTime,
                        @Param("auditorId") Long auditorId,
                        @Param("auditRemark") String auditRemark);

    /** 会员当日预约数量（每日上限校验 R6）：按排课的开课日期统计，而非下单日期 */
    @Select("SELECT COUNT(1) FROM booking b JOIN course_schedule s ON s.schedule_id = b.schedule_id "
            + "WHERE b.member_id = #{memberId} AND b.deleted = 0 "
            + "AND b.status IN ('PENDING','CONFIRMED','FINISHED') AND DATE(s.start_time) = #{day}")
    int countDailyBooked(@Param("memberId") Long memberId, @Param("day") String day);

    /** 会员本周取消次数（取消频率限制）：按取消发生时间统计，而非下单时间 */
    @Select("SELECT COUNT(1) FROM booking WHERE member_id = #{memberId} AND deleted = 0 "
            + "AND status = 'CANCELLED' AND cancel_time IS NOT NULL "
            + "AND YEARWEEK(cancel_time, 1) = YEARWEEK(NOW(), 1)")
    int countWeeklyCancelled(@Param("memberId") Long memberId);

    /** 行为画像：该会员历史预约的分类分布（推荐因素 2 数据来源） */
    @Select("SELECT c.category AS category, COUNT(1) AS cnt FROM booking b "
            + "JOIN course c ON c.course_id = b.course_id "
            + "WHERE b.member_id = #{memberId} AND b.deleted = 0 "
            + "AND b.status <> 'CANCELLED' GROUP BY c.category")
    List<Map<String, Object>> memberCategoryStats(@Param("memberId") Long memberId);

    /** 教练评分：该教练所授课程的平均评分（推荐因素 5 数据来源） */
    @Select("SELECT COALESCE(AVG(score), 5) FROM evaluation WHERE coach_id = #{coachId} AND status = 1")
    Double avgScoreByCoach(@Param("coachId") Long coachId);

    /** 近 N 天预约量趋势 */
    @Select("SELECT DATE(create_time) AS day, COUNT(1) AS cnt FROM booking "
            + "WHERE deleted = 0 AND create_time >= DATE_SUB(CURDATE(), INTERVAL #{days} DAY) "
            + "GROUP BY DATE(create_time) ORDER BY day")
    List<Map<String, Object>> trendByDay(@Param("days") int days);

    /** 状态分布统计 */
    @Select("SELECT status AS status, COUNT(1) AS cnt FROM booking WHERE deleted = 0 GROUP BY status")
    List<Map<String, Object>> countByStatus();

    /** 待审核预约量（教练工作台） */
    @Select("SELECT COUNT(1) FROM booking b JOIN course_schedule s ON s.schedule_id = b.schedule_id "
            + "WHERE b.status = 'PENDING' AND b.deleted = 0 AND s.coach_id = #{coachId}")
    int countPendingByCoach(@Param("coachId") Long coachId);

    /** 核销率：已签到数 / 已确认（含已完成）数 */
    @Select("SELECT COALESCE(SUM(CASE WHEN status = 'FINISHED' THEN 1 ELSE 0 END),0) AS finishedCnt, "
            + "COALESCE(SUM(CASE WHEN status IN ('CONFIRMED','FINISHED') THEN 1 ELSE 0 END),0) AS confirmedCnt "
            + "FROM booking WHERE deleted = 0")
    Map<String, Object> checkinRate();
}
