package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jsu.gym.common.BusinessException;
import com.jsu.gym.common.ResultCode;
import com.jsu.gym.common.CacheHelper;
import com.jsu.gym.common.RedisKeys;
import com.jsu.gym.common.WeightValidator;
import com.jsu.gym.common.config.GymProperties;
import com.jsu.gym.dto.WeightConfigRequest;
import com.jsu.gym.dto.vo.MemberWeightVO;
import com.jsu.gym.dto.vo.WeightConfigVO;
import com.jsu.gym.entity.MemberPreference;
import com.jsu.gym.entity.RecommendWeightConfig;
import com.jsu.gym.entity.SysUser;
import com.jsu.gym.mapper.MemberPreferenceMapper;
import com.jsu.gym.mapper.RecommendWeightConfigMapper;
import com.jsu.gym.mapper.SysUserMapper;
import com.jsu.gym.util.QuestionnaireSupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 推荐权重配置服务：权重版本化，支持人工调整与回滚
 * 约束：五项权重之和必须为 1.0（误差 ±0.001），保证推荐得分可比较
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WeightConfigService {

    private final RecommendWeightConfigMapper configMapper;
    private final GymProperties props;
    private final CacheHelper cacheHelper;
    private final MemberPreferenceMapper preferenceMapper;
    private final SysUserMapper sysUserMapper;

    /** 当前生效权重（带 Redis 缓存，修改后立即失效） */
    public RecommendWeightConfig activeConfig() {
        Object cached = cacheHelper.get(RedisKeys.ACTIVE_WEIGHTS);
        if (cached instanceof RecommendWeightConfig c) {
            return c;
        }
        RecommendWeightConfig cfg = configMapper.selectOne(new LambdaQueryWrapper<RecommendWeightConfig>()
                .eq(RecommendWeightConfig::getActive, 1)
                .orderByDesc(RecommendWeightConfig::getConfigId)
                .last("LIMIT 1"));
        if (cfg == null) {
            cfg = fallbackConfig();
        }
        cacheHelper.set(RedisKeys.ACTIVE_WEIGHTS, cfg, Duration.ofMinutes(30));
        return cfg;
    }

    /** 兜底：数据库中无配置时使用 yml 中的默认权重，保证推荐功能可用 */
    private RecommendWeightConfig fallbackConfig() {
        GymProperties.DefaultWeights dw = props.getRecommend().getDefaultWeights();
        RecommendWeightConfig cfg = new RecommendWeightConfig();
        cfg.setConfigId(0L);
        cfg.setConfigName("默认均衡配置(yml)");
        cfg.setPreference(dw.getPreference());
        cfg.setBehavior(dw.getBehavior());
        cfg.setTime(dw.getTime());
        cfg.setHot(dw.getHot());
        cfg.setCoach(dw.getCoach());
        cfg.setVersion("default");
        cfg.setActive(1);
        return cfg;
    }

    public List<WeightConfigVO> listAll() {
        List<RecommendWeightConfig> list = configMapper.selectList(
                new LambdaQueryWrapper<RecommendWeightConfig>()
                        .orderByDesc(RecommendWeightConfig::getConfigId));
        List<WeightConfigVO> result = new ArrayList<>();
        for (RecommendWeightConfig c : list) {
            result.add(toVO(c));
        }
        return result;
    }

    /** 管理端查看：所有填过问卷的会员及其个性化权重（五项之和恒为 1.00） */
    public List<MemberWeightVO> listMemberWeights() {
        List<MemberPreference> prefs = preferenceMapper.selectList(
                new LambdaQueryWrapper<MemberPreference>()
                        .isNotNull(MemberPreference::getPersonalWPreference)
                        .isNotNull(MemberPreference::getPersonalWBehavior)
                        .isNotNull(MemberPreference::getPersonalWTime)
                        .isNotNull(MemberPreference::getPersonalWHot)
                        .isNotNull(MemberPreference::getPersonalWCoach)
                        .orderByDesc(MemberPreference::getCreateTime));
        List<MemberWeightVO> result = new ArrayList<>();
        for (MemberPreference p : prefs) {
            if (!QuestionnaireSupport.hasPersonalWeight(p)) {
                continue;
            }
            MemberWeightVO vo = new MemberWeightVO();
            vo.setMemberId(p.getMemberId());
            SysUser user = sysUserMapper.selectById(p.getMemberId());
            if (user != null) {
                vo.setUsername(user.getUsername());
                vo.setRealName(user.getRealName());
            }
            vo.setPreference(p.getPersonalWPreference());
            vo.setBehavior(p.getPersonalWBehavior());
            vo.setTime(p.getPersonalWTime());
            vo.setHot(p.getPersonalWHot());
            vo.setCoach(p.getPersonalWCoach());
            vo.setSum(p.getPersonalWPreference().add(p.getPersonalWBehavior())
                    .add(p.getPersonalWTime()).add(p.getPersonalWHot()).add(p.getPersonalWCoach()));
            vo.setCreateTime(p.getCreateTime());
            result.add(vo);
        }
        return result;
    }

    /**
     * 保存新版本：不改动历史版本，生成递增版本号，可随时回滚
     */
    @Transactional(rollbackFor = Exception.class)
    public WeightConfigVO save(WeightConfigRequest req, Long operatorId) {
        validateSum(req);
        String version = nextVersion();
        RecommendWeightConfig cfg = new RecommendWeightConfig();
        cfg.setConfigName(req.getConfigName());
        cfg.setPreference(scale(req.getPreference()));
        cfg.setBehavior(scale(req.getBehavior()));
        cfg.setTime(scale(req.getTime()));
        cfg.setHot(scale(req.getHot()));
        cfg.setCoach(scale(req.getCoach()));
        // 先按两位小数舍入、再校验总和：若只对原始值校验，舍入可能使入库权重之和偏离 1.0
        WeightValidator.validate(cfg.getPreference(), cfg.getBehavior(), cfg.getTime(),
                cfg.getHot(), cfg.getCoach());
        cfg.setVersion(version);
        cfg.setActive(Boolean.TRUE.equals(req.getActivate()) ? 1 : 0);
        cfg.setOperatorId(operatorId);
        cfg.setRemark(req.getRemark());
        configMapper.insert(cfg);
        cacheHelper.delete(RedisKeys.ACTIVE_WEIGHTS);
        if (Boolean.TRUE.equals(req.getActivate())) {
            activate(cfg.getConfigId());
        }
        log.info("新增推荐权重配置 {} (version={})", cfg.getConfigName(), version);
        return toVO(cfg);
    }

    /** 切换生效版本（互斥：同时只允许一个 is_active=1） */
    @Transactional(rollbackFor = Exception.class)
    public void activate(Long configId) {
        RecommendWeightConfig cfg = configMapper.selectById(configId);
        if (cfg == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "权重配置不存在");
        }
        RecommendWeightConfig off = new RecommendWeightConfig();
        off.setActive(0);
        configMapper.update(off, new LambdaQueryWrapper<RecommendWeightConfig>()
                .eq(RecommendWeightConfig::getActive, 1));
        RecommendWeightConfig on = new RecommendWeightConfig();
        on.setConfigId(configId);
        on.setActive(1);
        configMapper.updateById(on);
        cacheHelper.delete(RedisKeys.ACTIVE_WEIGHTS);
        log.info("推荐权重切换生效: {} ({})", cfg.getConfigName(), cfg.getVersion());
    }

    private void validateSum(WeightConfigRequest req) {
        WeightValidator.validate(req.getPreference(), req.getBehavior(), req.getTime(),
                req.getHot(), req.getCoach());
    }

    private String nextVersion() {
        Long count = configMapper.selectCount(null);
        return "v" + (count + 1);
    }

    private BigDecimal scale(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private WeightConfigVO toVO(RecommendWeightConfig c) {
        WeightConfigVO vo = new WeightConfigVO();
        vo.setConfigId(c.getConfigId());
        vo.setConfigName(c.getConfigName());
        vo.setPreference(c.getPreference());
        vo.setBehavior(c.getBehavior());
        vo.setTime(c.getTime());
        vo.setHot(c.getHot());
        vo.setCoach(c.getCoach());
        vo.setVersion(c.getVersion());
        vo.setActive(c.getActive() != null && c.getActive() == 1);
        vo.setRemark(c.getRemark());
        vo.setCreateTime(c.getCreateTime());
        return vo;
    }
}
