package com.jsu.gym.service.support;

import com.jsu.gym.entity.Course;
import com.jsu.gym.entity.GymVenue;
import com.jsu.gym.entity.SysUser;
import com.jsu.gym.mapper.CourseMapper;
import com.jsu.gym.mapper.GymVenueMapper;
import com.jsu.gym.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 批量名称解析：把 ID 集合一次性查成名称映射，避免列表接口出现 N+1 查询
 */
@Component
@RequiredArgsConstructor
public class NameCache {

    private final SysUserMapper userMapper;
    private final GymVenueMapper venueMapper;
    private final CourseMapper courseMapper;

    public Map<Long, String> userNames(Collection<Long> ids) {
        Set<Long> set = ids.stream().filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> map = new HashMap<>();
        if (set.isEmpty()) {
            return map;
        }
        List<SysUser> list = userMapper.selectBatchIds(set);
        for (SysUser u : list) {
            map.put(u.getUserId(), u.getRealName() == null ? u.getUsername() : u.getRealName());
        }
        return map;
    }

    public Map<Long, String> venueNames(Collection<Long> ids) {
        Set<Long> set = ids.stream().filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> map = new HashMap<>();
        if (set.isEmpty()) {
            return map;
        }
        for (GymVenue v : venueMapper.selectBatchIds(set)) {
            map.put(v.getVenueId(), v.getVenueName());
        }
        return map;
    }

    public Map<Long, String> courseNames(Collection<Long> ids) {
        Set<Long> set = ids.stream().filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> map = new HashMap<>();
        if (set.isEmpty()) {
            return map;
        }
        for (Course c : courseMapper.selectBatchIds(set)) {
            map.put(c.getCourseId(), c.getCourseName());
        }
        return map;
    }

    public String user(Long id) {
        return id == null ? null : userNames(List.of(id)).get(id);
    }

    public String venue(Long id) {
        return id == null ? null : venueNames(List.of(id)).get(id);
    }
}
