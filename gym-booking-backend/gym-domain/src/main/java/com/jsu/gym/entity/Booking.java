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
 * 预约表（表 booking）
 *
 * @author 龙泽浩 2023400755
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("booking")
public class Booking {

    @TableId(value = "booking_id", type = IdType.AUTO)
    private Long bookingId;
    private String bookingNo;
    private Long memberId;
    private Long scheduleId;
    private Long courseId;
    private String status;
    private LocalDateTime bookTime;
    private LocalDateTime auditTime;
    private Long auditorId;
    private String auditRemark;
    private LocalDateTime cancelTime;
    private String cancelReason;
    private String remark;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

}
