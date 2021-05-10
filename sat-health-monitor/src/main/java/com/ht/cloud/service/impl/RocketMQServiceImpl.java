package com.ht.cloud.service.impl;

import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ListSplitter;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.ListUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.rocketmq.client.exception.MQBrokerException;
import org.apache.rocketmq.client.exception.MQClientException;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.remoting.exception.RemotingException;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

/**
 * @author WangHuan
 * @date 2021年4月14日
 */
@Slf4j
@Service
public class RocketMQServiceImpl implements RocketMQService {

    @Autowired
    public RocketMQTemplate rocketMQTemplate;

    @Resource
    private DefaultMQProducer defaultMQProducer;

    private final static Integer MAX_BATCH_SIZE = 500;

    @Override
    public void asyncSend(String destination, Object message) {
        rocketMQTemplate.asyncSend(destination, JacksonUtil.toJsonString(message), new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                // 发送失败
                if (!SendStatus.SEND_OK.equals(sendResult.getSendStatus())) {
                    log.error(destination + "发送失败..." + sendResult.getMsgId());
                }
            }

            @Override
            public void onException(Throwable e) {
                log.error(e.getMessage(), e);
            }
        });

    }

    @Override
    public void batchSend(List<Message> messageList) {
        try {

//            List<List<Message>> splitRet = splitList(messageList,MAX_BATCH_SIZE);
//            for (List<Message> msgList : splitRet) {
//                if(ObjectUtils.isNotEmpty(msgList)){
//
//                }
//            }

            //then you could split the large list into small ones:
            ListSplitter splitter = new ListSplitter(messageList);
            while (splitter.hasNext()) {
                try {
                    List<Message>  listItem = splitter.next();
                    defaultMQProducer.send(listItem);
                    ThreadUtil.sleep(50);
                } catch (Exception e) {
                    e.printStackTrace();
                    //handle the error
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

//    /**
//     * 将一个list均分成n个list,主要通过偏移量来实现的
//     * @param source
//     * @return
//     */
//    public static <T> List<List<T>> splitList(List<T> source,int listLength){
//        List<List<T>> result=new ArrayList<List<T>>();
//        int sourceSize = source.size();
//        int listSize = sourceSize%listLength == 0 ? sourceSize/listLength :( source.size()/listLength+1);
//        int remaider=sourceSize%listSize; //(先计算出余数)
//        int number=sourceSize/listSize; //然后是商
//        int offset=0;//偏移量
//        for(int i=0;i<listSize;i++){
//            List<T> value=null;
//            if(remaider>0){
//                value=source.subList(i*number+offset, (i+1)*number+offset+1);
//                remaider--;
//                offset++;
//            }else{
//                value=source.subList(i*number+offset, (i+1)*number+offset);
//            }
//            result.add(value);
//        }
//        return result;
//    }

    //按照给定长度均分list
    public static <T> List<List<T>> splitList(List<T> list, int listLength){
        int length = list.size();
        // 计算可以分成多少组
        int num = ( length + listLength - 1 )/listLength ;
        List<List<T>> newList = new ArrayList<>(num);
        for (int i = 0; i < num; i++) {
            // 开始位置
            int fromIndex = i * listLength;
            // 结束位置
            int toIndex = (i+1) * listLength < length ? ( i+1 ) * listLength : length ;
            newList.add(list.subList(fromIndex,toIndex)) ;
        }
        return  newList ;
    }



    @SuppressWarnings("unused")
    public static void main(String[] args) {
        List<Integer> integers=new ArrayList<>();
        integers.add(1);
        integers.add(2);
        integers.add(3);
        integers.add(4);
        integers.add(5);
        integers.add(6);
        integers.add(7);
        integers.add(8);
        integers.add(9);
        integers.add(10);
        System.out.println(integers.size());
        List<List<Integer>> lists=splitList(integers, 9);
        System.out.println(lists);
    }

}
