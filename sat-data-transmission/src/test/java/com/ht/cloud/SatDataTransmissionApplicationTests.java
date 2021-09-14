package com.ht.cloud;

import com.ht.cloud.dataHandler.FileDataTransmissionDataHandler;
import org.junit.Test;
import org.junit.runner.RunWith;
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

    @Test
    public void Test1() {
        String path = "C:\\Users\\JiachengLai\\Desktop\\设计文档\\MD-1\\数传测试数据\\tr_2021-08-26_15-43-26-033相机补充测试单58_数传A机.dat";
        FileDataTransmissionDataHandler dataHandler = new FileDataTransmissionDataHandler(11L, 1L, path, "E:\\QX数传测试\\output");
        dataHandler.startHandle();
    }
}
