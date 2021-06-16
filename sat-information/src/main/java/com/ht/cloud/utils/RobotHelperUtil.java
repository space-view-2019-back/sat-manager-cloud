package com.ht.cloud.utils;

import java.net.URLEncoder;
import java.util.Base64;
import java.util.Date;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import com.dingtalk.api.DefaultDingTalkClient;
import com.dingtalk.api.request.OapiRobotSendRequest;
import com.dingtalk.api.response.OapiRobotSendResponse;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BDingTalkRobot;
import com.ht.cloud.entity.SDingTalkLog;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: SatManager
 * @description:机器人工具类 每个机器人每分钟最多发送20条 , 限制6 个机器人/群
 * @author: JiachengLai
 * @create: 2020-02-18
 **/

@Slf4j
@Component
public class RobotHelperUtil {
    /**
     * 消息类型
     */
    private static final String MSG_TYPE_MARKDOWN = "markdown";

    /**
     * 调用钉钉SDK发送钉钉消息
     * 
     * @param msg
     *            消息对象
     * @param robot
     *            机器人对象
     * @return 成功 true | 失败false
     */
    public static boolean sendMessageByMarkdown(DingTalkMessage msg, BDingTalkRobot robot) {
        DefaultDingTalkClient client = getInstanceSignUrl(robot);

        StringBuffer markdownText = new StringBuffer();
        /* 添加提示消息 */
        if (msg.getIsAddTitleAndTime()) {
            markdownText = new StringBuffer(RobotHelperUtil.addTitleAndTime(msg.getTitle(), markdownText.toString()));
        }
        markdownText.append(msg.getContent());
        /* 输出发送到钉钉的消息到日志中 */
//        log.info(markdownText.toString());

        OapiRobotSendRequest request = new OapiRobotSendRequest();
        if (!CollectionUtils.isEmpty(msg.getMobileList())) {
            // 发送消息并@ 以下手机号联系人
            OapiRobotSendRequest.At at = new OapiRobotSendRequest.At();
            at.setAtMobiles(msg.getMobileList());
            request.setAt(at);
            if(msg.getShowMobileList()) {
                markdownText.append("\n\n");
                for (String mobile : msg.getMobileList()) {
                    markdownText.append("@").append(mobile).append(StringUtils.SPACE);
                }
            }
        }
        if (msg.getIsAtAll() || robot.getLevel().equals(1)) {
            // @all
            OapiRobotSendRequest.At at = new OapiRobotSendRequest.At();
            at.setIsAtAll(true);
            request.setAt(at);
        }
        OapiRobotSendRequest.Markdown markdown = new OapiRobotSendRequest.Markdown();
        markdown.setTitle(msg.getTitle());
        markdown.setText(markdownText.toString());
        request.setMsgtype(RobotHelperUtil.MSG_TYPE_MARKDOWN);
        request.setMarkdown(markdown);
        OapiRobotSendResponse response = new OapiRobotSendResponse();
        try {
            response = client.execute(request);
        } catch (Exception e) {
            log.error("发送Markdown消息失败，" + e);
        }
        /* 记录钉钉消息 */
        Boolean isSendSuccess = (null != response && response.isSuccess());
        SDingTalkLog ety = ServiceUtil.util.dingTalkLogService.save(DingTalkLogEnum.getEntityByCode(msg.getType()),
            msg.getTitle(), markdownText.toString(), client.getRequestUrl(), robot.getSatelliteId(),robot.getId(), isSendSuccess);

        // 推送至日志MQ,清除信息
        SServiceLog log =
            ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_DING_TALK_PUSH, ety, null, msg.getSatelliteId());
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);

        return isSendSuccess;
    }

    /**
     * 在标题后拼接当前时间
     * 
     * @param title
     *            标题
     * @param markdownText
     *            消息文本
     * @return 拼接之后的字符串
     */
    private static String addTitleAndTime(String title, String markdownText) {
        markdownText = MarkdownUtil.generateBoldContent(title) + "\n\n"
            + MarkdownUtil.generateBoldContent(DateUtil.formatByDefault(new Date())) + "\n\n" + markdownText;
        return markdownText;
    }

    /**
     * 根据机器人对象对象生成DefaultDingTalkClient自签实例
     * 
     * @param robot
     * @return DefaultDingTalkClient自签实例
     */
    public static DefaultDingTalkClient getInstanceSignUrl(BDingTalkRobot robot) {
        StringBuffer urlBuffer = new StringBuffer(robot.getWebhook());
        // 获取时间戳
        Long timestamp = System.currentTimeMillis();
        // 把时间戳和密钥拼接成字符串，中间加入一个换行符
        String stringToSign = timestamp + "\n" + robot.getSignKey();
        try {
            // 声明一个Mac对象，用来操作字符串
            Mac mac = Mac.getInstance("HmacSHA256");
            // 初始化Mac对象，设置Mac对象操作的字符串是UTF-8类型，加密方式是SHA256
            mac.init(new SecretKeySpec(robot.getSignKey().getBytes("UTF-8"), "HmacSHA256"));
            // 把字符串转化成字节形式
            byte[] signData = mac.doFinal(stringToSign.getBytes("UTF-8"));
            // 新建一个Base64编码对象
            Base64.Encoder encoder = Base64.getEncoder();
            // 把上面的字符串进行Base64加密后再进行URL编码
            String sign = URLEncoder.encode(new String(encoder.encodeToString(signData)), "UTF-8");
            urlBuffer.append("&timestamp=").append(timestamp).append("&sign=").append(sign);
            return new DefaultDingTalkClient(urlBuffer.toString());
        } catch (Exception e) {
            log.error("钉钉机器人自签出错...Please check it");
        }
        return new DefaultDingTalkClient(urlBuffer.toString());
    }

}
