package com.jsu.gym.service;

import com.jsu.gym.common.config.GymProperties;
import com.jsu.gym.dto.vo.ConflictCheckVO;
import com.jsu.gym.entity.CourseSchedule;
import com.jsu.gym.mapper.BookingMapper;
import com.jsu.gym.mapper.CourseScheduleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * 预约冲突检测规则单元测试（R1-R7 + 典型异常流程）
 * 通过 Mock 数据访问层，把规则判定从数据库依赖中隔离出来，保证规则本身的正确性可被稳定验证。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("预约冲突检测规则引擎")
class BookingRuleServiceTest {

    @Mock
    private CourseScheduleMapper scheduleMapper;

    @Mock
    private BookingMapper bookingMapper;

    private BookingRuleService service;

    private CourseSchedule schedule;

    @BeforeEach
    void setUp() {
        GymProperties props = new GymProperties();
        service = new BookingRuleService(scheduleMapper, bookingMapper, props);
        schedule = new CourseSchedule();
        schedule.setScheduleId(100L);
        schedule.setCourseId(1L);
        schedule.setCoachId(10L);
        schedule.setVenueId(1L);
        schedule.setStartTime(LocalDateTime.now().plusDays(1));
        schedule.setEndTime(LocalDateTime.now().plusDays(1).plusHours(1));
        schedule.setCapacity(20);
        schedule.setBookedCount(5);
        schedule.setBookingDeadline(LocalDateTime.now().plusHours(20));
        schedule.setStatus(1);
    }

    @Test
    @DisplayName("全部规则通过：返回可预约")
    void shouldPassAllRules() {
        ConflictCheckVO r = service.checkBooking(schedule, 1L);
        assertTrue(r.getPass());
        assertNull(r.getHitRule());
    }

    @Test
    @DisplayName("R5-A：时段未开放时拒绝预约（映射 3001）")
    void shouldHitR5WhenClosed() {
        schedule.setStatus(0);
        ConflictCheckVO r = service.checkBooking(schedule, 1L);
        assertFalse(r.getPass());
        assertEquals(BookingRuleService.R5A, r.getHitRule());
    }

    @Test
    @DisplayName("R5：超过预约截止时间时拒绝预约")
    void shouldHitR5WhenDeadlinePassed() {
        schedule.setBookingDeadline(LocalDateTime.now().minusMinutes(1));
        ConflictCheckVO r = service.checkBooking(schedule, 1L);
        assertFalse(r.getPass());
        assertEquals(BookingRuleService.R5, r.getHitRule());
    }

    @Test
    @DisplayName("R7：重复预约同一时段被拦截")
    void shouldHitR7WhenDuplicated() {
        when(bookingMapper.selectCount(any())).thenReturn(1L);
        ConflictCheckVO r = service.checkBooking(schedule, 1L);
        assertFalse(r.getPass());
        assertEquals(BookingRuleService.R7, r.getHitRule());
    }

    @Test
    @DisplayName("R4：名额已满（边界：恰好满员）")
    void shouldHitR4WhenFull() {
        schedule.setBookedCount(20);
        when(bookingMapper.selectCount(any())).thenReturn(0L);
        ConflictCheckVO r = service.checkBooking(schedule, 1L);
        assertFalse(r.getPass());
        assertEquals(BookingRuleService.R4, r.getHitRule());
    }

    @Test
    @DisplayName("R4 边界：剩 1 个名额时允许预约")
    void shouldPassWhenOneSeatLeft() {
        schedule.setBookedCount(19);
        when(bookingMapper.selectCount(any())).thenReturn(0L);
        assertTrue(service.checkBooking(schedule, 1L).getPass());
    }

    @Test
    @DisplayName("R3：会员同一时段已有预约被拦截")
    void shouldHitR3WhenMemberBusy() {
        when(bookingMapper.selectCount(any())).thenReturn(0L);
        when(bookingMapper.countMemberOverlap(anyLong(), any(), any())).thenReturn(1);
        ConflictCheckVO r = service.checkBooking(schedule, 1L);
        assertFalse(r.getPass());
        assertEquals(BookingRuleService.R3, r.getHitRule());
    }

    @Test
    @DisplayName("R6：达到每日预约上限被拦截")
    void shouldHitR6WhenDailyLimitReached() {
        when(bookingMapper.selectCount(any())).thenReturn(0L);
        when(bookingMapper.countDailyBooked(anyLong(), any())).thenReturn(3);
        ConflictCheckVO r = service.checkBooking(schedule, 1L);
        assertFalse(r.getPass());
        assertEquals(BookingRuleService.R6, r.getHitRule());
    }

    @Test
    @DisplayName("配置期 R1：场地时间窗重叠时拒绝配置")
    void shouldHitR1OnConfig() {
        when(scheduleMapper.countVenueOverlap(anyLong(), any(), any(), any())).thenReturn(1);
        ConflictCheckVO r = service.checkScheduleConfig(1L, 10L,
                schedule.getStartTime(), schedule.getEndTime(), null);
        assertFalse(r.getPass());
        assertEquals(BookingRuleService.R1, r.getHitRule());
    }

    @Test
    @DisplayName("配置期 R2：教练时间窗重叠时拒绝配置")
    void shouldHitR2OnConfig() {
        when(scheduleMapper.countVenueOverlap(anyLong(), any(), any(), any())).thenReturn(0);
        when(scheduleMapper.countCoachOverlap(anyLong(), any(), any(), any())).thenReturn(1);
        ConflictCheckVO r = service.checkScheduleConfig(1L, 10L,
                schedule.getStartTime(), schedule.getEndTime(), null);
        assertFalse(r.getPass());
        assertEquals(BookingRuleService.R2, r.getHitRule());
    }

    @Test
    @DisplayName("边界：时段不存在时返回 R0 且不抛异常")
    void shouldReturnR0WhenScheduleMissing() {
        when(scheduleMapper.selectById(anyLong())).thenReturn(null);
        ConflictCheckVO r = service.preCheck(999L, 1L);
        assertFalse(r.getPass());
        assertEquals("R0", r.getHitRule());
    }
}
