package com.ht.cloud.service.feign;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.SUser;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;


@FeignClient("sat-instruction")
public interface SatInstructionFeignService {

    @PostMapping("/instruction/lockSatelliteStatus")
    void lockSatelliteStatus(@RequestParam("satId") Long satId);
}
