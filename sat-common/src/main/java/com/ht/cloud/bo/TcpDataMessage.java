package com.ht.cloud.bo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * @program: sat-manager-cloud
 * @description: TCP数据信息
 * @author: JiachengLai
 * @create: 2021-03-31
 **/

@Data
@AllArgsConstructor
public class TcpDataMessage {
    private Long satelliteId;
    private String message;
}
