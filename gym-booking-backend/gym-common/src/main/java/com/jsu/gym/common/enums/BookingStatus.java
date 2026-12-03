package com.jsu.gym.common.enums;

import com.jsu.gym.common.BusinessException;
import com.jsu.gym.common.ResultCode;
import lombok.Getter;

import java.util.Arrays;

/**
 * 预约状态机（对应 PRJ-2026-013 详细设计 3.3.2）
 *
 * PENDING --审核通过--> CONFIRMED --完成--> FINISHED
 * PENDING --审核驳回--> REJECTED
 * PENDING/CONFIRMED --取消--> CANCELLED
 * CONFIRMED --未签到--> NOSHOW
 */
@Getter
public enum BookingStatus {

    PENDING("待审核"),
    CONFIRMED("已确认"),
    REJECTED("已驳回"),
    CANCELLED("已取消"),
    FINISHED("已完成"),
    NOSHOW("爽约");

    private final String label;

    BookingStatus(String label) {
        this.label = label;
    }

    public static BookingStatus of(String code) {
        return Arrays.stream(values())
                .filter(s -> s.name().equalsIgnoreCase(code))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ResultCode.PARAM_ERROR, "未知的预约状态：" + code));
    }

    /** 状态流转合法性校验 */
    public boolean canTransferTo(BookingStatus target) {
        switch (this) {
            case PENDING:
                return target == CONFIRMED || target == REJECTED || target == CANCELLED;
            case CONFIRMED:
                return target == FINISHED || target == CANCELLED || target == NOSHOW;
            default:
                return false;
        }
    }

    /** 是否占用名额（已取消/已驳回/爽约释放名额） */
    public boolean occupiesCapacity() {
        return this == PENDING || this == CONFIRMED || this == FINISHED;
    }
}
