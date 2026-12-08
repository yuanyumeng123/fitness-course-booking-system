package com.jsu.gym.util;

import com.jsu.gym.dto.QuestionnaireRequest;
import com.jsu.gym.entity.Course;
import com.jsu.gym.entity.CourseSchedule;
import com.jsu.gym.entity.MemberPreference;
import com.jsu.gym.entity.QuestionnaireAnswer;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 注册问卷（15 题）与推荐算法之间的转换与计算支持。
 * 问卷标签与系统既有枚举口径不完全一致，此处集中做映射，避免散落各处。
 *
 * @author 龙泽浩 2023400755
 */
public final class QuestionnaireSupport {

    private QuestionnaireSupport() {
    }

    private static final String SEP = ",";

    /** 个性化权重推导常量：w1+w2+w3 可分配池，w4 课程热度、w5 教练评分固定 */
    private static final BigDecimal POOL_ABC = new BigDecimal("0.70");
    private static final BigDecimal FIXED_HOT = new BigDecimal("0.15");
    private static final BigDecimal FIXED_COACH = new BigDecimal("0.15");

    /** 会员个性化权重（五项之和恒为 1.00） */
    public record PersonalWeight(BigDecimal preference, BigDecimal behavior, BigDecimal time,
                                 BigDecimal hot, BigDecimal coach) {
    }

    /** A1 目标：问卷标签 → 系统 GOALS（减脂/增肌/塑形/康复/减压） */
    private static final Map<String, String> GOAL_MAP = Map.of(
            "fatloss", "减脂", "muscle", "增肌", "relax", "减压",
            "perform", "塑形", "rehab", "康复");

    /** A2 训练形式：问卷标签 → 系统课程分类（力量/瑜伽/有氧/拉伸/搏击） */
    private static final Map<String, String> TYPE_MAP = Map.of(
            "strength", "力量", "group", "瑜伽", "cardio", "有氧",
            "functional", "拉伸", "outdoor", "搏击");

    /** A3 强度数值 → 系统 caloriePref（LOW/MEDIUM/HIGH） */
    private static final Map<BigDecimal, String> CALORIE_MAP = Map.of(
            new BigDecimal("0.30"), "LOW", new BigDecimal("0.60"), "MEDIUM", new BigDecimal("1.00"), "HIGH");

    /** 答案中文标签（统计展示用） */
    private static final Map<String, String> LABELS = buildLabels();

