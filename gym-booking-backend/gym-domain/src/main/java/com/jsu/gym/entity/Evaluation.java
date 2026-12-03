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

/**
 * 服务评价表（表 evaluation）
 *
 * @author 龙泽浩 2023400755
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("evaluation")
public class Evaluation {

    @TableId(value = "evaluation_id", type = IdType.AUTO)
    private Long evaluationId;
    private Long bookingId;
    private Long memberId;
    private Long courseId;
    private Long coachId;
    private Integer score;
    private Integer coachScore;
    private String content;
    private Integer anonymous;
    private String replyContent;
    private LocalDateTime replyTime;
    private Integer status;
    private LocalDateTime createTime;

}
