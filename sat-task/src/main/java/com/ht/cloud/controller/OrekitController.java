package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.comparator.CompareUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.VisibilityResult;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTle;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.utils.VisibilityAnalysisUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * @program: sat_manager
 * @description: Orekit Controller
 * @author: JiachengLai
 * @create: 2020-06-28
 **/

@Slf4j
@RestController
@RequestMapping("/orekit")
public class OrekitController {

    /**
     * 根据卫星id、地面站id数组、开始结束时间批量分析可见性
     *
     * @param stationsJson 地面站List Json
     * @param startTime    可见性分析开始时间
     * @param endTime      可见性分析结束时间
     * @param tleJson      两行数JSON
     * @return 可见性分析结果
     */
    @RequestMapping("/stationVisibilityAnalysis")
    public CommonResponse<List<VisibilityResult>> stationVisibilityAnalysis(
            @RequestParam("stations") String stationsJson
            , @RequestParam("startTime") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime
            , @RequestParam("endTime") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime
            , @RequestParam("tle") String tleJson) {
        TimeInterval timer = DateUtil.timer();
        /* 获取卫星和地面站ID List */
        List<BStation> stationList = JacksonUtil.parseObject(stationsJson, new TypeReference<List<BStation>>() {
        });
        int stationNum = stationList.size();
        if (CollectionUtil.isEmpty(stationList)) {
            return CommonResponse.validateError("地面站分析目标不能为空！");
        }
        /* 转换TLE */
        BTle tle = JacksonUtil.parseObject(tleJson, BTle.class);
        if (ObjectUtil.isEmpty(tle)) {
            return CommonResponse.validateError("两行数不能为空！");
        }

        /* 地面站数据校验 */
        List<String> taskTypeCollection = new ArrayList<String>() {{
            add("测控");
            add("数传");
        }};
        for (BStation station : stationList) {
            String taskType = station.getTaskType();
            if (StrUtil.isBlank(taskType)) {
                return CommonResponse.error("存在任务类型为空的地面站分析目标！");
            }
            if (!taskTypeCollection.contains(taskType)) {
                return CommonResponse.error("存在任务类型不为 测控/数传 的地面站分析目标！");
            }
            Double minElevation = station.getMinElevation();
            if (minElevation == null) {
                return CommonResponse.error("存在最低仰角为空的地面站分析目标！");
            }
        }

        /* 北京时间转UTC */
        startTime = startTime.minusHours(8);
        endTime = endTime.minusHours(8);
        /* 进行站点批量可见性分析 */
        List<VisibilityResult> visibilityResults = new ArrayList<>();
        final CountDownLatch latch = new CountDownLatch(stationNum);
        for (int i = 0; i < stationNum; i++) {
            int finalI = i;
            LocalDateTime finalStartTime = startTime;
            LocalDateTime finalEndTime = endTime;
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                BStation station = stationList.get(finalI);
                String taskType = station.getTaskType();

                /* 可见性分析 */
                List<VisibilityResult> planList = new VisibilityAnalysisUtil()
                        .analysisStation(tle, station, finalStartTime, finalEndTime);

                /* 去除因超出可见性分析时间，而缺少开始时间、结束时间的任务 */
                Iterator<VisibilityResult> planIterator = planList.iterator();
                while (planIterator.hasNext()) {
                    VisibilityResult next = planIterator.next();
                    if (next.getStartTime() == null || next.getEndTime() == null) {
                        planIterator.remove();
                    }
                    next.setTaskType(taskType);
                    next.setMinElevation(station.getMinElevation());
                }
                visibilityResults.addAll(planList);
                latch.countDown();
            });
        }
        try {
            latch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        /* 站点可见性按分析结果按开始时间排序 */
        visibilityResults.sort((v1, v2) -> CompareUtil.compare(v1.getStartTime(), v2.getStartTime()));
        log.info("批量可见性分析：" + timer.interval() + "ms");
        return CommonResponse.success(visibilityResults);
    }
}