    private static Map<String, String> buildLabels() {
        Map<String, String> m = new HashMap<>();
        m.put("a1Goal", "首要健身目标");
        m.put("fatloss", "减脂瘦身"); m.put("muscle", "增肌塑形"); m.put("relax", "情绪调节/解压");
        m.put("perform", "运动表现提升"); m.put("rehab", "康复/改善疼痛");
        m.put("a2Types", "偏好训练形式");
        m.put("strength", "力量器械"); m.put("group", "团体课");
        // cardio 在 A2（有氧）与 B5（心血管问题）语义不同，统一改用带题目前缀的专属标签，避免裸 key 冲突
        m.put("a2:cardio", "有氧");
        m.put("functional", "功能性/体态矫正"); m.put("outdoor", "球类/户外");
        m.put("a3Intensity", "期望训练强度");
        m.put("0.3", "舒缓放松"); m.put("0.6", "适度挑战");
        m.put("a3:0.3", "舒缓放松"); m.put("a3:0.6", "适度挑战"); m.put("a3:1", "大汗淋漓/力竭");
        m.put("a4Env", "训练氛围");
        m.put("solo", "安静专注"); m.put("coach", "活跃互动"); m.put("social", "社交氛围");
        m.put("a5Parts", "改善部位");
        m.put("abdomen", "腹部核心"); m.put("glutes", "臀腿"); m.put("shoulders", "肩背");
        m.put("arms", "手臂"); m.put("full", "全身协调");
        m.put("b1Job", "职业性质");
        m.put("desk", "久坐办公"); m.put("stand", "站立走动"); m.put("labor", "体力劳动"); m.put("free", "学生/自由职业");
        m.put("b2Frequency", "每周训练次数");
        m.put("b2:0.3", "1-2次"); m.put("b2:0.7", "3-4次"); m.put("b2:1", "5次以上");
        m.put("b3Experience", "健身经验");
        m.put("0.2", "完全新手"); m.put("0.5", "半年以内"); m.put("0.8", "半年到2年");
        m.put("b3:0.2", "完全新手"); m.put("b3:0.5", "半年以内"); m.put("b3:0.8", "半年到2年"); m.put("b3:1", "2年以上");
        m.put("b4Habits", "生活习惯");
        m.put("lateNight", "经常熬夜"); m.put("heavyDiet", "饮食偏重/外卖"); m.put("lessSleep", "睡眠不足6小时");
        m.put("smokeDrink", "吸烟/饮酒"); m.put("none", "以上都没有");
        m.put("b5Limits", "身体限制");
        m.put("kneeAnkle", "膝盖/踝关节问题"); m.put("lumbarCervical", "腰椎/颈椎问题");
        m.put("shoulderWrist", "肩袖/手腕问题"); m.put("b5:cardio", "心血管/血压/血糖问题");
        m.put("c1Slots", "可到店时段");
        m.put("WD_0609", "工作日 6:00-9:00"); m.put("WD_1214", "工作日 12:00-14:00");
        m.put("WD_1820", "工作日 18:00-20:00"); m.put("WD_2022", "工作日 20:00-22:00");
        m.put("WE_0912", "周末 9:00-12:00"); m.put("WE_1418", "周末 14:00-18:00");
        m.put("WE_1821", "周末 18:00-21:00");
        m.put("c2Duration", "单次可投入时长");
        m.put("30-45", "30-45分钟"); m.put("45-60", "45-60分钟"); m.put("60-90", "60-90分钟");
        m.put("c3Feedback", "效果反馈频率");
        m.put("weekly", "每周"); m.put("biweekly", "每两周"); m.put("monthly", "每月");
        m.put("d1Support", "期望支持");
        m.put("guidance", "专业动作指导"); m.put("diet", "饮食营养建议"); m.put("companion", "监督陪伴打卡"); m.put("data", "数据变化反馈");
        m.put("d2Service", "服务形式");
        m.put("private", "一对一私教"); m.put("smallGroup", "2-4人小团课"); m.put("self", "自主训练+定期指导"); m.put("noNeed", "暂不需要");
        return m;
    }

    public static String label(String code) {
        return LABELS.getOrDefault(code, code);
    }

    /** 是否填写了问卷（任一新增结构化字段有值即视为填写） */
    public static boolean hasQuestionnaire(MemberPreference p) {
        if (p == null) {
            return false;
        }
        return p.getIntensityValue() != null || StringUtils.hasText(p.getEnvPref())
                || StringUtils.hasText(p.getJobType()) || p.getFrequencyValue() != null
                || p.getExperienceValue() != null || StringUtils.hasText(p.getAvailableSlots());
    }

    /** 是否有个性化权重（五项都有值才启用，缺一不可，避免脏数据导致权重和≠1） */
    public static boolean hasPersonalWeight(MemberPreference p) {
        return p != null && p.getPersonalWPreference() != null && p.getPersonalWBehavior() != null
                && p.getPersonalWTime() != null && p.getPersonalWHot() != null && p.getPersonalWCoach() != null;
    }

