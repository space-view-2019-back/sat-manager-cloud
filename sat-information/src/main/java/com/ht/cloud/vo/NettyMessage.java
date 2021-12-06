 package com.ht.cloud.vo;

import com.ht.cloud.enums.InformationTypeEnum;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class NettyMessage {
    
    private String tcpInfo; // 链路信息
    private String satelliteName;  //卫星名称
    private InformationTypeEnum typeEnum; // 信息类别
    private String infoType; // 信息类别
    private String sendSrc; // 发送方标识
    private String sendTar; // 接收方标识
    private String packageSeq; // 包序号配置
    private String date; // 日期配置
    private String time; // 时间配置
    private Integer dataLength; // 数据域长度
    private String telemetryData; // 数据内容
    private boolean isSuccessAck = false;
    private StringBuffer logBuffer = new StringBuffer();
    
    @Override
    public String toString() {
        return "NettyMessage [tcpInfo=" + tcpInfo + ", satelliteName=" + satelliteName + ", typeEnum=" + typeEnum.getDesc()
             + "]";
    }
}
