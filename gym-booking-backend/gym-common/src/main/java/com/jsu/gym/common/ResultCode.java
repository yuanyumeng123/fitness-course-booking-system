package com.jsu.gym.common;

import lombok.Getter;

/**
 * 统一响应码（对应 PRJ-2026-013 详细设计 错误码段规范）
 * 0 成功 / 1xxx 通用 / 2xxx 认证权限 / 3xxx 业务规则 / 4xxx 数据 / 5xxx 系统
 */
@Getter
public enum ResultCode {

    SUCCESS(0, "操作成功"),

    /* 1xxx 通用 */
    PARAM_ERROR(1001, "请求参数不合法"),
    NOT_FOUND(1002, "请求的资源不存在"),
    METHOD_NOT_ALLOWED(1003, "请求方法不支持"),
    REPEAT_SUBMIT(1004, "请勿重复提交"),

    /* 2xxx 认证与权限 */
    UNAUTHORIZED(2001, "未登录或登录已过期"),
    LOGIN_FAILED(2002, "账号或密码错误"),
    ACCOUNT_DISABLED(2003, "账号已被禁用"),
    TOKEN_INVALID(2004, "登录凭证无效"),
    FORBIDDEN(2005, "无权限执行该操作"),
    ACCOUNT_LOCKED(2006, "登录失败次数过多，账号已临时锁定"),
    REGISTER_PENDING(2007, "注册申请正在等待管理员审核"),
    REGISTER_REJECTED(2008, "注册申请已被拒绝"),

    /* 3xxx 业务规则 */
    SCHEDULE_CLOSED(3001, "该时段未开放预约"),
    SCHEDULE_FULL(3002, "该时段名额已满"),
    BOOKING_DEADLINE_PASSED(3003, "已超过预约截止时间"),
    CONFLICT_VENUE(3011, "场地已被占用，请选择其他时段"),
    CONFLICT_COACH(3012, "教练在该时段已有课程安排"),
    CONFLICT_MEMBER_TIME(3013, "您在该时段已有其他预约"),
    CONFLICT_DAILY_LIMIT(3014, "已达到每日预约上限"),
    CONFLICT_DUPLICATE(3015, "您已预约该时段，请勿重复提交"),
    BOOKING_NOT_FOUND(3021, "预约记录不存在"),
    BOOKING_STATUS_ILLEGAL(3022, "当前预约状态不允许该操作"),
    BOOKING_NOT_OWNED(3023, "只能操作本人的预约记录"),
    CANCEL_LIMIT_EXCEEDED(3024, "本周取消次数已达上限"),
    CHECKIN_WINDOW_CLOSED(3031, "不在签到时间窗口内"),
    CHECKIN_ALREADY_DONE(3032, "该预约已完成签到"),
    EVALUATION_NOT_ALLOWED(3041, "课程未完成，暂不能评价"),
    EVALUATION_ALREADY_DONE(3042, "该课程已评价过"),
    WEIGHT_SUM_ILLEGAL(3051, "五项权重之和必须等于 1.0"),
    PREFERENCE_EMPTY(3061, "请先完善健身偏好后再获取推荐"),

    /* 4xxx 数据 */
    DATA_DUPLICATED(4001, "数据已存在"),
    DATA_CONFLICT(4002, "数据已被他人修改，请刷新后重试"),

    /* 5xxx 系统 */
    SYSTEM_ERROR(5000, "系统内部错误，请稍后重试"),
    REMOTE_ERROR(5001, "外部服务调用失败");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
