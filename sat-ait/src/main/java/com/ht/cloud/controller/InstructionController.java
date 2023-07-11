package com.ht.cloud.controller;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.annotation.AitRequest;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.dto.PageDTO;
import com.ht.cloud.dto.QueryCmdDTO;
import com.ht.cloud.dto.QueryJoinParamDTO;
import com.ht.cloud.entity.SCommandlog;
import com.ht.cloud.service.ISCommandlogService;
import com.ht.cloud.vo.CmdLogJoinParamVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;


@Slf4j
@RestController
@RequestMapping("/instruction")
public class InstructionController {

    @Autowired
    private ISCommandlogService commandlogService;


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
