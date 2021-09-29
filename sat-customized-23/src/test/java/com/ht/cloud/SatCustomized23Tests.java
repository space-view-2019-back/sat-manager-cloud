package com.ht.cloud;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.schedule.systemMonitor.bo.ProcessStatus;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-14
 **/


@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatCustomized23Tests {
    @Autowired
    private IRedisService redisService;

    @Autowired
    private DataTransmissionController dataTransmissionController;

    @Test
    public void test1() {
        String source = "E:\\Download\\test20210918_203734.dat";
        dataTransmissionController.handleDataTransmissionFile(8L, null, source);
    }

    @Test
    public void test2() {
        List<ProcessStatus> processStatuses = new ArrayList<>();
        ProcessStatus processStatus = new ProcessStatus();
        processStatus.setWorkFlow("数传解析服务");
        processStatus.setIsOk(false);
        processStatus.setDesc("sftp连接异常！");
        processStatuses.add(processStatus);

        this.redisService.lPush(RedisGlobalConstant.LIST_SMC_ERROR_LOGS, JacksonUtil.toJsonString(processStatus));
    }
}
