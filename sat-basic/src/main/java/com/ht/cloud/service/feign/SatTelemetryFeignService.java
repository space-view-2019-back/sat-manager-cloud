package com.ht.cloud.service.feign;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.vo.report.ParamAnalyzeVO;
import com.ht.cloud.vo.report.ParamReportVO;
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

    @PostMapping("/paramData/analyze")
    CommonResponse<List<ParamReportVO>> analyze(@RequestBody ParamAnalyzeVO paramAnalyzeVO);

}
