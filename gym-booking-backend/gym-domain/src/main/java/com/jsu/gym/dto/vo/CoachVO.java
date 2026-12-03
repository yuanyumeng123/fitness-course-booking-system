package com.jsu.gym.dto.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 教练简要信息（下拉选择场景，仅暴露必要字段，不含手机号等敏感信息）
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class CoachVO implements Serializable {

    private Long userId;
    private String username;
    private String realName;
}
