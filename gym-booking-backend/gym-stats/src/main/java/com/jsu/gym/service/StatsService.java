package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jsu.gym.dto.vo.StatsOverviewVO;
import com.jsu.gym.dto.vo.UtilizationVO;
import com.jsu.gym.entity.*;
import com.jsu.gym.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 统计与可视化服务：概览看板、利用率统计、趋势与分布
 * 说明：所有统计口径均基于真实表关联，不使用写死的演示数值
 */
@Service
@RequiredArgsConstructor
public class StatsService {

    private final BookingMapper bookingMapper;
    private final CourseMapper courseMapper;
    private final CourseScheduleMapper scheduleMapper;
    private final SysUserMapper userMapper;
    private final EvaluationMapper evaluationMapper;
    private final CheckinRecordMapper checkinMapper;
    private final MemberPreferenceMapper preferenceMapper;

    /** 概览看板 */
    public StatsOverviewVO overview() {
        StatsOverviewVO vo = new StatsOverviewVO();
        vo.setMemberCount(nullSafe(userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUserType, "MEMBER"))));
        vo.setCoachCount(nullSafe(userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUserType, "COACH"))));
        vo.setCourseCount(nullSafe(courseMapper.selectCount(new LambdaQueryWrapper<Course>()
                .eq(Course::getStatus, 1))));
        vo.setScheduleCount(nullSafe(scheduleMapper.selectCount(new LambdaQueryWrapper<CourseSchedule>()
                .eq(CourseSchedule::getStatus, 1))));

        Map<String, Long> dist = new LinkedHashMap<>();
        long total = 0;
        for (Map<String, Object> row : bookingMapper.countByStatus()) {
            long c = ((Number) row.get("cnt")).longValue();
            dist.put(String.valueOf(row.get("status")), c);
            total += c;
        }
        vo.setBookingTotal(total);
        vo.setBookingPending(dist.getOrDefault("PENDING", 0L));
        vo.setBookingConfirmed(dist.getOrDefault("CONFIRMED", 0L));
        vo.setBookingFinished(dist.getOrDefault("FINISHED", 0L));
        vo.setBookingCancelled(dist.getOrDefault("CANCELLED", 0L));

        Map<String, Object> rate = bookingMapper.checkinRate();
        long finished = rate == null ? 0 : ((Number) rate.getOrDefault("finishedCnt", 0)).longValue();
        long confirmed = rate == null ? 0 : ((Number) rate.getOrDefault("confirmedCnt", 0)).longValue();
        vo.setCheckinRate(confirmed == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(finished).divide(BigDecimal.valueOf(confirmed), 4, RoundingMode.HALF_UP));

        Double avg = evaluationMapper.avgScore();
        vo.setAvgScore(avg == null ? BigDecimal.ZERO
                : BigDecimal.valueOf(avg).setScale(2, RoundingMode.HALF_UP));

        LocalDateTime from = LocalDate.now().minusDays(30).atStartOfDay();
        LocalDateTime to = LocalDate.now().plusDays(1).atStartOfDay();
        List<UtilizationVO> utils = utilization("VENUE", from, to);
        vo.setTopUtilization(utils.stream().limit(5).collect(Collectors.toList()));
        return vo;
    }

    /**
     * 利用率统计：维度 COURSE / COACH / VENUE
     * 利用率 = 已预约人次 / 开放名额总数，反映资源使用效率
     */
    public List<UtilizationVO> utilization(String dimension, LocalDateTime from, LocalDateTime to) {
        String dim = dimension == null ? "VENUE" : dimension.toUpperCase(Locale.ROOT);
        List<Map<String, Object>> rows;
        switch (dim) {
            case "COURSE":
                rows = scheduleMapper.utilizationByCourse(from, to);
                break;
            case "COACH":
                rows = scheduleMapper.utilizationByCoach(from, to);
                break;
            default:
                rows = scheduleMapper.utilizationByVenue(from, to);
                dim = "VENUE";
                break;
        }
        // 课程维度补充平均评分（评分是评价回流的结果，与利用率并列展示）
        Map<Long, BigDecimal> ratingMap = new HashMap<>();
        if ("COURSE".equals(dim) && !rows.isEmpty()) {
            List<Long> ids = rows.stream().map(r -> ((Number) r.get("targetId")).longValue())
                    .collect(Collectors.toList());
            for (Course c : courseMapper.selectBatchIds(ids)) {
                ratingMap.put(c.getCourseId(), c.getRatingAvg());
            }
        }
        List<UtilizationVO> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            UtilizationVO vo = new UtilizationVO();
            vo.setDimension(dim);
            Object idObj = row.get("targetId");
            vo.setTargetId(idObj == null ? null : ((Number) idObj).longValue());
            vo.setTargetName(row.get("targetName") == null ? "未命名" : String.valueOf(row.get("targetName")));
            long sc = num(row.get("scheduleCount"));
            long cap = num(row.get("capacityTotal"));
            long booked = num(row.get("bookedTotal"));
            vo.setScheduleCount(sc);
            vo.setCapacityTotal(cap);
            vo.setBookedTotal(booked);
            vo.setUtilization(cap == 0 ? BigDecimal.ZERO
                    : BigDecimal.valueOf(booked).divide(BigDecimal.valueOf(cap), 4, RoundingMode.HALF_UP));
            if ("COURSE".equals(dim) && vo.getTargetId() != null) {
                vo.setAvgScore(ratingMap.get(vo.getTargetId()));
            }
            result.add(vo);
        }
        return result;
    }

    /** 近 N 天预约趋势（折线图） */
    public List<Map<String, Object>> bookingTrend(int days) {
        List<Map<String, Object>> raw = bookingMapper.trendByDay(days);
        Map<String, Long> map = new LinkedHashMap<>();
        for (Map<String, Object> row : raw) {
            map.put(String.valueOf(row.get("day")), num(row.get("cnt")));
        }
        // 补齐空缺日期，保证前端折线连续
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            String day = LocalDate.now().minusDays(i).toString();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("day", day);
            item.put("count", map.getOrDefault(day, 0L));
            result.add(item);
        }
        return result;
    }

    /** 课程分类分布（饼图） */
    public List<Map<String, Object>> categoryDistribution() {
        List<Map<String, Object>> raw = courseMapper.categoryDistribution();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : raw) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", row.get("category"));
            item.put("value", num(row.get("cnt")));
            result.add(item);
        }
        return result;
    }

    /** 评分分布（柱状图） */
    public List<Map<String, Object>> scoreDistribution() {
        List<Map<String, Object>> raw = evaluationMapper.scoreDistribution();
        Map<Integer, Long> map = new HashMap<>();
        for (Map<String, Object> row : raw) {
            map.put(((Number) row.get("score")).intValue(), num(row.get("cnt")));
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("star", i + "星");
            item.put("count", map.getOrDefault(i, 0L));
            result.add(item);
        }
        return result;
    }

    /** 教练工作台：待审核 / 今日课程 / 待核销 */
    public Map<String, Object> coachWorkbench(Long coachId) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("pendingAudit", bookingMapper.countPendingByCoach(coachId));
        LocalDateTime dayStart = LocalDate.now().atStartOfDay();
        LocalDateTime dayEnd = LocalDate.now().plusDays(1).atStartOfDay();
        List<CourseSchedule> today = scheduleMapper.selectList(new LambdaQueryWrapper<CourseSchedule>()
                .eq(CourseSchedule::getCoachId, coachId)
                .ge(CourseSchedule::getStartTime, dayStart)
                .lt(CourseSchedule::getStartTime, dayEnd)
                .orderByAsc(CourseSchedule::getStartTime));
        map.put("todaySchedules", today);
        map.put("todayScheduleCount", today.size());
        long booked = today.stream().mapToLong(s -> s.getBookedCount() == null ? 0 : s.getBookedCount()).sum();
        map.put("todayBooked", booked);
        long capacity = today.stream().mapToLong(s -> s.getCapacity() == null ? 0 : s.getCapacity()).sum();
        map.put("todayUtilization", capacity == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(booked).divide(BigDecimal.valueOf(capacity), 4, RoundingMode.HALF_UP));
        return map;
    }

    /** 会员个人运动统计（成长数据） */
    public Map<String, Object> memberStats(Long memberId) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("totalBookings", nullSafe(bookingMapper.selectCount(
                new LambdaQueryWrapper<Booking>().eq(Booking::getMemberId, memberId))));
        long finished = nullSafe(bookingMapper.selectCount(new LambdaQueryWrapper<Booking>()
                .eq(Booking::getMemberId, memberId).eq(Booking::getStatus, "FINISHED")));
        map.put("finishedCount", finished);
        map.put("checkinCount", nullSafe(checkinMapper.selectCount(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getMemberId, memberId))));
        // 待评价 = 已完成预约数 - 已提交评价数（每单限评一次，基于真实表关联而非固定值）
        long evaluated = nullSafe(evaluationMapper.selectCount(new LambdaQueryWrapper<Evaluation>()
                .eq(Evaluation::getMemberId, memberId)));
        map.put("pendingEvaluation", Math.max(0, finished - evaluated));
        var pref = preferenceMapper.selectOne(new LambdaQueryWrapper<MemberPreference>()
                .eq(MemberPreference::getMemberId, memberId));
        map.put("hasPreference", pref != null);
        return map;
    }

    private long nullSafe(Long v) {
        return v == null ? 0 : v;
    }

    private long num(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }
}
