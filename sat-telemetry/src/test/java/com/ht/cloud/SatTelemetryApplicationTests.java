package com.ht.cloud;

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.bo.frame.SuSatTypeTelemetryFrame;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.DateUtil;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.Scanner;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/


@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatTelemetryApplicationTests {
    @Autowired
    private IRedisService redisService;

    @Test
    public void test() {
        while (true) {
            Scanner scanner = new Scanner(System.in);
            String next = scanner.nextLine();
            try {
                new SuSatTypeTelemetryFrame(1L, "1ACFFC1D87A20DD533E303CA0000000000004117FEC08B01CF369B290C63C8D9F8D70E9309D719D718D65CD70BD709D709D709D709D709D7A3A779A779C66A5D73D06EE74306CE9A97A539E7DA3E09D709C7F2180992C6D709D655A7C4D70932709709D709D7089009BF08D609AFF62830F802DC16C816C81651A154FED009D709D709D799D709D709D709D709D709D709D709D709D7792809D709D709C3F43009560A45C8D80F582ED4BF2DCC285D7E0AC105EA4FA42102B1BD0C2AEDD3D5D709E09BCD347F6C958E2870D63ED7092C31D32405E9D709E85CA9382DFED70905EDD709D709D709D709D708D7E57C67E80170CA4DF8D70E9309D719D718D65CD70BD709D709D709D709D709D7B2A779A779C6675D72DA538E430690AA97B2779D1A3E09D709E3EE2609CA0B6842E80A684528F6D709D70AE5C288F61109D7F63109D701FD162909D70DE7EF3709C6040217230A1D09D709D709D724C0371782D60DC7EF370992E9D709D650A7C4D70932709709D709D7089D09BF08D309ABF62830E705DB16C816C81651A154FED009D709D709D789D709D709D709D709D709D709D709D709D7792809D709D70DDDFAB709E5AF8E48FB86588E508F50904EB48318C65CED5FE26AEF5CEF46D688D6302E0BD608D508D608D529DEF6D508D63C2E201EBD8EAED33D0A89D714D5F6EEF6D4B69C762809D7092899D8A12841D7DAB6", "2021-06-21 10:00:13", 1L)
                        .unpack();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @Test
    public void test1() {
        TimeInterval timer = DateUtil.timer();
        try {
            File file = new File("C:\\Users\\JiachengLai\\Desktop\\苏丹所有遥测帧.txt");
            BufferedReader br = new BufferedReader(new FileReader(file));//构造一个BufferedReader类来读取文件
            String s;
            int count = 0;
            while ((s = br.readLine()) != null) {//使用readLine方法，一次读一行
                log.info("=======当前解析遥测帧计数：" + (++count) + "=========");
                new SuSatTypeTelemetryFrame(1L, s, null, 1L).unpack();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        System.out.println("苏丹一号遥测帧解析入库耗时：" + timer.intervalSecond() + "s");
    }
}
