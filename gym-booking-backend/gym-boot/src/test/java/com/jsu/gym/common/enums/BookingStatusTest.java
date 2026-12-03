package com.jsu.gym.common.enums;

import com.jsu.gym.common.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 预约状态机单元测试：覆盖全部合法流转与典型非法流转
 */
@DisplayName("预约状态机")
class BookingStatusTest {

    @Test
    @DisplayName("待审核 → 已确认 / 已驳回 / 已取消 合法")
    void pendingTransfers() {
        assertTrue(BookingStatus.PENDING.canTransferTo(BookingStatus.CONFIRMED));
        assertTrue(BookingStatus.PENDING.canTransferTo(BookingStatus.REJECTED));
        assertTrue(BookingStatus.PENDING.canTransferTo(BookingStatus.CANCELLED));
    }

    @Test
    @DisplayName("待审核 不能直接变为 已完成 / 爽约")
    void pendingIllegal() {
        assertFalse(BookingStatus.PENDING.canTransferTo(BookingStatus.FINISHED));
        assertFalse(BookingStatus.PENDING.canTransferTo(BookingStatus.NOSHOW));
    }

    @Test
    @DisplayName("已确认 → 已完成 / 已取消 / 爽约 合法")
    void confirmedTransfers() {
        assertTrue(BookingStatus.CONFIRMED.canTransferTo(BookingStatus.FINISHED));
        assertTrue(BookingStatus.CONFIRMED.canTransferTo(BookingStatus.CANCELLED));
        assertTrue(BookingStatus.CONFIRMED.canTransferTo(BookingStatus.NOSHOW));
    }

    @Test
    @DisplayName("终态不可再流转")
    void terminalStates() {
        for (BookingStatus t : BookingStatus.values()) {
            assertFalse(BookingStatus.FINISHED.canTransferTo(t), "已完成不应流转到 " + t);
            assertFalse(BookingStatus.CANCELLED.canTransferTo(t), "已取消不应流转到 " + t);
            assertFalse(BookingStatus.REJECTED.canTransferTo(t), "已驳回不应流转到 " + t);
        }
    }

    @Test
    @DisplayName("只有待审核/已确认/已完成占用名额")
    void capacityOccupied() {
        assertTrue(BookingStatus.PENDING.occupiesCapacity());
        assertTrue(BookingStatus.CONFIRMED.occupiesCapacity());
        assertTrue(BookingStatus.FINISHED.occupiesCapacity());
        assertFalse(BookingStatus.CANCELLED.occupiesCapacity());
        assertFalse(BookingStatus.REJECTED.occupiesCapacity());
        assertFalse(BookingStatus.NOSHOW.occupiesCapacity());
    }

    @Test
    @DisplayName("非法状态码解析应抛出 1001")
    void illegalCode() {
        BusinessException e = assertThrows(BusinessException.class, () -> BookingStatus.of("UNKNOWN"));
        assertEquals(1001, e.getCode());
    }

    @Test
    @DisplayName("状态解析大小写不敏感")
    void caseInsensitive() {
        assertEquals(BookingStatus.CONFIRMED, BookingStatus.of("confirmed"));
    }
}
