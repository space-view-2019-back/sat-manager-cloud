package com.ht.cloud.schedule.systemMonitor.bo;

import lombok.Data;

import java.util.List;

/**
 * @program: system-monitor
 * @description: 系统资源状况
 * @author: JiachengLai
 * @create: 2021-04-08
 **/

@Data
public class Performance {
    /**
     * cpu资源占用率，单位%
     */
    private Double cpuUsage;

    /**
     * 内存占用率，单位%
     */
    private Double memoryUsage;

    /**
     * 线程数量
     */
    private Integer threadNum;

    /**
     * 硬盘监视数据
     */
    private List<DiskMonitorParam> diskMonitorParams;

    /**
     * 阵列监视数据
     */
    private List<RaidMonitorParam> raidMonitorParams;

    /**
     * 网络监视数据
     */
    private List<NetMonitorParam> netMonitorParams;
}
