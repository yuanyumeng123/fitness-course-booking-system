package com.jsu.gym.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

import java.io.Serializable;

/**
 * 会员偏好保存请求（推荐算法因素 1 的特征来源）
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class PreferenceRequest implements Serializable {

    /** 健身目标（增肌/减脂/塑形/健康），与推荐引擎的 TargetGoal 口径一致 */
    @Size(max = 20, message = "健身目标不合法")
    private String goal;

    /** 训练水平 1-3（与课程难度同口径） */
    @Min(value = 1, message = "训练水平取值 1-3")
    @Max(value = 3, message = "训练水平取值 1-3")
    private Integer level;

    @Size(max = 5, message = "偏好分类最多选择 5 个")
    private List<String> likeCategories;

    @Size(max = 5, message = "排斥分类最多选择 5 个")
    private List<String> dislikeCategories;

    @Size(max = 20, message = "偏好时段不合法")
    private String preferTimeSlot;

    @Size(max = 7, message = "偏好星期最多 7 天")
    private List<String> preferDays;

    private Long preferCoachId;

    @Size(max = 20, message = "热量偏好不合法")
    private String caloriePref;

}
