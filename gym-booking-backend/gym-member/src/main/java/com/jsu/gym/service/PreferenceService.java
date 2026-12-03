package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jsu.gym.common.BusinessException;
import com.jsu.gym.common.ResultCode;
import com.jsu.gym.dto.PreferenceRequest;
import com.jsu.gym.dto.vo.PreferenceVO;
import com.jsu.gym.entity.MemberPreference;
import com.jsu.gym.mapper.MemberPreferenceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 会员偏好服务：推荐算法因素 1（偏好匹配）的特征来源
 */
@Service
@RequiredArgsConstructor
public class PreferenceService {

    private static final String SEP = ",";

    private final MemberPreferenceMapper preferenceMapper;

    public MemberPreference getEntity(Long memberId) {
        return preferenceMapper.selectOne(new LambdaQueryWrapper<MemberPreference>()
                .eq(MemberPreference::getMemberId, memberId));
    }

    public PreferenceVO get(Long memberId) {
        MemberPreference p = getEntity(memberId);
        if (p == null) {
            return null;
        }
        return toVO(p);
    }

    /** 保存（不存在则新增）：偏好是推荐的强特征，未完善则推荐接口给出明确提示 */
    @Transactional(rollbackFor = Exception.class)
    public PreferenceVO save(Long memberId, PreferenceRequest req) {
        MemberPreference exist = getEntity(memberId);
        MemberPreference p = exist == null ? new MemberPreference() : exist;
        p.setMemberId(memberId);
        p.setGoal(req.getGoal());
        p.setLevel(req.getLevel() == null ? 1 : req.getLevel());
        p.setLikeCategories(join(req.getLikeCategories()));
        p.setDislikeCategories(join(req.getDislikeCategories()));
        p.setPreferTimeSlot(req.getPreferTimeSlot());
        p.setPreferDays(join(req.getPreferDays()));
        p.setPreferCoachId(req.getPreferCoachId());
        p.setCaloriePref(req.getCaloriePref());

        if (StringUtils.hasText(p.getLikeCategories())
                && StringUtils.hasText(p.getDislikeCategories())) {
            List<String> like = split(p.getLikeCategories());
            List<String> dislike = split(p.getDislikeCategories());
            if (like.stream().anyMatch(dislike::contains)) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "偏好分类与排斥分类不能重复");
            }
        }
        if (exist == null) {
            preferenceMapper.insert(p);
        } else {
            preferenceMapper.updateById(p);
        }
        return toVO(p);
    }

    public static String join(List<String> list) {
        if (list == null || list.isEmpty()) {
            return null;
        }
        return list.stream().filter(StringUtils::hasText).map(String::trim)
                .distinct().collect(Collectors.joining(SEP));
    }

    public static List<String> split(String text) {
        if (!StringUtils.hasText(text)) {
            return Collections.emptyList();
        }
        return Arrays.stream(text.split(SEP)).map(String::trim)
                .filter(StringUtils::hasText).collect(Collectors.toList());
    }

    private PreferenceVO toVO(MemberPreference p) {
        PreferenceVO vo = new PreferenceVO();
        vo.setMemberId(p.getMemberId());
        vo.setGoal(p.getGoal());
        vo.setLevel(p.getLevel());
        vo.setLikeCategories(split(p.getLikeCategories()));
        vo.setDislikeCategories(split(p.getDislikeCategories()));
        vo.setPreferTimeSlot(p.getPreferTimeSlot());
        vo.setPreferDays(split(p.getPreferDays()));
        vo.setPreferCoachId(p.getPreferCoachId());
        vo.setCaloriePref(p.getCaloriePref());
        vo.setInterestWeight(p.getInterestWeight());
        return vo;
    }
}
