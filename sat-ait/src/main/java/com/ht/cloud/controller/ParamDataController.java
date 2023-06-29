package com.ht.cloud.controller;

import com.ht.cloud.annotation.AitRequest;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.dto.QueryJoinParamDTO;
import com.ht.cloud.dto.QueryParamDataDTO;
import com.ht.cloud.dto.QueryPkgParamDTO;
import com.ht.cloud.service.ISCommandlogService;
import com.ht.cloud.service.ISParadataService;
import com.ht.cloud.vo.ParamGroupTableVO;
import com.ht.cloud.vo.ParamJoinParamVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;


@Slf4j
@RestController
@RequestMapping("/paramData")
public class ParamDataController {

    @Autowired
    private ISParadataService paradataService;


    @Autowired
    private ISCommandlogService commandlogService;

    @AitRequest
    @RequestMapping("/listForTable")
    public CommonResponse<ParamGroupTableVO> QueryParamDataDTO(@Valid @RequestBody QueryParamDataDTO query) {
        return null;
    }

    @AitRequest
    @RequestMapping("/listForEcharts")
    public CommonResponse<?> listForEcharts(@Valid @RequestBody QueryParamDataDTO query) {
        return null;
    }

    @AitRequest
    @PostMapping
    @RequestMapping("/getParamByPkg")
    public CommonResponse<?> getParamByPkg(@Valid @RequestBody QueryPkgParamDTO query) {
        return null;
    }

    @AitRequest
    @RequestMapping("/joinParam")
    public CommonResponse<ParamJoinParamVO> joinParam(@Valid @RequestBody QueryJoinParamDTO query) {
        return null;
    }

}
