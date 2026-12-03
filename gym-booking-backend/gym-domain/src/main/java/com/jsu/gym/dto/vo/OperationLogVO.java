package com.jsu.gym.dto.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalDate;

import java.io.Serializable;

/**
 * 操作日志对象
 *
 * @author 龙泽浩 2023400755
 */
@Data
public class OperationLogVO implements Serializable {

    private Long logId;
    private Long userId;
    private String username;
    private String module;
    private String operation;
    private String method;
    private String requestUri;
    private String requestParam;
    private String resultStatus;
    private String errorMsg;
    private String ip;
    private Long costMs;
    private LocalDateTime createTime;

}
