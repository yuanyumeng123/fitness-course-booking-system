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
 * 签到核销记录表（表 checkin_record）
 *
 * @author 龙泽浩 2023400755
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("checkin_record")
public class CheckinRecord {

    @TableId(value = "checkin_id", type = IdType.AUTO)
    private Long checkinId;
    private Long bookingId;
    private Long memberId;
    private Long scheduleId;
    private LocalDateTime checkinTime;
    private String checkinType;
    private Long operatorId;
    private String device;
    private String status;
    private String remark;
    private LocalDateTime createTime;

}
