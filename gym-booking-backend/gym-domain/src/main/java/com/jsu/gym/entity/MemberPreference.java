package com.jsu.gym.entity;

import com.baomidou.mybatisplus.annotation.IdType;

import com.baomidou.mybatisplus.annotation.TableId;

import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import java.math.BigDecimal;

/**
 * 会员偏好表（表 member_preference）
 *
 * @author 龙泽浩 2023400755
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("member_preference")
public class MemberPreference {

    @TableId(value = "pref_id", type = IdType.AUTO)
    private Long prefId;
    private Long memberId;
    private String goal;
    private Integer level;
    private String likeCategories;
    private String dislikeCategories;
    private String preferTimeSlot;
    private String preferDays;
    private Long preferCoachId;
    private String caloriePref;
    private BigDecimal interestWeight;

    /** 注册问卷结构化字段（15 题，喂给 w1/w2/w3 与推荐话术） */
    private BigDecimal intensityValue;   // A3 训练强度数值 0.30/0.60/1.00
    private String envPref;              // A4 训练氛围 solo/coach/social
    private String bodyParts;            // A5 改善部位，逗号分隔
    private String jobType;              // B1 职业 desk/stand/labor/free
    private BigDecimal frequencyValue;   // B2 每周训练次数数值
    private BigDecimal experienceValue;  // B3 健身经验数值
    private String habits;               // B4 习惯，逗号分隔
    private String limitations;          // B5 身体限制，逗号分隔
    private String availableSlots;       // C1 可到店时段编码，逗号分隔
    private String sessionDuration;      // C2 单次时长
    private String feedbackFreq;         // C3 反馈频率
    private String supportPref;          // D1 期望支持
    private String serviceForm;          // D2 服务形式

    /** 注册问卷推导的个性化推荐权重（五项之和恒为 1.00；为空则回退全局生效版本） */
    private BigDecimal personalWPreference; // w1 偏好匹配
    private BigDecimal personalWBehavior;   // w2 行为相似
    private BigDecimal personalWTime;       // w3 时间吻合
    private BigDecimal personalWHot;        // w4 课程热度
    private BigDecimal personalWCoach;      // w5 教练评分

    private LocalDateTime updateTime;
    private LocalDateTime createTime;

}