    /** 把问卷答案映射进偏好实体（注册时调用） */
    public static void applyToPreference(MemberPreference p, QuestionnaireRequest q) {
        if (q == null || p == null) {
            return;
        }
        // A1 目标 → goal；perform 在系统无对应目标，退化为塑形
        String goal = GOAL_MAP.get(q.getA1Goal());
        p.setGoal(goal != null ? goal : "塑形");
        // A2 训练形式 → likeCategories（系统课程分类）
        List<String> cats = new ArrayList<>();
        if (q.getA2Types() != null) {
            for (String t : q.getA2Types()) {
                String c = TYPE_MAP.get(t);
                if (c != null && !cats.contains(c)) {
                    cats.add(c);
                }
            }
        }
        p.setLikeCategories(join(cats));
        // A3 强度
        BigDecimal intensity = q.getA3Intensity();
        p.setIntensityValue(intensity);
        String calorie = intensity == null ? null : CALORIE_MAP.get(intensity.setScale(2, RoundingMode.HALF_UP));
        p.setCaloriePref(calorie != null ? (calorie.equals("MEDIUM") ? "MEDIUM" : calorie) : null);
        // A4 氛围
        p.setEnvPref(q.getA4Env());
        // A5 改善部位
        p.setBodyParts(join(q.getA5Parts()));
        // B1 职业
        p.setJobType(q.getB1Job());
        // B2 频率
        p.setFrequencyValue(q.getB2Frequency());
        // B3 经验 → 同时映射 level（1 入门 / 2 进阶 / 3 高级），兼容既有算法
        BigDecimal exp = q.getB3Experience();
        p.setExperienceValue(exp);
        p.setLevel(levelOf(exp));
        // B4 习惯
        p.setHabits(join(q.getB4Habits()));
        // B5 身体限制
        p.setLimitations(join(q.getB5Limits()));
        // C1 时段
        p.setAvailableSlots(join(q.getC1Slots()));
        // C1 派生 preferDays（兼容既有 w3 的星期匹配）
        p.setPreferDays(preferDaysOf(q.getC1Slots()));
        // C2 时长
        p.setSessionDuration(q.getC2Duration());
        // C3 反馈频率
        p.setFeedbackFreq(q.getC3Feedback());
        // D1/D2 话术
        p.setSupportPref(q.getD1Support());
        p.setServiceForm(q.getD2Service());
        // 新注册会员默认入门偏好教练为空、兴趣权重走数据库默认 1.00
    }

    /**
     * 根据问卷答案推导会员个性化权重。
     *
     * <p>规则：w4 课程热度、w5 教练评分问卷无对应题，固定各 0.15；剩余 0.70 由
     * A/B/C 三模块「偏好强度」按比例分摊——某模块答案越明确（数值越高、选项越具体），
     * 该因素在推荐中的占比越高。三项强度之和为 0 时（极端空答案）退回等分，保证权重可用。</p>
     *
     * <p>五项权重之和恒为 1.00：w3 = 1.00 − w1 − w2 − 0.15 − 0.15，规避逐项舍入误差。</p>
     */
    public static PersonalWeight deriveWeights(QuestionnaireRequest q) {
        if (q == null) {
            return defaultWeight();
        }
        double sA = strengthA(q);
        double sB = strengthB(q);
        double sC = strengthC(q);
        double sum = sA + sB + sC;
        if (sum <= 0) {
            return defaultWeight();
        }
        BigDecimal w1 = POOL_ABC.multiply(BigDecimal.valueOf(sA / sum))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal w2 = POOL_ABC.multiply(BigDecimal.valueOf(sB / sum))
                .setScale(2, RoundingMode.HALF_UP);
        // w3 用减法反推，保证五项之和精确为 1.00
        BigDecimal w3 = BigDecimal.ONE.subtract(w1).subtract(w2)
                .subtract(FIXED_HOT).subtract(FIXED_COACH);
        // 边界保护：极端比例下 w3 可能为负，回退等分
        if (w3.compareTo(BigDecimal.ZERO) < 0) {
            return defaultWeight();
        }
        return new PersonalWeight(w1, w2, w3, FIXED_HOT, FIXED_COACH);
    }

    private static PersonalWeight defaultWeight() {
        // 0.70 三等分，逐项舍入后用最后一项补齐到 1.00
        BigDecimal w = new BigDecimal("0.23");
        BigDecimal w3 = BigDecimal.ONE.subtract(w).subtract(w)
                .subtract(FIXED_HOT).subtract(FIXED_COACH);
        return new PersonalWeight(w, w, w3, FIXED_HOT, FIXED_COACH);
    }

