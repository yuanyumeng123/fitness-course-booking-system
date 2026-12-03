package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jsu.gym.common.PageResult;
import com.jsu.gym.dto.vo.OperationLogVO;
import com.jsu.gym.entity.SysOperationLog;
import com.jsu.gym.mapper.SysOperationLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 操作日志查询服务
 */
@Service
@RequiredArgsConstructor
public class OperationLogService {

    private final SysOperationLogMapper logMapper;

    public PageResult<OperationLogVO> pageQuery(String module, String username, String resultStatus,
                                               LocalDate from, LocalDate to,
                                               Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<SysOperationLog> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(module)) {
            w.like(SysOperationLog::getModule, module);
        }
        if (StringUtils.hasText(username)) {
            w.like(SysOperationLog::getUsername, username);
        }
        if (StringUtils.hasText(resultStatus)) {
            w.eq(SysOperationLog::getResultStatus, resultStatus);
        }
        if (from != null) {
            w.ge(SysOperationLog::getCreateTime, from.atStartOfDay());
        }
        if (to != null) {
            w.le(SysOperationLog::getCreateTime, to.atTime(LocalTime.MAX));
        }
        w.orderByDesc(SysOperationLog::getLogId);
        Page<SysOperationLog> page = logMapper.selectPage(
                new Page<>(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize), w);
        return PageResult.of(page, this::toVO);
    }

    private OperationLogVO toVO(SysOperationLog e) {
        OperationLogVO vo = new OperationLogVO();
        vo.setLogId(e.getLogId());
        vo.setUserId(e.getUserId());
        vo.setUsername(e.getUsername());
        vo.setModule(e.getModule());
        vo.setOperation(e.getOperation());
        vo.setMethod(e.getMethod());
        vo.setRequestUri(e.getRequestUri());
        vo.setRequestParam(e.getRequestParam());
        vo.setResultStatus(e.getResultStatus());
        vo.setErrorMsg(e.getErrorMsg());
        vo.setIp(e.getIp());
        vo.setCostMs(e.getCostMs());
        vo.setCreateTime(e.getCreateTime());
        return vo;
    }
}
