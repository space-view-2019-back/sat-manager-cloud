package com.ht.cloud.controller;

import com.ht.cloud.annotation.AitRequest;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.QueryPackageDTO;
import com.ht.cloud.model.entity.STmpkgblock;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;


@Slf4j
@RestController
@RequestMapping("/package")
public class PackageController {

    @AitRequest
    @RequestMapping("/listPage")
    public CommonResponse<List<STmpkgblock>> listPage(@Valid @RequestBody QueryPackageDTO query) {
        return null;
    }

}
