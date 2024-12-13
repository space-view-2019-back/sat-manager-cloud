package com.ht.cloud.service.feign;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.watch.QueryWatchParamTotal;
import com.ht.cloud.model.bo.watch.ResetWatchRule;
import com.ht.cloud.model.bo.watch.ShowWatchRuleTotal;
import com.ht.cloud.model.dto.QueryParamDataDTO;
import com.ht.cloud.model.dto.report.BatchParamAnalyzeDTO;
import com.ht.cloud.model.entity.BParamData;
import com.ht.cloud.model.vo.report.ParamReportVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;
import java.util.Map;

/**
 * Description:
 *
 * @author wh
 * @date 2021年07月28日
 */
@FeignClient("sat-telemetry-statistics")
public interface SatTelemetryFeignService {

    @PostMapping("/paramData/analyze")
    CommonResponse<Map<Long, Map<String, List<ParamReportVO>>>> analyze(@RequestBody BatchParamAnalyzeDTO batchParamAnalyzeDTO);

    @PostMapping("/paramData/queryParam")
    CommonResponse<Map<String, List<BParamData>>> queryParam(@RequestBody QueryParamDataDTO queryCondition);

    /**
     * 规则缓存重置
     *
     * @param resetWatchRule
     * @return
     */
    @PostMapping("/watchRule/resetCache")
    CommonResponse<?> resetCache(@RequestBody ResetWatchRule resetWatchRule);

    @PostMapping("/watchRule/analyze")
    CommonResponse<ShowWatchRuleTotal> analyze(@RequestBody QueryWatchParamTotal queryWatchParamTotal);

}
