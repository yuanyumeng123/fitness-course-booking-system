package com.jsu.gym.service;

import com.jsu.gym.common.BusinessException;
import com.jsu.gym.common.ResultCode;
import com.jsu.gym.common.config.GymProperties;
import com.jsu.gym.dto.vo.RecommendItemVO;
import com.jsu.gym.entity.Course;
import com.jsu.gym.entity.CourseSchedule;
import com.jsu.gym.entity.MemberPreference;
import com.jsu.gym.entity.RecommendWeightConfig;
import com.jsu.gym.mapper.BookingMapper;
import com.jsu.gym.mapper.CourseMapper;
import com.jsu.gym.mapper.CourseScheduleMapper;
import com.jsu.gym.mapper.EvaluationMapper;
import com.jsu.gym.mapper.MemberPreferenceMapper;
import com.jsu.gym.mapper.RecommendLogMapper;
import com.jsu.gym.service.support.NameCache;
import com.jsu.gym.service.support.VoAssembler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * 多因素加权推荐引擎单元测试（对应课题要求：典型样例验证相关性与边界条件）
 *
 * 覆盖三个维度：
 *   相关性    —— 偏好命中的课程得分应高于未命中课程，排序正确
 *   覆盖率    —— 多样性约束防止单一分类霸榜，兴趣分类被人工反馈累积加权
 *   边界条件  —— 冷启动（无行为数据）、无偏好、无候选、排斥分类硬过滤、得分封顶、topN 兜底
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("多因素加权推荐引擎")
class RecommendServiceTest {

    @Mock private MemberPreferenceMapper preferenceMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private CourseScheduleMapper scheduleMapper;
    @Mock private RecommendLogMapper recommendLogMapper;
    @Mock private BookingMapper bookingMapper;
    @Mock private EvaluationMapper evaluationMapper;
    @Mock private WeightConfigService weightConfigService;
    @Mock private NameCache nameCache;
    @Mock private VoAssembler assembler;

    private RecommendService service;
    private MemberPreference pref;

    @BeforeEach
    void setUp() {
        GymProperties props = new GymProperties();
        service = new RecommendService(preferenceMapper, courseMapper, scheduleMapper,
                recommendLogMapper, bookingMapper, evaluationMapper,
                weightConfigService, nameCache, assembler, props);

        // 会员画像：目标减脂、水平 2、偏好瑜伽/普拉提、排斥搏击操、偏好上午
        pref = new MemberPreference();
        pref.setPrefId(1L);
        pref.setMemberId(100L);
        pref.setGoal("减脂");
        pref.setLevel(2);
        pref.setLikeCategories("瑜伽,普拉提");
        pref.setDislikeCategories("搏击操");
        pref.setPreferTimeSlot("MORNING");
        pref.setPreferCoachId(10L);

        // 均衡权重（管理员人工调整的活跃配置）
        RecommendWeightConfig weights = new RecommendWeightConfig();
        weights.setConfigId(1L);
        weights.setVersion("v1-test");
        weights.setPreference(new BigDecimal("0.30"));
        weights.setBehavior(new BigDecimal("0.20"));
        weights.setTime(new BigDecimal("0.20"));
        weights.setHot(new BigDecimal("0.15"));
        weights.setCoach(new BigDecimal("0.15"));
        lenient().when(weightConfigService.activeConfig()).thenReturn(weights);

        lenient().when(nameCache.user(anyLong())).thenReturn("教练");
        lenient().when(nameCache.venue(anyLong())).thenReturn("场馆");
        lenient().when(assembler.toScheduleVO(any(), any(), any(), any())).thenReturn(null);
    }

    /* ---------------- 典型样例：相关性与排序 ---------------- */

    @Test
    @DisplayName("相关性：偏好命中的课程得分高于未命中课程且排在前面")
    void shouldRankPreferredCourseFirst() {
        Course yoga = course(1L, "空中瑜伽", "瑜伽", 2, "减脂", 10L, 60);
        Course boxing = course(2L, "拳击入门", "有氧操", 1, "健康", 20L, 90);

        when(preferenceMapper.selectOne(any())).thenReturn(pref);
        when(scheduleMapper.selectCandidates(any(), any()))
                .thenReturn(List.of(schedule(11L, 1L), schedule(12L, 2L)));
        when(courseMapper.selectBatchIds(anyCollection())).thenReturn(List.of(yoga, boxing));
        when(courseMapper.maxHotScore()).thenReturn(90);
        when(bookingMapper.memberCategoryStats(anyLong())).thenReturn(List.of());
        when(evaluationMapper.avgScoreByCoach(anyLong())).thenReturn(4.0);

        List<RecommendItemVO> result = service.recommendForMember(100L, 5);

        // 瑜伽命中偏好分类/目标/难度/教练（f1 拉满），应排在有氧操之前
        assertEquals(2, result.size());
        assertEquals(1L, result.get(0).getCourseId());
        assertTrue(result.get(0).getScore().compareTo(result.get(1).getScore()) > 0);
        // 偏好命中课程应携带自然语言推荐依据（可解释性）
        assertFalse(result.get(0).getReasons().isEmpty());
    }

