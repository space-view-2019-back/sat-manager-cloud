package com.ht.cloud.service.feign;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FramePlaybackConfig;
import com.ht.cloud.dto.ParamReportQueryDTO;
import com.ht.cloud.dto.param.AnalyzeDTO;
import com.ht.cloud.vo.ParamReportVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * Description:
 *
 * @author wh
 * @date 2021年07月28日
 */
@FeignClient("sat-telemetry")
public interface SatTelemetryFeignService {

    @PostMapping("/telemetryFrame/playBackObsDat")
    CommonResponse<?> playBackObsDat(@RequestBody FramePlaybackConfig config);

    @PostMapping("/paramData/queryReportDetail")
    CommonResponse<List<ParamReportVO>> paramReport(@RequestBody ParamReportQueryDTO queryDTO);

    @PostMapping("/paramData/analyze")
    CommonResponse<List<ParamReportVO>> analyze(@RequestBody AnalyzeDTO analyzeDTO);
}
