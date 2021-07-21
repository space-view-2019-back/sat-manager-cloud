package com.ht.cloud.schedule.systemMonitor.bo;

import lombok.Data;

import java.sql.Timestamp;

@Data
public class DiskMonitorParam {

    private String uuid;

    private String logdeviceid;
    private String hostname;
    private String diskname;
    private long badchannel;
    private Timestamp createTime;

    //**********************************硬盘****************************************/
    //磁盘的已用存储空间
    private Long used_disk;
    //磁盘使用率
    private Double utilization_disk;
    //普通用户和超级用户的磁盘剩余存储空间
    private Long free_disk;
    //普通用户的磁盘剩余存储空间。
    private Long avail_disk;
    //磁盘存储总量
    private Long total_disk;
    //磁盘每秒读取的字节数
    private Double readbytes;
    //磁盘每秒写入的字节数
    private Double writebytes;
    //磁盘每秒的读请求数量
    private Double readiops;
    //磁盘每秒的写请求数量
    private Double writeiops;
    //inode 使用率
    private Double inode_disk;

}
