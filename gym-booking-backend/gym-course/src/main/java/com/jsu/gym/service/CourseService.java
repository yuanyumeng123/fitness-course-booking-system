package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jsu.gym.common.BusinessException;
import com.jsu.gym.common.PageResult;
import com.jsu.gym.common.ResultCode;
import com.jsu.gym.dto.CourseQuery;
import com.jsu.gym.dto.CourseSaveRequest;
import com.jsu.gym.dto.ScheduleQuery;
import com.jsu.gym.dto.vo.CoachVO;
import com.jsu.gym.dto.vo.CourseVO;
import com.jsu.gym.dto.vo.ScheduleVO;
import com.jsu.gym.entity.Course;
import com.jsu.gym.entity.CourseSchedule;
import com.jsu.gym.entity.SysUser;
import com.jsu.gym.mapper.CourseMapper;
import com.jsu.gym.mapper.CourseScheduleMapper;
import com.jsu.gym.mapper.SysUserMapper;
import com.jsu.gym.service.support.NameCache;
import com.jsu.gym.service.support.VoAssembler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 课程服务：组合 + 分页查询、详情、时段查询、上架维护
 */
@Service
@RequiredArgsConstructor
public class CourseService {

    /** 允许的排序字段白名单，避免 order by 注入 */
    private static final Set<String> SORT_WHITELIST =
            Set.of("hot_score", "rating_avg", "price", "create_time", "duration");

    private static final Map<Integer, String> DIFFICULTY_LABEL =
            Map.of(1, "入门", 2, "进阶", 3, "高级");

    private final CourseMapper courseMapper;
    private final CourseScheduleMapper scheduleMapper;
    private final SysUserMapper userMapper;
    private final NameCache nameCache;
    private final VoAssembler assembler;