    /** A 模块偏好强度：目标明确度 + 训练形式数量 + 强度数值 + 氛围明确度 + 改善部位数量 → [0,1] */
    private static double strengthA(QuestionnaireRequest q) {
        double goal = StringUtils.hasText(q.getA1Goal()) ? 1.0 : 0.0;
        double types = sizeRatio(q.getA2Types(), 2);
        double intensity = q.getA3Intensity() == null ? 0.5 : q.getA3Intensity().doubleValue();
        double env = StringUtils.hasText(q.getA4Env()) ? 1.0 : 0.0;
        double parts = sizeRatio(q.getA5Parts(), 5);
        return (goal + types + intensity + env + parts) / 5.0;
    }

    /** B 模块行为强度：职业明确度 + 频率 + 经验 + 习惯明确度 + 限制明确度 → [0,1] */
    private static double strengthB(QuestionnaireRequest q) {
        double job = StringUtils.hasText(q.getB1Job()) ? 1.0 : 0.0;
        double freq = q.getB2Frequency() == null ? 0.5 : q.getB2Frequency().doubleValue();
        double exp = q.getB3Experience() == null ? 0.5 : q.getB3Experience().doubleValue();
        double habits = sizeRatio(q.getB4Habits(), 4);
        double limits = sizeRatio(q.getB5Limits(), 4);
        return (job + freq + exp + habits + limits) / 5.0;
    }

    /** C 模块时间强度：时段数量适中度（2-3 项最高）+ 时长明确度 → [0,1] */
    private static double strengthC(QuestionnaireRequest q) {
        int slots = q.getC1Slots() == null ? 0 : q.getC1Slots().size();
        double slotScore;
        if (slots >= 2 && slots <= 3) {
            slotScore = 1.0;          // 符合建议的 2-3 项，时间画像清晰
        } else if (slots == 1) {
            slotScore = 0.6;
        } else if (slots > 3) {
            slotScore = 0.3;          // 全勾等于没填，区分度低
        } else {
            slotScore = 0.0;
        }
        double duration = StringUtils.hasText(q.getC2Duration()) ? 1.0 : 0.0;
        double feedback = StringUtils.hasText(q.getC3Feedback()) ? 1.0 : 0.0;
        return (slotScore + duration + feedback) / 3.0;
    }

    private static double sizeRatio(List<String> list, int cap) {
        if (list == null || list.isEmpty()) {
            return 0.0;
        }
        return Math.min(list.size(), cap) / (double) cap;
    }

    private static Integer levelOf(BigDecimal exp) {
        if (exp == null) {
            return 1;
        }
        double v = exp.doubleValue();
        if (v <= 0.2) {
            return 1;
        }
        if (v <= 0.5) {
            return 1;
        }
        if (v <= 0.8) {
            return 2;
        }
        return 3;
    }

    private static String preferDaysOf(List<String> slots) {
        if (slots == null || slots.isEmpty()) {
            return null;
        }
        boolean weekday = false;
        boolean weekend = false;
        for (String s : slots) {
            if (s != null && s.startsWith("WD_")) {
                weekday = true;
            } else if (s != null && s.startsWith("WE_")) {
                weekend = true;
            }
        }
        List<String> days = new ArrayList<>();
        if (weekday) {
            days.addAll(List.of("MON", "TUE", "WED", "THU", "FRI"));
        }
        if (weekend) {
            days.addAll(List.of("SAT", "SUN"));
        }
        return join(days);
    }

    /** 构建 15 题原始答案行（每题一行，数值题存数值字符串） */
    public static List<QuestionnaireAnswer> buildAnswers(Long memberId, QuestionnaireRequest q) {
        List<QuestionnaireAnswer> list = new ArrayList<>();
        if (q == null) {
            return list;
        }
        add(list, memberId, "A1", "a1", q.getA1Goal());
        add(list, memberId, "A2", "a2", join(q.getA2Types()));
        add(list, memberId, "A3", "a3", num(q.getA3Intensity()));
        add(list, memberId, "A4", "a4", q.getA4Env());
        add(list, memberId, "A5", "a5", join(q.getA5Parts()));
        add(list, memberId, "B1", "b1", q.getB1Job());
        add(list, memberId, "B2", "b2", num(q.getB2Frequency()));
        add(list, memberId, "B3", "b3", num(q.getB3Experience()));
        add(list, memberId, "B4", "b4", join(q.getB4Habits()));
        add(list, memberId, "B5", "b5", join(q.getB5Limits()));
        add(list, memberId, "C1", "c1", join(q.getC1Slots()));
        add(list, memberId, "C2", "c2", q.getC2Duration());
        add(list, memberId, "C3", "c3", q.getC3Feedback());
        add(list, memberId, "D1", "d1", q.getD1Support());
        add(list, memberId, "D2", "d2", q.getD2Service());
        return list;
    }