    @Test
    @DisplayName("覆盖率：多样性约束限制单一分类占比（默认 60%）")
    void shouldLimitCategoryShare() {
        // 5 个瑜伽 + 2 个有氧操，topN=5 时瑜伽最多 3 条（ceil(5*0.6)），另 2 条由有氧操补位
        List<Course> courses = new ArrayList<>();
        List<CourseSchedule> schedules = new ArrayList<>();
        long sid = 1L;
        for (long i = 1; i <= 5; i++) {
            courses.add(course(i, "瑜伽课" + i, "瑜伽", 2, "减脂", 10L, 50));
            schedules.add(schedule(sid++, i));
        }
        courses.add(course(6L, "燃脂操", "有氧操", 1, "减脂", 20L, 80));
        schedules.add(schedule(sid++, 6L));
        courses.add(course(7L, "踏板操", "有氧操", 1, "减脂", 21L, 70));
        schedules.add(schedule(sid++, 7L));

        when(preferenceMapper.selectOne(any())).thenReturn(pref);
        when(scheduleMapper.selectCandidates(any(), any())).thenReturn(schedules);
        when(courseMapper.selectBatchIds(anyCollection())).thenReturn(courses);
        when(courseMapper.maxHotScore()).thenReturn(80);
        when(bookingMapper.memberCategoryStats(anyLong())).thenReturn(List.of());
        when(evaluationMapper.avgScoreByCoach(anyLong())).thenReturn(4.0);

        List<RecommendItemVO> result = service.recommendForMember(100L, 5);

        long yoga = result.stream().filter(v -> "瑜伽".equals(v.getCategory())).count();
        assertEquals(5, result.size());
        assertEquals(3, yoga, "同一分类最多占 60%");
    }

    /* ---------------- 边界条件 ---------------- */

