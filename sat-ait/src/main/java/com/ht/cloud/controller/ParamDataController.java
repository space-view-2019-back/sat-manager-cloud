package com.ht.cloud.controller;

import com.ht.cloud.annotation.AitRequest;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.QueryJoinParamDTO;
import com.ht.cloud.model.dto.QueryParamDataDTO;
import com.ht.cloud.model.dto.QueryPkgParamDTO;
import com.ht.cloud.model.vo.ParamGroupTableVO;
import com.ht.cloud.model.vo.ParamJoinParamVO;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@Slf4j
@RestController
@RequestMapping("/paramData")
public class ParamDataController {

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
