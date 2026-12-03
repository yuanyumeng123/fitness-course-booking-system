package com.jsu.gym.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 业务规则可配置项（application.yml 中 gym.* 绑定）
 * 将业务规则外置，避免硬编码，便于按场馆实际运营策略调整
 */
@Data
@Component
@ConfigurationProperties(prefix = "gym")
public class GymProperties {

    private Jwt jwt = new Jwt();
    private Booking booking = new Booking();
    private Checkin checkin = new Checkin();
    private Recommend recommend = new Recommend();

    @Data
    public static class Jwt {
        private String secret;
        private long expireMinutes = 120;
        private String header = "Authorization";
        private String prefix = "Bearer ";
    }

    @Data
    public static class Booking {
        /** 开课前多久停止预约（分钟） */
        private int deadlineBeforeStartMinutes = 30;
        /** 每日预约上限 */
        private int dailyLimit = 3;
        /** 每周取消上限 */
        private int weeklyCancelLimit = 5;
    }

    @Data
    public static class Checkin {
        /** 签到窗口：开课前 N 分钟开启 */
        private int windowOpenBeforeMinutes = 30;
        /** 签到窗口：开课后 N 分钟关闭 */
        private int windowCloseAfterMinutes = 20;
    }

    @Data
    public static class Recommend {
        private DefaultWeights defaultWeights = new DefaultWeights();
        private int topN = 10;
        private BigDecimal maxCategoryRatio = new BigDecimal("0.6");
    }

    @Data
    public static class DefaultWeights {
        private BigDecimal preference = new BigDecimal("0.30");
        private BigDecimal behavior = new BigDecimal("0.20");
        private BigDecimal time = new BigDecimal("0.20");
        private BigDecimal hot = new BigDecimal("0.15");
        private BigDecimal coach = new BigDecimal("0.15");
    }
}
