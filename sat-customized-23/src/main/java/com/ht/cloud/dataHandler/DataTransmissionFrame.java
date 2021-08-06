package com.ht.cloud.dataHandler;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-12
 **/

@Slf4j
@Data
public class DataTransmissionFrame {

    /**
     * 虚拟信道类型
     */
    private String virtualChannel;

    /**
     * 帧计数
     */
    private Long frameCount;

    /**
     * 回放标志 0：回放 1：直传
     */
    private Integer playBackFlag;

    /**
     * 回放地址 当传输实时遥测数据和空帧时，此处填充“0xAAAAAAAA”
     * 当传输其它数传帧时，则填充对应数传帧的回放地址，长度不足时，高位填充0；
     */
    private String playBackAddress;

    /**
     * 帧内容(整一帧的内容)
     */
    private byte[] frameData;

    /**
     * 卫星id
     */
    private Long satelliteId;

    /**
     * 上一数传帧数据
     */
    private DataTransmissionFrame preFrame;

}
