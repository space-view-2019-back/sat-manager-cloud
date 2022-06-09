package com.ht.cloud;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.CheckController;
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
    private CheckController checkController;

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
    public void fakeParamData() throws InterruptedException {
        int count = 0;
        while (true) {
            /* YY005 */
            BParamData paramData = JacksonUtil.parseObject("{\"id\":null,\"rawValue\":\"01\",\"paramValue\":0.0,\"paramValueDetail\":\"1-锁定\",\"delayFlag\":false,\"errorFlag\":null,\"satelliteTime\":\"2022-05-24 09:53:31.617\",\"correctedSatelliteTime\":null,\"insertTime\":\"2022-05-24 09:53:35.468\",\"paramId\":\"1496379822367068161\",\"satelliteId\":\"13\",\"telemetryPlanId\":\"1526047872793669634\",\"needCorrectTime\":true,\"needHealthCheck\":true,\"needPushByWebSocket\":true,\"param\":null,\"frameDataInsertTime\":\"2022-05-24 09:53:35.468\",\"paraName\":null,\"paraCode\":null,\"deleteFlag\":false,\"satelliteTimestamp\":1653357211617,\"insertTimestamp\":1653357215468}", BParamData.class);
            if (count == 0) {
                redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramData.getParamId().toString(), JacksonUtil.toJsonString(paramData));
            }
            checkController.testTrigger(paramData.getParamId());
            Thread.sleep(50);
            /* YY006 */
            paramData = JacksonUtil.parseObject("{\"id\":null,\"rawValue\":\"01\",\"paramValue\":1.0,\"paramValueDetail\":\"1-锁定\",\"delayFlag\":false,\"errorFlag\":null,\"satelliteTime\":\"2022-05-24 09:54:23.619\",\"correctedSatelliteTime\":null,\"insertTime\":\"2022-05-24 09:54:27.464\",\"paramId\":\"1496379822773915677\",\"satelliteId\":\"13\",\"telemetryPlanId\":\"1526047872793669634\",\"needCorrectTime\":true,\"needHealthCheck\":true,\"needPushByWebSocket\":true,\"param\":null,\"frameDataInsertTime\":\"2022-05-24 09:54:27.464\",\"paraName\":null,\"paraCode\":null,\"deleteFlag\":false,\"satelliteTimestamp\":1653357263619,\"insertTimestamp\":1653357267464}", BParamData.class);
            if (count == 0) {
                redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramData.getParamId().toString(), JacksonUtil.toJsonString(paramData));
            }
            checkController.testTrigger(paramData.getParamId());
            Thread.sleep(50);
            /* NS029 */
            paramData = JacksonUtil.parseObject("{\"id\":null,\"rawValue\":\"57\",\"paramValue\":0.7230718033388257,\"paramValueDetail\":\"0.7231\",\"delayFlag\":false,\"errorFlag\":null,\"satelliteTime\":\"2022-05-24 09:54:41.619\",\"correctedSatelliteTime\":null,\"insertTime\":\"2022-05-24 09:54:45.466\",\"paramId\":\"1496379822752944145\",\"satelliteId\":\"13\",\"telemetryPlanId\":\"1526047872793669634\",\"needCorrectTime\":true,\"needHealthCheck\":true,\"needPushByWebSocket\":true,\"param\":null,\"frameDataInsertTime\":\"2022-05-24 09:54:45.466\",\"paraName\":null,\"paraCode\":null,\"deleteFlag\":false,\"satelliteTimestamp\":1653357281619,\"insertTimestamp\":1653357285466}", BParamData.class);
            if (count == 0) {
                redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramData.getParamId().toString(), JacksonUtil.toJsonString(paramData));
            }
            count++;
            checkController.testTrigger(paramData.getParamId());
            Thread.sleep(1000);
        }
    }
}