    private static void add(List<QuestionnaireAnswer> list, Long memberId, String code, String prefix, String value) {
        if (!StringUtils.hasText(value)) {
            return;
        }
        QuestionnaireAnswer a = new QuestionnaireAnswer();
        a.setMemberId(memberId);
        a.setQuestionCode(code);
        a.setAnswerValue(value);
        StringBuilder labels = new StringBuilder();
        for (String v : value.split(SEP)) {
            String key = v.trim();
            // 数值题优先取「题目前缀:数值」专用标签，否则取通用标签
            String label = LABELS.getOrDefault(prefix + ":" + key, label(key));
            if (labels.length() > 0) {
                labels.append("、");
            }
            labels.append(label);
        }
        a.setAnswerLabel(labels.toString());
        list.add(a);
    }

    private static String num(BigDecimal v) {
        return v == null ? null : v.stripTrailingZeros().toPlainString();
    }

    private static String join(List<String> list) {
        if (list == null || list.isEmpty()) {
            return null;
        }
        return list.stream().filter(StringUtils::hasText).map(String::trim).distinct().collect(Collectors.joining(SEP));
    }

    /* ===================== 推荐算法计算辅助 ===================== */

    /** 课程氛围推断：瑜伽/拉伸→solo，有氧/搏击→social，力量→coach */
    public static String inferEnv(String category) {
        if (!StringUtils.hasText(category)) {
            return null;
        }
        if (category.equals("瑜伽") || category.equals("拉伸")) {
            return "solo";
        }
        if (category.equals("有氧") || category.equals("搏击")) {
            return "social";
        }
        if (category.equals("力量")) {
            return "coach";
        }
        return null;
    }

    /** 课程强度值：难度 1/2/3 → 0.33/0.67/1.00，与会员 A3 同口径 */
    public static BigDecimal courseIntensity(Integer difficulty) {
        if (difficulty == null) {
            return new BigDecimal("0.50");
        }
        return switch (difficulty) {
            case 1 -> new BigDecimal("0.33");
            case 2 -> new BigDecimal("0.67");
            case 3 -> new BigDecimal("1.00");
            default -> new BigDecimal("0.50");
        };
    }

    /** B5  cardio（心血管/血压/血糖）→ 对高强度课程硬排除 */
    public static boolean isHighRisk(MemberPreference p, Course course) {
        if (p == null || !StringUtils.hasText(p.getLimitations())) {
            return false;
        }
        if (!Arrays.asList(p.getLimitations().split(SEP)).contains("cardio")) {
            return false;
        }
        return (course.getDifficulty() != null && course.getDifficulty() >= 3)
                || (course.getCalorie() != null && course.getCalorie() >= 500);
    }

    /** w2 行为相似：会员问卷行为向量与固定高留存基准向量的中心化余弦相似度（0~1） */
    private static final double[] BASE = {0.2, 0.7, 0.6, 1.0};

    public static BigDecimal behaviorSimilarity(MemberPreference p) {
        double job = switch (p.getJobType() == null ? "" : p.getJobType()) {
            case "stand" -> 0.5;
            case "labor" -> 0.8;
            case "free" -> 0.6;
            default -> 0.2; // desk
        };
        double freq = p.getFrequencyValue() == null ? 0.5 : p.getFrequencyValue().doubleValue();
        double exp = p.getExperienceValue() == null ? 0.5 : p.getExperienceValue().doubleValue();
        double habit = habitScore(p.getHabits());
        double[] v = {job, freq, exp, habit};
        return BigDecimal.valueOf(centeredCosine(v, BASE));
    }

