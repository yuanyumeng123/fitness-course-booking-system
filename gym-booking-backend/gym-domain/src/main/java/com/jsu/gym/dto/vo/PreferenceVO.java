package com.jsu.gym.dto.vo;

import lombok.Data;

import java.util.List;
import java.math.BigDecimal;

import java.io.Serializable;

/**
 * 会员偏好对象
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class PreferenceVO implements Serializable {

    private Long memberId;
    private String goal;
    private Integer level;
    private List<String> likeCategories;
    private List<String> dislikeCategories;
    private String preferTimeSlot;
    private List<String> preferDays;
    private Long preferCoachId;
    private String caloriePref;
    private BigDecimal interestWeight;

}
