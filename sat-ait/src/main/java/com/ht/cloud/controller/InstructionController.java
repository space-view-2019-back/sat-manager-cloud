package com.ht.cloud.controller;

import com.ht.cloud.annotation.AitRequest;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.PageDTO;
import com.ht.cloud.model.dto.QueryCmdDTO;
import com.ht.cloud.model.dto.QueryJoinParamDTO;
import com.ht.cloud.model.entity.SCommandlog;
import com.ht.cloud.model.vo.CmdLogJoinParamVO;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@Slf4j
@RestController
@RequestMapping("/instruction")
public class InstructionController {


    @AitRequest
    @PostMapping
    @RequestMapping("/listPage")
    public CommonResponse<PageDTO<SCommandlog>> listPage(@Valid @RequestBody QueryCmdDTO query) {
        return null;
    }


    @AitRequest
    @PostMapping
    @RequestMapping("/joinParam")
    public CommonResponse<PageDTO<CmdLogJoinParamVO>> joinParam(@Valid @RequestBody QueryJoinParamDTO query) {
        return null;
    }

}
