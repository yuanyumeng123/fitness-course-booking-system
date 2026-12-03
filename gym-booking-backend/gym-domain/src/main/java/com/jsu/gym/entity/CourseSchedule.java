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
 * 课程开放时段表（表 course_schedule）
 *
 * @author 龙泽浩 2023400755
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("course_schedule")
public class CourseSchedule {

    @TableId(value = "schedule_id", type = IdType.AUTO)
    private Long scheduleId;
    private Long courseId;
    private Long coachId;
    private Long venueId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer capacity;
    private Integer bookedCount;
    private LocalDateTime bookingDeadline;
    private Integer status;
    private String remark;
    @Version
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

}
