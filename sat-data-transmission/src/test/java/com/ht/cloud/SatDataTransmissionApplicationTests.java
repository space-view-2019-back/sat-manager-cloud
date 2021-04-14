package com.ht.cloud;

import com.ht.cloud.bo.frame.FileDataTransmission;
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
        String filePath = "C:\\Users\\JiachengLai\\Desktop\\数传文件\\SD_2021_03_25_22_39_02_ZZ.dat";
        new FileDataTransmission(1L, filePath).unpack();
    }
}
