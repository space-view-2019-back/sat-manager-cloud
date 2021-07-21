package com.ht.cloud.schedule.systemMonitor.bo;

import lombok.Data;

import java.sql.Timestamp;

@Data
public class NetMonitorParam {

    private String uuid;

    private String logdeviceid;
    private String hostname;
    private String networkname;
    private Timestamp createTime;

    //**********************************网卡****************************************/
    //带宽
    private Double downstreamRate;
    private Double upstreamRate;
    //包数
    private Double in_packages_per;
    private Double out_packages_per;
    //错误数
    private Double in_errorpackages_per;
    private Double out_errorpackages_per;
    //丢包数
    private Double in_drops_per;
    private Double out_drops_per;

}
