package com.jsu.gym.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.EqualsAndHashCode;


/**
 * 健身场地表（表 gym_venue）
 *
 * @author 龙泽浩 2023400755
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("gym_venue")
public class GymVenue {

    @TableId(value = "venue_id", type = IdType.AUTO)
    private Long venueId;
    private String venueName;
    private String location;
    private Integer capacity;
    private String venueType;
    private Integer status;
    private String remark;

}
