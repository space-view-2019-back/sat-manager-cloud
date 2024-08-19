package com.ht.cloud.controller;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.entity.BTle;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2024-07-23
 **/

@Slf4j
@RestController
@RequestMapping("/orbit")
public class OrbitController {

    @RequestMapping("/tleToOrbit")
    public CommonResponse<?> tleToOrbit(@RequestBody BTle tle) {
        return null;
    }

}
