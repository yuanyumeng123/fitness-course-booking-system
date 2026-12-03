package com.jsu.gym.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 推荐权重校验器单元测试（边界条件验证）
 */
@DisplayName("推荐权重校验器")
class WeightValidatorTest {

    private BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    @Test
    @DisplayName("默认权重之和为 1.0，校验通过")
    void shouldPassDefaultWeights() {
        assertTrue(WeightValidator.isValid(d("0.30"), d("0.20"), d("0.20"), d("0.15"), d("0.15")));
    }

    @Test
    @DisplayName("权重和误差在 ±0.001 内视为合法")
    void shouldTolerateTinyError() {
        assertTrue(WeightValidator.isValid(d("0.301"), d("0.20"), d("0.20"), d("0.15"), d("0.15")));
        assertTrue(WeightValidator.isValid(d("0.299"), d("0.20"), d("0.20"), d("0.15"), d("0.15")));
    }

    @Test
    @DisplayName("权重和偏差超过容差应抛出 3051")
    void shouldRejectWrongSum() {
        BusinessException e = assertThrows(BusinessException.class,
                () -> WeightValidator.validate(d("0.50"), d("0.50"), d("0.50"), d("0.15"), d("0.15")));
        assertEquals(ResultCode.WEIGHT_SUM_ILLEGAL.getCode(), e.getCode());
    }

    @Test
    @DisplayName("单项权重越界应抛出 1001")
    void shouldRejectOutOfRangeWeight() {
        BusinessException e = assertThrows(BusinessException.class,
                () -> WeightValidator.validate(d("1.20"), d("-0.20"), d("0.0"), d("0.0"), d("0.0")));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
    }

    @Test
    @DisplayName("全 0 权重不合法（无法形成有效排序）")
    void shouldRejectAllZero() {
        assertFalse(WeightValidator.isValid(d("0.00"), d("0.00"), d("0.00"), d("0.00"), d("0.00")));
    }

    @Test
    @DisplayName("极端配置：单因素独占 1.0 合法")
    void shouldAcceptSingleFactor() {
        assertTrue(WeightValidator.isValid(d("1.00"), d("0.00"), d("0.00"), d("0.00"), d("0.00")));
    }
}
