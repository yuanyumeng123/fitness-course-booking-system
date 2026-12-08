package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jsu.gym.common.BusinessException;
import com.jsu.gym.common.ResultCode;
import com.jsu.gym.common.config.GymProperties;
import com.jsu.gym.common.enums.TargetGoal;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.dto.RecommendFeedbackRequest;
import com.jsu.gym.dto.vo.RecommendItemVO;
import com.jsu.gym.entity.*;
import com.jsu.gym.mapper.*;
import com.jsu.gym.service.support.NameCache;
import com.jsu.gym.service.support.VoAssembler;
import com.jsu.gym.util.QuestionnaireSupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 智能推荐服务 —— 核心智能化功能（对应 PRJ-2026-013 详细设计 3.5 多因素加权算法）
 * 算法流程：构造特征 → 候选集筛选 → 五因素打分 → 加权求和 → 多样性约束 → 排序输出 → 记录依据
 * 五因素（权重可配置、可版本化、可人工调整）：
 *   f1 偏好匹配  会员声明的目标 / 分类 / 水平 / 教练偏好与该课程的契合度
 *   f2 行为相似  会员历史预约的分类分布（隐式兴趣）
 *   f3 时间吻合  候选时段是否落在会员偏好的时段与星期
 *   f4 课程热度  近期预约量归一化（冷启动时用于兜底）
 *   f5 教练评分  教练历史评分归一化
 * 可解释性：每条推荐结果都回传五因素得分与自然语言依据，并写入 recommend_log 供人工调整追溯。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendService {

    /** 推荐候选窗口：未来 N 天 */
    private static final int CANDIDATE_DAYS = 7;
    /** 无任何行为数据时的中性分（冷启动兜底） */
    private static final BigDecimal NEUTRAL = new BigDecimal("0.5");

    private final MemberPreferenceMapper preferenceMapper;
    private final CourseMapper courseMapper;
    private final CourseScheduleMapper scheduleMapper;
    private final RecommendLogMapper recommendLogMapper;
    private final BookingMapper bookingMapper;
    private final EvaluationMapper evaluationMapper;
    private final WeightConfigService weightConfigService;
    private final NameCache nameCache;
    private final VoAssembler assembler;
    private final GymProperties props;

    /**
     * 权重解析：会员填过注册问卷（有个性化权重）则用它，否则回退全局生效版本。
     * 个性化权重随会员偏好表存储，管理员切换全局版本不影响已填问卷的会员。
     */
    private RecommendWeightConfig resolveWeights(MemberPreference pref) {
        RecommendWeightConfig global = weightConfigService.activeConfig();
        if (!QuestionnaireSupport.hasPersonalWeight(pref)) {
            return global;
        }
        RecommendWeightConfig personal = new RecommendWeightConfig();
        personal.setConfigId(0L);
        personal.setConfigName("会员个性化权重(问卷推导)");
        personal.setPreference(pref.getPersonalWPreference());
        personal.setBehavior(pref.getPersonalWBehavior());
        personal.setTime(pref.getPersonalWTime());
        personal.setHot(pref.getPersonalWHot());
        personal.setCoach(pref.getPersonalWCoach());
        personal.setVersion("personal");
        personal.setActive(1);
        return personal;
    }

    /* ==================================================================
     * 对外入口
     * ================================================================== */
    /**
     * 事务注解必须放在本入口方法上：内部对 recommendForMember 的调用属于自调用，
     * 不经过代理，放在被调方法上不会生效（推荐日志批量写入需要与偏好更新同事务）
     */
    @Transactional(rollbackFor = Exception.class)
    public List<RecommendItemVO> recommendForCurrentUser(Integer topN) {
        return recommendForMember(UserContext.userId(), topN);
    }
    /**
     * 为指定会员生成推荐列表
     */
    @Transactional(rollbackFor = Exception.class)
    public List<RecommendItemVO> recommendForMember(Long memberId, Integer topN) {
        int limit = topN == null || topN <= 0 ? props.getRecommend().getTopN() : topN;

        MemberPreference pref = preferenceMapper.selectOne(new LambdaQueryWrapper<MemberPreference>()
                .eq(MemberPreference::getMemberId, memberId));
        if (pref == null) {
            throw new BusinessException(ResultCode.PREFERENCE_EMPTY);
        }
        RecommendWeightConfig weights = resolveWeights(pref);

        // 1) 候选集：未来 7 天、状态开放、尚有余量的时段
        LocalDateTime from = LocalDateTime.now();
        LocalDateTime to = from.plusDays(CANDIDATE_DAYS);
        List<CourseSchedule> schedules = scheduleMapper.selectCandidates(from, to);
        if (schedules.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, List<CourseSchedule>> byCourse = schedules.stream()
                .collect(Collectors.groupingBy(CourseSchedule::getCourseId,
                        LinkedHashMap::new, Collectors.toList()));

        List<Course> courses = courseMapper.selectBatchIds(byCourse.keySet());
        Map<Long, Course> courseMap = courses.stream()
                .collect(Collectors.toMap(Course::getCourseId, c -> c));

        // 2) 特征准备
        int maxHot = Math.max(1, courseMapper.maxHotScore());
        Map<String, Long> behaviorDist = behaviorDistribution(memberId);
        long behaviorTotal = behaviorDist.values().stream().mapToLong(Long::longValue).sum();
        List<String> dislikes = splitCsv(pref.getDislikeCategories());
        List<String> likes = splitCsv(pref.getLikeCategories());
        List<String> preferDays = splitCsv(pref.getPreferDays());
        Map<Long, Double> coachScoreCache = new HashMap<>();

        // 3) 逐课程打分
        List<RecommendItemVO> scored = new ArrayList<>();
        for (Map.Entry<Long, List<CourseSchedule>> entry : byCourse.entrySet()) {
            Course course = courseMap.get(entry.getKey());
            if (course == null || course.getStatus() == null || course.getStatus() != 1) {
                continue;
            }
            // 排斥分类直接剔除（硬过滤）
            if (dislikes.contains(course.getCategory())) {
                continue;
            }
            // 问卷 B5 身体限制硬过滤：心血管/血压/血糖问题排除高强度课程
            if (QuestionnaireSupport.isHighRisk(pref, course)) {
                continue;
            }
            List<CourseSchedule> cs = entry.getValue();

            BigDecimal f1 = scorePreference(pref, course, likes);
            BigDecimal f2 = scoreBehavior(behaviorDist, behaviorTotal, course, pref);
            BigDecimal f3 = scoreTime(pref, cs, preferDays, course.getDuration());
            BigDecimal f4 = scoreHot(course, maxHot);
            BigDecimal f5 = scoreCoach(course, pref, coachScoreCache);

            BigDecimal score = weightedScore(f1, f2, f3, f4, f5, weights);

            RecommendItemVO vo = new RecommendItemVO();
            vo.setCourseId(course.getCourseId());
            vo.setCourseName(course.getCourseName());
            vo.setCategory(course.getCategory());
            vo.setDifficulty(course.getDifficulty());
            vo.setDuration(course.getDuration());
            vo.setCalorie(course.getCalorie());
            vo.setTargetGoal(course.getTargetGoal());
            vo.setCoachName(nameCache.user(course.getCoachId()));
            vo.setRatingAvg(course.getRatingAvg());
            vo.setHotScore(course.getHotScore());
            vo.setScore(score);
            vo.setFPreference(f1);
            vo.setFBehavior(f2);
            vo.setFTime(f3);
            vo.setFHot(f4);
            vo.setFCoach(f5);
            vo.setAdjusted(false);
            vo.setReasons(buildReasons(pref, course, cs, f1, f2, f3, f4, f5));
            vo.setSchedules(cs.stream().limit(3).map(s -> assembler.toScheduleVO(s, course,
                    nameCache.user(s.getCoachId()), nameCache.venue(s.getVenueId())))
                    .collect(Collectors.toList()));
            scored.add(vo);
        }

        // 4) 排序 + 多样性约束（避免结果被同一分类霸榜）
        scored.sort(Comparator.comparing(RecommendItemVO::getScore).reversed());
        List<RecommendItemVO> result = applyDiversity(scored, limit);

        // 5) 记录推荐依据（可解释性 + 人工调整追溯）
        for (RecommendItemVO vo : result) {
            RecommendLog logEntity = new RecommendLog();
            logEntity.setMemberId(memberId);
            logEntity.setCourseId(vo.getCourseId());
            // 空值防御：装配出的 ScheduleVO 可能为 null（对应时段无法装配），
            // 留痕日志不应因单个时段装配失败而 NPE 中断整个推荐流程
            var firstSchedule = vo.getSchedules().isEmpty() ? null : vo.getSchedules().get(0);
            logEntity.setScheduleId(firstSchedule == null ? null : firstSchedule.getScheduleId());
            logEntity.setScore(vo.getScore());
            logEntity.setPreference(vo.getFPreference());
            logEntity.setBehavior(vo.getFBehavior());
            logEntity.setTime(vo.getFTime());
            logEntity.setHot(vo.getFHot());
            logEntity.setCoach(vo.getFCoach());
            // recommend_log.reason 列宽 VARCHAR(500)：多条中文依据拼接易超长，
            // 超长会被数据库拒绝并回滚整个推荐事务，写库前截断保护（展示用完整依据仍在 VO 中）
            logEntity.setReason(truncate(String.join("；", vo.getReasons())));
            logEntity.setAlgorithmVersion(weights.getVersion());
            logEntity.setAdjusted(0);
            logEntity.setRecommendTime(LocalDateTime.now());
            recommendLogMapper.insert(logEntity);
            vo.setLogId(logEntity.getLogId());
        }
        log.info("为会员 {} 生成 {} 条推荐（权重版本 {}）", memberId, result.size(), weights.getVersion());
        return result;
    }

    /** 单课程推荐依据解释（用于「为什么推荐给我」弹窗） */
    public RecommendItemVO explain(Long memberId, Long courseId) {
        MemberPreference pref = preferenceMapper.selectOne(new LambdaQueryWrapper<MemberPreference>()
                .eq(MemberPreference::getMemberId, memberId));
        if (pref == null) {
            throw new BusinessException(ResultCode.PREFERENCE_EMPTY);
        }
        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "课程不存在");
        }
        RecommendWeightConfig weights = resolveWeights(pref);
        LocalDateTime from = LocalDateTime.now();
        LocalDateTime to = from.plusDays(CANDIDATE_DAYS);
        List<CourseSchedule> cs = scheduleMapper.selectCandidates(from, to).stream()
                .filter(s -> s.getCourseId().equals(courseId)).collect(Collectors.toList());

        int maxHot = Math.max(1, courseMapper.maxHotScore());
        Map<String, Long> behaviorDist = behaviorDistribution(memberId);
        long total = behaviorDist.values().stream().mapToLong(Long::longValue).sum();

        BigDecimal f1 = scorePreference(pref, course, splitCsv(pref.getLikeCategories()));
        BigDecimal f2 = scoreBehavior(behaviorDist, total, course, pref);
        BigDecimal f3 = scoreTime(pref, cs, splitCsv(pref.getPreferDays()), course.getDuration());
        BigDecimal f4 = scoreHot(course, maxHot);
        BigDecimal f5 = scoreCoach(course, pref, new HashMap<>());
        BigDecimal score = weightedScore(f1, f2, f3, f4, f5, weights);

        RecommendItemVO vo = new RecommendItemVO();
        vo.setCourseId(course.getCourseId());
        vo.setCourseName(course.getCourseName());
        vo.setCategory(course.getCategory());
        vo.setScore(score);
        vo.setFPreference(f1);
        vo.setFBehavior(f2);
        vo.setFTime(f3);
        vo.setFHot(f4);
        vo.setFCoach(f5);
        vo.setCoachName(nameCache.user(course.getCoachId()));
        vo.setRatingAvg(course.getRatingAvg());
        vo.setHotScore(course.getHotScore());
        vo.setReasons(buildReasons(pref, course, cs, f1, f2, f3, f4, f5));
        vo.setSchedules(cs.stream().limit(3).map(s -> assembler.toScheduleVO(s, course,
                nameCache.user(s.getCoachId()), nameCache.venue(s.getVenueId())))
                .collect(Collectors.toList()));
        return vo;
    }

    /**
     * 人工调整反馈：采纳 / 不感兴趣
     * 反馈会作用到会员偏好特征上（不感兴趣 → 加入排斥分类；采纳 → 提升兴趣权重），
     * 使下一轮推荐随之变化，实现「机器推荐 + 人工干预」的闭环。
     */
    @Transactional(rollbackFor = Exception.class)
    public void feedback(RecommendFeedbackRequest req) {
        Long memberId = UserContext.userId();
        RecommendLog logEntity = recommendLogMapper.selectById(req.getLogId());
        if (logEntity == null || !logEntity.getMemberId().equals(memberId)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "推荐记录不存在");
        }
        String fb = req.getFeedback().toUpperCase(Locale.ROOT);
        if (!List.of("ADOPT", "REJECT").contains(fb)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "反馈类型仅支持 ADOPT / REJECT");
        }
        RecommendLog upd = new RecommendLog();
        upd.setLogId(logEntity.getLogId());
        upd.setAdjusted(1);
        upd.setFeedback(fb);
        recommendLogMapper.updateById(upd);

        Course course = courseMapper.selectById(logEntity.getCourseId());
        MemberPreference pref = preferenceMapper.selectOne(new LambdaQueryWrapper<MemberPreference>()
                .eq(MemberPreference::getMemberId, memberId));
        if (course != null && pref != null) {
            if ("REJECT".equals(fb)) {
                List<String> dislikes = new ArrayList<>(splitCsv(pref.getDislikeCategories()));
                if (!dislikes.contains(course.getCategory())) {
                    dislikes.add(course.getCategory());
                }
                MemberPreference p = new MemberPreference();
                p.setPrefId(pref.getPrefId());
                p.setDislikeCategories(String.join(",", dislikes));
                preferenceMapper.updateById(p);
            } else {
                BigDecimal w = pref.getInterestWeight() == null
                        ? BigDecimal.ONE : pref.getInterestWeight();
                MemberPreference p = new MemberPreference();
                p.setPrefId(pref.getPrefId());
                p.setInterestWeight(w.add(new BigDecimal("0.05"))
                        .min(new BigDecimal("2.00")));
                preferenceMapper.updateById(p);
            }
        }
        log.info("会员 {} 对推荐记录 {} 反馈 {}", memberId, req.getLogId(), fb);
    }

    /** 近 30 天推荐记录（人工调整追溯） */
    public List<RecommendLog> recentLogs(Long memberId, int limit) {
        return recommendLogMapper.selectList(new LambdaQueryWrapper<RecommendLog>()
                .eq(RecommendLog::getMemberId, memberId)
                .orderByDesc(RecommendLog::getLogId)
                .last("LIMIT " + Math.max(1, Math.min(limit, 100))));
    }

    /* ==================================================================
     * 五因素打分实现
     * ================================================================== */

    /**
     * f1 偏好匹配：
     * 有问卷数据时按 0.4×目标命中 + 0.25×类型命中 + 0.2×强度接近度 + 0.15×氛围命中；
     * 无问卷数据（老会员）时回退原有「分类+目标+水平+教练」口径。
     */
    private BigDecimal scorePreference(MemberPreference pref, Course course, List<String> likes) {
        if (QuestionnaireSupport.hasQuestionnaire(pref)) {
            BigDecimal s = BigDecimal.ZERO;
            boolean goalHit = StringUtils.hasText(pref.getGoal()) && pref.getGoal().equals(course.getTargetGoal());
            boolean typeHit = !likes.isEmpty() && likes.contains(course.getCategory());
            // 强度接近度 = 1 - |会员强度 - 课程强度|
            BigDecimal closeness = BigDecimal.ONE.subtract(
                    pref.getIntensityValue() == null ? new BigDecimal("0.5")
                            : pref.getIntensityValue().subtract(QuestionnaireSupport.courseIntensity(course.getDifficulty())).abs());
            // 氛围命中
            boolean envHit = StringUtils.hasText(pref.getEnvPref())
                    && pref.getEnvPref().equalsIgnoreCase(QuestionnaireSupport.inferEnv(course.getCategory()));
            s = s.add(goalHit ? new BigDecimal("0.40") : BigDecimal.ZERO);
            s = s.add(typeHit ? new BigDecimal("0.25") : BigDecimal.ZERO);
            s = s.add(closeness.multiply(new BigDecimal("0.20")));
            s = s.add(envHit ? new BigDecimal("0.15") : BigDecimal.ZERO);
            // 人工采纳反馈（兴趣权重）继续叠加，保持人工调整闭环
            if (typeHit && pref.getInterestWeight() != null) {
                BigDecimal bonus = pref.getInterestWeight().subtract(BigDecimal.ONE)
                        .max(BigDecimal.ZERO).divide(new BigDecimal("10"), 4, RoundingMode.HALF_UP);
                s = s.add(bonus);
            }
            return cap01(s);
        }
        // 老会员回退口径
        BigDecimal s = BigDecimal.ZERO;
        if (!likes.isEmpty() && likes.contains(course.getCategory())) {
            s = s.add(new BigDecimal("0.50"));
            if (pref.getInterestWeight() != null) {
                BigDecimal bonus = pref.getInterestWeight().subtract(BigDecimal.ONE)
                        .max(BigDecimal.ZERO).divide(new BigDecimal("10"), 4, RoundingMode.HALF_UP);
                s = s.add(bonus);
            }
        }
        if (StringUtils.hasText(pref.getGoal()) && pref.getGoal().equals(course.getTargetGoal())) {
            s = s.add(new BigDecimal("0.30"));
        }
        if (pref.getLevel() != null && course.getDifficulty() != null) {
            int diff = Math.abs(pref.getLevel() - course.getDifficulty());
            if (diff == 0) {
                s = s.add(new BigDecimal("0.20"));
            } else if (diff == 1) {
                s = s.add(new BigDecimal("0.10"));
            }
        }
        if (pref.getPreferCoachId() != null && pref.getPreferCoachId().equals(course.getCoachId())) {
            s = s.add(new BigDecimal("0.10"));
        }
        return cap01(s);
    }

    /**
     * f2 行为相似：有问卷数据时，问卷行为向量与高留存基准向量的中心化余弦相似度占 0.6，
     * 历史预约分类占比占 0.4；无历史时纯问卷相似度；老会员回退纯历史占比。
     */
    private BigDecimal scoreBehavior(Map<String, Long> dist, long total, Course course, MemberPreference pref) {
        BigDecimal history = NEUTRAL;
        if (total > 0) {
            long cnt = dist.getOrDefault(course.getCategory(), 0L);
            BigDecimal ratio = BigDecimal.valueOf(cnt)
                    .divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP);
            history = cap01(ratio.divide(new BigDecimal("0.5"), 4, RoundingMode.HALF_UP));
        }
        if (QuestionnaireSupport.hasQuestionnaire(pref)) {
            BigDecimal survey = QuestionnaireSupport.behaviorSimilarity(pref);
            if (total <= 0) {
                return survey;
            }
            return cap01(survey.multiply(new BigDecimal("0.60"))
                    .add(history.multiply(new BigDecimal("0.40"))));
        }
        return history;
    }

    /** f3 时间吻合：有问卷数据时用 C1 精细时段重合 + C2 时长扣减；老会员回退原策略 */
    private BigDecimal scoreTime(MemberPreference pref, List<CourseSchedule> cs,
                                 List<String> preferDays, Integer courseDuration) {
        if (cs.isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal surveyScore = QuestionnaireSupport.timeMatch(pref, cs, courseDuration);
        if (surveyScore != null) {
            return surveyScore;
        }
        String slot = pref.getPreferTimeSlot();
        long match = 0;
        long dayMatch = 0;
        for (CourseSchedule s : cs) {
            if (StringUtils.hasText(slot)
                    && slot.equalsIgnoreCase(TargetGoal.TimeSlot.ofHour(s.getStartTime().getHour()).getCode())) {
                match++;
            }
            if (!preferDays.isEmpty()) {
                DayOfWeek dow = s.getStartTime().getDayOfWeek();
                String brief = dow.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).toUpperCase(Locale.ROOT);
                if (preferDays.stream().anyMatch(d -> d.toUpperCase(Locale.ROOT).startsWith(brief.substring(0, 3)))) {
                    dayMatch++;
                }
            }
        }
        BigDecimal s1 = BigDecimal.valueOf(match)
                .divide(BigDecimal.valueOf(cs.size()), 4, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("0.8"));
        BigDecimal s2 = dayMatch > 0 ? new BigDecimal("0.2") : BigDecimal.ZERO;
        return cap01(s1.add(s2));
    }

    /** f4 热度：当前热度 / 全站最大热度 */
    private BigDecimal scoreHot(Course course, int maxHot) {
        int hot = course.getHotScore() == null ? 0 : course.getHotScore();
        return cap01(BigDecimal.valueOf(hot)
                .divide(BigDecimal.valueOf(maxHot), 4, RoundingMode.HALF_UP));
    }

    /** f5 教练评分：教练历史均分 / 5；偏好教练额外加权 */
    private BigDecimal scoreCoach(Course course, MemberPreference pref, Map<Long, Double> cache) {
        Double avg = cache.computeIfAbsent(course.getCoachId(),
                evaluationMapper::avgScoreByCoach);
        if (avg == null || avg <= 0) {
            avg = course.getRatingAvg() == null ? 5.0 : course.getRatingAvg().doubleValue();
        }
        BigDecimal s = BigDecimal.valueOf(avg)
                .divide(new BigDecimal("5"), 4, RoundingMode.HALF_UP);
        if (pref.getPreferCoachId() != null && pref.getPreferCoachId().equals(course.getCoachId())) {
            s = s.multiply(new BigDecimal("1.10"));
        }
        return cap01(s);
    }

    /* ==================================================================
     * 辅助方法
     * ================================================================== */

    /** 五因素加权求和：主推荐流程与单课程解释共用，保证打分口径一致 */
    private BigDecimal weightedScore(BigDecimal f1, BigDecimal f2, BigDecimal f3,
                                     BigDecimal f4, BigDecimal f5, RecommendWeightConfig weights) {
        return f1.multiply(weights.getPreference())
                .add(f2.multiply(weights.getBehavior()))
                .add(f3.multiply(weights.getTime()))
                .add(f4.multiply(weights.getHot()))
                .add(f5.multiply(weights.getCoach()))
                .setScale(4, RoundingMode.HALF_UP);
    }

    private BigDecimal cap01(BigDecimal v) {
        if (v.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        if (v.compareTo(BigDecimal.ONE) > 0) {
            return BigDecimal.ONE.setScale(4, RoundingMode.HALF_UP);
        }
        return v.setScale(4, RoundingMode.HALF_UP);
    }

    /** 会员行为画像：分类 → 次数 */
    private Map<String, Long> behaviorDistribution(Long memberId) {
        Map<String, Long> map = new HashMap<>();
        for (Map<String, Object> row : bookingMapper.memberCategoryStats(memberId)) {
            Object k = row.get("category");
            Object v = row.get("cnt");
            if (k != null && v instanceof Number n) {
                map.put(String.valueOf(k), n.longValue());
            }
        }
        return map;
    }

    private List<String> splitCsv(String text) {
        if (!StringUtils.hasText(text)) {
            return new ArrayList<>();
        }
        return Arrays.stream(text.split(",")).map(String::trim)
                .filter(StringUtils::hasText).collect(Collectors.toList());
    }

    /** recommend_log.reason 列宽 VARCHAR(500)，按字符数截断防止超长写入失败 */
    private String truncate(String text) {
        int max = 500;
        if (text == null || text.length() <= max) {
            return text;
        }
        return text.substring(0, max);
    }

    /**
     * 多样性约束：同一分类最多占结果的 maxCategoryRatio（默认 60%），
     * 避免高分课程集中在单一分类，提升推荐结果的相关性覆盖度。
     */
    private List<RecommendItemVO> applyDiversity(List<RecommendItemVO> sorted, int limit) {
        int maxPerCategory = Math.max(1,
                (int) Math.ceil(limit * props.getRecommend().getMaxCategoryRatio().doubleValue()));
        Map<String, Integer> counter = new HashMap<>();
        List<RecommendItemVO> picked = new ArrayList<>();
        List<RecommendItemVO> overflow = new ArrayList<>();
        for (RecommendItemVO vo : sorted) {
            int c = counter.getOrDefault(vo.getCategory(), 0);
            if (c < maxPerCategory) {
                counter.put(vo.getCategory(), c + 1);
                picked.add(vo);
            } else {
                overflow.add(vo);
            }
            if (picked.size() >= limit) {
                break;
            }
        }
        // 数量不足时用溢出项补齐，保证结果条数
        for (RecommendItemVO vo : overflow) {
            if (picked.size() >= limit) {
                break;
            }
            picked.add(vo);
        }
        return picked;
    }

    /** 生成自然语言推荐依据（可解释性输出） */
    private List<String> buildReasons(MemberPreference pref, Course course,
                                      List<CourseSchedule> cs,
                                      BigDecimal f1, BigDecimal f2, BigDecimal f3,
                                      BigDecimal f4, BigDecimal f5) {
        List<String> reasons = new ArrayList<>();
        List<String> likes = splitCsv(pref.getLikeCategories());
        if (likes.contains(course.getCategory())) {
            reasons.add("您偏好「" + course.getCategory() + "」类课程，本课程属于该类");
        }
        if (StringUtils.hasText(pref.getGoal()) && pref.getGoal().equals(course.getTargetGoal())) {
            reasons.add("训练目标「" + pref.getGoal() + "」与课程定位一致");
        }
        if (pref.getLevel() != null && course.getDifficulty() != null
                && pref.getLevel().equals(course.getDifficulty())) {
            reasons.add("难度与您的运动水平匹配");
        }
        if (pref.getPreferCoachId() != null && pref.getPreferCoachId().equals(course.getCoachId())) {
            reasons.add("您在偏好中标记了该教练");
        }
        // 问卷新增依据
        if (QuestionnaireSupport.hasQuestionnaire(pref)) {
            if (pref.getIntensityValue() != null) {
                reasons.add("训练强度接近您的期望（" + pref.getIntensityValue().stripTrailingZeros().toPlainString() + "）");
            }
            if (StringUtils.hasText(pref.getEnvPref())
                    && pref.getEnvPref().equalsIgnoreCase(QuestionnaireSupport.inferEnv(course.getCategory()))) {
                reasons.add("课程氛围符合您偏好的「" + QuestionnaireSupport.label(pref.getEnvPref()) + "」");
            }
            if (StringUtils.hasText(pref.getSupportPref())) {
                reasons.add("已按您的期望支持（" + QuestionnaireSupport.label(pref.getSupportPref()) + "）呈现");
            }
        }
        if (f2.compareTo(NEUTRAL) > 0) {
            reasons.add("您近期常练该分类课程，行为画像相似度高");
        }
        if (!cs.isEmpty()) {
            CourseSchedule first = cs.get(0);
            reasons.add("最近可约时段：" + first.getStartTime().toLocalDate()
                    + " " + first.getStartTime().toLocalTime().toString().substring(0, 5)
                    + "，剩余 " + (first.getCapacity() - first.getBookedCount()) + " 个名额");
        }
        if (f4.compareTo(new BigDecimal("0.6")) >= 0) {
            reasons.add("该课程近期热度较高（热度值 " + course.getHotScore() + "）");
        }
        if (f5.compareTo(new BigDecimal("0.9")) >= 0) {
            reasons.add("教练历史评分优秀（" + course.getRatingAvg() + " 分）");
        }
        reasons.add(String.format("五因素得分：偏好 %.2f / 行为 %.2f / 时间 %.2f / 热度 %.2f / 教练 %.2f",
                f1.doubleValue(), f2.doubleValue(), f3.doubleValue(),
                f4.doubleValue(), f5.doubleValue()));
        return reasons;
    }
}
