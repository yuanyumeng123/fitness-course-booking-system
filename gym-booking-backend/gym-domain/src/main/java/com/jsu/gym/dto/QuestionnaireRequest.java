package com.jsu.gym.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 注册调查问卷请求（15 题，砍掉 D3 预算区间）。
 * 数值题（A3/B2/B3）直接提交 0~1 的数值，避免服务端再做文字→数值转换。
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class QuestionnaireRequest implements Serializable {

    /** A1 首要健身目标：fatloss/muscle/relax/perform/rehab */
    @NotNull(message = "请选择首要健身目标")
    @Size(max = 20, message = "健身目标不合法")
    private String a1Goal;

    /** A2 偏好训练形式（最多 2 项）：strength/group/cardio/functional/outdoor */
    @Size(max = 2, message = "训练形式最多选择 2 项")
    private List<String> a2Types;

    /** A3 期望训练强度数值：0.3/0.6/1.0 */
    @NotNull(message = "请选择训练强度")
    @DecimalMin(value = "0", message = "强度数值不合法")
    @DecimalMax(value = "1", message = "强度数值不合法")
    private BigDecimal a3Intensity;

    /** A4 训练氛围：solo/coach/social */
    @Size(max = 20, message = "训练氛围不合法")
    private String a4Env;

    /** A5 改善部位（可多选）：abdomen/glutes/shoulders/arms/full */
    @Size(max = 5, message = "改善部位最多 5 项")
    private List<String> a5Parts;

    /** B1 职业：desk/stand/labor/free */
    @Size(max = 20, message = "职业不合法")
    private String b1Job;

    /** B2 每周训练次数数值：0.3/0.7/1.0 */
    @DecimalMin(value = "0", message = "训练次数数值不合法")
    @DecimalMax(value = "1", message = "训练次数数值不合法")
    private BigDecimal b2Frequency;

    /** B3 健身经验数值：0.2/0.5/0.8/1.0 */
    @DecimalMin(value = "0", message = "健身经验数值不合法")
    @DecimalMax(value = "1", message = "健身经验数值不合法")
    private BigDecimal b3Experience;

    /** B4 习惯（可多选）：lateNight/heavyDiet/lessSleep/smokeDrink/none */
    @Size(max = 5, message = "习惯最多 5 项")
    private List<String> b4Habits;

    /** B5 身体限制（可多选）：none/kneeAnkle/lumbarCervical/shoulderWrist/cardio */
    @Size(max = 5, message = "身体限制最多 5 项")
    private List<String> b5Limits;

    /** C1 可到店时段编码（建议 2-3 项）：WD_0609/WD_1214/WD_1820/WD_2022/WE_0912/WE_1418/WE_1821 */
    @Size(max = 7, message = "时段最多 7 项")
    private List<String> c1Slots;

    /** C2 单次时长：30-45/45-60/60-90 */
    @Size(max = 20, message = "时长不合法")
    private String c2Duration;

    /** C3 反馈频率：weekly/biweekly/monthly */
    @Size(max = 20, message = "反馈频率不合法")
    private String c3Feedback;

    /** D1 期望支持：guidance/diet/companion/data */
    @Size(max = 20, message = "期望支持不合法")
    private String d1Support;

    /** D2 服务形式：private/smallGroup/self/none */
    @Size(max = 20, message = "服务形式不合法")
    private String d2Service;
}
