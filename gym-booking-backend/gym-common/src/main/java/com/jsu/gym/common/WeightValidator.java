package com.jsu.gym.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 推荐权重校验器：独立成工具类，便于对边界条件做单元测试
 *
 * 约束：五项权重之和必须等于 1.0（允许 ±0.001 误差），单项取值范围 [0,1]
 */
public final class WeightValidator {

    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal TOLERANCE = new BigDecimal("0.001");

    private WeightValidator() {
    }

    /**
     * 校验五项权重
     *
     * @throws BusinessException 权重非法时抛出（3051 权重和异常 / 1001 单项越界）
     */
    public static void validate(BigDecimal preference, BigDecimal behavior,
                                BigDecimal time, BigDecimal hot, BigDecimal coach) {
        BigDecimal[] arr = {preference, behavior, time, hot, coach};
        for (BigDecimal v : arr) {
            if (v == null) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "权重项不能为空");
            }
            if (v.compareTo(BigDecimal.ZERO) < 0 || v.compareTo(ONE) > 0) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "单项权重需在 0-1 之间");
            }
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal v : arr) {
            sum = sum.add(v);
        }
        if (sum.subtract(ONE).abs().compareTo(TOLERANCE) > 0) {
            throw new BusinessException(ResultCode.WEIGHT_SUM_ILLEGAL,
                    "五项权重之和必须等于 1.0，当前为 " + sum.setScale(2, RoundingMode.HALF_UP));
        }
    }

    public static boolean isValid(BigDecimal... weights) {
        try {
            if (weights.length != 5) {
                return false;
            }
            validate(weights[0], weights[1], weights[2], weights[3], weights[4]);
            return true;
        } catch (BusinessException e) {
            return false;
        }
    }
}
