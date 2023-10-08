package com.ht.cloud.service.feign;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.FramePlaybackConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Description:
 *
 * @author wh
 * @date 2021年07月28日
 */
@FeignClient("sat-telemetry-consumer")
public interface SatTelemetryConsumerFeignService {

    /**
     * 刷新健康判读的规则内存
     */
    @PostMapping("/paramRule/resetCache")
    CommonResponse<Object> resetHealthMonitorCache();

    /**
     * 遥测帧回放
     */
    @PostMapping("/telemetryFrame/playBackObsDat")
    CommonResponse<?> playBackObsDat(@RequestBody FramePlaybackConfig config);

}
