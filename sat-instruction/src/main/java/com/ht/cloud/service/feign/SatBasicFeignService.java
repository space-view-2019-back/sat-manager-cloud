package com.ht.cloud.service.feign;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.SUser;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * @program: sat-manager-cloud
 * @description: sat-basic feign service
 * @author: JiachengLai
 * @create: 2022-06-13
 **/

@FeignClient("sat-basic")
public interface SatBasicFeignService {

    @PostMapping("/user/getUserInfo")
    SUser getUserInfo(@RequestParam("token") String token);

    /**
     * 查询程控指令快的公共前判
     * @param satelliteId
     * @return
     */
    @PostMapping("/watchRule/getCommonInsWatchRule")
    CommonResponse<String> getCommonInsWatchRule(@RequestParam("satelliteId") Long satelliteId);


}
