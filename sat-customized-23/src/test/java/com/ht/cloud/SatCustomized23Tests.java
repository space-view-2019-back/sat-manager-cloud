package com.ht.cloud;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dataHandler.FileDataTransmissionDataHandler;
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

    @Test
    public void test1() {
        String source = "C:\\Users\\JiachengLai\\Desktop\\设计文档\\MD-1\\数传测试数据\\tr_2021-08-26_15-43-26-033相机补充测试单58_数传A机.dat";
        FileDataTransmissionDataHandler dataHandler = new FileDataTransmissionDataHandler(11L, 1L, source, "E:\\QX数传测试\\output\\");
        dataHandler.startHandle();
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
