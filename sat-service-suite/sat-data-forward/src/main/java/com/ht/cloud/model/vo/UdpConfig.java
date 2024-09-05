package com.ht.cloud.model.vo;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UdpConfig {

    /**
     * 主机地址
     */
//    private String host;

    /**
     * 端口
     */
//    private int port;

    /**
     * 服务端口IP
     */
    private int serverPort;

    /**
     * 落盘文件路径
     */
    private String logPath;

    /**
     * 网卡名称
     */
    private String networkName;

    /**
     * 消息类型
     */
    private String  dataType;

    /**
     *帧封装地址
     */
    private String  frameUrl;

}
