package com.ht.cloud.model.vo;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.*;

import java.sql.Timestamp;

/**
 * @program: sat-manager-cloud-automatic-service
 * @description: 遥测解析配置
 * @author: JiachengLai
 * @create: 2022-08-25
 **/

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TelemetryParseConfig {

    /**
     * 测控圈次id
     */
    private Long telemetryPlanId;

    /**
     * 是否CAN数据,true-can数据 false-实时数据
     */
    private Boolean canFlag = false;

    /**
     * 遥测帧接收时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    public Timestamp frameInsertTime;

    /**
     * 数据类型
     */
    public DataTypeEnum dataTypeEnum;

    /* ++++++++++++++++++++++++++遥测解析配置++++++++++++++++++++++++++ */
    /**
     * 是否跳过延时遥测解析（一般用于CAN遥测帧解析）
     */
    private Boolean skipDelayedPackage;

    /**
     * 是否解析参数
     */
    private Boolean parseParam;

    /**
     * 是否解析自定义参数
     */
    private Boolean parseCustomizedParam;
    /* ++++++++++++++++++++++++++健康判读解析配置++++++++++++++++++++++++++ */
    /**
     * 是否发送至健康判读
     */
    private Boolean sendToHealthCheckQueue = true;

    /**
     * 是否星时校准
     */
    private Boolean correctSatelliteTime;

    /**
     * 是否参数健康判读
     */
    private Boolean healthCheck;

    /**
     * 是否WebSocket推送
     */
    private Boolean pushByWebsocket;

    public TelemetryParseConfig(Long taskId, Timestamp frameInsertTime, DataTypeEnum dataTypeEnum, Boolean canFlag) {
        this.telemetryPlanId = taskId;
        this.frameInsertTime = frameInsertTime;
        this.dataTypeEnum = dataTypeEnum;
        this.canFlag = canFlag;
        switch (dataTypeEnum) {
            case REALTIME:
                this.sendToHealthCheckQueue = true;
                this.skipDelayedPackage = false;
                this.parseParam = true;
                this.parseCustomizedParam = true;
                this.correctSatelliteTime = true;
                this.healthCheck = true;
                this.pushByWebsocket = true;
                break;
            case CAN:
                this.sendToHealthCheckQueue = true;
                this.skipDelayedPackage = true;
                this.parseParam = true;
                this.parseCustomizedParam = true;
                this.correctSatelliteTime = true;
                this.healthCheck = false;
                this.pushByWebsocket = false;
                break;
            case PLAYBACK:
                this.sendToHealthCheckQueue = true;
                this.skipDelayedPackage = false;
                this.parseParam = true;
                this.parseCustomizedParam = true;
                this.correctSatelliteTime = false;
                this.healthCheck = true;
                this.pushByWebsocket = true;
                break;
            case ONLY_UNPACK_PACKAGE:
                this.sendToHealthCheckQueue = false;
                this.skipDelayedPackage = false;
                this.parseParam = false;
                this.parseCustomizedParam = false;
                this.correctSatelliteTime = false;
                this.healthCheck = false;
                this.pushByWebsocket = false;
                break;
            case NO_SEND_HEALTH_MONITOR:
                this.sendToHealthCheckQueue = false;
                this.skipDelayedPackage = false;
                this.parseParam = true;
                this.parseCustomizedParam = true;
                this.correctSatelliteTime = false;
                this.healthCheck = false;
                this.pushByWebsocket = false;
                break;
        }
    }

    @AllArgsConstructor
    public enum DataTypeEnum {
        REALTIME(1, "实时遥测"),
        CAN(2, "CAN数据"),
        PLAYBACK(3, "回放数据"),
        ONLY_UNPACK_PACKAGE(4, "仅解包不解参不判读"),
        NO_SEND_HEALTH_MONITOR(5, "不发送至健康判读微服务");

        @Setter
        @EnumValue
        private Integer type;

        @Getter
        @Setter
        private String desc;

        @JsonCreator
        public static DataTypeEnum getEnumByType(Integer type) {
            DataTypeEnum[] enums = DataTypeEnum.values();
            for (DataTypeEnum temp : enums) {
                if (temp.type.equals(type)) {
                    return temp;
                }
            }
            return null;
        }

        @JsonValue
        public Integer getType() {
            return type;
        }
    }
}
