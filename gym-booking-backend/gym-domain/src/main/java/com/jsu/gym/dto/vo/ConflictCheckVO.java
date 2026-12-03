package com.jsu.gym.dto.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

import java.io.Serializable;

/**
 * 冲突检测结果（可解释性输出）
 *
 * @author 龙泽浩 2023400755
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConflictCheckVO implements Serializable {

    private Boolean pass;
    /** 命中的规则编号，如 R4 */
    private String hitRule;
    /** 人类可读的原因 */
    private String message;
    /** 供前端展示的补充信息 */
    private List<String> details;

}
