package com.jsu.gym.common.enums;

import lombok.Getter;

/**
 * 健身目标与偏好强度枚举（推荐特征取值域）
 */
public final class TargetGoal {

    private TargetGoal() {
    }

    @Getter
    public enum Goal {
        LOSE_FAT("减脂", "减脂"),
        GAIN_MUSCLE("增肌", "增肌"),
        SHAPE("塑形", "塑形"),
        REHAB("康复", "康复"),
        RELAX("减压", "减压");

        private final String code;
        private final String label;

        Goal(String code, String label) {
            this.code = code;
            this.label = label;
        }
    }

    @Getter
    public enum TimeSlot {
        MORNING("MORNING", 6, 12),
        AFTERNOON("AFTERNOON", 12, 18),
        EVENING("EVENING", 18, 24);

        private final String code;
        private final int fromHour;
        private final int toHour;

        TimeSlot(String code, int fromHour, int toHour) {
            this.code = code;
            this.fromHour = fromHour;
            this.toHour = toHour;
        }

        /** 判断小时落在哪个时段 */
        public static TimeSlot ofHour(int hour) {
            if (hour >= MORNING.fromHour && hour < MORNING.toHour) {
                return MORNING;
            }
            if (hour >= AFTERNOON.fromHour && hour < AFTERNOON.toHour) {
                return AFTERNOON;
            }
            return EVENING;
        }
    }

    @Getter
    public enum Intensity {
        LOW("LOW", "低强度"),
        MID("MID", "中等强度"),
        HIGH("HIGH", "高强度");

        private final String code;
        private final String label;

        Intensity(String code, String label) {
            this.code = code;
            this.label = label;
        }
    }
}
