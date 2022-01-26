package com.ht.cloud.lifecycle;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.util.PythonHttpUtil;

import cn.hutool.core.util.ObjectUtil;


@Component
public class RunAtStart implements ApplicationRunner {
    
    @Autowired
    private IDEnumerateService enumerateService;

    @Override
    public void run(ApplicationArguments args) {
        initPythonInfo();
    }

    private void initPythonInfo() {
        DEnumerate pythonApiEnum = enumerateService.lambdaQuery().eq(DEnumerate::getLabel, "PythonApiUrl").one();
        if(ObjectUtil.isNotEmpty(pythonApiEnum)) {
            PythonHttpUtil.initReqUrl(pythonApiEnum.getValue());
        }
    }
}
