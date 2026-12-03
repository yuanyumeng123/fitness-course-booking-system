package com.jsu.gym.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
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
    private LocalDateTime updateTime;
    private LocalDateTime createTime;

}
