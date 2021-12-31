package com.ht.cloud;

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.dataHandler.DataTransmissionDataHandler;
import com.ht.cloud.utils.DateUtil;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/


@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatDataTransmissionApplicationTests {
    @Autowired
    private DataTransmissionController dataTransmissionController;

    @Test
    public void Test1() throws Exception {
        String source = "E:\\Download\\XMU0101_21551803_SC_20211230_084554_00000_0001.dat";
        String output = "E:\\Download\\output\\";
        TimeInterval timer = DateUtil.timer();
        new DataTransmissionDataHandler(9L, 1468051014488821760L, source, output).handleFile();
        System.out.println("耗时:" + timer.intervalSecond() + "秒");
        // dataTransmissionController.handleDataTransmissionFile(9L, 1471321871562706944L, source, output);
    }
}
