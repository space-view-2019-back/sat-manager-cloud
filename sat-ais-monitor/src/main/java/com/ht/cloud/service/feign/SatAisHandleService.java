package com.ht.cloud.service.feign;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.ais.AisHandleInfo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;


@FeignClient("sat-ais-handle")
public interface SatAisHandleService {
    @PostMapping("/aisHandle/parseAis")
    CommonResponse<String> parseAis(@RequestBody AisHandleInfo aisHandleInfo);

}