    private static double habitScore(String habits) {
        if (!StringUtils.hasText(habits)) {
            return 0.5;
        }
        List<String> h = Arrays.asList(habits.split(SEP));
        if (h.contains("none")) {
            return 1.0;
        }
        return Math.max(0.0, 1.0 - 0.25 * h.size());
    }

    /** 中心化余弦：各维度先减 0.5 再算余弦，映射到 [0,1]，提升正向量场景的区分度 */
    private static double centeredCosine(double[] a, double[] b) {
        double dot = 0.0, na = 0.0, nb = 0.0;
        for (int i = 0; i < a.length; i++) {
            double x = a[i] - 0.5;
            double y = b[i] - 0.5;
            dot += x * y;
            na += x * x;
            nb += y * y;
        }
        if (na == 0 || nb == 0) {
            return 0.5;
        }
        double cos = dot / (Math.sqrt(na) * Math.sqrt(nb));
        return Math.round(((cos + 1.0) / 2.0) * 10000.0) / 10000.0;
    }

    /** C1 时段编码 → [工作日?, 起, 止] */
    private static final Map<String, int[]> SLOTS = Map.of(
            "WD_0609", new int[]{0, 6, 9}, "WD_1214", new int[]{0, 12, 14},
            "WD_1820", new int[]{0, 18, 20}, "WD_2022", new int[]{0, 20, 22},
            "WE_0912", new int[]{1, 9, 12}, "WE_1418", new int[]{1, 14, 18},
            "WE_1821", new int[]{1, 18, 21});

    /** w3 时间吻合：可用时段∩排课时段的重合小时数 ÷ 会员总可用小时数；时长不匹配扣 0.3 */
    public static BigDecimal timeMatch(MemberPreference p, List<CourseSchedule> cs, Integer courseDuration) {
        if (!StringUtils.hasText(p.getAvailableSlots())) {
            return null; // 无问卷数据，回退旧算法
        }
        List<int[]> slots = new ArrayList<>();
        int totalHours = 0;
        for (String code : p.getAvailableSlots().split(SEP)) {
            int[] slot = SLOTS.get(code.trim());
            if (slot != null) {
                slots.add(slot);
                totalHours += slot[2] - slot[1];
            }
        }
        if (slots.isEmpty()) {
            return null;
        }
        // 取单个时段与会员可用时段的最大重合小时数
        double bestOverlap = 0;
        for (CourseSchedule s : cs) {
            if (s.getStartTime() == null || s.getEndTime() == null) {
                continue;
            }
            DayOfWeek dow = s.getStartTime().getDayOfWeek();
            boolean weekend = dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY;
            int sh = s.getStartTime().getHour();
            int eh = s.getEndTime().getHour() + (s.getEndTime().getMinute() > 0 ? 1 : 0);
            double overlap = 0;
            for (int[] slot : slots) {
                if (slot[0] != (weekend ? 1 : 0)) {
                    continue;
                }
                overlap = Math.max(overlap, Math.max(0, Math.min(eh, slot[2]) - Math.max(sh, slot[1])));
            }
            bestOverlap = Math.max(bestOverlap, overlap);
        }
        double ratio = bestOverlap / totalHours;
        BigDecimal score = BigDecimal.valueOf(Math.min(1.0, ratio)).setScale(4, RoundingMode.HALF_UP);
        // C2 时长不匹配扣减 0.3
        Integer maxMins = durationMax(p.getSessionDuration());
        if (maxMins != null && courseDuration != null && courseDuration > maxMins) {
            score = score.subtract(new BigDecimal("0.30"));
        }
        if (score.compareTo(BigDecimal.ZERO) < 0) {
            score = BigDecimal.ZERO;
        }
        return score.setScale(4, RoundingMode.HALF_UP);
    }

    private static Integer durationMax(String code) {
        if (code == null) {
            return null;
        }
        return switch (code) {
            case "30-45" -> 45;
            case "45-60" -> 60;
            case "60-90" -> 90;
            default -> null;
        };
    }
}
