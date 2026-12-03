package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jsu.gym.entity.GymVenue;
import com.jsu.gym.mapper.GymVenueMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 场地服务
 */
@Service
@RequiredArgsConstructor
public class VenueService {

    private final GymVenueMapper venueMapper;

    /** 全部可用场地（下拉选项） */
    public List<GymVenue> listAvailable() {
        return venueMapper.selectList(new LambdaQueryWrapper<GymVenue>()
                .eq(GymVenue::getStatus, 1)
                .orderByAsc(GymVenue::getVenueId));
    }
}