    /**
     * 在岗教练列表（下拉数据源）：直接查用户表而非从课程列表反推，
     * 保证尚未开课的教练也能被选中
     */
    public List<CoachVO> listCoaches() {
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUserType, "COACH")
                .eq(SysUser::getStatus, 1)
                .orderByAsc(SysUser::getUserId));
        List<CoachVO> result = new ArrayList<>();
        for (SysUser u : users) {
            CoachVO vo = new CoachVO();
            vo.setUserId(u.getUserId());
            vo.setUsername(u.getUsername());
            vo.setRealName(u.getRealName());
            result.add(vo);
        }
        return result;
    }

    /**
     * 课程组合条件分页查询：关键词 + 分类 + 难度 + 目标 + 教练 + 最低评分 + 指定日期有课
     */
    public PageResult<CourseVO> pageQuery(CourseQuery q) {
        LambdaQueryWrapper<Course> w = new LambdaQueryWrapper<>();
        w.eq(Course::getStatus, 1);
        if (StringUtils.hasText(q.getKeyword())) {
            String kw = q.getKeyword().trim();
            w.and(x -> x.like(Course::getCourseName, kw)
                    .or().like(Course::getCourseCode, kw)
                    .or().like(Course::getDescription, kw));
        }
        if (StringUtils.hasText(q.getCategory())) {
            w.eq(Course::getCategory, q.getCategory());
        }
        if (q.getDifficulty() != null) {
            w.eq(Course::getDifficulty, q.getDifficulty());
        }
        if (StringUtils.hasText(q.getTargetGoal())) {
            w.eq(Course::getTargetGoal, q.getTargetGoal());
        }
        if (q.getCoachId() != null) {
            w.eq(Course::getCoachId, q.getCoachId());
        }
        if (q.getMinRating() != null) {
            w.ge(Course::getRatingAvg, q.getMinRating());
        }
        // 指定日期有开放时段：先查时段再 in，避免子查询带来的索引失效
        if (q.getAvailableDate() != null) {
            List<CourseSchedule> list = scheduleMapper.selectList(new LambdaQueryWrapper<CourseSchedule>()
                    .eq(CourseSchedule::getStatus, 1)
                    .ge(CourseSchedule::getStartTime, q.getAvailableDate().atStartOfDay())
                    .lt(CourseSchedule::getStartTime, q.getAvailableDate().plusDays(1).atStartOfDay()));
            Set<Long> ids = list.stream().map(CourseSchedule::getCourseId).collect(Collectors.toSet());
            if (ids.isEmpty()) {
                PageResult<CourseVO> empty = new PageResult<>();
                empty.setRecords(Collections.emptyList());
                return empty;
            }
            w.in(Course::getCourseId, ids);
        }

        String sortField = SORT_WHITELIST.contains(q.getSortField()) ? q.getSortField() : "hot_score";
        boolean asc = "asc".equalsIgnoreCase(q.getSortOrder());
        w.last("ORDER BY " + sortField + (asc ? " ASC" : " DESC") + ", course_id DESC");

        Page<Course> page = courseMapper.selectPage(
                new Page<>(nz(q.getPageNum()), nz(q.getPageSize())), w);
        List<Course> records = page.getRecords();
        Map<Long, String> coaches = nameCache.userNames(records.stream()
                .map(Course::getCoachId).collect(Collectors.toList()));
        Map<Long, String> venues = nameCache.venueNames(records.stream()
                .map(Course::getVenueId).collect(Collectors.toList()));

        Map<Long, ScheduleVO> nextSchedule = nextScheduleMap(records.stream()
                .map(Course::getCourseId).collect(Collectors.toList()));

        PageResult<CourseVO> pr = new PageResult<>();
        List<CourseVO> vos = new ArrayList<>();
        for (Course c : records) {
            CourseVO vo = toVO(c, coaches, venues);
            vo.setNextSchedule(nextSchedule.get(c.getCourseId()));
            vos.add(vo);
        }
        pr.setRecords(vos);
        pr.setTotal(page.getTotal());
        pr.setPageNum(page.getCurrent());
        pr.setPageSize(page.getSize());
        pr.setPages(page.getPages());
        return pr;
    }

    public CourseVO detail(Long courseId) {
        Course c = courseMapper.selectById(courseId);
        if (c == null || (c.getDeleted() != null && c.getDeleted() == 1)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "课程不存在");
        }
        CourseVO vo = toVO(c, nameCache.userNames(List.of(c.getCoachId())),
                nameCache.venueNames(List.of(c.getVenueId())));
        ScheduleQuery q = new ScheduleQuery();
        q.setCourseId(courseId);
        List<ScheduleVO> schedules = listSchedules(q);
        if (!schedules.isEmpty()) {
            vo.setNextSchedule(schedules.get(0));
        }
        return vo;
    }

    /**
     * 时段条件查询：日期/日期区间 + 课程 + 教练 + 场地 + 只看可预约
     */
    public List<ScheduleVO> listSchedules(ScheduleQuery q) {
        LambdaQueryWrapper<CourseSchedule> w = new LambdaQueryWrapper<>();
        if (q.getCourseId() != null) {
            w.eq(CourseSchedule::getCourseId, q.getCourseId());
        }
        if (q.getCoachId() != null) {
            w.eq(CourseSchedule::getCoachId, q.getCoachId());
        }
        if (q.getVenueId() != null) {
            w.eq(CourseSchedule::getVenueId, q.getVenueId());
        }
        if (q.getDate() != null) {
            w.ge(CourseSchedule::getStartTime, q.getDate().atStartOfDay());
            w.lt(CourseSchedule::getStartTime, q.getDate().plusDays(1).atStartOfDay());
        } else {
            LocalDate from = q.getFrom() != null ? q.getFrom() : LocalDate.now();
            LocalDate to = q.getTo() != null ? q.getTo() : from.plusDays(7);
            w.ge(CourseSchedule::getStartTime, from.atStartOfDay());
            w.lt(CourseSchedule::getStartTime, to.plusDays(1).atStartOfDay());
        }
        w.orderByAsc(CourseSchedule::getStartTime);
        List<CourseSchedule> list = scheduleMapper.selectList(w);

        List<Long> courseIds = list.stream().map(CourseSchedule::getCourseId).distinct()
                .collect(Collectors.toList());
        Map<Long, Course> courseMap = new HashMap<>();
        if (!courseIds.isEmpty()) {
            for (Course c : courseMapper.selectBatchIds(courseIds)) {
                courseMap.put(c.getCourseId(), c);
            }
        }
        Map<Long, String> coaches = nameCache.userNames(list.stream()
                .map(CourseSchedule::getCoachId).collect(Collectors.toList()));
        Map<Long, String> venues = nameCache.venueNames(list.stream()
                .map(CourseSchedule::getVenueId).collect(Collectors.toList()));

        List<ScheduleVO> result = new ArrayList<>();
        for (CourseSchedule s : list) {
            ScheduleVO vo = assembler.toScheduleVO(s, courseMap.get(s.getCourseId()),
                    coaches.get(s.getCoachId()), venues.get(s.getVenueId()));
            if (Boolean.TRUE.equals(q.getOnlyBookable()) && !Boolean.TRUE.equals(vo.getBookable())) {
                continue;
            }
            result.add(vo);
        }
        return result;
    }

    /** 教练工作台：我的时段 */
    public List<ScheduleVO> mySchedules(Long coachId, LocalDate date) {
        ScheduleQuery q = new ScheduleQuery();
        q.setCoachId(coachId);
        q.setDate(date);
        return listSchedules(q);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createCourse(CourseSaveRequest req) {
        Course c = new Course();
        c.setCourseCode(nextCourseCode());
        applyRequest(c, req);
        c.setRatingAvg(new java.math.BigDecimal("5.00"));
        c.setRatingCount(0);
        c.setHotScore(0);
        c.setStatus(1);
        courseMapper.insert(c);
        return c.getCourseId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateCourse(Long courseId, CourseSaveRequest req) {
        Course exist = courseMapper.selectById(courseId);
        if (exist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "课程不存在");
        }
        Course c = new Course();
        c.setCourseId(courseId);
        applyRequest(c, req);
        courseMapper.updateById(c);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long courseId, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "状态取值只能是 0 或 1");
        }
        Course exist = courseMapper.selectById(courseId);
        if (exist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "课程不存在");
        }
        Course c = new Course();
        c.setCourseId(courseId);
        c.setStatus(status);
        courseMapper.updateById(c);
    }

    private void applyRequest(Course c, CourseSaveRequest req) {
        c.setCourseName(req.getCourseName());
        c.setCategory(req.getCategory());
        c.setDifficulty(req.getDifficulty());
        c.setDuration(req.getDuration());
        c.setCalorie(req.getCalorie());
        c.setTargetGoal(req.getTargetGoal());
        c.setCoachId(req.getCoachId());
        c.setVenueId(req.getVenueId());
        c.setCapacity(req.getCapacity());
        c.setPrice(req.getPrice() == null ? java.math.BigDecimal.ZERO : req.getPrice());
        c.setCoverUrl(req.getCoverUrl());
        c.setDescription(req.getDescription());
    }

    /** 课程编号：C + 年份 + 4 位序号 */
    private String nextCourseCode() {
        String year = String.valueOf(LocalDate.now().getYear());
        Long count = courseMapper.selectCount(new LambdaQueryWrapper<Course>()
                .likeRight(Course::getCourseCode, "C" + year));
        return "C" + year + String.format("%04d", (count == null ? 0 : count) + 1);
    }

    /** 批量取每门课最近一个可预约时段（避免逐条查询） */
    private Map<Long, ScheduleVO> nextScheduleMap(List<Long> courseIds) {
        Map<Long, ScheduleVO> map = new HashMap<>();
        if (courseIds.isEmpty()) {
            return map;
        }
        List<CourseSchedule> list = scheduleMapper.selectList(new LambdaQueryWrapper<CourseSchedule>()
                .in(CourseSchedule::getCourseId, courseIds)
                .eq(CourseSchedule::getStatus, 1)
                .ge(CourseSchedule::getStartTime, java.time.LocalDateTime.now())
                .orderByAsc(CourseSchedule::getStartTime));
        Map<Long, Course> courseMap = new HashMap<>();
        for (Course c : courseMapper.selectBatchIds(courseIds)) {
            courseMap.put(c.getCourseId(), c);
        }
        Map<Long, String> coaches = nameCache.userNames(list.stream()
                .map(CourseSchedule::getCoachId).collect(Collectors.toList()));
        Map<Long, String> venues = nameCache.venueNames(list.stream()
                .map(CourseSchedule::getVenueId).collect(Collectors.toList()));
        for (CourseSchedule s : list) {
            map.putIfAbsent(s.getCourseId(), assembler.toScheduleVO(s,
                    courseMap.get(s.getCourseId()), coaches.get(s.getCoachId()),
                    venues.get(s.getVenueId())));
        }
        return map;
    }

    private CourseVO toVO(Course c, Map<Long, String> coaches, Map<Long, String> venues) {
        CourseVO vo = new CourseVO();
        vo.setCourseId(c.getCourseId());
        vo.setCourseCode(c.getCourseCode());
        vo.setCourseName(c.getCourseName());
        vo.setCategory(c.getCategory());
        vo.setDifficulty(c.getDifficulty());
        vo.setDifficultyLabel(DIFFICULTY_LABEL.getOrDefault(c.getDifficulty(), "未知"));
        vo.setDuration(c.getDuration());
        vo.setCalorie(c.getCalorie());
        vo.setTargetGoal(c.getTargetGoal());
        vo.setCoachId(c.getCoachId());
        vo.setCoachName(coaches.get(c.getCoachId()));
        vo.setVenueId(c.getVenueId());
        vo.setVenueName(venues.get(c.getVenueId()));
        vo.setCapacity(c.getCapacity());
        vo.setPrice(c.getPrice());
        vo.setCoverUrl(c.getCoverUrl());
        vo.setDescription(c.getDescription());
        vo.setRatingAvg(c.getRatingAvg());
        vo.setRatingCount(c.getRatingCount());
        vo.setHotScore(c.getHotScore());
        vo.setStatus(c.getStatus());
        return vo;
    }

    private long nz(Integer v) {
        return v == null || v <= 0 ? 10 : v;
    }

    public static LocalTime endOfDay() {
        return LocalTime.MAX;
    }

    public static DateTimeFormatter dayFormatter() {
        return DateTimeFormatter.ofPattern("yyyy-MM-dd");
    }
}
