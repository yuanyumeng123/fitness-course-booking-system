package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jsu.gym.common.BusinessException;
import com.jsu.gym.common.PageResult;
import com.jsu.gym.common.ResultCode;
import com.jsu.gym.common.enums.BookingStatus;
import com.jsu.gym.common.security.LoginUser;
import com.jsu.gym.common.security.UserContext;
import com.jsu.gym.dto.EvaluationReplyRequest;
import com.jsu.gym.dto.EvaluationRequest;
import com.jsu.gym.dto.vo.EvaluationVO;
import com.jsu.gym.entity.Booking;
import com.jsu.gym.entity.CourseSchedule;
import com.jsu.gym.entity.Evaluation;
import com.jsu.gym.mapper.*;
import com.jsu.gym.service.support.NameCache;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 评价服务：服务评价 → 评分回流（更新课程评分与热度，供下一轮推荐使用）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EvaluationService {

    private final EvaluationMapper evaluationMapper;
    private final BookingMapper bookingMapper;
    private final CourseMapper courseMapper;
    private final CourseScheduleMapper scheduleMapper;
    private final NameCache nameCache;

    /**
     * 提交评价：仅「已完成」的预约可评价，且一单一评
     * 评价回流：写入后立即更新课程平均分与热度，形成推荐闭环
     */
    @Transactional(rollbackFor = Exception.class)
    public Long submit(EvaluationRequest req) {
        LoginUser lu = UserContext.mustGet();
        Booking b = bookingMapper.selectById(req.getBookingId());
        if (b == null) {
            throw new BusinessException(ResultCode.BOOKING_NOT_FOUND);
        }
        if (!b.getMemberId().equals(lu.getUserId())) {
            throw new BusinessException(ResultCode.BOOKING_NOT_OWNED);
        }
        if (!BookingStatus.FINISHED.name().equals(b.getStatus())) {
            throw new BusinessException(ResultCode.EVALUATION_NOT_ALLOWED);
        }
        Long dup = evaluationMapper.selectCount(new LambdaQueryWrapper<Evaluation>()
                .eq(Evaluation::getBookingId, b.getBookingId()));
        if (dup != null && dup > 0) {
            throw new BusinessException(ResultCode.EVALUATION_ALREADY_DONE);
        }
        CourseSchedule s = scheduleMapper.selectById(b.getScheduleId());
        if (s == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "时段不存在");
        }

        Evaluation e = new Evaluation();
        e.setBookingId(b.getBookingId());
        e.setMemberId(b.getMemberId());
        e.setCourseId(b.getCourseId());
        e.setCoachId(s.getCoachId());
        e.setScore(req.getScore());
        e.setCoachScore(req.getCoachScore());
        e.setContent(req.getContent());
        e.setAnonymous(Boolean.TRUE.equals(req.getAnonymous()) ? 1 : 0);
        e.setStatus(1);
        try {
            evaluationMapper.insert(e);
        } catch (org.springframework.dao.DuplicateKeyException e2) {
            // 唯一索引 uk_booking 兜底：并发重复提交评价时给出友好提示而不是 500
            throw new BusinessException(ResultCode.EVALUATION_ALREADY_DONE);
        }

        // 评分回流：推荐因素 4/5 的输入数据在这里被更新
        courseMapper.applyNewRating(b.getCourseId(), req.getScore());
        log.info("课程评价提交: bookingNo={}, score={}", b.getBookingNo(), req.getScore());
        return e.getEvaluationId();
    }

    /** 教练回复评价 */
    @Transactional(rollbackFor = Exception.class)
    public void reply(EvaluationReplyRequest req) {
        LoginUser lu = UserContext.mustGet();
        Evaluation e = evaluationMapper.selectById(req.getEvaluationId());
        if (e == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "评价不存在");
        }
        boolean isCoach = e.getCoachId().equals(lu.getUserId());
        if (!isCoach && !lu.hasRole("TEACH_ADMIN") && !lu.hasRole("SYS_ADMIN")) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有授课教练可以回复评价");
        }
        Evaluation upd = new Evaluation();
        upd.setEvaluationId(e.getEvaluationId());
        upd.setReplyContent(req.getContent());
        upd.setReplyTime(LocalDateTime.now());
        evaluationMapper.updateById(upd);
    }

    /** 课程评价分页（公开，匿名评价隐藏会员姓名） */
    public PageResult<EvaluationVO> pageByCourse(Long courseId, Long coachId,
                                                 int pageNum, int pageSize) {
        LambdaQueryWrapper<Evaluation> w = new LambdaQueryWrapper<>();
        w.eq(Evaluation::getStatus, 1);
        if (courseId != null) {
            w.eq(Evaluation::getCourseId, courseId);
        }
        if (coachId != null) {
            w.eq(Evaluation::getCoachId, coachId);
        }
        w.orderByDesc(Evaluation::getEvaluationId);
        return assemblePage(evaluationMapper.selectPage(new Page<>(pageNum, pageSize), w));
    }

    /** 我提交的评价分页（按登录会员过滤，供会员端「我的评价」使用） */
    public PageResult<EvaluationVO> pageMine(Long memberId, int pageNum, int pageSize) {
        LambdaQueryWrapper<Evaluation> w = new LambdaQueryWrapper<>();
        w.eq(Evaluation::getMemberId, memberId);
        w.orderByDesc(Evaluation::getEvaluationId);
        return assemblePage(evaluationMapper.selectPage(new Page<>(pageNum, pageSize), w));
    }

    /** 分页结果统一组装 VO（补齐课程/教练/会员名称，匿名隐藏会员姓名） */
    private PageResult<EvaluationVO> assemblePage(Page<Evaluation> page) {
        var memberNames = nameCache.userNames(page.getRecords().stream()
                .map(Evaluation::getMemberId).collect(Collectors.toList()));
        var courseNames = nameCache.courseNames(page.getRecords().stream()
                .map(Evaluation::getCourseId).collect(Collectors.toList()));
        var coachNames = nameCache.userNames(page.getRecords().stream()
                .map(Evaluation::getCoachId).collect(Collectors.toList()));

        return PageResult.of(page, e -> {
            EvaluationVO vo = new EvaluationVO();
            vo.setEvaluationId(e.getEvaluationId());
            vo.setBookingId(e.getBookingId());
            vo.setMemberId(e.getMemberId());
            boolean anon = e.getAnonymous() != null && e.getAnonymous() == 1;
            vo.setMemberName(anon ? "匿名会员" : memberNames.get(e.getMemberId()));
            vo.setAnonymous(anon);
            vo.setCourseId(e.getCourseId());
            vo.setCourseName(courseNames.get(e.getCourseId()));
            vo.setCoachId(e.getCoachId());
            vo.setCoachName(coachNames.get(e.getCoachId()));
            vo.setScore(e.getScore());
            vo.setCoachScore(e.getCoachScore());
            vo.setContent(e.getContent());
            vo.setReplyContent(e.getReplyContent());
            vo.setReplyTime(e.getReplyTime());
            vo.setCreateTime(e.getCreateTime());
            return vo;
        });
    }

    /** 该会员待评价的预约（用于「待评价」提醒） */
    public List<Booking> pendingEvaluations(Long memberId) {
        List<Booking> finished = bookingMapper.selectList(new LambdaQueryWrapper<Booking>()
                .eq(Booking::getMemberId, memberId)
                .eq(Booking::getStatus, BookingStatus.FINISHED.name())
                .orderByDesc(Booking::getBookingId));
        if (finished.isEmpty()) {
            return List.of();
        }
        List<Long> bookingIds = finished.stream().map(Booking::getBookingId).collect(Collectors.toList());
        List<Evaluation> evaluated = evaluationMapper.selectList(new LambdaQueryWrapper<Evaluation>()
                .in(Evaluation::getBookingId, bookingIds));
        List<Long> evaluatedIds = evaluated.stream().map(Evaluation::getBookingId)
                .collect(Collectors.toList());
        return finished.stream().filter(b -> !evaluatedIds.contains(b.getBookingId()))
                .collect(Collectors.toList());
    }
}
