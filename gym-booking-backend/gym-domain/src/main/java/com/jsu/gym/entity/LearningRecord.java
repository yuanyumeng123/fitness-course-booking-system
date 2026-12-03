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
 * 学习记录表（表 learning_record）
 *
 * @author 龙泽浩 2023400755
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("learning_record")
public class LearningRecord {

    @TableId(value = "record_id", type = IdType.AUTO)
    private Long recordId;
    private Long bookingId;
    private Long memberId;
    private Long courseId;
    private Integer actualDuration;
    private Integer calorieBurn;
    private Integer intensity;
    private String notes;
    private String coachComment;
    private LocalDateTime completeTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

}
