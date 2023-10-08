package com.ht.cloud.controller;

import com.ht.cloud.annotation.AitRequest;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.PageDTO;
import com.ht.cloud.model.dto.frame.QueryFrameDTO;
import com.ht.cloud.model.dto.frame.QueryFrameDetailDTO;
import com.ht.cloud.model.entity.SDatablock;
import com.ht.cloud.model.vo.FrameDetailVO;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@Slf4j
@RestController
@RequestMapping("/frame")
public class FrameController {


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
