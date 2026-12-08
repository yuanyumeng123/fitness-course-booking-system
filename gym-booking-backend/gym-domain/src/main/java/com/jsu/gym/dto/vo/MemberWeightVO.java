package com.jsu.gym.dto.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会员个性化推荐权重（管理端查看，由注册问卷推导）
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class MemberWeightVO {

    private Long memberId;
    private String username;
    private String realName;
    private BigDecimal preference;
    private BigDecimal behavior;
    private BigDecimal time;
    private BigDecimal hot;
    private BigDecimal coach;
    /** 五项权重之和，恒为 1.00 */
    private BigDecimal sum;
    private LocalDateTime createTime;
}
