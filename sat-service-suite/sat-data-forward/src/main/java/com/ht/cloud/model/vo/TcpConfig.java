package com.ht.cloud.model.vo;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TcpConfig {

    /**
     * 端口
     */
    private int port;
    /**
     * 名称
     */
    private String name;

    /**
     * 地面站两行
     */
    private String catalogNumber;


    /**
     * 运管系统ID
     */
    private Long satelliteId;

    /**
     * 回放路径
     */
    private String datPath;

    /**
     * 字节长度
     */
    private int byteSize;

}
