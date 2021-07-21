package com.ht.cloud.schedule.systemMonitor.bo;

import lombok.Data;

import java.util.List;

/**
 * @program: system-monitor
 * @description: 系统状态信息
 * @author: JiachengLai
 * @create: 2021-04-08
 **/

@Data
public class SystemStatus {
    private String sourceSys;
    private String type;
    private String createTime;
    private String startTime;
    private Performance performance;
    private List<ProcessStatus> processStatus;
}
