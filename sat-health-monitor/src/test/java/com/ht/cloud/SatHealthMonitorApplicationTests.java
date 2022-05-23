package com.ht.cloud;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.HealthCheckResult;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/


@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatHealthMonitorApplicationTests {

    @Autowired
    private IBParamRuleService paramRuleService;

    @Autowired
    private IRedisService redisService;

    @Test
    public void testCheckRangeChange() {
        Long satelliteId = 1L;
        Long paramId = 1352055716499820544L;
        String paramIdStr = paramId.toString();

        /* 获取参数 */
        BParam param = JacksonUtil.parseObject(ServiceUtil.util.getParamIdParamCache().get(paramIdStr).toString(), BParam.class);// 获取对应的参数信息

        /* 获取规则 */
        Object paramRulesJson = ServiceUtil.util.getParamRulesCache().get(paramIdStr);
        List<BParamRule> paramRules = JacksonUtil.parseObject(paramRulesJson.toString(),
                new TypeReference<List<BParamRule>>() {
                });

        // redisService.hDel(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramIdStr);
        // redisService.hDel(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_RANGECHECK, paramIdStr);
        // redisService.hDel(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID, paramIdStr);

        // /* 构造 HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID 缓存 */
        // BParamData preData = new BParamData();
        // preData.setParamValue(2.0);
        // preData.setTelemetryPlanId(2L);
        // preData.setParamId(paramId);
        // preData.setSatelliteId(satelliteId);
        // preData.setSatelliteTime(LocalDateTime.now());
        // preData.setInsertTime(LocalDateTime.now());
        // redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramIdStr, JacksonUtil.toJsonString(preData));
        //
        // /* 构造 HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_RANGECHECK 缓存 */
        // BParamData rangeData = new BParamData();
        // rangeData.setParamValue(2.0);
        // rangeData.setTelemetryPlanId(2L);
        // rangeData.setParamId(paramId);
        // rangeData.setSatelliteId(satelliteId);
        // rangeData.setSatelliteTime(LocalDateTime.now());
        // rangeData.setInsertTime(LocalDateTime.now());
        // redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_RANGECHECK, paramIdStr, JacksonUtil.toJsonString(rangeData));

        /* 构造当前数据 */
        BParamData currentData = new BParamData();
        currentData.setParamValue(10.0);
        currentData.setTelemetryPlanId(3L);
        currentData.setParamId(paramId);
        currentData.setSatelliteId(satelliteId);
        currentData.setSatelliteTime(LocalDateTime.now());
        currentData.setInsertTime(LocalDateTime.now());

        /* 进行判读 */
        HealthCheckResult checkResult = paramRuleService.healthCheck(false, satelliteId, param, currentData, paramRules);
    }

    @Test
    public void fakeParamData() {
        /* YY005 */
        BParamData YY005 = JacksonUtil.parseObject("{\"id\":null,\"rawValue\":\"00\",\"paramValue\":0.0,\"paramValueDetail\":\"0-失锁\",\"delayFlag\":false,\"errorFlag\":null,\"satelliteTime\":\"2022-05-23 10:08:07.922\",\"correctedSatelliteTime\":null,\"insertTime\":\"2022-05-23 10:08:11.751\",\"paramId\":\"1496379822367068161\",\"satelliteId\":\"13\",\"telemetryPlanId\":\"1526047663804084226\",\"needCorrectTime\":true,\"needHealthCheck\":true,\"needPushByWebSocket\":true,\"param\":null,\"frameDataInsertTime\":\"2022-05-23 10:08:11.751\",\"paraName\":null,\"paraCode\":null,\"deleteFlag\":false,\"satelliteTimestamp\":1653271687922,\"insertTimestamp\":1653271691751}", BParamData.class);
        redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, "1496379822367068161", JacksonUtil.toJsonString(YY005));

        /* YY006 */
        BParamData YY006 = JacksonUtil.parseObject("{\"id\":null,\"rawValue\":\"00\",\"paramValue\":0.0,\"paramValueDetail\":\"0-失锁\",\"delayFlag\":false,\"errorFlag\":null,\"satelliteTime\":\"2022-05-23 10:08:07.922\",\"correctedSatelliteTime\":null,\"insertTime\":\"2022-05-23 10:08:11.751\",\"paramId\":\"1496379822773915677\",\"satelliteId\":\"13\",\"telemetryPlanId\":\"1526047663804084226\",\"needCorrectTime\":true,\"needHealthCheck\":true,\"needPushByWebSocket\":true,\"param\":null,\"frameDataInsertTime\":\"2022-05-23 10:08:11.751\",\"paraName\":null,\"paraCode\":null,\"deleteFlag\":false,\"satelliteTimestamp\":1653271687922,\"insertTimestamp\":1653271691751}", BParamData.class);
        redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, "1496379822773915677", JacksonUtil.toJsonString(YY006));

    }
}