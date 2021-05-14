package com.ht.cloud.enums;

import com.ht.cloud.constant.SatGlobalConstant;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ServiceLogTypeEnum {
    /* sat-information */
    INFORMATION_TCP_TELEMETRY_RECEIVE(SatGlobalConstant.SAT_INFORMATION, 1, false, "TCP遥测接收"),
    INFORMATION_TCP_INSTRUCTION_ACK(SatGlobalConstant.SAT_INFORMATION, 2, false, "TCP指令应答"),
    INFORMATION_TCP_INSTRUCTION_SEND(SatGlobalConstant.SAT_INFORMATION, 3, true, "TCP指令发送"),
    INFORMATION_TCP_LINK_RETENTION(SatGlobalConstant.SAT_INFORMATION, 4, false, "TCP链路保持"),
    INFORMATION_FTP_DATA_PUSH(SatGlobalConstant.SAT_INFORMATION, 5, true, "FTP数据推送"),
    INFORMATION_DING_TALK_PUSH(SatGlobalConstant.SAT_INFORMATION, 6, false, "钉钉信息推送"),
    INFORMATION_API_PUSH(SatGlobalConstant.SAT_INFORMATION, 7, true, "外部消息通知"),
    INFORMATION_API_TLE_GAIN(SatGlobalConstant.SAT_INFORMATION, 8, false, "外部信息TLE获取"),

    /* sat-telemetry */
    TELEMETRY_UNPACK(SatGlobalConstant.SAT_TELEMETRY, 9, false, "遥测解析"),

    /* sat-data-transmission */
    DATA_TRANSMISSION_PARSE(SatGlobalConstant.SAT_DATA_TRANSMISSION, 10, true, "数传解析"),

    /* sat-task */
    TASK_MANAGE(SatGlobalConstant.SAT_TASK, 11, true, "任务管理"),

    /* sat-station */
    STATION_MANAGE(SatGlobalConstant.SAT_STATION, 12, true, "地面站资源"),

    /* sat-satellite */
    SATELLITE_MANAGE(SatGlobalConstant.SAT_SATELLITE, 13, true, "卫星资源"),
    SATELLITE_SATTION_CONNECT(SatGlobalConstant.SAT_SATELLITE, 21, true, "卫星资源"),
    SATELLITE_SATTION_DISCONNECT(SatGlobalConstant.SAT_SATELLITE, 22, true, "卫星资源"),

    /* sat-user */
    USER_MANAGE(SatGlobalConstant.SAT_USER, 14, true, "用户管理"),
    USER_ROLE_MANAGE(SatGlobalConstant.SAT_USER, 15, true, "角色管理"),
    USER_PERMISSION_MANAGE(SatGlobalConstant.SAT_USER, 16, true, "权限管理"),
    USER_SUBSCRIBE_MANAGE(SatGlobalConstant.SAT_USER, 17, true, "订阅管理"),
    USER_LOGIN(SatGlobalConstant.SAT_USER, 19, true, "用户登录"),
    USER_LOGOUT(SatGlobalConstant.SAT_USER, 20, true, "用户退出"),
    USRE_SUBSCRIPTION(SatGlobalConstant.SAT_USER, 21, true, "用户新增参数订阅"),
    USER_UNSUBSCRIBE(SatGlobalConstant.SAT_USER, 22, true, "用户取消参数订阅"),
    /* sat-health-monitor */
    PARAM_CHECK_ERROR(SatGlobalConstant.SAT_HEALTH_MONITOR, 18, true, "参数判读");

    /**
     * 对应的微服务名
     */
    private String service;

    /**
     * 日志类型
     */
    private Integer type;

    /**
     * 标志该类型是否必须含有ID
     */
    private boolean needId;
    /**
     * 日志类型描述
     */
    private String description;


    public static ServiceLogTypeEnum getEtyByType(Integer type) {
        ServiceLogTypeEnum[] enums = ServiceLogTypeEnum.values();
        for (ServiceLogTypeEnum temp : enums) {
            if (temp.getType().equals(type)) {
                return temp;
            }
        }
        throw new RuntimeException("type 错误");
    }

}
