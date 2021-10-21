package com.ht.cloud;

import com.ht.cloud.bo.GeoJson;
import com.ht.cloud.entity.BTle;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/


@Slf4j
@RunWith(SpringRunner.class)
@ActiveProfiles("EnableOrekit")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatOrekitApplicationTests {

    @Test
    public void test() {
        AnalyseAreaVisibilityCondition condition = new AnalyseAreaVisibilityCondition();

        condition.setSatelliteIds(Arrays.asList(9L));

        BTle tle = new BTle();
        tle.setTleLine1("1 48840U 21050A   21255.77103516 -.00000073  00000-0  00000+0 0  9997");
        tle.setTleLine2("2 48840  97.5063 325.5982 0010495 312.2947 165.8383 15.23923616 14251");
        HashMap<Long, BTle> satelliteIdTleMap = new HashMap<Long, BTle>() {{
            put(9L, tle);
        }};
        condition.setSatelliteIdTleMap(satelliteIdTleMap);

        HashMap<Long, Double> satelliteIdYawAngleMap = new HashMap<Long, Double>() {{
            put(9L, 0.0);
        }};
        condition.setSatelliteIdYawAngleMap(satelliteIdYawAngleMap);

        double[][] arr = {
                {1.20484808975735e+002, 2.71617433447262e+001},
                {1.19587641604831e+002, 2.76402326092084e+001},
                {1.19268648761843e+002, 2.74209250296541e+001},
                {1.18903136129252e+002, 2.74674448192565e+001},
                {1.18736994023529e+002, 2.79392883995097e+001},
                {1.18723702655071e+002, 2.82981553478714e+001},
                {1.18324961601336e+002, 2.81718873475219e+001},
                {1.17294880545854e+002, 2.78528945045338e+001},
                {1.17035698860926e+002, 2.76468782934373e+001},
                {1.17062281597842e+002, 2.71484519762684e+001},
                {1.16577146649131e+002, 2.67630022909911e+001},
                {1.16497398438384e+002, 2.60917881838703e+001},
                {1.15892641173552e+002, 2.49155020753516e+001},
                {1.16829682649830e+002, 2.46297376535081e+001},
                {1.17168612545504e+002, 2.35331997557365e+001},
                {1.20484808975735e+002, 2.71484519762684e+001},
                {1.20484808975735e+002, 2.71617433447262e+001}
        };
        GeoJson target = GeoJson.constructGeoJson(1, arr);
        condition.setTarget(target);

        condition.setScheduledStartTime(DateUtil.toLocalDateTime("2021-09-08 12:00:00"));
        condition.setScheduledEndTime(DateUtil.toLocalDateTime("2021-09-18 16:00:00"));

        JacksonUtil.toJsonString(condition);
    }

    @Data
    class AnalyseAreaVisibilityCondition {
        private List<Long> satelliteIds;

        private Map<Long, BTle> satelliteIdTleMap;

        private Map<Long, Double> satelliteIdYawAngleMap;

        private GeoJson target;

        private LocalDateTime scheduledStartTime;

        private LocalDateTime scheduledEndTime;
    }
}
