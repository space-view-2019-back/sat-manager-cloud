package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.IdUtil;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.FramePlaybackConfig;
import com.ht.cloud.model.bo.watch.QueryWatchParamTotal;
import com.ht.cloud.model.bo.watch.ResetWatchRule;
import com.ht.cloud.model.bo.watch.ShowWatchRuleTotal;
import com.ht.cloud.model.enums.ErrorResponseEnum;
import com.ht.cloud.model.vo.TelemetryParseConfig;
import com.ht.cloud.service.IBWatchRuleService;
import com.ht.cloud.utils.BatchWatchParamAnalyze;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.Timestamp;
import java.time.LocalDateTime;

@Slf4j
@RestController
@RequestMapping("watchRule")
@RefreshScope
public class WatchRuleController {

    @Autowired
    private IBWatchRuleService watchRuleService;
    @Autowired
    private TelemetryFrameController telemetryFrameController;
    @Value("${spring.application.name}")
    private String applicationName;

    @PostMapping(value = "/resetCache")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<Object> resetCache(@RequestBody ResetWatchRule resetWatchRule) {
        log.info("resetCache 查询条件==》》{}", resetWatchRule);
        watchRuleService.resetCache(resetWatchRule);
        return CommonResponse.success();
    }

    @PostMapping("/analyze")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<ShowWatchRuleTotal> analyze(@RequestBody QueryWatchParamTotal queryWatchParamTotal) {
        try {
            boolean isParamQuery = CacheManager.isParamQuery(applicationName);
            log.info("当前服务是否为参数查询 【{}】", isParamQuery);
            if (!isParamQuery) {
                log.info("当前服务不支持参数统计回放");
                return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
            }
            String queryCondition = JacksonUtil.toJsonString(queryWatchParamTotal);
            log.info("查询条件==》》{}", queryCondition);
            TimeInterval timer = DateUtil.timer();
            ShowWatchRuleTotal result = new BatchWatchParamAnalyze(queryWatchParamTotal).batchAnalyze();
            log.info("watchRule 分析完毕，耗时：{}ms", timer.intervalMs());
            return CommonResponse.success(result);
        } catch (Exception e) {
            log.error("ShowWatchRuleTotal 查询错误 ", e);
            return CommonResponse.error("请求参数错误");
        }
    }

    @RequestMapping("/test")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<?> test() {
        TelemetryParseConfig parseConfig = TelemetryParseConfig.builder()
                .telemetryPlanId(IdUtil.getSnowflakeNextId())
                .frameInsertTime(Timestamp.valueOf(LocalDateTime.now()))
                .skipDelayedPackage(false)
                .parseParam(true)
                .parseCustomizedParam(false)
                .sendToHealthCheckQueue(true)
                .healthCheck(true)
                .pushByWebsocket(false)
                .dataTypeEnum(TelemetryParseConfig.DataTypeEnum.PLAYBACK)
                .build();
        FramePlaybackConfig config = FramePlaybackConfig.makeOBSDatConfig(Long.valueOf("9"),
                "qxsjcloud",
                "plan_frame_dat/planFrameData_驭星_七台河站-7.5_海丝二号_2023年12月24日21时45分42秒.dat",
                200, parseConfig);
        telemetryFrameController.playbackObsDat(config);
        return CommonResponse.success(parseConfig.getTelemetryPlanId());

    }
}
