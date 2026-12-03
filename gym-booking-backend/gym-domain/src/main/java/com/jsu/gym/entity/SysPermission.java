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
 * 权限表（表 sys_permission）
 *
 * @author 龙泽浩 2023400755
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("sys_permission")
public class SysPermission {

    @TableId(value = "permission_id", type = IdType.AUTO)
    private Long permissionId;
    private String permCode;
    private String permName;
    private String permType;
    private Long parentId;
    private String path;
    private Integer sort;

}
