package com.ht.cloud.schedule.systemMonitor.bo;

import lombok.Data;

import java.sql.Timestamp;

@Data
public class RaidMonitorParam {

    private String uuid;

    private String logdeviceid;
    private String hostname;

    //总状态
    private Boolean allState;

    //raid卡编号
    private int adapter;
    //所属磁盘组
    private int diskGroup;
    private Timestamp createTime;

    //磁盘编号
    private int physicalDisk;
    //raid级别
    private String raidLevel;
    //raid状态
    private String raidState;
    //raid卡槽号
    private int slotNumber;
    //磁盘空间
    private Double rawSize;
    //使用空间
    private Double usedSize;
    //剩余空间
    private Double freeSize;
    //磁盘状态
    private String diskState;
    //磁盘序列号
    private String inquiryData;
    //raid卡名称
    private String productName;
    //磁盘错误数
    private int failureCount;
    //磁盘设备全球唯一编号
    private String WWN;

    // 磁盘读速度
    private Double diskioreadrate;
    // 磁盘写速度
    private Double diskiowriterate;
}
