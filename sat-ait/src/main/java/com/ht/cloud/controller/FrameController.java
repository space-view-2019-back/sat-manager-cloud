package com.ht.cloud.controller;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.annotation.AitRequest;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.dto.PageDTO;
import com.ht.cloud.dto.frame.QueryFrameDTO;
import com.ht.cloud.dto.frame.QueryFrameDetailDTO;
import com.ht.cloud.entity.SDatablock;
import com.ht.cloud.service.ISDatablockService;
import com.ht.cloud.vo.FrameDetailVO;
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
@RequestMapping("/frame")
public class FrameController {

    @Autowired
    private ISDatablockService datablockService;

    @AitRequest
    @PostMapping("/listPage")
    public CommonResponse<PageDTO<SDatablock>> listPage(@Valid @RequestBody QueryFrameDTO query) {
        return null;
    }

    @AitRequest
    @PostMapping("/detail")
    public CommonResponse<FrameDetailVO> frameDetail(@Valid @RequestBody QueryFrameDetailDTO query) {
        /*  改动：切换为TD
         * 去除ID查询条件， 增加时间确定唯一性
         * */
        return null;
    }



    @AitRequest
    @PostMapping("/showBin")
    public CommonResponse<String> showBin(@Valid @RequestBody QueryFrameDetailDTO query) {
      /*  改动：切换为TD
      * 去除ID查询条件， 增加时间确定唯一性
      * */
        return null;
    }

}
