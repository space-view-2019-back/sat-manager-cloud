package com.ht.cloud.controller;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.service.IDEnumerateService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 天气
 */
@Slf4j
@RestController
@RequestMapping("enums")
public class EnumsController {

    @Autowired
    private IDEnumerateService enumerateService;

    @PostMapping("/getValue")
    public CommonResponse<?> getValue(@RequestParam String enumKey) {
        return CommonResponse.success(enumerateService.getValue(enumKey));
    }

}