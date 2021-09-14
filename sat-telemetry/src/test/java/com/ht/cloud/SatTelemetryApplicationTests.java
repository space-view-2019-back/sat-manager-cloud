package com.ht.cloud;

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.bo.frame.SuSatTypeTelemetryFrame;
import com.ht.cloud.controller.TelemetryFrameController;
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
import java.io.IOException;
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

    @Autowired
    private TelemetryFrameController telemetryFrameController;

    @Test
    public void test() {
        while (true) {
            Scanner scanner = new Scanner(System.in);
            String next = scanner.nextLine();
            try {
                String frame = "1ACFFC1DB513073911AE03E720FAF000AF060020F8F0002D0000AE002833EE0928E9D70F532AC028D6FF2709D709D709D709D709D709D709D709D709D709D709D709D729D709C7D47909E3A7B4D0979917FFF509D709D7F6D709D7A977A957A9D78957095789578957895789D709D709D709D709D709D709D509489648964896D71A0AA7D72120805B29D608D680D799D086D709C82BF608F818A87CA961B18D528FB10CD709D50BD7093009D73BC309C3E700098504E624D2C7DC43D9F624F63DF60DF62209C6F62A29FFCC4B1F39C3AADBB40EDDD94ACF3016BC09D709D709D709D709D7F63409D709D709D7E9D709D709D709D709A37DA3F5C8F6D7A39309D709D709D709D709D73D31ECD753D70998573F2D983E9CAD987C4B4699B1598B9844072B99EB5090D165D539A942CC59AB09D709D709D777D509D709D709D777D509C109F1F62409D709D709D7A27452E81912FC8A045D60D084D6430517D3979DDBC1AFF9E4324CD709CBC87F09DD64D70BD708D725D72A9727D7100AA5D71949EE49EFE1985286520409045DF9D1F9D309CFD1DD09C70932FC32D1A94CA94CDC74DC74270B270BD3102069D71957EFBDEFE199E786520466045DF9D3F9D30DE3DA17098D09D7473131EC475E108F469E25A4471AB46347F3ABCE434A775D0FBB1111779C13762DD709D709D709A90BD709D709D709A90BD713D72BD7093469";
                new SuSatTypeTelemetryFrame(8L, frame, DateUtil.toLocalDateTime("2021-06-01 11:30:16"), false, 1L)
                        .unpack();
                // frame = "1ACFFC1D87A20F37599803D92C173EC00F2430171EC00E00211579A7C663839C12C5BD9DD81C3B4837F02CC4EED709D7192128D74CF609D708462D3FFAD5134A48A389420DD649D7E1DF25D7A8D708E83CD6089816B866B809D70A28E6D709D709D709D709D7097689DF09D709D709D709D709D709A1F6D709D709D71D2C19D788F209D709D609D709D0F62109D7A22CE778209709D709D609D709D0F62109D7CD4AA94BD34622D509D6F64209D7FEEC1EA3056609D7A0A391E4FEFB1EB5056709D709D709D709D709D709E38740DA0D00132AE709174DD709D709D709D0F22C18D719FB88C735CA5EDD037D79A779A7C663839C11CEFB9DD8648F4835B03AB1ECD709D70B24FCD70F8C235B09D2D0D70DD5FAB709D152F585D70C9309D31B14A9D700D718C218D719D709D709D3392299D718D83E8E0ED4DEFA1EE9C9D82DF81EC9C9D909D3192299D74C4709D708442B3FD8D5FF4A48A589400DD642D7E1DF1BD7AFD708E83CC719981638E63809D70A28E6D709D709D709D709D7097689DF09D709D709D709D709D709A1F6D709D709D32D0889D72AD75CD78128FED7B6DB9497C50D0FB36AD83E8E06D47CD709DEA2DEAAD755FCBED3DBFFB3D30B2479D70F8C225B09D25DD70DE7FC7709C606E050C00A0024C0371706F326C0171707D70DC7FC770992A9D709D69BF5E1260BC194967B579ED3089C093F01C309718CAB";
                // new SuSatTypeTelemetryFrame(1L, frame, DateUtil.toLocalDateTime("2021-06-01 11:30:16"), false, 1L)
                //         .unpack();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @Test
    public void test2() throws IOException {
        TimeInterval timer = DateUtil.timer();
        File file = new File("C:\\Users\\JiachengLai\\Desktop\\回放.txt");
        BufferedReader br = new BufferedReader(new FileReader(file));//构造一个BufferedReader类来读取文件
        String s;
        int count = 0;
        while ((s = br.readLine()) != null) {//使用readLine方法，一次读一行
            log.info("=======当前解析遥测帧计数：" + (++count) + "=========");
            telemetryFrameController.playBackByString(9L, s, 1427990783569518594L, 0);

            System.out.println("遥测帧解析入库耗时：" + timer.intervalSecond() + "s");
        }
    }

    @Test
    public void playBackDat() {
        long satelliteId = 9L;
        String path = "E:\\Download\\20210913_100000.dat";
        telemetryFrameController.playBackByDat(satelliteId, path, 233L, 1);
    }
}
