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
                new SuSatTypeTelemetryFrame(1L, "1ACFFC1D87A21072F86F039D2C173EC002082C171EC003001266CBD44DD70ED709D709D70A9FF7ABF7BB09BE09F0F662098ABCD9C33F45242F295835F016F27FF5DD07CEC387C37DD740C0AB6174C3BDC9084CA7D3894CC587FECC15A4417784E4A460FCF4D377C4F0C0010D7D234ECD89D509644B0D97CC4933ED58C317434709C7DDC509921BD709D6770AC8EC0BB96C96645794D30894093F0BF5097109D637E307D946C8E638E6D709D4F63809D709D709D709D709D7C05711D709D709D709D709D709D77F2809D709D709D3C3DE095A0D24D32B18DB61D758D6762C8DD6E139F6FE498D902756793ECC288D9F276B793ACC29D70628F129C8D64BD70ED709D709D70A9FF7ACF7AA09A009E5F764F628504BE245A66F16B4EE450B87354DD34B063F19E0C356F66B43499DC54067B4654AC05D6B4CDF3227CC3192657784F941A8FAF4D377D84FF7F700C223555589D509264B57844849394289C3E488F709F3E76A09F409A009E5F764F628DA4178150704129119A5F1BB0BD309D7194F194F09F5D34B063F19E009DDC3DE09E5A68ECEE287598E508F50904EB7814D935ABE5F8E61C35BEF595748C5F72E0B4E0BD50B8461D528D5F6D508D541224822478259D70B0709D70F8D225B09DE25810DDDE39709E5A78ECEE887598E508F50904EB7E14D9357EF58B36AC353C45B9536C4F72E0B7F0BD50BB26ED528D58794")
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
                new SuSatTypeTelemetryFrame(1L, s).unpack();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        System.out.println("苏丹一号遥测帧解析入库耗时：" + timer.intervalSecond() + "s");
    }
}
