package com.ht.cloud.constant;

/**
 * Rocketmq推送常量类
 */
public class RocketMQGlobalConstant {

    /**
     * 钉钉机器人推送渠道号
     * 推送内容： DingTalkMessage
     */
    public static final String TOPIC_DING_TALK_MSG = "topic_ding_talk_msg";
    public static final String CONSUMER_DING_TALK_MSG_GROUP = "consumer_ding_talk_msg_group";


    /**
     * websocket推送渠道号
     * 推送内容： WebSocketMessage
     */
    public static final String TOPIC_WEBSOCKET_PUSH_MSG = "topic_websocket_push_msg1";
    public static final String CONSUMER_WEBSOCKET_PUSH_MSG_GROUP = "consumer_websocket_push_msg_group1";

    /**
     * tcp数据推送渠道号
     * 推送内容： TCP数据
     */
    public static final String TOPIC_TCP_DATA_MSG = "topic_tcp_data_msg1";
    public static final String CONSUMER_TCP_DATA_MSG_GROUP = "consumer_tcp_data_msg_group1";

    /**
     * 遥测参数健康状态判断推送渠道号
     * 推送内容： BParamData
     */
    public static final String TOPIC_PARAM_DATA_HEALTH_MSG = "topic_param_data_health_msg1";
    public static final String CONSUMER_PARAM_DATA_HEALTH_MSG_GROUP = "consumer_param_data_health_msg_group1";
}
