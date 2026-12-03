package com.jsu.gym.controller;

import com.jsu.gym.common.PageResult;
import com.jsu.gym.common.Result;
import com.jsu.gym.common.log.OperationLog;
import com.jsu.gym.common.security.RequiresPerm;
import com.jsu.gym.dto.CheckinQuery;
import com.jsu.gym.dto.CheckinRequest;
import com.jsu.gym.dto.vo.CheckinVO;
import com.jsu.gym.dto.vo.LearningRecordVO;
import com.jsu.gym.service.CheckinService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 签到核销接口：自助签到 / 教练核销 / 补签 / 学习记录
 */
@Tag(name = "04-签到核销")
@RestController
@RequestMapping("/api/checkin")
@RequiredArgsConstructor
public class CheckinController {

    private final CheckinService checkinService;

    @Operation(summary = "会员自助签到", description = "需在签到窗口内（开课前 30 分钟 ~ 开课后 20 分钟）")
    @OperationLog(module = "签到", operation = "自助签到")
    @PostMapping("/{bookingId}")
    public Result<CheckinVO> selfCheckin(@PathVariable Long bookingId) {
        return Result.success("签到成功", checkinService.selfCheckin(bookingId));
    }

    @Operation(summary = "教练核销", description = "扫码/工号核销，超出时限自动记为补签")
    @OperationLog(module = "签到", operation = "教练核销")
    @RequiresPerm("checkin:verify")
    @PostMapping("/verify")
    public Result<CheckinVO> verify(@Valid @RequestBody CheckinRequest req) {
        return Result.success("核销成功", checkinService.verifyByStaff(req.getBookingId(), req.getRemark()));
    }

    @Operation(summary = "人工补签", description = "异常处理：设备故障/临时故障等场景，必须填写原因")
    @OperationLog(module = "签到", operation = "人工补签")
    @RequiresPerm("checkin:verify")
    @PostMapping("/makeup")
    public Result<CheckinVO> makeup(@Valid @RequestBody CheckinRequest req) {
        return Result.success("补签完成", checkinService.makeup(req.getBookingId(), req.getRemark()));
    }

    @Operation(summary = "签到记录查询", description = "会员仅可见本人，教练仅可见本人课程")
    @GetMapping("/records")
    public Result<PageResult<CheckinVO>> records(CheckinQuery query) {
        return Result.success(checkinService.pageQuery(query));
    }

    @Operation(summary = "我的学习记录")
    @GetMapping("/learning-records")
    public Result<PageResult<LearningRecordVO>> learningRecords(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.success(checkinService.myLearningRecords(pageNum, pageSize));
    }

    @Operation(summary = "教练填写训练点评")
    @OperationLog(module = "签到", operation = "训练点评")
    @RequiresPerm("checkin:verify")
    @PostMapping("/comment/{bookingId}")
    public Result<Void> comment(@PathVariable Long bookingId, @RequestParam String comment) {
        checkinService.comment(bookingId, comment);
        return Result.success("点评已保存", null);
    }
}
