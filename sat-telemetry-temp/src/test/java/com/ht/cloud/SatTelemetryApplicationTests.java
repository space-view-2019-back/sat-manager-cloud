package com.ht.cloud;

import java.util.ArrayList;
import java.util.List;

import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import com.ht.cloud.bo.frame.SuSatTypeTelemetryFrame;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;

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
        try {} catch (Exception e) {
            e.printStackTrace();
        }
    }

//    @Test
    public void test1() {
        List<BParamData> paramDataList = new ArrayList<>();
        BParamData add = new BParamData();
        paramDataList.add(add);
        /* 按包发送遥测参数消息给健康判读所用MQ */
        String message = JacksonUtil.toJsonString(paramDataList);
        String hashKey = String.valueOf(IdUtil.getSnowflake(1, 1).nextId());
        ServiceUtil.serviceUtil.rocketMQTemplate.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG, message, hashKey, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                //发送失败
                if (!SendStatus.SEND_OK.equals(sendResult.getSendStatus())) {
                    log.error("消息{}发送给健康判读微服务失败！", message);
                }
                log.error("消息 SEND_OK");
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("消息{}发送给健康判读微服务失败！", message);
            }
        });
    }
//        TimeInterval timer = DateUtil.timer();
//        try {
//            File file = new File("C:\\Users\\JiachengLai\\Desktop\\苏丹所有遥测帧.txt");
//            BufferedReader br = new BufferedReader(new FileReader(file));//构造一个BufferedReader类来读取文件
//            String s;
//            int count = 0;
//            while ((s = br.readLine()) != null) {//使用readLine方法，一次读一行
//                log.info("=======当前解析遥测帧计数：" + (++count) + "=========");
//                new SuSatTypeTelemetryFrame(1L, s, null, 1L).unpack();
//            }
//        } catch (Exception e) {
//            e.printStackTrace();
//        }
//        System.out.println("苏丹一号遥测帧解析入库耗时：" + timer.intervalSecond() + "s");
//    }
}
