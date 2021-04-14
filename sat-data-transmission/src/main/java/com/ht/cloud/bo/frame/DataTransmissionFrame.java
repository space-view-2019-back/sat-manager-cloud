package com.ht.cloud.bo.frame;

import lombok.Data;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-12
 **/

@Data
public class DataTransmissionFrame {
    private String frameType; // 帧类型
    private Long frameCount; // 帧类型相应的帧计数
    private byte[] frameData; // 帧内容
}
