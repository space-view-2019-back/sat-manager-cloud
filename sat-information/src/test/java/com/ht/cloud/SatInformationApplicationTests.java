package com.ht.cloud;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.entity.BDingTalkRobot;
import com.ht.cloud.utils.RobotHelperUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/

@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest(classes = SatInformationApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatInformationApplicationTests {

    /**
     * 测试方法
     * 
     * @param webhook
     * @param signKey
     */
    @Test
    public void testDingTalkSend() {
        String webhook =
            "https://oapi.dingtalk.com/robot/send?access_token=3ed5dda3ecdee1db3ce6728d4108b2b09651d0d88b573a9b31d9dbadcd1dd94f",
            signKey = "SECb827d39d2e81b3547c1120b069f840fe3ea79d732626e6a77a9c9fb7ded2bee0";
        DingTalkMessage msg = new DingTalkMessage();
        msg.setContent("22222");
        msg.setTitle("222222");
        msg.setLevel(0);
        msg.setIsAtAll(false);
        List<String> mobileList = new ArrayList<>();
        msg.setMobileList(mobileList);
        BDingTalkRobot robot = new BDingTalkRobot();
        robot.setWebhook(webhook);
        robot.setSignKey(signKey);
        robot.setLevel(0);
        RobotHelperUtil.sendMessageByMarkdown(msg, robot);
    }

}
