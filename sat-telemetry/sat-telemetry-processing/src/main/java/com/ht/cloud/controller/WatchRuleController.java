package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.watch.QueryWatchParamTotal;
import com.ht.cloud.model.bo.watch.ResetWatchRule;
import com.ht.cloud.model.bo.watch.ShowWatchRuleTotal;
import com.ht.cloud.service.IBWatchRuleService;
import com.ht.cloud.utils.BatchWatchParamAnalyze;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("watchRule")
@RefreshScope
public class WatchRuleController {

    @Autowired
    private IBWatchRuleService watchRuleService;
    @Autowired
    private TelemetryFrameController telemetryFrameController;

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
}
