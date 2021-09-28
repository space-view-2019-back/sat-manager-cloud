package com.ht.cloud;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import com.ht.cloud.util.MD1Util;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/


@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatImageProcessorApplicationTests {

    @Test
    public void Test1() {
        MD1Util util = new MD1Util();
        String filePath = "G:\\share\\md\\tr_2021-08-26_15-43-26-033相机补充测试单58_数传A机_10.dec";
        util.startParse(filePath);
    }
}
