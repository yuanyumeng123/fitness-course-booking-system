package com.jsu.gym.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jsu.gym.GymBookingApplication;
import com.jsu.gym.common.BusinessException;
import com.jsu.gym.common.ResultCode;
import com.jsu.gym.dto.vo.RecommendItemVO;
import com.jsu.gym.entity.MemberPreference;
import com.jsu.gym.entity.RecommendLog;
import com.jsu.gym.mapper.MemberPreferenceMapper;
import com.jsu.gym.mapper.RecommendLogMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 多因素加权推荐引擎 —— Spring 集成测试（启动 Spring 上下文 + 真实 MySQL/Redis）
 *
 * 与 {@link RecommendServiceTest}（Mock 数据访问层的纯单元测试）互补：
 * 本类把推荐链路跑在真实依赖上，验证「候选集筛选 → 五因素打分 → 排序 → 留痕入库」
 * 在真实库表与真实 SQL 下的端到端行为，规避"单测通过但真实 SQL 失配"的风险。
 *
 * 默认不在 `mvn test` 中执行（避免未部署 MySQL 的机器构建失败），需显式开启：
 *     mvn -pl gym-boot test -Dgym.it=true -Dtest=RecommendIntegrationTest
 *
 * 前置：数据库已按 seed.sql 初始化（含 member_preference 种子偏好）。
 * 事务：类级 @Transactional，测试结束回滚，不污染演示数据。
 */
@EnabledIfSystemProperty(named = "gym.it", matches = "true")
@SpringBootTest(classes = GymBookingApplication.class)
@Transactional
@DisplayName("多因素加权推荐引擎（真实 MySQL 集成）")
class RecommendIntegrationTest {

    @Autowired
    private RecommendService recommendService;

    @Autowired
    private MemberPreferenceMapper preferenceMapper;

    @Autowired
    private RecommendLogMapper recommendLogMapper;

    /** 从真实库中挑一个已配置偏好的会员，保证推荐有特征来源 */
    private Long memberId;

    @BeforeEach
    void pickMemberWithPreference() {
        MemberPreference pref = preferenceMapper.selectList(
                        new LambdaQueryWrapper<MemberPreference>().last("LIMIT 1"))
                .stream().findFirst().orElse(null);
        assumeTrue(pref != null, "库中无 member_preference 数据，跳过（请先执行 sql/seed.sql）");
        memberId = pref.getMemberId();
    }

    @Test
    @DisplayName("端到端：真实库上生成推荐——分值落在 [0,1] 且降序、依据非空、留痕条数一致")
    void recommendAgainstRealDatabase() {
        // 先清空该会员历史留痕，便于断言"本次新增"的条数
        recommendLogMapper.delete(new LambdaQueryWrapper<RecommendLog>()
                .eq(RecommendLog::getMemberId, memberId));

        List<RecommendItemVO> items = recommendService.recommendForMember(memberId, 5);

        assumeTrue(!items.isEmpty(), "未来 7 天无候选时段，跳过断言");
        assertTrue(items.size() <= 5, "返回条数不应超过 topN");

        BigDecimal prev = null;
        for (RecommendItemVO vo : items) {
            assertNotNull(vo.getScore(), "推荐分不应为空");
            assertTrue(vo.getScore().compareTo(BigDecimal.ZERO) >= 0, "推荐分不应为负");
            assertTrue(vo.getScore().compareTo(BigDecimal.ONE) <= 0, "推荐分不应超过 1");
            assertNotNull(vo.getReasons(), "推荐依据不应为空");
            assertFalse(vo.getReasons().isEmpty(), "推荐依据应至少有一条");
            // 五因素明细应与综合分一同返回（可解释性）
            assertNotNull(vo.getFPreference());
            assertNotNull(vo.getFBehavior());
            assertNotNull(vo.getFTime());
            assertNotNull(vo.getFHot());
            assertNotNull(vo.getFCoach());
            if (prev != null) {
                assertTrue(prev.compareTo(vo.getScore()) >= 0, "推荐结果应按分值降序");
            }
            prev = vo.getScore();
        }

        // 推荐结果不重复课程（多样性去重后不应出现同课重复）
        long distinct = items.stream().map(RecommendItemVO::getCourseId).distinct().count();
        assertEquals(items.size(), distinct, "推荐结果不应包含重复课程");

        // 留痕：写入 recommend_log 的条数应与返回条数一致（可解释性 + 人工调整追溯）
        Long logged = recommendLogMapper.selectCount(new LambdaQueryWrapper<RecommendLog>()
                .eq(RecommendLog::getMemberId, memberId));
        assertEquals(items.size(), logged.intValue(), "推荐留痕条数应与返回条数一致");
    }

    @Test
    @DisplayName("端到端：无偏好会员请求推荐时给出明确业务异常（3061），而非空指针")
    void rejectWhenPreferenceAbsent() {
        Long noPrefMember = 999_999L;
        BusinessException ex = assertThrows(BusinessException.class,
                () -> recommendService.recommendForMember(noPrefMember, 5));
        assertEquals(ResultCode.PREFERENCE_EMPTY.getCode(), ex.getCode());
    }
}
