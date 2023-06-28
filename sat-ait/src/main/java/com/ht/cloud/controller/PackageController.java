package com.ht.cloud.controller;

import com.ht.cloud.annotation.AitRequest;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.dto.QueryPackageDTO;
import com.ht.cloud.entity.STmpkgblock;
import com.ht.cloud.service.ISTmpkgblockService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;


@Slf4j
@RestController
@RequestMapping("/package")
public class PackageController {

    @Autowired
    private ISTmpkgblockService tmpkgblockService;

    @AitRequest
    @RequestMapping("/listPage")
    public CommonResponse<List<STmpkgblock>> listPage(@Valid @RequestBody QueryPackageDTO query) {
        return null;
    }

}
