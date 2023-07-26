package com.ht.cloud.service.feign;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FramePlaybackConfig;
import com.ht.cloud.dto.param.AnalyzeDTO;
import com.ht.cloud.vo.ParamReportVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

/**
 * Description:
 *
 * @author wh
 * @date 2021年07月28日
 */
@FeignClient("sat-telemetry")
public interface SatTelemetryFeignService {
    /**
     * 刷新用户订阅参数缓存
     */
    @RequestMapping("/param/initUserParamCache")
    void initUserParamCache();

    /**
     * 刷新健康判读的规则内存
     */
    @PostMapping("/paramRule/resetCache")
    CommonResponse<Object> resetHealthMonitorCache();

    @PostMapping("/telemetryFrame/playBackObsDat")
    CommonResponse<?> playBackObsDat(@RequestBody FramePlaybackConfig config);

    @PostMapping("/paramData/analyze")
    CommonResponse<List<ParamReportVO>> analyze(@RequestBody AnalyzeDTO analyzeDTO);
}
