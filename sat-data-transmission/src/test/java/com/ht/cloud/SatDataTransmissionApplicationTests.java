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
        FileDataTransmissionDataHandler dataHandler = new FileDataTransmissionDataHandler(8L, 1L, "E:\\QX数传测试\\测试.dat", "E:\\QX数传测试\\output");
        dataHandler.startHandle();
    }
}