    @Test
    @DisplayName("边界：无偏好记录时给出明确业务异常（而非空指针）")
    void shouldThrowWhenPreferenceMissing() {
        when(preferenceMapper.selectOne(any())).thenReturn(null);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.recommendForMember(100L, 5));
        assertEquals(ResultCode.PREFERENCE_EMPTY.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("边界：未来 7 天无可约时段时返回空列表")
    void shouldReturnEmptyWhenNoCandidates() {
        when(preferenceMapper.selectOne(any())).thenReturn(pref);
        when(scheduleMapper.selectCandidates(any(), any())).thenReturn(List.of());
        assertTrue(service.recommendForMember(100L, 5).isEmpty());
    }

    @Test
    @DisplayName("边界：排斥分类被硬过滤，绝不进入推荐结果")
    void shouldExcludeDislikedCategory() {
        Course boxing = course(2L, "搏击操", "搏击操", 2, "减脂", 10L, 100);
        when(preferenceMapper.selectOne(any())).thenReturn(pref);
        when(scheduleMapper.selectCandidates(any(), any()))
                .thenReturn(List.of(schedule(11L, 2L)));
        when(courseMapper.selectBatchIds(anyCollection())).thenReturn(List.of(boxing));
        when(courseMapper.maxHotScore()).thenReturn(100);
        when(bookingMapper.memberCategoryStats(anyLong())).thenReturn(List.of());

        assertTrue(service.recommendForMember(100L, 5).isEmpty());
    }

    @Test
    @DisplayName("边界：冷启动（无历史行为）时 f2 取中性分 0.5，不产生空推荐")
    void shouldUseNeutralScoreOnColdStart() {
        Course yoga = course(1L, "空中瑜伽", "瑜伽", 2, "减脂", 10L, 10);
        when(preferenceMapper.selectOne(any())).thenReturn(pref);
        when(scheduleMapper.selectCandidates(any(), any()))
                .thenReturn(List.of(schedule(11L, 1L)));
        when(courseMapper.selectBatchIds(anyCollection())).thenReturn(List.of(yoga));
        when(courseMapper.maxHotScore()).thenReturn(50);
        when(bookingMapper.memberCategoryStats(anyLong())).thenReturn(List.of());
        when(evaluationMapper.avgScoreByCoach(anyLong())).thenReturn(4.0);

        List<RecommendItemVO> result = service.recommendForMember(100L, 5);
        assertEquals(1, result.size());
        assertEquals(0, BigDecimal.valueOf(0.5).compareTo(result.get(0).getFBehavior()));
    }

    @Test
    @DisplayName("边界：历史行为集中于单一分类时 f2 封顶为 1（不越界）")
    void shouldCapBehaviorScore() {
        Course yoga = course(1L, "空中瑜伽", "瑜伽", 2, "减脂", 10L, 10);
        when(preferenceMapper.selectOne(any())).thenReturn(pref);
        when(scheduleMapper.selectCandidates(any(), any()))
                .thenReturn(List.of(schedule(11L, 1L)));
        when(courseMapper.selectBatchIds(anyCollection())).thenReturn(List.of(yoga));
        when(courseMapper.maxHotScore()).thenReturn(50);
        // 10 次历史预约全部是瑜伽
        Map<String, Object> row = new HashMap<>();
        row.put("category", "瑜伽");
        row.put("cnt", 10L);
        when(bookingMapper.memberCategoryStats(anyLong())).thenReturn(List.of(row));
        when(evaluationMapper.avgScoreByCoach(anyLong())).thenReturn(4.0);

        RecommendItemVO vo = service.recommendForMember(100L, 5).get(0);
        assertEquals(0, BigDecimal.ONE.compareTo(vo.getFBehavior()));
        // 五因素与总分均落在 [0,1]
        assertTrue(vo.getScore().compareTo(BigDecimal.ONE) <= 0);
        assertTrue(vo.getScore().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @DisplayName("边界：topN 传 null 或非正数时回退默认值 10")
    void shouldFallbackTopN() {
        when(preferenceMapper.selectOne(any())).thenReturn(pref);
        when(scheduleMapper.selectCandidates(any(), any())).thenReturn(List.of());
        assertDoesNotThrow(() -> service.recommendForMember(100L, null));
        assertDoesNotThrow(() -> service.recommendForMember(100L, -3));
    }

    @Test
    @DisplayName("典型样例：偏好教练命中时 f5 上浮 10% 且封顶 1")
    void shouldBoostPreferredCoachButCap() {
        // 偏好教练 10L，历史评分 5.0 → 5/5*1.1 封顶为 1
        Course yoga = course(1L, "空中瑜伽", "瑜伽", 2, "减脂", 10L, 10);
        when(preferenceMapper.selectOne(any())).thenReturn(pref);
        when(scheduleMapper.selectCandidates(any(), any()))
                .thenReturn(List.of(schedule(11L, 1L)));
        when(courseMapper.selectBatchIds(anyCollection())).thenReturn(List.of(yoga));
        when(courseMapper.maxHotScore()).thenReturn(50);
        when(bookingMapper.memberCategoryStats(anyLong())).thenReturn(List.of());
        when(evaluationMapper.avgScoreByCoach(anyLong())).thenReturn(5.0);

        RecommendItemVO vo = service.recommendForMember(100L, 5).get(0);
        assertEquals(0, BigDecimal.ONE.compareTo(vo.getFCoach()));
    }

    /* ---------------- 测试数据构造 ---------------- */

    private Course course(Long id, String name, String category, int difficulty,
                          String goal, Long coachId, int hot) {
        Course c = new Course();
        c.setCourseId(id);
        c.setCourseName(name);
        c.setCategory(category);
        c.setDifficulty(difficulty);
        c.setTargetGoal(goal);
        c.setCoachId(coachId);
        c.setHotScore(hot);
        c.setStatus(1);
        c.setDuration(60);
        return c;
    }

    private CourseSchedule schedule(Long id, Long courseId) {
        CourseSchedule s = new CourseSchedule();
        s.setScheduleId(id);
        s.setCourseId(courseId);
        s.setCoachId(10L);
        s.setVenueId(1L);
        // 上午 10 点开课（命中偏好时段 MORNING）
        s.setStartTime(LocalDateTime.now().plusDays(1).withHour(10).withMinute(0));
        s.setEndTime(LocalDateTime.now().plusDays(1).withHour(11).withMinute(0));
        s.setCapacity(20);
        s.setBookedCount(5);
        s.setStatus(1);
        return s;
    }
}
