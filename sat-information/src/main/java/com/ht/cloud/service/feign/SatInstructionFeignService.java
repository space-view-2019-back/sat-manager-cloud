package com.ht.cloud.service.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;


@FeignClient("sat-instruction")
public interface SatInstructionFeignService {

    @PostMapping("/insRule/lockSatelliteStatus")
    void lockSatelliteStatus(@RequestParam("satId") Long satId);
}
